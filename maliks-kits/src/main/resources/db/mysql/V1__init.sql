CREATE TABLE IF NOT EXISTS kit_cooldowns (
    player_uuid  VARCHAR(36) NOT NULL,
    kit_id       VARCHAR(64) NOT NULL,
    last_used_at BIGINT      NOT NULL,
    PRIMARY KEY (player_uuid, kit_id)
);
