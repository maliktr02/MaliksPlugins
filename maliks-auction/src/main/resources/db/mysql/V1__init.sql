CREATE TABLE IF NOT EXISTS auction_listings (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    seller      CHAR(36)      NOT NULL,
    item        TEXT          NOT NULL,
    mode        VARCHAR(8)    NOT NULL,
    price_cents BIGINT        NOT NULL,
    bid_cents   BIGINT        NOT NULL DEFAULT 0,
    bidder      CHAR(36)      NULL,
    buyer       CHAR(36)      NULL,
    status      VARCHAR(16)   NOT NULL,
    created_at  BIGINT        NOT NULL,
    expires_at  BIGINT        NULL,
    INDEX idx_auction_active (status, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS auction_bids (
    id           BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    listing      BIGINT        NOT NULL,
    bidder       CHAR(36)      NOT NULL,
    amount_cents BIGINT        NOT NULL,
    created_at   BIGINT        NOT NULL,
    refunded     INT           NOT NULL DEFAULT 0,
    INDEX idx_auction_bids_listing (listing, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
