CREATE TABLE accounts (
    id          UUID          PRIMARY KEY,
    owner_name  VARCHAR(100)  NOT NULL,
    currency    VARCHAR(3)    NOT NULL,
    balance     NUMERIC(19,2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
    status      VARCHAR(20)   NOT NULL,
    version     BIGINT        NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL
);

CREATE TABLE transactions (
    id                 UUID          PRIMARY KEY,
    type               VARCHAR(20)   NOT NULL,
    amount             NUMERIC(19,2) NOT NULL CHECK (amount > 0),
    currency           VARCHAR(3)    NOT NULL,
    source_account_id  UUID          REFERENCES accounts (id),
    target_account_id  UUID          REFERENCES accounts (id),
    description        VARCHAR(255),
    created_at         TIMESTAMPTZ   NOT NULL,
    CHECK (source_account_id IS NOT NULL OR target_account_id IS NOT NULL)
);

-- One row per balance change. For every account: balance = SUM(amount).
CREATE TABLE ledger_entries (
    id              BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id  UUID          NOT NULL REFERENCES transactions (id),
    account_id      UUID          NOT NULL REFERENCES accounts (id),
    amount          NUMERIC(19,2) NOT NULL CHECK (amount <> 0),
    balance_after   NUMERIC(19,2) NOT NULL CHECK (balance_after >= 0),
    created_at      TIMESTAMPTZ   NOT NULL
);

CREATE INDEX idx_ledger_entries_account ON ledger_entries (account_id, id DESC);
CREATE INDEX idx_transactions_source ON transactions (source_account_id);
CREATE INDEX idx_transactions_target ON transactions (target_account_id);

-- Stored responses of money movements, so a retried request is answered
-- with the original result instead of moving money twice.
CREATE TABLE idempotency_keys (
    idempotency_key  VARCHAR(100) PRIMARY KEY,
    request_hash     CHAR(64)     NOT NULL,
    response_body    TEXT,
    created_at       TIMESTAMPTZ  NOT NULL
);
