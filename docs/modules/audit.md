# MaliksAudit

MaliksAudit is the suite's audit log: it records block changes, chat, commands, containers,
deaths, joins/leaves, teleports, game-mode changes, punishments and balance changes, and lets
staff query the history by player or by block position.

- Namespace: `maliks.audit` · Module id: `audit` · Jar: `MaliksAudit.jar`
- Depends on MaliksCore. Runs standalone next to any other plugin set.

## What it records

| Type | Source | Table | Toggle |
| --- | --- | --- | --- |
| `block-break`, `block-place` | Bukkit block events | `block_history` | `log.block-break`, `log.block-place` |
| `chat` | Paper async chat | `audit_events` | `log.chat` |
| `command` | Player commands | `audit_events` | `log.command` |
| `container` | Chest/barrel/hopper/shulker opens | `audit_events` | `log.container` (off by default) |
| `death` | Player deaths (killer when known) | `audit_events` | `log.death` |
| `session` | Join and quit | `audit_events` | `log.session` |
| `teleport` | Player teleports (not plugin teleports) | `audit_events` | `log.teleport` |
| `game-mode` | Game-mode changes | `audit_events` | `log.game-mode` (off by default) |
| `punishment` | Core bus `PunishmentAppliedEvent`/`PunishmentRevokedEvent` | `audit_events` | `log.punishment` |
| `economy` | Core bus `BalanceChangeEvent` | `audit_events` | `log.economy` (off by default) |
| `custom` | Any module through `AuditService` | `audit_events` | always on |

Block changes go into a dedicated position-indexed table because their volume is orders of
magnitude higher than everything else; every other event goes into `audit_events`.

## How it stores

`AuditService.record(...)` never blocks and never throws: events land in a bounded in-memory
queue (`queue-capacity`) and a background task flushes `batch-size` records per kind in one
transaction every `flush-interval-seconds`. When the queue overflows (a database outage, for
example) the oldest records are dropped and a warning is logged — auditing must not take the
server down. Pending records are drained synchronously (max five seconds) on disable.

A retention task deletes rows older than `retention-days` every `purge-interval-minutes`
(`0` keeps everything). `/auditadmin purge [days]` runs the same delete on demand.

## Schema

Migrations are managed by Core (`schema_migrations`, module `audit`).

```
audit_events (id, created_at, type, action, actor_uuid, actor_name, world, x, y, z, target, details)
  indexes: (actor_uuid, created_at), (actor_name, created_at), (created_at)
block_history (id, created_at, actor_uuid, actor_name, world, x, y, z, action, material)
  indexes: (world, x, y, z), (actor_uuid, created_at), (created_at)
```

Text columns are width-limited (`action` 64, `actor_name` 16, `target` 64, `details` 512);
`AuditEvent` truncates at construction so a producer can never overflow a column.

## Commands

| Command | Description |
| --- | --- |
| `/audit <player> [type] [limit]` | Recent events for a player, newest first |
| `/audit block <x> <y> <z>` | Block changes at the sender's position in the sender's world |
| `/auditadmin reload` | Reload config and messages |
| `/auditadmin purge [days]` | Delete rows older than the given horizon (default `retention-days`) |

`type` accepts the toggle names above (`chat`, `command`, `block-break`, ...) or `all`. The limit
defaults to `query.default-limit` and cannot exceed `query.max-limit`.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.audit.query` | op | Search the audit history with `/audit` |
| `maliks.audit.admin` | op | Use `/auditadmin` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `log.<type>` | see table | Per-type recording toggles |
| `queue-capacity` | `20000` | In-memory queue size (min 100) |
| `flush-interval-seconds` | `5` | Batch flush interval |
| `batch-size` | `250` | Records per kind per flush (max 1000) |
| `retention-days` | `30` | Purge horizon; `0` disables purging |
| `purge-interval-minutes` | `60` | How often the retention task runs |
| `query.default-limit` | `15` | Default `/audit` result size |
| `query.max-limit` | `100` | Largest requested limit |
| `query.block-history-limit` | `15` | `/audit block` result size |

## API

Other modules log through the Core API contract; they never depend on this jar:

```java
AuditService audit = AuditService.findOrNoop(api.services());
audit.record(AuditEvent.player(System.currentTimeMillis(), AuditType.CUSTOM, "shop-buy",
        player.getUniqueId(), player.getName(), "bought diamond x3"));
```

`AuditEvent` is an immutable record with `system(...)`, `player(...)`, `at(world, x, y, z)` and
`targeting(...)` builders. `AuditType.fromKey`/`key()` map to the config toggle names. When
MaliksAudit is not installed, `findOrNoop` returns a no-op and events are simply dropped.

MaliksAudit registers no PlaceholderAPI placeholders.

## Privacy notes

The module stores what players type in chat and which commands they run. This is the point of an
audit log, but it is personal data: keep `retention-days` as short as your moderation workflow
allows, leave `log.economy` and `log.container` off unless you need them, and restrict
`maliks.audit.query` to trusted staff.

## Troubleshooting

- **`/audit` shows nothing for a renamed player** — the query matches the name you type or the
  id of a currently online player. Ask for the current name, or query shortly after they join.
- **"Audit queue was full" warnings** — the database is slower than the event flow (or down);
  raise `batch-size`/`queue-capacity` or fix the database. Only the oldest records are dropped.
- **`/audit block` is empty** — the query uses the world you are standing in; block history has
  no cross-world lookup on purpose.
