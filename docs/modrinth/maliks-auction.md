# MaliksAuction

```yaml
name: MaliksAuction
slug: maliks-auction
summary: Escrowed player market with buy-now and timed auctions, items in database rows, 31 locales.
categories: [economy, gameplay]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**A market where nothing can double-pay.** MaliksAuction stores listed items
inside their database rows — never as dropped entities — and moves money
through Vault in escrow: purchases and bids withdraw immediately, outbid
players are refunded in the same operation, and every ownership change is an
atomic compare-and-set, so a race or a crash can leave money claimable but
never duplicated.

## Why MaliksAuction?

- **Escrow by construction.** Buy-now sales and bids withdraw first, then flip
  the listing row with a guarded `UPDATE`; the loser of the race is refunded on
  the spot. There is no window where money and item both move.
- **No floating items.** Items are serialized into the listing row; collected
  items only leave the database when they fit the player's inventory.
- **Fits the suite.** Notices use the shared message service in all 31
  locales; money flows through Vault, so MaliksEco or any provider works.

## Features

- **Buy-now and timed auctions** — `/ah sell 500 bin` or
  `/ah sell 100 2h` (durations like `30m`, `2h`, `3d`).
- **Live bid mechanics** — configurable bid step, automatic outbid refunds,
  self-bid raising that only charges the difference.
- **Chest menus of real items** — browse pages show the listed items with
  seller, price and countdown lore; each listing offers exactly one action.
- **Seller tax and listing limits** — configurable burn rate and concurrent
  listings per player.
- **Async expiry sweeper** — ended auctions pay sellers net of tax and turn
  items over to `/ah collect`.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| For buying/selling | Any Vault economy (e.g. MaliksEco) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksAuction.jar` into `plugins/`.
3. Adjust `plugins/MaliksAuction/config.yml`, then `/ah reload`.

## Commands

| Command | Description |
| --- | --- |
| `/ah browse [page]` | Market menu with the listed items |
| `/ah sell <price> [bin\|10m\|2h\|3d]` | List the held item |
| `/ah collect` | Take out purchases, cancellations and unsold items |
| `/ah cancel <id>` | Cancel your own listing |
| `/ah remove <id>` | Admin take-down of any active listing |
| `/ah inspect <id>` | Seller, mode, prices, leader and status |
| `/ah reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.auction.use` | true | Browse, list, buy, bid and collect |
| `maliks.auction.admin` | op | Reload, remove and inspect |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `max-duration-minutes` | `10080` | Longest timed auction |
| `min-duration-minutes` | `10` | Shortest timed auction |
| `bid-increment` | `0.10` | Required step above the current bid |
| `tax-rate` | `0.05` | Share burned from completed payouts |
| `listing-limit` | `10` | Concurrent listings per player |
| `sweep-seconds` | `30` | Expiry sweep period |
| `notify-on-join` | `true` | Collect reminder after join |

## Notes and limitations

- Item blobs are serialized with Bukkit's public YAML item format and are
  bound to the server version family; collect before a major upgrade.
- Bids always jump to the next valid step; there is no free-form bid input.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksAuction/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/auction.md](../modules/auction.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
