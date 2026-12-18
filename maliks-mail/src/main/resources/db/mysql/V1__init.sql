CREATE TABLE IF NOT EXISTS mail_messages (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    sender      CHAR(36)      NOT NULL,
    recipient   CHAR(36)      NOT NULL,
    body        VARCHAR(1000) NOT NULL DEFAULT '',
    money_cents BIGINT        NOT NULL DEFAULT 0,
    created_at  BIGINT        NOT NULL,
    read_at     BIGINT        NULL,
    claimed     INT           NOT NULL DEFAULT 0,
    INDEX idx_mail_inbox (recipient, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
