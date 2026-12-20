--liquibase formatted sql
--changeset market:003-create-inbox
CREATE TABLE inbox_events (
    event_id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    user_id VARCHAR(100) NOT NULL,
    amount NUMERIC(19,2) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    received_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
