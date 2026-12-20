--liquibase formatted sql
--changeset market:004-index-outbox
CREATE INDEX outbox_pending_idx ON outbox_events(next_attempt_at, created_at) WHERE published_at IS NULL;
