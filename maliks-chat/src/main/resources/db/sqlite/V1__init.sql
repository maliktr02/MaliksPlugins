CREATE TABLE IF NOT EXISTS chat_channels (
    player     CHAR(36)    NOT NULL PRIMARY KEY,
    channel    VARCHAR(16) NOT NULL,
    updated_at BIGINT      NOT NULL
);
