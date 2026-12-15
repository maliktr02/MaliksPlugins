CREATE TABLE IF NOT EXISTS reward_claims (
    uuid       VARCHAR(36)  NOT NULL,
    reward_key VARCHAR(128) NOT NULL,
    period_key VARCHAR(64)  NOT NULL,
    claimed_at BIGINT       NOT NULL,
    PRIMARY KEY (uuid, reward_key, period_key)
);

CREATE INDEX IF NOT EXISTS idx_reward_claims_key ON reward_claims (reward_key, period_key);
CREATE INDEX IF NOT EXISTS idx_reward_claims_uuid ON reward_claims (uuid, claimed_at);
