# MaliksStats

The suite's single activity listener. MaliksStats watches block breaking,
placing, kills, deaths, fishing, crafting, joins and an online playtime clock,
and turns every event into a buffered counter. Everything else — Jobs,
Scoreboard, Rewards objectives, your own placeholders — reads those counters
through the Core `StatsService` contract instead of registering listeners of
its own.

- Namespace: `maliks.stats` · Jar: `MaliksStats.jar`
- Depends on MaliksCore (storage, messages, scheduler). PlaceholderAPI is a
  soft hook.

## How counters are stored

One table, `stats_counters`, keyed `(player, counter, period, bucket)`:

| Period | Bucket example | Rotates |
| --- | --- | --- |
| `all` | `all` | never (lifetime) |
| `day` | `2026-12-17` | at server-local midnight |
| `week` | `2026-W51` | ISO-8601, Monday start |
| `month` | `2026-12` | on the 1st |

An increment writes four rows, so a leaderboard is one indexed `ORDER BY value
DESC LIMIT n` over a single window and period rotation is free — no cron job,
no table swaps. Bucket keys sort lexicographically in date order, which lets
the nightly retention job delete expired windows with a plain
`bucket < cutoff` comparison. The lifetime bucket is never purged.

Hot paths never touch the database: increments land in an in-memory buffer and
are flushed as batched upsert transactions every `flush-seconds`. Reads merge
the stored value with the pending buffer, so a counter is never seen to go
backwards across a flush.

## Counter ids

Counters are free-form `prefix.NAME` ids, so any module can invent one:

| Counter | Counted when |
| --- | --- |
| `block.<MATERIAL>` | the player breaks a block (toggled per material type) |
| `place.<MATERIAL>` | the player places a block |
| `kill.<ENTITY>` | the player kills a mob |
| `death` | the player dies |
| `fish.<MATERIAL>` | the player reels in an item |
| `craft.<MATERIAL>` | the player crafts (counts result amount) |
| `join` | the player joins |
| `playtime-seconds` | every playtime tick while online and not AFK-paused |

`StatsService.increment(uuid, "my.counter", 1)` adds any custom id; increments
are fire-and-forget.

## Commands

| Command | Description |
| --- | --- |
| `/stats` | Your lifetime overview (top counters) |
| `/stats [player] [period]` | Another player's counters (`maliks.stats.other`) |
| `/stats top <counter> [period] [limit]` | Leaderboard; period `all` (default), `day`, `week`, `month` |
| `/statsadmin reload` | Reload config and messages |
| `/statsadmin wipe <player> [counter\|all]` | Delete stored and pending counters |
| `/statsadmin counters` | List every counter id seen so far |

Tab completion offers known counter ids from a periodically refreshed cache;
it never queries the database synchronously.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.stats.use` | true | View own statistics and leaderboards |
| `maliks.stats.other` | op | View other players' statistics |
| `maliks.stats.admin` | op | Access to `/statsadmin` |

## Placeholders

With PlaceholderAPI installed, `%maliksstats_<counter>[_<period>]%` answers
from a small cache that refreshes asynchronously:

| Placeholder | Output |
| --- | --- |
| `%maliksstats_death%` | lifetime deaths |
| `%maliksstats_block.STONE_day%` | stone mined today |
| `%maliksstats_playtime-seconds_week%` | this week's playtime, formatted (`4h 12m`) |

Counters ending in `-seconds` render as durations everywhere (commands,
placeholders, leaderboards).

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `tracking.blocks` / `.places` / `.kills` / `.deaths` / `.fishing` / `.crafting` / `.playtime` | `true` | per-listener toggles |
| `flush-seconds` | `10` | buffer-to-database interval (1–300) |
| `playtime-tick-seconds` | `60` | precision of the playtime clock |
| `overview-counters` | `10` | rows listed by `/stats [player]` |
| `leaderboard-limit` | `10` | default `/stats top` rows |
| `retention-days` | `90` | age after which expired day/week/month windows are purged (`0` keeps all) |

## API

Modules consume the contract from the Core API (`dev.maliks.api.stats`):

```java
StatsService stats = StatsService.findOrNoop(api.services());
stats.increment(player, "block.STONE", 1);            // fire-and-forget
long today = stats.get(player, "kill.ZOMBIE", StatsPeriod.DAY).join();
List<StatEntry> top = stats.leaderboard("block.STONE", StatsPeriod.WEEK, 10).join();
```

Without MaliksStats installed every method answers zero/empty and increments
vanish, so consumers never need an availability check. `setPlaytimePaused`
lets AFK-style modules pause the playtime clock per player.

## Notes and limitations

- Only player-caused activity counts: no hopper mining, no piston kills
  without a killer, no dispensers.
- Playtime is ticked while the player is online; it is approximate to
  `playtime-tick-seconds`, not to the tick.
- Counters are per server on a shared database; there is no network split
  beyond the counter id itself.
- The buffer lives in memory; a hard kill (`kill -9`) can lose up to
  `flush-seconds` of increments. Clean restarts always flush.

## Troubleshooting

- **A counter is behind by a few seconds** — that is the flush buffer; reads
  include pending values, so this is only visible in raw database inspection.
- **`/stats top <counter>` is empty** — the counter id is case-sensitive after
  the dot (`block.STONE`, not `block.stone`); `/statsadmin counters` lists the
  exact ids.
- **Playtime does not stop while AFK** — the AFK module must call
  `setPlaytimePaused(uuid, true)`; MaliksAfk does this automatically.
