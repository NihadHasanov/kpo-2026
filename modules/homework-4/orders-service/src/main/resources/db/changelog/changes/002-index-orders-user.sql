--liquibase formatted sql
--changeset market:002-index-orders-user
CREATE INDEX orders_user_idx ON orders(user_id, created_at, id);
