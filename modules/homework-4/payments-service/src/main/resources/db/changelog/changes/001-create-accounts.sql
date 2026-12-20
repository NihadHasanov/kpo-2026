--liquibase formatted sql
--changeset market:001-create-accounts
CREATE TABLE accounts (
    user_id VARCHAR(100) PRIMARY KEY CHECK (btrim(user_id) <> ''),
    balance NUMERIC(19,2) NOT NULL DEFAULT 0 CHECK (balance >= 0 AND balance <> 'NaN'::numeric)
);
