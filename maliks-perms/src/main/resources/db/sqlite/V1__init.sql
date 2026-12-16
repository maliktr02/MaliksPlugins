CREATE TABLE IF NOT EXISTS perms_groups (
    name         VARCHAR(64)  NOT NULL PRIMARY KEY,
    display_name VARCHAR(128) NOT NULL,
    weight       INT          NOT NULL DEFAULT 0,
    prefix       VARCHAR(255),
    suffix       VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS perms_inheritance (
    group_name  VARCHAR(64) NOT NULL,
    parent_name VARCHAR(64) NOT NULL,
    PRIMARY KEY (group_name, parent_name)
);

CREATE TABLE IF NOT EXISTS perms_nodes (
    holder_type VARCHAR(16)  NOT NULL,
    holder_id   VARCHAR(100) NOT NULL,
    node        VARCHAR(255) NOT NULL,
    value       BOOLEAN      NOT NULL,
    context     VARCHAR(255) NOT NULL DEFAULT '',
    expires_at  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (holder_type, holder_id, node, context)
);

CREATE TABLE IF NOT EXISTS perms_players (
    uuid          VARCHAR(36) NOT NULL PRIMARY KEY,
    username      VARCHAR(32) NOT NULL,
    primary_group VARCHAR(64),
    updated_at    BIGINT      NOT NULL
);

CREATE TABLE IF NOT EXISTS perms_user_groups (
    uuid       VARCHAR(36) NOT NULL,
    group_name VARCHAR(64) NOT NULL,
    PRIMARY KEY (uuid, group_name)
);

CREATE TABLE IF NOT EXISTS perms_tracks (
    name VARCHAR(64) NOT NULL PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS perms_track_groups (
    track_name VARCHAR(64) NOT NULL,
    group_name VARCHAR(64) NOT NULL,
    position   INT         NOT NULL,
    PRIMARY KEY (track_name, group_name)
);

CREATE TABLE IF NOT EXISTS perms_version (
    scope      VARCHAR(32) NOT NULL PRIMARY KEY,
    version    BIGINT      NOT NULL DEFAULT 0,
    updated_at BIGINT      NOT NULL
);

INSERT INTO perms_version (scope, version, updated_at)
SELECT 'global', 0, 0
WHERE NOT EXISTS (SELECT 1 FROM perms_version WHERE scope = 'global');
