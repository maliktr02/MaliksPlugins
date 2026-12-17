CREATE TABLE IF NOT EXISTS audit_events (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    created_at BIGINT       NOT NULL,
    type       VARCHAR(16)  NOT NULL,
    action     VARCHAR(64)  NOT NULL,
    actor_uuid VARCHAR(36),
    actor_name VARCHAR(16),
    world      VARCHAR(64),
    x          INT,
    y          INT,
    z          INT,
    target     VARCHAR(64),
    details    VARCHAR(512),
    INDEX idx_audit_events_actor (actor_uuid, created_at),
    INDEX idx_audit_events_name (actor_name, created_at),
    INDEX idx_audit_events_ts (created_at)
);

CREATE TABLE IF NOT EXISTS block_history (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    created_at BIGINT      NOT NULL,
    actor_uuid VARCHAR(36) NOT NULL,
    actor_name VARCHAR(16) NOT NULL,
    world      VARCHAR(64) NOT NULL,
    x          INT         NOT NULL,
    y          INT         NOT NULL,
    z          INT         NOT NULL,
    action     VARCHAR(16) NOT NULL,
    material   VARCHAR(64),
    INDEX idx_block_history_pos (world, x, y, z),
    INDEX idx_block_history_actor (actor_uuid, created_at),
    INDEX idx_block_history_ts (created_at)
);
