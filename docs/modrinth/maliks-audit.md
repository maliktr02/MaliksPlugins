# MaliksAudit

```yaml
name: MaliksAudit
slug: maliks-audit
summary: Audit log for blocks, chat, commands, containers, deaths and sessions with /audit queries, retention purge and 31 locales.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Know what happened, when and by whom.** MaliksAudit records block changes, chat, commands,
container opens, deaths, joins/leaves, teleports, game-mode changes, punishments and balance
changes, and lets staff query the history by player or by exact block position. Fully asynchronous
and translated into 31 languages.

## Why MaliksAudit?

- **Zero main-thread cost.** Every record goes into a bounded in-memory queue and is written in
  batched transactions on a background task; recording never touches the main thread and a database
  hiccup can never take the server down.
- **Block history that stays fast.** Block breaks and places go into a position-indexed table, so
  "who changed this chest?" is an index lookup even on a busy server.
- **One log for the whole suite.** Any MaliksPlugins module can log through Core's `AuditService`
  contract without depending on this jar; punishments and economy changes are captured over the
  shared event bus automatically.
- **Retention built in.** A background purge keeps the tables bounded by `retention-days` instead
  of growing forever.

## Features

- **Recorded events** — `block-break`, `block-place`, `chat`, `command`, `container`
  (chests, barrels, hoppers, shulker boxes), `death` (with killer when known), `session`
  (join/quit), `teleport`, `game-mode`, `punishment`, `economy` and custom events from other
  modules; each type has its own toggle in `config.yml`.
- **Queries** — `/audit <player> [type] [limit]` for a player's recent history and
  `/audit block <x> <y> <z>` for every change at a position.
- **Batched async storage** — `queue-capacity`, `flush-interval-seconds` and `batch-size`; the
  oldest records are dropped (with a warning) only when the queue overflows, and pending records
  are drained on shutdown.
- **Retention** — automatic purge every `purge-interval-minutes` and on demand with
  `/auditadmin purge [days]`.
- **Cross-module logging** — punishments from MaliksModeration and balance changes from MaliksEco
  are logged through the Core event bus; other modules use `AuditService.findOrNoop(...)`.
- **Three dialects** — SQLite, MySQL/MariaDB and PostgreSQL through Core's migration runner.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | None (punishment/economy rows appear when those modules broadcast core bus events) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksAudit.jar` into `plugins/`.
3. Start the server. `plugins/MaliksAudit/config.yml` is created on first run and the schema
   migration (`audit_events`, `block_history`) runs automatically.
4. Break a block, then try `/audit <yourname>` and `/audit block <x> <y> <z>`.

## Commands

| Command | Description |
| --- | --- |
| `/audit <player> [type] [limit]` | Recent audit entries for a player, newest first |
| `/audit block <x> <y> <z>` | Block changes at that position in your world |
| `/auditadmin reload` | Reload config and messages (admin) |
| `/auditadmin purge [days]` | Delete rows older than the given horizon (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.audit.query` | op | Search the audit history with `/audit` |
| `maliks.audit.admin` | op | Use `/auditadmin` |

## Configuration

`plugins/MaliksAudit/config.yml`:

| Key | Default | Description |
| --- | --- | --- |
| `log.<type>` | see table in docs | Per-type recording toggles; container, game-mode and economy start off |
| `queue-capacity` | `20000` | In-memory buffer size (min 100) |
| `flush-interval-seconds` | `5` | How often batches are written |
| `batch-size` | `250` | Records per kind per flush (max 1000) |
| `retention-days` | `30` | Purge horizon; `0` keeps everything |
| `purge-interval-minutes` | `60` | How often the retention task runs |
| `query.default-limit` | `15` | Default `/audit` result size |
| `query.max-limit` | `100` | Largest requested limit |
| `query.block-history-limit` | `15` | `/audit block` result size |

## API

Other modules log through the Core API contract and never depend on this jar:

```java
AuditService audit = AuditService.findOrNoop(api.services());
audit.record(AuditEvent.player(System.currentTimeMillis(), AuditType.CUSTOM, "shop-buy",
        player.getUniqueId(), player.getName(), "bought diamond x3"));
```

When MaliksAudit is not installed, `findOrNoop` returns a no-op and events are simply dropped.
MaliksAudit registers no PlaceholderAPI placeholders.

## Notes and limitations

- Block queries are per world: `/audit block` uses the world you are standing in.
- Player-name queries match the name stored on the record; after a rename, query the new name or
  query while the player is online (the uuid is resolved then).
- The queue is bounded on purpose: during a long database outage the oldest entries are dropped so
  the server stays alive. Watch for "queue was full" warnings.
- Chat and command logging store what players type. This is personal data: keep `retention-days`
  short and hand out `maliks.audit.query` only to trusted staff.

## Troubleshooting

- **`/audit` shows nothing for a renamed player** — ask for the current name or query shortly
  after they join.
- **"Audit queue was full" warnings** — the database is slower than the event flow or down; raise
  `batch-size`/`queue-capacity` or fix the database.
- **`/audit block` is empty** — the query uses your current world; block history has no
  cross-world lookup on purpose.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksAudit/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/audit.md](../modules/audit.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
