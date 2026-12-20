#!/usr/bin/env python3
"""Black-box checks against a running Docker Compose deployment (no pip dependencies)."""
import argparse
import concurrent.futures
import json
import os
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from decimal import Decimal
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = os.environ.get("MARKET_URL", "http://localhost:8080")


def api(method, path, user, body=None, expected=200):
    url = BASE + path + "?" + urllib.parse.urlencode({"user_id": user})
    data = None if body is None else json.dumps(body).encode()
    request = urllib.request.Request(url, data=data, method=method,
                                     headers={"Content-Type": "application/json"})
    try:
        response = urllib.request.urlopen(request, timeout=15)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        raw = response.read().decode()
        assert response.status == expected, (method, url, response.status, raw)
        return json.loads(raw, parse_float=Decimal)


def eventually(check, timeout=90):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        value = check()
        if value:
            return value
        time.sleep(0.5)
    raise AssertionError("Timed out waiting for expected result")


def compose(*args, input_text=None):
    return subprocess.run(["docker", "compose", *args], cwd=ROOT, input=input_text,
                          text=True, capture_output=True, check=True, timeout=120).stdout.strip()


def sql(service, database, query):
    return compose("exec", "-T", service, "psql", "-U", database, "-d", database,
                   "-At", "-v", "ON_ERROR_STOP=1", "-c", query)


def publish(topic, key, payload):
    compose("exec", "-T", "kafka", "/opt/kafka/bin/kafka-console-producer.sh",
            "--bootstrap-server", "kafka:19092", "--topic", topic,
            "--property", "parse.key=true", "--property", "key.separator=|",
            "--producer-property", "acks=all", input_text=f"{key}|{payload}\n")


def create(user, amount):
    order = api("POST", "/api/orders", user, {"amount": amount, "description": "E2E"}, 201)
    assert order["status"] == "NEW", order
    return order["id"]


def status(user, order_id, expected):
    def read():
        result = api("GET", f"/api/orders/{order_id}", user)
        if result["status"] == "NEW":
            return None
        assert result["status"] == expected, result
        return result
    return eventually(read)


def balance(user):
    return Decimal(api("GET", "/api/accounts/balance", user)["balance"])


def funded(amount):
    user = str(uuid.uuid4())
    assert api("POST", "/api/accounts", user, expected=201)["balance"] == 0
    api("POST", "/api/accounts/top-up", user, {"amount": amount})
    return user


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--failure-demo", action="store_true", help="temporarily stops Kafka")
    args = parser.parse_args()
    user = funded(1000)
    api("POST", "/api/accounts", user, expected=409)
    api("POST", "/api/accounts/top-up", user, {"amount": -1}, 400)
    order = create(user, 300)
    status(user, order, "FINISHED")
    assert balance(user) == 700
    assert any(o["id"] == order for o in api("GET", "/api/orders", user))
    failed = create(user, 1000)
    assert status(user, failed, "CANCELLED")["failureReason"] == "INSUFFICIENT_FUNDS"
    assert balance(user) == 700
    other = str(uuid.uuid4())
    api("GET", f"/api/orders/{order}", other, expected=404)
    assert status(other, create(other, 1), "CANCELLED")["failureReason"] == "ACCOUNT_NOT_FOUND"
    print("OK: six API operations, cancellation, ownership, validation")

    payload = sql("orders-db", "orders", f"SELECT payload FROM outbox_events WHERE message_key='{order}'")
    original = json.loads(payload)
    publish("market.payment-requested.v1", order, payload)
    # Distinct event ID for the same order: inbox records the event, payment PK blocks another debit.
    original["eventId"] = str(uuid.uuid4())
    publish("market.payment-requested.v1", order, json.dumps(original))
    eventually(lambda: sql("payments-db", "payments", f"SELECT count(*) FROM inbox_events WHERE order_id='{order}'") == "2")
    assert balance(user) == 700
    assert sql("payments-db", "payments", f"SELECT count(*) FROM payment_operations WHERE order_id='{order}'") == "1"
    assert sql("payments-db", "payments", f"SELECT count(*) FROM outbox_events WHERE message_key='{order}'") == "1"
    result_payload = sql("payments-db", "payments", f"SELECT payload FROM outbox_events WHERE message_key='{order}'")
    publish("market.payment-completed.v1", order, result_payload)
    assert status(user, order, "FINISHED")["status"] == "FINISHED"
    print("OK: repeated message and repeated order identity do not cause double debit")

    concurrent_user = funded(1000)
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as executor:
        credits = [executor.submit(api, "POST", "/api/accounts/top-up", concurrent_user, {"amount": 10}) for _ in range(10)]
        orders = [executor.submit(create, concurrent_user, 20) for _ in range(10)]
        for f in credits:
            f.result()
        ids = [f.result() for f in orders]
    for id_ in ids:
        status(concurrent_user, id_, "FINISHED")
    assert balance(concurrent_user) == 900
    print("OK: concurrent top-ups and payments")

    if args.failure_demo:
        outage_user = funded(100)
        compose("stop", "kafka")
        try:
            delayed = create(outage_user, 30)
            assert api("GET", f"/api/orders/{delayed}", outage_user)["status"] == "NEW"
            assert sql("orders-db", "orders", f"SELECT count(*) FROM outbox_events WHERE message_key='{delayed}' AND published_at IS NULL") == "1"
            assert balance(outage_user) == 100
        finally:
            compose("start", "kafka")
        status(outage_user, delayed, "FINISHED")
        assert balance(outage_user) == 70
        print("OK: Kafka outage and recovery")

    print("All requested E2E scenarios passed")


if __name__ == "__main__":
    main()
