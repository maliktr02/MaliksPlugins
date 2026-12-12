CREATE TABLE IF NOT EXISTS eco_accounts (
    uuid        VARCHAR(36)      NOT NULL,
    currency    VARCHAR(32)      NOT NULL DEFAULT 'money',
    balance     DECIMAL(19, 2)   NOT NULL DEFAULT 0,
    updated_at  BIGINT           NOT NULL,
    PRIMARY KEY (uuid, currency)
);

CREATE TABLE IF NOT EXISTS eco_transactions (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    uuid          VARCHAR(36)     NOT NULL,
    currency      VARCHAR(32)     NOT NULL,
    amount        DECIMAL(19, 2)  NOT NULL,
    balance_after DECIMAL(19, 2)  NOT NULL,
    type          VARCHAR(32)     NOT NULL,
    reference     VARCHAR(128),
    created_at    BIGINT          NOT NULL
);

CREATE TABLE IF NOT EXISTS eco_transfers (
    idempotency_key VARCHAR(128) NOT NULL PRIMARY KEY,
    from_uuid       VARCHAR(36)  NOT NULL,
    to_uuid         VARCHAR(36)  NOT NULL,
    currency        VARCHAR(32)  NOT NULL,
    amount          DECIMAL(19, 2) NOT NULL,
    created_at      BIGINT       NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_eco_transactions_uuid ON eco_transactions (uuid, created_at);
CREATE INDEX IF NOT EXISTS idx_eco_accounts_balance ON eco_accounts (currency, balance);
