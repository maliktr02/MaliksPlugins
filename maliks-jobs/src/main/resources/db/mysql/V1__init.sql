CREATE TABLE IF NOT EXISTS jobs_data (
    player     CHAR(36)    NOT NULL,
    job        VARCHAR(32) NOT NULL,
    xp         BIGINT      NOT NULL DEFAULT 0,
    level      INT         NOT NULL DEFAULT 0,
    updated_at BIGINT      NOT NULL,
    PRIMARY KEY (player, job)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS jobs_selection (
    player     CHAR(36)    NOT NULL PRIMARY KEY,
    job        VARCHAR(32) NOT NULL,
    updated_at BIGINT      NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
