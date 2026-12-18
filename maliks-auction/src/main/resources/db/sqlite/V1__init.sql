CREATE TABLE IF NOT EXISTS auction_listings (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    seller      CHAR(36)      NOT NULL,
    item        TEXT          NOT NULL,
    mode        VARCHAR(8)    NOT NULL,
    price_cents BIGINT        NOT NULL,
    bid_cents   BIGINT        NOT NULL DEFAULT 0,
    bidder      CHAR(36),
    buyer       CHAR(36),
    status      VARCHAR(16)   NOT NULL,
    created_at  BIGINT        NOT NULL,
    expires_at  BIGINT
);

CREATE INDEX IF NOT EXISTS idx_auction_active ON auction_listings (status, id);

CREATE TABLE IF NOT EXISTS auction_bids (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    listing      BIGINT        NOT NULL,
    bidder       CHAR(36)      NOT NULL,
    amount_cents BIGINT        NOT NULL,
    created_at   BIGINT        NOT NULL,
    refunded     INT           NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_auction_bids_listing ON auction_bids (listing, id);
