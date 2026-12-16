# MaliksEco

```yaml
name: MaliksEco
slug: maliks-eco
summary: Auditable player economy with exact BigDecimal balances, atomic SQL updates, idempotent transfers, a full transaction log, Vault support and a leaderboard.
categories: [economy, management]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**A player economy that survives crashes, restarts and two players clicking `pay` at the same
moment.** Built for servers that care where the money went — every balance change is exact,
transactional and recorded.

## Why MaliksEco?

- **No money duplication.** Atomic SQL updates with row locking plus idempotency keys make
  concurrent transfers safe.
- **No rounding drift.** Balances use `BigDecimal` at scale 2, never `double`.
- **Every coin is traceable.** `eco_transactions` records actor, target, amount, reason and time
  for every give, take, set, reset and transfer.
- **Drops into existing setups.** Registers itself as the Vault economy provider at highest
  priority when Vault is installed.

## Features

- **Exact math** — balances are `BigDecimal`, never `double`.
- **Atomic updates** — every balance change is one SQL transaction with row locking, so two
  withdrawals from the same account cannot both succeed.
- **Idempotent transfers** — `/pay` is backed by the `eco_transfers` table; a retry after a timeout
  cannot pay twice.
- **Full audit trail** — every give, take, set, reset and transfer lands in `eco_transactions`.
- **Leaderboard** — `/baltop` runs an indexed query, not a memory snapshot.
- **Vault and PlaceholderAPI** — Vault provider registered at highest priority, plus
  `%maliks_balance%`, `%maliks_balance_raw%` and `%maliks_currency%`.
- **Configurable economy** — currency name, starting balance, maximum balance, minimum transfer,
  transfer tax and leaderboard size.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | Vault (economy provider for other plugins), PlaceholderAPI (placeholders) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksEco.jar` into `plugins/`.
3. Optionally install Vault if other plugins need an economy provider; MaliksEco registers itself
   automatically.
4. Restart and run `/balance` to see the starting balance.

Balances live in the shared core database; the eco schema is created automatically on first start.

## Commands

| Command | Description |
| --- | --- |
| `/balance [player]` | Show a balance (aliases `/bal`, `/money`) |
| `/pay <player> <amount>` | Send money to another player |
| `/baltop` | The richest players |
| `/eco give\|take\|set\|reset <player> <amount>` | Administration (console or `maliks.eco.admin`) |

`<player>` accepts online players; administration commands can also target cached offline players.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.eco.balance` | true | View your own balance |
| `maliks.eco.balance.others` | op | View another player's balance |
| `maliks.eco.pay` | true | Send money |
| `maliks.eco.baltop` | true | View the leaderboard |
| `maliks.eco.admin` | op | `/eco` administration |

## Configuration

`plugins/MaliksEco/config.yml`:

```yaml
config-version: 1

currency:
  # Key stored in the database; changing it affects existing balances.
  key: money
  name: credit
  name-plural: credits

economy:
  # Balance granted to a player on first join.
  starting-balance: '100'
  # Upper limit a single account may reach.
  max-balance: '1000000000'
  # Minimum amount accepted by /pay.
  min-transfer: '1'
  # Percentage tax taken from each transfer (0-100). The receiver gets the net amount.
  transfer-tax: 0
  # Number of players shown by /baltop.
  baltop-size: 10
```

| Key | Description |
| --- | --- |
| `currency.key` | Database key for the currency. Pick one before launch — renaming it hides existing balances. |
| `currency.name` / `name-plural` | Display name used in messages and `%maliks_currency%`. |
| `economy.starting-balance` | String amount given on first join. |
| `economy.max-balance` | Maximum an account may hold. |
| `economy.min-transfer` | Smallest `/pay` amount. |
| `economy.transfer-tax` | Percent of each transfer removed; the receiver gets the net amount. |
| `economy.baltop-size` | Rows shown by `/baltop`. |

Amounts are YAML **strings** so exact decimal values survive the round trip.

## Placeholders

When PlaceholderAPI is installed, MaliksEco registers the `maliks` expansion:

| Placeholder | Description |
| --- | --- |
| `%maliks_balance%` | Formatted balance (currency symbol/name and thousands separators). |
| `%maliks_balance_raw%` | Plain numeric balance with two decimals (alias `%maliks_balance_number%`). |
| `%maliks_currency%` | Currency display name. |

## Notes

- MaliksEco is a complete economy on its own; it does not require another economy plugin. If you
  run another Vault economy provider alongside it, the highest-priority provider wins — avoid
  running two economies that both store balances.
- If you use MaliksRewards money rewards, MaliksEco is the recommended Vault provider.
- If Vault is missing, MaliksEco still works for its own commands and placeholders; it simply does
  not expose a Vault provider to other plugins.
- All data is stored in the shared MaliksCore database (`eco_accounts`, `eco_transfers`,
  `eco_transactions`).

## Compatibility and notes

- Server versions: Paper 1.21.8 → 26.x, Purpur, Folia. Java 21 on 1.21.x, Java 25+ on 26.x.
- Keep MaliksEco on the same suite version as MaliksCore.
- Back up your database before upgrading.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/eco.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
