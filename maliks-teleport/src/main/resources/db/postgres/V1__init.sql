CREATE TABLE IF NOT EXISTS teleport_homes (
    uuid       VARCHAR(36)  NOT NULL,
    name       VARCHAR(32)  NOT NULL,
    world      VARCHAR(128) NOT NULL,
    x          DOUBLE PRECISION NOT NULL,
    y          DOUBLE PRECISION NOT NULL,
    z          DOUBLE PRECISION NOT NULL,
    yaw        REAL         NOT NULL DEFAULT 0,
    pitch      REAL         NOT NULL DEFAULT 0,
    created_at BIGINT       NOT NULL,
    updated_at BIGINT       NOT NULL,
    PRIMARY KEY (uuid, name)
);

CREATE TABLE IF NOT EXISTS teleport_warps (
    name       VARCHAR(64)  NOT NULL PRIMARY KEY,
    world      VARCHAR(128) NOT NULL,
    x          DOUBLE PRECISION NOT NULL,
    y          DOUBLE PRECISION NOT NULL,
    z          DOUBLE PRECISION NOT NULL,
    yaw        REAL         NOT NULL DEFAULT 0,
    pitch      REAL         NOT NULL DEFAULT 0,
    permission VARCHAR(255) NOT NULL DEFAULT '',
    created_by VARCHAR(64)  NOT NULL DEFAULT '',
    created_at BIGINT       NOT NULL,
    updated_at BIGINT       NOT NULL
);

CREATE TABLE IF NOT EXISTS teleport_spawns (
    world      VARCHAR(128) NOT NULL PRIMARY KEY,
    x          DOUBLE PRECISION NOT NULL,
    y          DOUBLE PRECISION NOT NULL,
    z          DOUBLE PRECISION NOT NULL,
    yaw        REAL         NOT NULL DEFAULT 0,
    pitch      REAL         NOT NULL DEFAULT 0,
    updated_by VARCHAR(64)  NOT NULL DEFAULT '',
    updated_at BIGINT       NOT NULL
);
