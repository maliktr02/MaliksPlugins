# MaliksAFK

Idle detection for the suite. MaliksAFK decides who is away from keyboard,
announces it, and — its main job for the suite — pauses the MaliksStats
playtime clock so AFK minutes never count as playtime.

- Namespace: `maliks.afk` · Jar: `MaliksAFK.jar`
- Depends on MaliksCore. MaliksStats is the intended consumer; the module
  works without it (the clock pause becomes a no-op).

## How idleness is decided

A per-player timestamp is refreshed by genuine input: moving at least
`move-threshold-blocks` (so turning around or jump-spamming in place does not
count), typing a command, chatting, interacting and taking damage. A sync
timer every `check-interval-ticks` marks everyone idle past
`timeout-seconds` as away. The bookkeeping lives in a small engine with an
injected clock and a transition sink — fully unit-tested without a server.

Nothing in MaliksAFK ever moves, teleports or otherwise touches the player.

## On every transition

1. `StatsService.setPlaytimePaused(player, true/false)` — the Stats playtime
   clock stops and resumes (Stats remains the single activity clock).
2. A configurable sound pings the player who changed state.
3. With `announcements.broadcast` the whole server sees who went away or came
   back.

Exits are triggered by activity, a second `/afk`, quit, or disable; the module
never strands a player in the paused state (disable unpauses everyone).

## Cross-module contract

MaliksAFK registers the Core API `AfkService` (`dev.maliks.api.afk`):

```java
AfkService afk = AfkService.findOrNoop(api.services());
if (afk.isAfk(target)) {
    // skip the AFK target, deliver the mail quietly, show a badge
}
```

Without MaliksAFK loaded, `findOrNoop` answers "active" for everyone.

## Commands

| Command | Description |
| --- | --- |
| `/afk` | Toggle your away state manually |
| `/afk reload` | Reload config and messages (`maliks.afk.admin`) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.afk.use` | true | Toggle AFK manually |
| `maliks.afk.bypass` | false | Never be marked automatically (manual toggle still works) |
| `maliks.afk.admin` | op | `/afk reload` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `timeout-seconds` | `300` | Idle seconds before AFK (clamped 30–86400) |
| `check-interval-ticks` | `20` | Ticks between idle checks (clamped 10–200) |
| `move-threshold-blocks` | `1.0` | Blocks of travel that count as activity |
| `announcements.broadcast` | `true` | Broadcast transitions to the server |
| `announcements.sound` | `true` | Play a sound to the player |
| `announcements.sound-id` | `entity.enderman.teleport` | The sound to play |
| `announcements.volume` / `pitch` | `0.5` / `0.8` | Sound parameters |

## Notes and limitations

- Config-only, in-memory: after a restart everyone is active again until the
  timer runs out; AFK state is never persisted.
- A manual `/afk` ends with the first input — it is a heads-up flag, not a
  doorbell disable.
- Movement below the threshold is ignored on purpose; an AFK player grinding
  button mashes does not stay "active".

## Troubleshooting

- **Nobody goes AFK** — check `timeout-seconds` (clamped to at least 30) and
  that players lack `maliks.afk.bypass`.
- **Playtime still grows while AFK** — MaliksStats is absent or a newer
  version was loaded after MaliksAFK; the pause is a no-op without the service.
- **No sound** — the configured `sound-id` is unknown; the console reports it
  once at reload.
