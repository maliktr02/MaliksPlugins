CREATE TABLE IF NOT EXISTS rewards_streaks (
    uuid        VARCHAR(36) NOT NULL PRIMARY KEY,
    streak      INT         NOT NULL,
    last_period VARCHAR(32) NOT NULL,
    updated_at  BIGINT      NOT NULL
);

CREATE TABLE IF NOT EXISTS rewards_objectives (
    uuid       VARCHAR(36)  NOT NULL,
    objective  VARCHAR(128) NOT NULL,
    period_key VARCHAR(64)  NOT NULL,
    amount     BIGINT       NOT NULL DEFAULT 0,
    updated_at BIGINT       NOT NULL,
    PRIMARY KEY (uuid, objective, period_key)
);

CREATE TABLE IF NOT EXISTS rewards_code_uses (
    code VARCHAR(64) NOT NULL PRIMARY KEY,
    uses INT         NOT NULL DEFAULT 0
);
