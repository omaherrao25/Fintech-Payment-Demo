--liquibase formatted sql

--changeset paydemo:003-create-transactions-table
CREATE TABLE transactions (
    id              BIGSERIAL PRIMARY KEY,
    reference_id    UUID           NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    sender_id       BIGINT         REFERENCES users(id),
    receiver_id     BIGINT         REFERENCES users(id),
    amount          NUMERIC(15,2)  NOT NULL,
    type            VARCHAR(20)    NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    description     VARCHAR(500),
    created_at      TIMESTAMP      NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_transactions_reference_id ON transactions(reference_id);
CREATE INDEX idx_transactions_sender_id ON transactions(sender_id);
CREATE INDEX idx_transactions_receiver_id ON transactions(receiver_id);
CREATE INDEX idx_transactions_type ON transactions(type);
CREATE INDEX idx_transactions_status ON transactions(status);
CREATE INDEX idx_transactions_created_at ON transactions(created_at);
