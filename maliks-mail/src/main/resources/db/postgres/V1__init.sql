CREATE TABLE IF NOT EXISTS mail_messages (
    id          BIGSERIAL     PRIMARY KEY,
    sender      CHAR(36)      NOT NULL,
    recipient   CHAR(36)      NOT NULL,
    body        VARCHAR(1000) NOT NULL DEFAULT '',
    money_cents BIGINT        NOT NULL DEFAULT 0,
    created_at  BIGINT        NOT NULL,
    read_at     BIGINT        NULL,
    claimed     INT           NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_mail_inbox ON mail_messages (recipient, id);
