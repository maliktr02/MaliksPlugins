CREATE TABLE IF NOT EXISTS backpack_items (
    owner    CHAR(36)    NOT NULL,
    backpack VARCHAR(32) NOT NULL,
    slot     INT         NOT NULL,
    item     TEXT        NOT NULL,
    PRIMARY KEY (owner, backpack, slot)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
