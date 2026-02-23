--liquibase formatted sql

--changeset paydemo:007-create-scheduled-transactions-table
CREATE TABLE scheduled_transactions (
    id              BIGSERIAL PRIMARY KEY,
    sender_id       BIGINT         NOT NULL REFERENCES users(id),
    receiver_id     BIGINT         NOT NULL REFERENCES users(id),
    amount          NUMERIC(15,2)  NOT NULL,
    description     VARCHAR(500),
    cron_expression VARCHAR(100),
    next_execution  TIMESTAMP      NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    recurring       BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP      NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_scheduled_tx_sender_id ON scheduled_transactions(sender_id);
CREATE INDEX idx_scheduled_tx_status ON scheduled_transactions(status);
CREATE INDEX idx_scheduled_tx_next_execution ON scheduled_transactions(next_execution);
