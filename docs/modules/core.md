# MaliksCore

The foundation of the MaliksPlugins suite. MaliksCore owns the database connection, schema
management, messaging, the event bus, the scheduler abstraction and the service registry. Every
other module is built on top of it.

> **Note:** MaliksCore exposes no player-facing features of its own, but no other module works
> without it. It must always be installed.

## Requirements

| Requirement | Value |
| --- | --- |
| Server | Paper **1.21.8 → 26.4** (Folia supported) |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Database | SQLite (default), MySQL 8+, MariaDB 10.6+, PostgreSQL 14+ |

## Installation

1. Copy `MaliksCore.jar` into `plugins/`.
2. Start the server. `plugins/MaliksCore/config.yml` and `data.db` are created automatically.
3. Run `/maliks doctor` to verify storage health and environment details.

Schema migrations are applied synchronously on first start. Applied versions are tracked in
`maliks_schema_migrations` as `(module, version, applied_at)`, so a migration never runs twice, and
two modules can migrate independently of each other.

## Configuration

`plugins/MaliksCore/config.yml`:

```yaml
config-version: 1

storage:
  # sqlite | mysql | postgres
  type: sqlite
  host: localhost
  port: 3306
  database: maliks
  username: root
  password: ''
  pool-size: 10
  sqlite-file: data.db

messages:
  locale: en_us
  player-locale: true

debug: false
```

| Key | Description |
| --- | --- |
| `storage.type` | `sqlite`, `mysql` or `postgres`. `mariadb` is accepted and uses the MySQL driver. |
| `storage.pool-size` | HikariCP connection pool size. Keep it small; a plugin rarely needs more than 10. |
| `storage.sqlite-file` | SQLite file name, relative to the plugin data folder. |
| `messages.locale` | Default locale for the console and for players without a bundled translation. Defaults to `en_us`; the suite ships 31 locales. |
| `messages.player-locale` | `true` shows each player messages in their own client language. `false` uses `messages.locale` for everybody. |
| `debug` | Verbose logging. |

> Changing `storage.type` requires a server restart. `/maliks reload` only reloads configuration
> and messages; it never swaps the database connection.

## Commands

| Command | Description |
| --- | --- |
| `/maliks version` | Prints the suite version. |
| `/maliks modules` | Lists loaded Maliks modules and whether each is enabled. |
| `/maliks doctor` | Reports server, Java, Folia, storage health, TPS, memory and module count. |
| `/maliks reload` | Reloads `config.yml` and all message files. |

Alias: `/mlks`.

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.core.admin` | op | Grants every child permission below. |
| `maliks.core.version` | op | `/maliks version` |
| `maliks.core.modules` | op | `/maliks modules` |
| `maliks.core.doctor` | op | `/maliks doctor` |
| `maliks.core.reload` | op | `/maliks reload` |

## Developer API

Modules never compile against MaliksCore itself. They depend on the `maliks-core:api` module and
discover the running implementation through Bukkit's `ServicesManager`:

```java
MaliksAPI api = getServer().getServicesManager().load(MaliksAPI.class);
if (api == null) {
    // MaliksCore is not installed; disable or degrade this module.
    return;
}
```

Looking the service up instead of casting a plugin instance is what allows modules to be installed
in any order and to be tested with a fake API.

### `MaliksAPI`

| Accessor | Returns | Purpose |
| --- | --- | --- |
| `api.version()` | `String` | Suite version. |
| `api.storage()` | `MaliksStorage` | Asynchronous SQL executor and migration runner. |
| `api.events()` | `MaliksEvents` | Type-safe asynchronous event bus. |
| `api.scheduler()` | `MaliksScheduler` | Paper/Folia compatible scheduler. |
| `api.messages()` | `MaliksMessages` | MiniMessage-based message service. |
| `api.services()` | `MaliksServices` | Cross-module service registry. |

### Storage

```java
api.storage().applyMigrations(
        "eco",
        getClassLoader(),
        List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));

List<UUID> ids = api.storage()
        .query("SELECT uuid FROM eco_accounts", rs -> UUID.fromString(rs.getString(1)))
        .join();
```

- Every method returns a `CompletableFuture`; nothing blocks the calling thread.
- `transaction(...)` rolls back automatically when the block throws and commits when it returns.
- Migration files are per dialect: `db/sqlite`, `db/mysql`, `db/postgres`.
- Additive schema changes go into a **new** `VN__name.sql` file. Never edit a migration that has
  shipped, because existing servers have already recorded it as applied.
- Bind parameters instead of concatenating values. `UUID`, enums and `null` are handled by the
  parameter binder.

```java
long id = api.storage()
        .insert("INSERT INTO eco_accounts (uuid, balance) VALUES (?, ?)", uuid, amount)
        .join();

Optional<BigDecimal> balance = api.storage()
        .queryFirst("SELECT balance FROM eco_accounts WHERE uuid = ?", rs -> rs.getBigDecimal(1), uuid)
        .join();
```

### Events

```java
MaliksEvents.Subscription subscription = api.events()
        .subscribe(BalanceChangeEvent.class, event -> {
            // Runs asynchronously; do not touch the Bukkit API here.
        });

// In onDisable:
subscription.close();
```

Events are dispatched asynchronously by `SimpleEventBus`. A listener that throws is logged and
isolated; it cannot prevent other listeners from running. If you need to react on the main thread,
hop back with `api.scheduler().runSync(...)`.

### Messages

```java
api.messages().register(this); // loads messages/<locale>.yml from the jar

api.messages().send(sender, "eco.balance", Placeholder.of("amount", "1,250.00"));
Component line = api.messages().get("eco.balance", Placeholder.of("amount", "1,250.00"));

Component turkish = api.messages().get("tr_tr", "eco.balance", Placeholder.of("amount", "1,250.00"));
String resolved = api.messages().resolveLocale(sender);
```

Messages are MiniMessage components. The `prefix` key is shared by every module. Prefix your own
keys with the module name (`eco.`, `mod.`, `ac.`) so two modules can never collide on one key.

`send(sender, ...)` and `get(sender, ...)` resolve the sender's locale: a player's client locale when
`messages.player-locale` is enabled, otherwise the configured default. Use `get(locale, ...)` when you
need a specific language, for example to render a value that a staff member will read. A key that is
missing in the selected locale falls back to its language alias, then the default locale, then
`en_us`.

`register(Plugin)` merges the jar defaults with an optional override file in the plugin data
folder, so server owners can edit text without rebuilding the jar. Calling `reload()` re-reads every
registered source.

### Scheduler

```java
api.scheduler().runSync(task);                                  // main thread
api.scheduler().runSyncLater(task, 20L);                        // one second later
api.scheduler().runSyncTimer(task, 20L, 20L);                   // every second
api.scheduler().runAsync(task);                                 // async pool
api.scheduler().runAsyncLater(task, 5, TimeUnit.SECONDS);       // delayed async
api.scheduler().runAsyncTimer(task, 0, 30, TimeUnit.SECONDS);   // periodic async
```

On Folia, `runSync*` is delegated to the appropriate region scheduler; on Paper it runs on the main
thread. Modules that only use this interface work on both platforms without conditional code.

### Service registry

```java
api.services().register(EconomyService.class, economy);

EconomyService economy = api.services().find(EconomyService.class).orElse(null);
if (economy == null) {
    return; // MaliksEco is not installed; skip the optional integration.
}
```

The registry is the only supported way for modules to integrate. Never reference another module's
classes directly: it creates a hard dependency, breaks standalone installs and makes load order
matter.

### Shared services

MaliksCore registers four reusable services that optional modules consume through the registry:

| Service | Contract | Purpose |
| --- | --- | --- |
| Claims | `dev.maliks.api.claim.ClaimService` | Idempotent claim ledger keyed by `(player, reward key, period key)`. `claim` inserts a row once and reports `CLAIMED` or `ALREADY_CLAIMED`; `isClaimed`, `history`, `revoke` and `revokeAll` support menus, audits and resets. |
| Menus | `dev.maliks.api.menu.MenuService` | Chest menus built with a fluent `Menu` builder (items, filler, click actions), with drag/click protection, per-player back history and quit cleanup. |
| Virtual inventories | `dev.maliks.api.inventory.VirtualInventoryService` | Free-movement windows (like an ender chest) between 9 and 54 slots; the contents snapshot returns to the caller exactly once on close, logout or shutdown, so items can never be lost in a forgotten window. |
| Objectives | `dev.maliks.api.objective.ObjectiveTracker` | Period-scoped progress counters. The first module to register an implementation owns it; MaliksRewards ships a JDBC fallback used when no other module (such as a future MaliksStats) provides one. |

The claim ledger lives in the `core_claims` table, created by the `core` migration
(`db/<dialect>/V1__claims.sql`). A module only needs to register its own migration and then call
`ClaimService`; it never touches the ledger table directly.

## Architecture

```
maliks-core/
├── api/      Paper-free contracts (MaliksAPI, MaliksStorage, events, messages, claim, menu, objective)
├── common/   JDBC storage, migration runner, event bus (unit tested, no Paper)
└── plugin/   Paper bootstrap, /maliks command, message service, scheduler
```

`common` has no Paper dependency at the type level, which is why it can be covered by fast unit
tests. `plugin` contains only the glue code that needs a running server.

Startup order in `MaliksCorePlugin` is intentional: configuration → database → services → messages
→ command. Registering the API with `ServicesManager` last prevents a module from seeing a
half-initialised core.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| A module logs "MaliksCore not found" | The module was installed without Core, or Core failed to enable. Check the log above the message. |
| `doctor` reports storage as unhealthy | Wrong credentials, unreachable host, or a firewall. Verify the `storage` block first. |
| Non-Latin characters render incorrectly | Save `config.yml` and message files as UTF-8 (no BOM). Bundled locale files are shipped as UTF-8. |
| A player sees the default language | The client locale has no bundled translation, or `messages.player-locale` is `false`. Check `resolveLocale` and the locale list above. |
| MySQL reports `Unknown database` | Create the database first; the plugin creates tables, not databases. |
| Migrations keep re-running | The `maliks_schema_migrations` table was dropped or the database was switched. Restore a backup before restarting. |
