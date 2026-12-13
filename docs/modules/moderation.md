# MaliksModeration

Punishments, chat filtering and player history for MaliksPlugins. Every action is stored in the
database with its actor, reason and duration, so staff always have an audit trail.

**MaliksCore is required.** If MaliksCore is missing, MaliksModeration disables itself instead of
running without storage.

## Features

- Permanent and temporary bans, mutes and warnings, plus recorded kicks.
- Bans are enforced on the async pre-login thread, before the player reaches the world.
- Mutes are cached in memory and primed on join, so chat is checked without touching the database.
- Revoke by player name or by punishment id (`/unban #42`), recorded with the same actor/reason
  trail as the original punishment.
- Chat filter: blocked words (leet-speak and repeated characters are normalised), regular
  expressions, link blocking with a domain allowlist, capital-letter and spam checks.
- Optional automatic mute after spam.
- `/history` and `/warnings` list the newest records first.
- `PunishmentService` API plus `PunishmentAppliedEvent` / `PunishmentRevokedEvent`, so an
  anti-cheat or a web panel can punish players without bypassing caches or events.
- Schema migration for SQLite, MySQL/MariaDB and PostgreSQL.
- Bundled messages in all 31 locales, English (`en_us`) by default; players see their own client
  language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksModeration.jar` into `plugins/`.
2. Start the server. `plugins/MaliksModeration/config.yml` is created on first run.
3. The `mod_punishments` table is created automatically on first start.
4. Grant the `maliks.mod.*` permissions to your staff group.

The module never reads another plugin's ban list. Existing bans from other plugins are not
imported; keep both plugins installed during a migration period if you need them.

## Configuration

`plugins/MaliksModeration/config.yml`:

```yaml
config-version: 1

server-name: 'server'          # stored with every punishment

punishment:
  default-reason: 'No reason given'
  max-reason-length: 200       # longer reasons are truncated
  kick-on-ban: true            # disconnect an online player immediately
  notify-staff: true           # message holders of maliks.mod.notify

chat-filter:
  enabled: true
  blocked-words: []            # literal words, case-insensitive
  blocked-patterns: []         # regular expressions
  block-links: true
  allowed-domains: [youtube.com, youtu.be, twitch.tv, github.com]
  caps:
    enabled: true
    min-length: 8              # shorter messages are ignored
    max-percent: 70
  spam:
    enabled: true
    window-seconds: 5
    max-messages: 5
    auto-mute-seconds: 0       # 0 disables the automatic mute
```

| Key | Description |
| --- | --- |
| `server-name` | Written to every row, so a shared database can tell servers apart. |
| `punishment.default-reason` | Used when staff run a command without a reason. |
| `punishment.max-reason-length` | Hard limit, clamped to 3-1000 characters. |
| `punishment.kick-on-ban` | Kicks an online player right after `/ban` succeeds. |
| `punishment.notify-staff` | Sends a notification to every online holder of `maliks.mod.notify`. |
| `chat-filter.blocked-words` | Plain words. Matching ignores case, simple leet-speak (`4` → `a`, `0` → `o`, …) and runs of three or more identical characters. Words of four letters or fewer must match a whole word, so `ass` does not trigger on `class`. |
| `chat-filter.blocked-patterns` | Java regular expressions, matched case-insensitively. An invalid pattern is logged once at startup and skipped. |
| `chat-filter.block-links` | Rejects URLs and bare domains. |
| `chat-filter.allowed-domains` | Domains (and their subdomains) that stay allowed while links are blocked. |
| `chat-filter.caps.*` | Rejects messages whose upper-case letter ratio exceeds `max-percent`; messages with fewer than `min-length` letters are ignored. |
| `chat-filter.spam.*` | Sliding-window rate limit per player. Setting `auto-mute-seconds` above zero also applies a mute when the limit is hit. |

## Commands

| Command | Description |
| --- | --- |
| `/ban <player> [reason]` | Permanent ban and kick. |
| `/tempban <player> <duration> [reason]` | Temporary ban and kick. |
| `/unban <player\|id>` | Revokes the active ban of a player, or a specific punishment id. |
| `/mute <player> [reason]` | Permanent mute. |
| `/tempmute <player> <duration> [reason]` | Temporary mute. |
| `/unmute <player\|id>` | Revokes the active mute of a player, or a specific punishment id. |
| `/kick <player> [reason]` | Kicks an online player and records the action. |
| `/warn <player> [reason]` | Records a warning and informs the player. |
| `/warnings <player> [limit]` | Lists warnings, newest first (default 10, maximum 50). |
| `/history <player> [limit]` | Lists every punishment, newest first (default 10, maximum 50). |
| `/mod reload` | Reloads configuration, the chat filter and message files. |

Targets can be an online player, a cached offline player name, or a UUID. Names that the server has
never seen are rejected; this is what keeps the commands from blocking the main thread on a web
lookup. Offline players who have joined at least once are resolvable through the server's player
cache.

## Durations

Durations are written as one or more `<number><unit>` tokens, in any order and case-insensitively:

| Unit | Meaning |
| --- | --- |
| `s` | seconds |
| `m` | minutes |
| `h` | hours |
| `d` | days |
| `w` | weeks |
| `mo` | months (30 days) |
| `y` | years (365 days) |

Examples: `30m`, `12h`, `1d12h`, `2w`, `1mo`. The maximum accepted duration is 10 years. `permanent`
is expressed by using `/ban` or `/mute` instead of the temporary variant.

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.mod.ban` | op | Permanent bans. |
| `maliks.mod.tempban` | op | Temporary bans. |
| `maliks.mod.unban` | op | Revoke bans. |
| `maliks.mod.mute` | op | Permanent mutes. |
| `maliks.mod.tempmute` | op | Temporary mutes. |
| `maliks.mod.unmute` | op | Revoke mutes. |
| `maliks.mod.kick` | op | Kick online players. |
| `maliks.mod.warn` | op | Warn players. |
| `maliks.mod.warnings` | op | View warnings. |
| `maliks.mod.history` | op | View punishment history. |
| `maliks.mod.notify` | op | Receive staff notifications. |
| `maliks.mod.bypass` | op | Bypass the chat filter (mutes still apply). |
| `maliks.mod.admin` | op | `/mod reload`. |

## Enforcement behaviour

- **Bans** are checked in `AsyncPlayerPreLoginEvent`. The lookup runs on the async thread, so tick
  timing is unaffected. If the database cannot be reached within 10 seconds the player is allowed
  in and the error is logged; a storage outage must not lock out the whole server.
- **Mutes** are read from an in-memory cache that is filled on join and updated when a mute is
  applied, revoked or expires. A muted player's chat message is cancelled and only the sender sees
  the remaining time.
- **Chat filter** runs after the mute check. `maliks.mod.bypass` skips the filter but not the mute.
- **Auto-mute** applies a normal mute punishment with the actor `Chat filter` (the all-zero UUID), so
  it appears in `/history` like any other punishment.
- **Cache cleanup:** the mute entry and spam window are dropped on quit, so player counts do not
  grow the maps forever.

## Developer API

Compile against the `maliks-core:api` artifact. The contracts live in `dev.maliks.api.moderation`, so a
module can use them without depending on the MaliksModeration jar. At runtime, resolve the service
from the registry:

```java
PunishmentService moderation = api.services().find(PunishmentService.class).orElse(null);
if (moderation == null) {
    return; // MaliksModeration is not installed; skip the optional integration.
}

UUID actor = new UUID(0L, 0L); // system action; use the staff UUID otherwise
moderation.apply(new PunishmentRequest(
        PunishmentType.BAN,
        player.getUniqueId(),
        player.getName(),
        actor,
        "MaliksAC",
        "Killaura",
        Duration.ofDays(7)))
    .thenAccept(punishment ->
        api.scheduler().runSync(() -> player.kick(Component.text("Banned: " + punishment.reason()))));
```

### Contract

```java
CompletableFuture<Punishment> apply(PunishmentRequest request);
CompletableFuture<Boolean> revoke(long id, UUID actor, String actorName, String reason);
CompletableFuture<Optional<Punishment>> active(PunishmentType type, UUID target);
CompletableFuture<Optional<Punishment>> find(long id);
CompletableFuture<Optional<Punishment>> activeBan(UUID target);
CompletableFuture<Optional<Punishment>> activeMute(UUID target);
CompletableFuture<List<Punishment>> history(UUID target, int limit);
CompletableFuture<List<Punishment>> warnings(UUID target, int limit);
CompletableFuture<Void> refreshMute(UUID target);
boolean muted(UUID target);
Optional<Long> muteExpiresAt(UUID target);
void invalidateMute(UUID target);
```

`Punishment` is an immutable snapshot with `permanent()`, `expired(now)`, `revoked()`,
`active(now)` and `remainingMillis(now)` helpers.

### Rules worth knowing

- **Use the service, not the table.** Applying through `PunishmentService` keeps the mute cache and
  the events consistent. Writing SQL directly will leave connected players unmuted until they
  rejoin.
- **Events.** `PunishmentAppliedEvent` and `PunishmentRevokedEvent` are published asynchronously.
  They carry the punishment id, type, target, actor, reason and timestamps.
- **Actor for system actions.** Use `new UUID(0L, 0L)` with a descriptive `actorName`
  (for example `MaliksAC`), matching what the chat filter does.
- **Warnings and kicks** are history records only. They never block login or chat and are always
  stored as permanent (`expiresAt == null`).

## Data model

| Table | Purpose |
| --- | --- |
| `mod_punishments` | One row per punishment: type, target, actor, reason, server, timestamps, expiry and revocation fields. |

Indexes cover `(target_uuid, created_at)` for history and
`(target_uuid, type, revoked_at, expires_at)` for active lookups.

Migration files: `db/sqlite/V1__init.sql`, `db/mysql/V1__init.sql`, `db/postgres/V1__init.sql`.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| "MaliksCore not found" | Install and enable MaliksCore first. |
| A banned player can still join | The ban was written by another plugin, or the database was unreachable during pre-login. Check the console for the logged lookup error. |
| A muted player can still talk after a manual SQL update | The cache is primed on join and on punishment events. Rejoin the player or run `/mod reload`. |
| `/ban Name` says "Player not found" | The name is not in the server's player cache. Use the UUID or wait until the player has joined once. |
| Chat filter rejects normal words | Check `blocked-words` and `blocked-patterns`; short words match whole words only, longer words match substrings. |
| Links to your own domain are blocked | Add the domain to `chat-filter.allowed-domains`. |
