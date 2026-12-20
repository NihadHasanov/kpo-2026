--liquibase formatted sql
--changeset market:003-create-outbox
CREATE TABLE outbox_events (
    event_id UUID PRIMARY KEY,
    topic VARCHAR(150) NOT NULL,
    message_key VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lock_token UUID,
    locked_until TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    CHECK ((lock_token IS NULL) = (locked_until IS NULL)),
    CHECK (published_at IS NULL OR lock_token IS NULL)
);
