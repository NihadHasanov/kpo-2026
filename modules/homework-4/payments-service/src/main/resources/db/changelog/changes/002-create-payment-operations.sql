--liquibase formatted sql
--changeset market:002-create-payment-operations
CREATE TABLE payment_operations (
    order_id UUID PRIMARY KEY,
    user_id VARCHAR(100) NOT NULL,
    amount NUMERIC(19,2) NOT NULL CHECK (amount > 0 AND amount <> 'NaN'::numeric),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PROCESSING','FINISHED','CANCELLED')),
    failure_reason VARCHAR(32),
    CHECK ((status = 'CANCELLED' AND failure_reason IS NOT NULL AND failure_reason IN ('ACCOUNT_NOT_FOUND','INSUFFICIENT_FUNDS'))
        OR (status <> 'CANCELLED' AND failure_reason IS NULL))
);
