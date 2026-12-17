# MaliksShop

```yaml
name: MaliksShop
slug: maliks-shop
summary: Menu-driven shop with dynamic market prices, per-player purchase limits and Vault money, 31 locales.
categories: [economy, gameplay, management]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**A shop whose prices actually move.** MaliksShop runs your server economy from
chest menus: players browse categories, buy with a click and sell what they
just mined. Prices react to what the market trades — flooding the shop drops
sell prices, demand raises buy prices — and drift back toward their base on a
decay timer.

## Why MaliksShop?

- **A real market, not a price list.** Each item's price follows its net
  traded volume within configured clamps, and the model cannot be farmed for
  infinite money: every trade moves the price against the trader.
- **Pairs perfectly with MaliksEco.** Money flows through Vault, so MaliksEco
  (or any Vault provider) backs every transaction — and every trade is written
  to the audit log through the suite's audit contract.
- **Built for survival economies.** Per-player purchase limits per day, hour
  or never-resetting period stop one farm from draining the shop.
- **The main thread never waits.** Market counters and purchase limits live in
  memory and persist asynchronously; menu clicks are instant.

## Features

- **Chest menus everywhere** — category overview, per-category buy menus
  (click buys one, shift-click buys sixteen) and a sell menu that only lists
  what is actually in the player's inventory.
- **Dynamic pricing** — per-item `dynamic-step`, multiplier clamps and a decay
  timer pull prices back to base; `dynamic-step: 0` keeps an item static.
- **Purchase limits** — daily, hourly or manual resets, a configurable reset
  hour, remaining-limit lines in the item lore and a bypass permission.
- **Admin tools** — `/shopadmin reload`, `/shopadmin reset <player> [item]`
  for counters and `/shopadmin prices reset [item]` for the market.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Economy | Vault plus any provider, for example MaliksEco |
| Optional | MaliksAudit (trades land in the audit log automatically) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Install Vault and an economy provider such as
   [MaliksPlugins MaliksEco](https://modrinth.com/plugin/maliks-eco).
3. Drop `MaliksShop.jar` into `plugins/`.
4. Start the server; `plugins/MaliksShop/config.yml` is created with two
   example categories. Define your items under `categories`, then `/shop`.

## Commands

| Command | Description |
| --- | --- |
| `/shop` | Open the category overview |
| `/shop <category>` | Open one category's buy menu |
| `/shop sell` | Open the sell menu |
| `/shopadmin reload` | Reload config and messages (admin) |
| `/shopadmin reset <player> [item]` | Clear purchase counters (admin) |
| `/shopadmin prices reset [item]` | Reset market counters (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.shop.use` | true | Open the shop and buy items |
| `maliks.shop.sell` | true | Use the sell menu |
| `maliks.shop.limits.bypass` | op | Ignore per-player purchase limits |
| `maliks.shop.admin` | op | Access to `/shopadmin` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `currency.symbol` | `"$"` | Display-only money prefix |
| `limits.period` / `reset-hour` | `daily` / `3` | Limit period and daily reset hour |
| `pricing.dynamic.enabled` | `true` | Enable dynamic pricing |
| `pricing.dynamic.min-multiplier` / `max-multiplier` | `0.25` / `4.0` | Price band around the base price |
| `pricing.dynamic.decay-interval-hours` / `decay-multiplier` | `24` / `0.5` | How fast prices relax toward base |
| `categories.<id>.items.<item>.*` | — | Material, prices, limit and price step per item |

## Notes and limitations

- The sell menu only accepts plain, unmodified stacks; renamed or enchanted
  items are ignored because pricing them by material alone is not fair.
- There is one shared market per item — no per-world price boards.
- With no Vault provider installed the shop stays politely closed instead of
  trading with imaginary money.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksShop/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/shop.md](../modules/shop.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
