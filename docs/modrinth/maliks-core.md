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

The foundation every MaliksPlugins module is built on. Install it once; the modules you actually
need sit on top of it.

## What it does

- **Async storage** — a HikariCP connection pool over SQLite, MySQL, MariaDB or PostgreSQL. The main
  thread never waits on the database.
- **Schema migrations** — versioned SQL files per dialect, tracked in `maliks_schema_migrations`, so
  they run exactly once and never twice.
- **Messages** — MiniMessage everywhere, 31 bundled locales, per-player locales taken from the
  client's own language, and a fallback chain that never shows a broken placeholder.
- **Event bus** — typed, asynchronous and isolated: a listener that throws is logged and cannot stop
  the others.
- **Scheduler** — one abstraction that maps to Paper's main thread and to Folia's region schedulers.
- **Service registry** — modules discover each other at runtime, so a missing module degrades
  gracefully instead of failing startup.
- **`/maliks doctor`** — server, Java, Folia, storage health, TPS, memory and module count in a
  single report.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Database | SQLite (bundled) or MySQL 8+ / MariaDB 10.6+ / PostgreSQL 14+ |

## Installation

1. Drop `MaliksCore.jar` into `plugins/`.
2. Start the server. SQLite needs no setup at all.
3. Run `/maliks doctor` to confirm storage and scheduler health.

To use MySQL, MariaDB or PostgreSQL, edit the `storage` block in `plugins/MaliksCore/config.yml`.
Migrations are applied automatically on startup.

## Commands

| Command | Description |
| --- | --- |
| `/maliks version` | Suite version |
| `/maliks modules` | Loaded modules and their state |
| `/maliks doctor` | Diagnostics report |
| `/maliks reload` | Reloads configuration and every message file |

Alias: `/mlks`.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.core.admin` | op | Every Core command |
| `maliks.core.version` | op | `/maliks version` |
| `maliks.core.modules` | op | `/maliks modules` |
| `maliks.core.doctor` | op | `/maliks doctor` |
| `maliks.core.reload` | op | `/maliks reload` |

## Configuration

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
| `storage.type` | `sqlite`, `mysql`, `mariadb` or `postgres`. |
| `storage.pool-size` | HikariCP pool size. Keep it small; a plugin rarely needs more than 10. |
| `messages.locale` | Default locale for the console and for players without a bundled translation. |
| `messages.player-locale` | `true` shows each player messages in their own client language. |
| `debug` | Verbose logging. |

Changing `storage.type` needs a restart. `/maliks reload` only reloads configuration and messages.

## Localization

31 locales ship in the jar: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`,
`pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`,
`sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`,
`hr_hr`, `he_il`.

Override any file in `plugins/MaliksCore/messages/`. Missing keys fall back to the default locale and
then to `en_us`.

## For developers

Modules compile against `maliks-core:api` only and talk to Core through `MaliksServices`:

```java
MaliksAPI api = MaliksServices.get();
api.messages().send(sender, "eco.balance", Placeholder.of("amount", "1,250.00"));
api.scheduler().runSync(task);
```

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/tree/main/docs/modules

## License

MIT.
