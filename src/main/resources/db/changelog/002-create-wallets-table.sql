--liquibase formatted sql

--changeset paydemo:002-create-wallets-table
CREATE TABLE wallets (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT         NOT NULL UNIQUE REFERENCES users(id),
    balance    NUMERIC(15,2)  NOT NULL DEFAULT 0.00,
    currency   VARCHAR(3)     NOT NULL DEFAULT 'INR',
    created_at TIMESTAMP      NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP      NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_balance_non_negative CHECK (balance >= 0)
);

CREATE INDEX idx_wallets_user_id ON wallets(user_id);
