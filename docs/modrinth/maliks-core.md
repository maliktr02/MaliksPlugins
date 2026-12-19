# MaliksCore

```yaml
name: MaliksCore
slug: maliks-core
summary: Shared core for the MaliksPlugins suite — async storage, migrations, MiniMessage messages in 31 locales, an event bus, a scheduler and a service registry.
categories: [library, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies: []
```

---

**The foundation every MaliksPlugins module is built on.** Install MaliksCore once and add only the
modules your server actually needs — each module JAR is standalone and talks to the others through
Core's service registry.

## Why MaliksCore?

- **One database connection, one schema history.** Every module shares Core's connection pool and
  migration runner instead of opening its own connections.
- **Consistent behaviour across modules.** One message engine, one permission namespace
  (`maliks.<module>.<action>`), one config dialect, one scheduler abstraction.
- **Graceful optional integrations.** Modules never hard-depend on each other; if another module
  is missing, features that need it disable themselves and the rest keeps working.
- **Zero setup start.** SQLite works out of the box with no database server to install.

## Features

- **Asynchronous storage** — HikariCP connection pool over SQLite, MySQL/MariaDB or PostgreSQL.
  All module queries run off the main thread; the server never waits on the database.
- **Versioned schema migrations** — dialect-specific SQL files tracked in
  `maliks_schema_migrations`, so every migration runs exactly once per database.
- **MiniMessage messages** — 31 bundled locales, per-player client locales, per-module overrides
  in `plugins/<Module>/messages/` and a fallback chain that never exposes raw keys.
- **Typed event bus** — asynchronous listeners with isolation: one failing listener is logged and
  cannot stop the others.
- **Paper + Folia scheduler** — one abstraction that uses Paper's main thread and Folia's region
  schedulers.
- **Service registry** — modules share `ClaimService`, `MenuService`, `VirtualInventoryService`,
  `ObjectiveTracker`, `PermsService` and module APIs at runtime.
- **Claim ledger** — an idempotent `(player, reward key, period key)` ledger used by MaliksRewards
  and MaliksKits so a reward can never be paid twice.
- **Chest menu service** — shared menu builder and click dispatcher used by reward, permission,
  teleport and kit menus.
- **Virtual inventory service** — ender-chest-style windows with free item movement whose contents
  are returned exactly once on close, logout or shutdown, ready for storage-backed backpacks.
- **Diagnostics** — `/maliks doctor` reports server, Java, Folia, storage health, TPS, memory and
  loaded modules in one command.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Database | SQLite (zero configuration, driver provided by Paper), MySQL 8+ / MariaDB 10.6+ / PostgreSQL 14+ |
| Optional | Vault, PlaceholderAPI and other plugins used by individual modules |

## Installation

1. Drop `MaliksCore.jar` into your server's `plugins/` directory.
2. Start the server. SQLite is created automatically at `plugins/MaliksCore/data.db`.
3. Run `/maliks doctor` to confirm storage, scheduler and environment health.
4. Add any Maliks modules you want (`MaliksEco.jar`, `MaliksRewards.jar`, `MaliksPerms.jar`, …)
   and restart.

To use MySQL, MariaDB or PostgreSQL, edit the `storage` block in
`plugins/MaliksCore/config.yml` before first start (or restart after changing it). Migrations are
applied automatically. SQLite is fine for a single server; a shared MySQL/MariaDB/PostgreSQL
database is what enables multi-server features such as MaliksPerms sync and cross-server claim
ledgers.

## Commands

| Command | Description |
| --- | --- |
| `/maliks version` | Show the suite version |
| `/maliks modules` | List loaded Maliks modules and their state |
| `/maliks doctor` | Print a diagnostics report |
| `/maliks reload` | Reload config and every message file |

Alias: `/mlks`. All commands require `maliks.core.admin` by default.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.core.admin` | op | Every Core command (children grant the nodes below) |
| `maliks.core.version` | op | `/maliks version` |
| `maliks.core.modules` | op | `/maliks modules` |
| `maliks.core.doctor` | op | `/maliks doctor` |
| `maliks.core.reload` | op | `/maliks reload` |

## Configuration

`plugins/MaliksCore/config.yml`:

```yaml
config-version: 1

storage:
  # sqlite | mysql | postgres  (mysql also accepts mariadb; postgres accepts postgresql)
  type: sqlite
  host: localhost
  port: 3306
  database: maliks
  username: root
  password: ''
  pool-size: 10
  # SQLite file, relative to the plugin data folder.
  sqlite-file: data.db

messages:
  # Default locale for the console and players without a bundled translation.
  locale: en_us
  # Show each player messages in their own client language.
  player-locale: true

# Verbose log output.
debug: false
```

| Key | Description |
| --- | --- |
| `storage.type` | `sqlite`, `mysql` / `mariadb`, or `postgres` / `postgresql`. Unknown values fall back to SQLite. |
| `storage.host` / `port` / `database` | Remote database connection. Default ports: 3306 for MySQL/MariaDB, 5432 for PostgreSQL. |
| `storage.username` / `password` | Database credentials. Never logged or shown by diagnostics. |
| `storage.pool-size` | HikariCP pool size. Keep it modest; 10 is plenty for most networks. |
| `storage.sqlite-file` | SQLite file name relative to `plugins/MaliksCore/`. |
| `messages.locale` | Default locale identifier in underscore form (for example `en_us`, `tr_tr`, `de_de`). |
| `messages.player-locale` | `true` uses each player's client language; `false` forces `messages.locale` for everyone. |
| `debug` | Extra diagnostic logging. |

Changing `storage.type`, host or credentials requires a server restart. `/maliks reload` reloads
configuration values and messages; it does not migrate open data to another database.

## Localization

All 31 locales ship in the JAR: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`,
`fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`,
`hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`,
`bg_bg`, `hr_hr` and `he_il`.

- Override any locale by placing `plugins/<Module>/messages/<locale>.yml`; missing keys fall back to
  the default locale and then to `en_us`.
- Language-only tags such as `pt`, `zh` or `nb` resolve to the shipped regional variant.
- Placeholders are inserted as plain text, so a player name can never inject a MiniMessage tag.

## For developers

Modules compile against `maliks-core:api` only. Resolve the API from Bukkit's service registry:

```java
MaliksAPI api = Bukkit.getServicesManager().load(MaliksAPI.class);
if (api == null) {
    // MaliksCore is missing or disabled.
    return;
}

api.messages().send(sender, "eco.balance", Placeholder.of("amount", "1,250.00"));
api.scheduler().runSync(task);
ClaimService claims = api.services().require(ClaimService.class);
```

`MaliksAPI` exposes `version()`, `services()`, `events()`, `scheduler()`, `messages()` and
`storage()`. All storage methods return `CompletableFuture` values.

## Compatibility and notes

- The same JAR runs on Paper 1.21.8 through 26.x (Purpur and Folia supported). It is compiled
  against the 1.21 API surface; 26.x servers need Java 25+.
- MaliksCore does not depend on Vault or PlaceholderAPI. Individual modules register those bridges
  only when the plugin is present.
- Keep all `Maliks*.jar` files on the same suite version. Modules share one `maliks_schema_migrations`
  table and one database schema.
- Back up your database before upgrading a suite version, especially when using MySQL/PostgreSQL.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/core.md
- Roadmap and release policy: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/roadmap.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
