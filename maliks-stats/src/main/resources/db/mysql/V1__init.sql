CREATE TABLE IF NOT EXISTS stats_counters (
    player     CHAR(36)    NOT NULL,
    counter    VARCHAR(64) NOT NULL,
    period     VARCHAR(8)  NOT NULL,
    bucket     VARCHAR(16) NOT NULL,
    value      BIGINT      NOT NULL DEFAULT 0,
    updated_at BIGINT      NOT NULL,
    PRIMARY KEY (player, counter, period, bucket),
    INDEX idx_stats_top (counter, period, bucket, value)
);
