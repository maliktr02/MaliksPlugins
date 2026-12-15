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

A player economy that survives crashes, restarts and two players clicking `pay` at the same moment.
Built for servers that care where the money went.

## What it does

- **Exact math** — balances are `BigDecimal`, never `double`. No drift, no `0.30000000000000004`.
- **Atomic updates** — every balance change is a single SQL transaction with row locking, so two
  withdrawals from the same account cannot both succeed.
- **Idempotent transfers** — `/pay` is backed by the `eco_transfers` table. A retry after a timeout
  can never pay twice.
- **Full audit trail** — every give, take, set, reset and transfer lands in `eco_transactions` with
  actor, target, amount and timestamp.
- **Leaderboard** — `/baltop` reads an indexed query, not a memory snapshot.
- **Vault and PlaceholderAPI** — a Vault economy provider registered at the highest priority, plus
  `%maliks_balance%`, `%maliks_balance_raw%` and `%maliks_currency%`.
- **No database on the main thread** — all storage work is asynchronous.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 |
| Required | MaliksCore |
| Optional | Vault, PlaceholderAPI |

## Installation

1. Install MaliksCore.
2. Drop `MaliksEco.jar` into `plugins/`.
3. Restart and run `/balance` to see the starting balance.

## Commands

| Command | Description |
| --- | --- |
| `/balance [player]` | Show a balance (aliases `/bal`, `/money`) |
| `/pay <player> <amount>` | Send money to another player |
| `/baltop` | The richest players |
| `/eco give\|take\|set\|reset <player> <amount>` | Administration |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.eco.balance` | true | View your own balance |
| `maliks.eco.balance.others` | op | View another player's balance |
| `maliks.eco.pay` | true | Send money |
| `maliks.eco.baltop` | true | View the leaderboard |
| `maliks.eco.admin` | op | `/eco` administration |

## Configuration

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

## Notes

- Amounts are strings in the config so the exact value survives the YAML round trip.
- The currency `key` is what the database stores. Renaming it after players have balances makes
  those balances invisible, so pick one before launch.

## Localization

All 31 suite locales, English by default, per-player locales supported.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/eco.md

## License

MIT.
