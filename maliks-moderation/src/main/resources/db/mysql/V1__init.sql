CREATE TABLE IF NOT EXISTS mod_punishments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    type            VARCHAR(16)  NOT NULL,
    target_uuid     VARCHAR(36)  NOT NULL,
    target_name     VARCHAR(64)  NOT NULL,
    actor_uuid      VARCHAR(36)  NOT NULL,
    actor_name      VARCHAR(64)  NOT NULL,
    reason          VARCHAR(255) NOT NULL,
    server          VARCHAR(64)  NOT NULL,
    created_at      BIGINT       NOT NULL,
    expires_at      BIGINT,
    revoked_by      VARCHAR(36),
    revoked_by_name VARCHAR(64),
    revoked_at      BIGINT,
    revoke_reason   VARCHAR(255),
    INDEX idx_mod_punishments_target (target_uuid, created_at),
    INDEX idx_mod_punishments_active (target_uuid, type, revoked_at, expires_at)
);
