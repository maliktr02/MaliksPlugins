CREATE TABLE IF NOT EXISTS shop_market (
    item   VARCHAR(96) PRIMARY KEY,
    bought BIGINT NOT NULL DEFAULT 0,
    sold   BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS shop_purchases (
    player_uuid VARCHAR(36) NOT NULL,
    item        VARCHAR(96) NOT NULL,
    period_key  VARCHAR(16) NOT NULL,
    units       INT         NOT NULL,
    PRIMARY KEY (player_uuid, item, period_key)
);

CREATE INDEX IF NOT EXISTS idx_shop_purchases_player ON shop_purchases (player_uuid, period_key);
