CREATE TABLE IF NOT EXISTS audit_events (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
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
    details    VARCHAR(512)
);

CREATE INDEX IF NOT EXISTS idx_audit_events_actor ON audit_events (actor_uuid, created_at);
CREATE INDEX IF NOT EXISTS idx_audit_events_name ON audit_events (actor_name, created_at);
CREATE INDEX IF NOT EXISTS idx_audit_events_ts ON audit_events (created_at);

CREATE TABLE IF NOT EXISTS block_history (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    created_at BIGINT      NOT NULL,
    actor_uuid VARCHAR(36) NOT NULL,
    actor_name VARCHAR(16) NOT NULL,
    world      VARCHAR(64) NOT NULL,
    x          INT         NOT NULL,
    y          INT         NOT NULL,
    z          INT         NOT NULL,
    action     VARCHAR(16) NOT NULL,
    material   VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_block_history_pos ON block_history (world, x, y, z);
CREATE INDEX IF NOT EXISTS idx_block_history_actor ON block_history (actor_uuid, created_at);
CREATE INDEX IF NOT EXISTS idx_block_history_ts ON block_history (created_at);
