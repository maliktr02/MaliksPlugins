# MaliksShop

Menu-driven buy and sell with dynamic market prices and per-player purchase
limits. Money flows through Vault, so pairing it with MaliksEco gives you a
complete, auditable economy loop.

- Namespace: `maliks.shop` · Jar: `MaliksShop.jar`
- Depends on MaliksCore (menu service, storage, messages, audit contract).
  Vault is a soft dependency; without a provider the shop stays closed.

## How trading works

### Menus

All menus are chest menus built on Core's `MenuService`; clicks are cancelled
and dispatched by the service, so icons can never be taken out.

- `/shop` opens the **category overview** — one icon per configured category.
- Clicking a category opens its **item menu**: up to 45 items, click buys one,
  shift-click buys sixteen. The lore shows the current buy price, sell price,
  remaining purchase limit and a dynamic-price marker where it applies. After
  a trade the menu reopens with recomputed prices.
- `/shop sell` opens the **sell menu**, which only lists sellable materials
  actually sitting (plain, unmodified) in your inventory. Left-click sells
  every matching item, right-click sells one.

Menus are rebuilt after every trade, so displayed prices and limits always
match the market state.

### Money

Buy and sell prices are Vault money. The provider is looked up on every call,
so MaliksEco (or any Vault plugin) can start before or after MaliksShop. With
no provider, every click answers with `shop.economy-unavailable`. Buying
withdraws first and only then gives the items; a full inventory drops the
leftovers at the player's feet with a warning. Selling removes the items,
credits the money, and puts the items back if the deposit fails.

### Dynamic pricing

Each item carries one market counter: the **net traded amount**
(`bought units − sold units`). Effective prices are

- buy price = `base + step × net`, sell price = `base − step × net`,
  clamped to `base × min-multiplier … base × max-multiplier`;
- every `decay-interval-hours` the net position is multiplied by
  `decay-multiplier` (0 resets the market), pulling prices toward base.

Because a buy always costs more than a sell and every trade moves the price
against the trader, the loop cannot be farmed for infinite money. Items with
`dynamic-step: 0` keep their configured price no matter what.

The counters live in memory and are written through to `shop_market`
asynchronously; a crash may shift one price slightly, nothing else.

### Purchase limits

Items with `purchase-limit > 0` cap the units one player can buy per period:

| `limits.period` | Period boundary |
| --- | --- |
| `daily` | Every day at `limits.reset-hour` (server time) |
| `hourly` | Every full hour |
| `none` | Never; counters only reset by `/shopadmin reset` |

Counters are cached in memory, preloaded on join, written through to
`shop_purchases` per `(player, item, period)` and dropped as a whole when the
period rolls over. `maliks.shop.limits.bypass` ignores them; a requested stack
larger than the remaining limit is trimmed to fit instead of refused.

## Commands

| Command | Description |
| --- | --- |
| `/shop` | Open the category overview |
| `/shop <category>` | Open one category's buy menu |
| `/shop sell` | Open the sell menu |
| `/shopadmin reload` | Reload config and messages (market state is kept) |
| `/shopadmin reset <player> [item]` | Clear a player's purchase counters |
| `/shopadmin prices reset [item]` | Reset market counters (prices back to base) |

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
| `currency.symbol` | `"$"` | Display-only prefix in menus and messages |
| `limits.period` | `daily` | `daily`, `hourly` or `none` |
| `limits.reset-hour` | `3` | Hour of day when daily limits roll over (`0`–`23`) |
| `pricing.dynamic.enabled` | `true` | Enable dynamic pricing at all |
| `pricing.dynamic.min-multiplier` | `0.25` | Lowest price as a multiple of base |
| `pricing.dynamic.max-multiplier` | `4.0` | Highest price as a multiple of base |
| `pricing.dynamic.decay-interval-hours` | `24` | Hours between decays (`0` disables) |
| `pricing.dynamic.decay-multiplier` | `0.5` | Factor applied to the net position per decay |
| `menus.categories-title` / `items-title` / `sell-title` | see config | MiniMessage titles; `<category>` is replaced |
| `menus.filler` | `BLACK_STAINED_GLASS_PANE` | Filler icon for empty slots |
| `categories.<id>.display-name` / `icon` | id / `CHEST` | Category decoration |
| `categories.<id>.items.<item>.material` | required | Traded material |
| `...items.<item>.display-name` / `lore` | material name | MiniMessage icon name and extra lines |
| `...items.<item>.buy-price` / `sell-price` | unset | Money per unit; unset or negative disables that side |
| `...items.<item>.purchase-limit` | `0` | Units per player per period (`0` = unlimited) |
| `...items.<item>.dynamic-step` | `0` | Price movement per net traded unit |

Category and item ids are lower-case (`a-z`, `0-9`, `_`, `-`, up to 32
characters); item ids are addressed as `<category>.<item>`. Invalid ids,
unknown materials and items without a usable price are skipped at load, so one
typo cannot take the whole shop down.

## Notes and limitations

- The sell menu only accepts plain, unmodified stacks — renamed, enchanted or
  damaged items are ignored on purpose, because pricing them fairly by
  material alone is impossible.
- Both prices of an item follow the same net counter, so the market is one
  shared economy per item; there are no per-world or per-server markets.
- Prices and limits shown in menus are a snapshot of the in-memory state at
  render time; another player's trade a moment earlier is reflected on the
  next reopen.
- Trades are recorded as `shop-buy`/`shop-sell` audit events through the Core
  `AuditService` contract, so MaliksAudit captures them automatically and the
  shop degrades silently when Audit is absent.
- Shop data is two tables (`shop_market`, `shop_purchases`); removing them
  resets the market and every purchase counter.

## Troubleshooting

- **"the shop is closed" on every click** — no Vault economy provider is
  registered; install MaliksEco (plus Vault) or another economy plugin.
- **Prices never move** — the item has no `dynamic-step`, dynamic pricing is
  disabled, or the step is too small for the traded volume
  (`step × units` rounds to zero at cent precision).
- **Limits never reset** — `limits.period: none` only resets via
  `/shopadmin reset`; daily resets happen at `limits.reset-hour` server time.
- **A category is missing from the menu** — every item in it was invalid
  (unknown material, no usable price), so the category loads empty and is
  skipped; check the startup warnings and fix the config.
