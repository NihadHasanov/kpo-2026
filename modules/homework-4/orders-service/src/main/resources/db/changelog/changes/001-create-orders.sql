--liquibase formatted sql
--changeset market:001-create-orders
CREATE TABLE orders (
    id UUID PRIMARY KEY,
    user_id VARCHAR(100) NOT NULL CHECK (btrim(user_id) <> ''),
    amount NUMERIC(19,2) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    description VARCHAR(500) NOT NULL CHECK (btrim(description) <> ''),
    status VARCHAR(16) NOT NULL CHECK (status IN ('NEW','FINISHED','CANCELLED')),
    failure_reason VARCHAR(32),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((status = 'CANCELLED' AND failure_reason IS NOT NULL AND failure_reason IN ('ACCOUNT_NOT_FOUND','INSUFFICIENT_FUNDS'))
        OR (status <> 'CANCELLED' AND failure_reason IS NULL))
);
