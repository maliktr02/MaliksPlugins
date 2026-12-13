# MaliksEco

An auditable player economy for MaliksPlugins, built on `BigDecimal` arithmetic with atomic SQL
updates, an idempotency guard and a complete transaction history.

**MaliksCore is required.** If MaliksCore is missing, MaliksEco disables itself rather than running
half-configured; a partially working economy is worse than a stopped one.

## Features

- `BigDecimal` (scale 2) money math, so `double` rounding drift cannot appear in balances.
- Atomic SQL updates plus row locking, so concurrent `/pay` requests cannot overdraw an account.
- Idempotency keys: replaying the same transfer never moves money twice.
- Every balance change is appended to `eco_transactions` for auditing and rollback.
- `/balance`, `/pay`, `/baltop` and `/eco` commands with permission checks.
- Vault economy provider and a PlaceholderAPI expansion.
- Configurable currency key, display names, starting balance, maximum balance, minimum transfer,
  transfer tax and baltop size.
- Bundled message files in all 31 locales, English (`en_us`) by default; players see their own
  client language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksEco.jar` into `plugins/`.
2. Start the server. `plugins/MaliksEco/config.yml` is created on first run.
3. The schema migration runs automatically on first start for SQLite, MySQL/MariaDB and PostgreSQL.
4. Vault and PlaceholderAPI integrations activate automatically when those plugins are present.

No commands need to be registered manually and no player data is imported; accounts are created
lazily on first join, first balance query or first admin operation.

## Configuration

`plugins/MaliksEco/config.yml`:

```yaml
config-version: 1

currency:
  key: money          # database key, not shown to players
  name: credit        # singular display name
  name-plural: credits

economy:
  starting-balance: '100'        # granted when an account is created
  max-balance: '1000000000'      # hard ceiling per account
  min-transfer: '1'              # minimum /pay amount
  transfer-tax: 0                # percentage, 0-100
  baltop-size: 10                # rows shown by /baltop
```

| Key | Description |
| --- | --- |
| `currency.key` | Currency key used in the database. Changing it does **not** convert existing balances; the plugin will simply treat them as a different currency. |
| `currency.name` / `name-plural` | Display names used in messages and Vault. |
| `starting-balance` | Balance granted when an account row is first created. |
| `max-balance` | Hard ceiling. Deposits and transfers that would exceed it are rejected with `LIMIT_EXCEEDED`. |
| `min-transfer` | Minimum amount accepted by `/pay`. |
| `transfer-tax` | Percentage taken from each transfer. The sender pays the full amount; the receiver gets the amount minus tax. The tax is currently not credited anywhere, so it is effectively a money sink. |
| `baltop-size` | Rows returned by `/baltop`, clamped to 1-100. |

> Write amounts as **quoted strings** (`'100'`, not `100`). An unquoted YAML number may be parsed
> as a `double` and lose precision before it ever reaches the plugin.

## Commands

| Command | Description |
| --- | --- |
| `/balance [player]` | Shows your own balance, or another player's with `maliks.eco.balance.others`. Aliases: `/bal`, `/money`. |
| `/pay <player> <amount>` | Sends money to an online player. |
| `/baltop` | Lists the richest accounts. |
| `/eco give\|take\|set\|reset <player> [amount]` | Admin operations. `reset` does not need an amount. |

Amounts accept `1000`, `1,000.50` and `1000.50`. Output is formatted with grouping separators and
two decimals, followed by the configured currency display name.

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.eco.balance` | true | View your own balance. |
| `maliks.eco.balance.others` | op | View another player's balance. |
| `maliks.eco.pay` | true | Send money to another player. |
| `maliks.eco.baltop` | true | View the leaderboard. |
| `maliks.eco.admin` | op | Use `/eco` admin subcommands. |

## Vault integration

When Vault is installed, MaliksEco registers itself as an economy provider with
`ServicePriority.Highest`, so plugins that go through Vault (shops, chest shops, kits, quests) read
and write MaliksEco balances automatically.

Two caveats:

- Vault's API is `double`-based and synchronous, so a plugin using Vault can only see two decimal
  places and will block its own thread while waiting for the result. MaliksEco's own API is
  `BigDecimal` and asynchronous.
- With several economy plugins installed, only one can win the highest priority slot. Remove the
  others or lower their priority to avoid unpredictable behaviour.

## PlaceholderAPI

When PlaceholderAPI is installed, the `maliks` expansion is registered automatically:

| Placeholder | Example output |
| --- | --- |
| `%maliks_balance%` | `1,250.00 credits` |
| `%maliks_balance_raw%` | `1,250.00` |
| `%maliks_currency%` | `credits` |

The balance placeholders read from a cache that is populated on join and refreshed on every balance
change event, so they are safe to use in scoreboards and tab lists that update every tick. The cache
is cleared on quit to avoid unbounded growth on large networks.

## Developer API

Compile against `maliks-core:api` (for the event) and either mirror the `EconomyService` interface
or depend on the `maliks-eco` artifact. At runtime, resolve the service from the registry:

```java
EconomyService economy = api.services().find(EconomyService.class).orElse(null);
if (economy == null) {
    return; // MaliksEco is not installed; skip the optional integration.
}

economy.balance(player.getUniqueId(), economy.defaultCurrency())
        .thenAccept(balance ->
                api.scheduler().runSync(() -> player.sendMessage("Balance: " + balance)));
```

### Contract

```java
String defaultCurrency();
CompletableFuture<BigDecimal> balance(UUID uuid, String currency);
CompletableFuture<Boolean> has(UUID uuid, String currency, BigDecimal amount);
CompletableFuture<Boolean> accountExists(UUID uuid, String currency);
CompletableFuture<Void> ensureAccount(UUID uuid, String currency);
CompletableFuture<TransactionResult> set(UUID uuid, String currency, BigDecimal amount, String reason);
CompletableFuture<TransactionResult> deposit(UUID uuid, String currency, BigDecimal amount, String reason);
CompletableFuture<TransactionResult> withdraw(UUID uuid, String currency, BigDecimal amount, String reason);
CompletableFuture<TransactionResult> transfer(
        UUID from, UUID to, String currency, BigDecimal amount, UUID actor, String idempotencyKey);
CompletableFuture<List<BalanceEntry>> top(String currency, int limit);
CompletableFuture<List<TransactionRecord>> history(UUID uuid, String currency, int limit);
```

`TransactionResult` carries `success()`, `balance()` and, on failure, `reason()`. Failure reasons:

| Reason | Meaning |
| --- | --- |
| `INSUFFICIENT_FUNDS` | The source account cannot cover the amount. |
| `INVALID_AMOUNT` | Null, zero, negative or unparsable amount, or a malformed currency key. |
| `LIMIT_EXCEEDED` | The operation would push the account above `max-balance`. |
| `SELF_TRANSFER` | `from` and `to` are the same account. |
| `DUPLICATE_OPERATION` | This idempotency key was already applied. |
| `STORAGE_ERROR` | The database rejected or failed the operation; details are logged. |

### Rules worth knowing

- **Asynchronous by default.** Every method returns a `CompletableFuture`. Never call `.join()` on
  the main thread; use `thenAccept` and hop back with `api.scheduler().runSync(...)` for anything
  that touches the Bukkit API.
- **Idempotency.** Pass a stable key (for example `"shop:" + orderId`) when retrying a transfer. The
  same key always resolves to `DUPLICATE_OPERATION` after the first success, so a network hiccup or
  a double click cannot duplicate money.
- **Currency is explicit.** Every call names a currency even though only one is configured today.
  That keeps multi-currency support additive instead of a breaking migration later.
- **Events.** Each successful change publishes `dev.maliks.api.economy.BalanceChangeEvent` with the
  old balance, new balance, reason and actor. Listeners run asynchronously.
- **`set` is an admin operation.** It overwrites the balance without checking funds. Prefer
  `deposit`/`withdraw` in gameplay code so the audit trail stays meaningful.

## Data model

| Table | Purpose |
| --- | --- |
| `eco_accounts` | One row per `(uuid, currency)` with the current balance and an update timestamp. |
| `eco_transactions` | Append-only audit log: amount, resulting balance, type, reference, timestamp. |
| `eco_transfers` | Idempotency keys; the primary key prevents a replay from applying twice. |

Migration files: `db/sqlite/V1__init.sql`, `db/mysql/V1__init.sql`, `db/postgres/V1__init.sql`.
Later versions are added as `V2__...` and applied in order by the core migration runner.

## Consistency and safety

- A transfer is one database transaction: either both accounts are updated or neither is.
- Balances are locked with `SELECT ... FOR UPDATE` on MySQL/PostgreSQL and an immediate write
  transaction on SQLite, so two simultaneous transfers cannot read the same starting balance.
- Insufficient funds and the maximum balance ceiling are checked inside the transaction, after the
  lock is taken, not in Java before it.
- All amounts are normalised to scale 2 with `RoundingMode.DOWN`; currency symbols never appear in
  stored data.
- Transfer amounts are validated as strictly positive before any write happens.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| "MaliksCore not found" | Install and enable MaliksCore first; it must load before MaliksEco. |
| A balance never changes | Check `eco_accounts` for the player's `uuid` and the configured `currency.key`. |
| `/pay` always fails with "Transfer could not be completed" | Either `max-balance` is reached or storage failed. Check the console for the logged exception. |
| `/baltop` is empty | No account has been created yet. Players get one on join, first balance query or first admin command. |
| A Vault-based plugin does not see balances | Another economy plugin is also registered with Vault, or Vault is not loaded. |
| Balances look wrong after switching databases | Balances are not migrated between backends automatically; export/import them yourself. |
