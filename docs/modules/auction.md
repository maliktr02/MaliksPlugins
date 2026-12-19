# MaliksAuction

A player-to-player market: items are stored inside their listing rows and
money is held in escrow while a listing is open, so nothing ever exists as a
floating entity or in a plugin-owned vault folder.

- Namespace: `maliks.auction` · Jar: `MaliksAuction.jar`
- Depends on MaliksCore. Buying and bidding need a Vault provider (MaliksEco
  or any Vault economy); without one the market refuses money actions.

## How escrow works

Every money move is paired with an atomic compare-and-set on the listing row:

```
/ah sell 500 bin   →  row stored (active) with the item as a YAML blob
bob buys           →  500 withdrawn from bob NOW  →  UPDATE ... WHERE status='active'
                       winner = whoever flipped the row; the loser is refunded
bid, outbid        →  new bid withdrawn, previous bid refunded in the same step
auction ends       →  buyer = bidder flipped once  →  seller paid minus tax
/ah collect        →  item leaves the database only when it fits the inventory
```

A race or a crash can leave money claimable, never duplicated: the flip
`UPDATE auction_listings SET status = 'sold', buyer = ? WHERE id = ? AND
status = 'active'` has exactly one winner, and outbid refunds ride the same
transaction chain as the new bid. Cancel a listing with a bid on it and the
bidder is refunded immediately.

## Storage

Listings live in `auction_listings (id, seller, item, mode, price_cents,
bid_cents, bidder, buyer, status, created_at, expires_at)` and escrow history
in `auction_bids (id, listing, bidder, amount_cents, created_at, refunded)`,
created through the Core migration path on SQLite, MySQL or PostgreSQL. Items
are serialized with `YamlConfiguration` into the row — same-version blobs only,
corrupt blobs decode to empty and stay visible for admins. Money is whole
cents. All reads and writes are async; an expiry sweeper runs on the Core
async scheduler.

## Commands

| Command | Description |
| --- | --- |
| `/ah browse [page]` | Chest menu of active listings showing the real items |
| `/ah sell <price> [bin\|10m\|2h\|3d]` | List the held item; no duration = buy-now |
| `/ah collect` | Take out purchased, cancelled and unsold items |
| `/ah cancel <id>` | Cancel your own listing; escrowed bids are refunded |
| `/ah remove <id>` | Admin take-down of any active listing (`maliks.auction.admin`) |
| `/ah inspect <id>` | Seller, mode, prices, leader and status of any listing |
| `/ah reload` | Reload config and messages (`maliks.auction.admin`) |

Clicking a listing opens a confirm menu with exactly one action for the
viewer: buy now, place the next bid, or cancel your own; admins viewing
someone else's active listing also get a remove button. A removal refunds
the escrowed bidder immediately and moves the item into the seller's
collect queue. Collectable items are
announced a couple of seconds after join (`notify-on-join`).

`/auction` and `/market` are aliases.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.auction.use` | true | Browse, list, buy, bid and collect |
| `maliks.auction.admin` | op | `/ah reload`, `/ah remove`, and the admin remove button |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `max-duration-minutes` | `10080` | Longest timed auction (clamped 1–10080) |
| `min-duration-minutes` | `10` | Shortest timed auction (clamped 1–max) |
| `bid-increment` | `0.10` | Required step above the current bid (clamped 0.01–0.50) |
| `tax-rate` | `0.05` | Share burned from completed payouts (clamped 0–0.50) |
| `listing-limit` | `10` | Concurrent listings per player (0 disables) |
| `sweep-seconds` | `30` | Expiry sweep period (clamped 5–600) |
| `notify-on-join` | `true` | Remind about collectable items after join |

## Notes and limitations

- Item blobs are version-bound: an item saved on one server version may decode
  to empty after a major upgrade. Collect before upgrading, the row stays
  listed so nothing is silently deleted.
- Bids always jump to the next valid amount (`bid × (1 + bid-increment)`,
  rounded up to a cent); there is no free-form bid input.
- The seller is paid when the auction ends or the buy-now flips, not at
  collect time; the item is what waits in the database.
- Offline winners and sellers receive their money normally; only the chat
  notice is skipped until they join.

## Troubleshooting

- **`/ah sell` refuses** — no Vault provider registered, or your hand is empty.
- **Buy says "no listing you can act on"** — someone won the flip a moment
  earlier; your money was refunded in the same operation.
- **Item not in `/ah collect`** — the listing is still active, or the blob
  failed to decode (check the server log).
