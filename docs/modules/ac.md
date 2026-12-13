# MaliksAC

Movement and combat checks for MaliksPlugins, built on the Bukkit event bus instead of a packet
library. It answers "is this player moving or hitting faster than the game allows?" with four checks,
per-check violation levels and an optional automatic punishment that goes through MaliksModeration.

**MaliksCore is required.** MaliksAC uses the Core messages and scheduler. It does not use the
database, so there is no schema to migrate and no player data is stored between restarts.

MaliksModeration is optional. Without it the checks and `/ac violations` still work; only auto-punish
is unavailable.

## Features

- **Reach** — distance from the attacker's eyes to the target's bounding box, with a ping allowance.
- **Attack rate** — attacks inside a sliding window, per player.
- **Killaura** — distinct targets inside a short window; repeated hits on one mob are normal.
- **Speed** — horizontal distance per move, flagged only after several consecutive overspeed moves.
- Per-check violation levels with automatic decay, so an old flag cannot count against a player
  forever.
- Staff alerts on every flag, toggleable per player with `/ac alerts`.
- Optional auto-punish through `PunishmentService`: `ban`, `mute`, `warn` or `kick`, with a duration
  and a reason template; the violation level restarts after a punishment.
- `AcService` API for other modules.
- Bundled messages in all 31 locales, English (`en_us`) by default; players see their own client
  language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksAC.jar` into `plugins/`. Add `MaliksModeration.jar` if you want
   auto-punish.
2. Start the server. `plugins/MaliksAC/config.yml` is created on first run.
3. Run `/ac status`, watch `/ac violations <player>` for a while, and only then tighten the limits and
   run `/ac reload`.

## What MaliksAC is not

MaliksAC never sees the raw client stream. It cannot know the exact packet order, so it measures what
the server can prove: distance, timing and target switching. The defaults are deliberately forgiving.
A packet-level solution catches more, but it also breaks on every protocol change and produces far
more false positives. If you need hard guarantees, keep a packet-level anti-cheat alongside this one.

## Configuration

`plugins/MaliksAC/config.yml`:

```yaml
config-version: 1

checks:
  enabled: true
  disabled-worlds: []

  reach:
    enabled: true
    max-reach: 3.1
    ping-tolerance-per-ms: 0.002
    max-ping-tolerance: 0.6
    cancel: false

  attack-rate:
    enabled: true
    max-cps: 18
    window-ms: 1000
    cancel: false

  killaura:
    enabled: true
    max-targets: 4
    window-ms: 400
    cancel: false

  speed:
    enabled: true
    max-blocks-per-tick: 0.9
    min-consecutive-moves: 10
    setback: false

violations:
  decay-seconds: 60
  auto-punish:
    enabled: false
    after: 5
    type: BAN
    duration-minutes: 10080
    reason: 'MaliksAC: {check}'
```

| Key | Description |
| --- | --- |
| `checks.enabled` | Master switch. When off, no check runs and no state is recorded. |
| `checks.disabled-worlds` | Worlds where no check runs, matched case-insensitively. |
| `checks.reach.max-reach` | Allowed eye-to-box distance. Vanilla survival reach is about 3.0. |
| `checks.reach.ping-tolerance-per-ms` | Extra blocks granted per millisecond of ping. |
| `checks.reach.max-ping-tolerance` | Upper bound for the ping allowance. |
| `checks.reach.cancel` | Cancel the hit when the check fires, instead of only flagging it. |
| `checks.attack-rate.max-cps` | Attacks allowed inside `window-ms`, including the current one. |
| `checks.attack-rate.window-ms` | Sliding window length in milliseconds. |
| `checks.attack-rate.cancel` | Cancel the hit when the check fires. |
| `checks.killaura.max-targets` | Distinct targets allowed inside `window-ms`. |
| `checks.killaura.window-ms` | Sliding window length in milliseconds. |
| `checks.killaura.cancel` | Cancel the hit when the check fires. |
| `checks.speed.max-blocks-per-tick` | Horizontal blocks per move event. Vanilla sprint-jump stays below 0.8. |
| `checks.speed.min-consecutive-moves` | Overspeed moves in a row before a flag, so a single knockback is ignored. |
| `checks.speed.setback` | Teleport the player back to the last position when the check fires. |
| `violations.decay-seconds` | Idle seconds after which a player's level for one check restarts at zero. |
| `violations.auto-punish.enabled` | Apply a punishment through MaliksModeration. |
| `violations.auto-punish.after` | Level that triggers the punishment. The level restarts afterwards. |
| `violations.auto-punish.type` | `BAN`, `MUTE`, `WARN` or `KICK`; unknown values fall back to `BAN`. |
| `violations.auto-punish.duration-minutes` | Duration in minutes; `0` means permanent. |
| `violations.auto-punish.reason` | Stored reason; `{check}` and `{level}` are replaced. |

Numeric values are clamped on load: `max-reach` cannot go below `2.0`, `max-cps` below `1`, the
windows below `100` ms, `max-blocks-per-tick` below `0.1` and `after` below `2`. A typo therefore
weakens or strengthens a check, but it cannot disable the safety margins.

## Commands

| Command | Description |
| --- | --- |
| `/ac status` | Check state, TPS, auto-punish settings, total flags and your own levels. |
| `/ac violations <player> [limit]` | Recent flags of a player, newest first (default 10, maximum 50). |
| `/ac reset <player>` | Clears every violation level and the history of one player. |
| `/ac alerts` | Toggles staff alerts for yourself. |
| `/ac reload` | Reloads the configuration, the trackers and the messages. |

`/maliksac` is an alias for `/ac`.

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.ac.command` | op | `/ac status` and `/ac violations`. |
| `maliks.ac.admin` | op | `/ac reset` and `/ac reload`. |
| `maliks.ac.notify` | op | Receive staff alerts on every flag. |
| `maliks.ac.bypass` | op | Skip every check. |

`/ac alerts` needs no permission of its own; it only changes whether a player who already holds
`maliks.ac.notify` receives alerts.

## How the checks work

### Reach

`EntityDamageByEntityEvent` carries the damager and the target. The check measures the distance from
the attacker's eye location to the closest point of the target's bounding box, then adds
`ping / 1000 * ping-tolerance-per-ms` blocks, capped at `max-ping-tolerance`. Projectiles, explosions
and pet damage are ignored, because the attacker's eye location says nothing about them.

### Attack rate

Every melee attack is appended to a per-player sliding window. When the window holds more than
`max-cps` entries, the player is flagged. The window is a single deque and is pruned on every attack,
so memory is bounded by the number of attacks inside one window.

### Killaura

The same attack is also recorded with the target entity id. When more than `max-targets` distinct
entities appear inside `window-ms`, the player is flagged. Hitting one mob repeatedly never triggers
the check.

### Speed

`PlayerMoveEvent` gives the previous and the new location. The check uses only the horizontal
distance, so jumping and falling do not count. A move is skipped entirely when the player is riding,
gliding, flying, riptiding, swimming, climbing, sneaking, affected by Speed or Jump Boost, standing on
ice or a slime block, or teleported within the last second. Those states produce large horizontal moves
that no client hack is needed for.

The tracker flags only after `min-consecutive-moves` overspeed moves in a row, so knockback, pistons
and a single lag spike do not count. With `setback` enabled the player is returned to the previous
position and the direction is preserved.

`Player#isOnGround()` is deprecated because the client controls it. MaliksAC reads it only to skip a
move: a spoofed value can hide a player from the speed check, but it can never cause a false flag.

## Violation levels

Each player has one level per check. A flag raises the level by one; after `decay-seconds` without a
flag the level restarts at zero. The last 500 flags are kept for `/ac violations`, and all per-player
state is dropped on quit.

When auto-punish is on and a level reaches `after`, MaliksAC applies the configured punishment through
`PunishmentService` and resets the levels. `BAN` and `KICK` also disconnect the player. If
MaliksModeration is missing, the flag is logged and nothing else happens.

Auto-punish uses the all-zero UUID as the actor and `MaliksAC` as the actor name, so the punishment
history shows that no staff member issued it.

## Folia

MaliksAC is event-driven, so the checks work on Folia. `/ac status` and `/ac violations` only read
in-memory state and are safe from any thread; the punishment kick is scheduled through the Core
scheduler, which targets the right region.

## Developer API

Compile against the `maliks-ac` artifact, or mirror the small interface if you prefer to stay
decoupled. At runtime, resolve the service from the registry:

```java
AcService ac = api.services().find(AcService.class).orElse(null);
if (ac == null) {
    return; // MaliksAC is not installed.
}

int reach = ac.violations(uuid, CheckType.REACH);
List<Violation> recent = ac.recentViolations(uuid, 5);
```

`AcService` also exposes `tps()`, `alertsEnabled(UUID)`, `setAlertsEnabled(UUID, boolean)` and
`resetViolations(UUID)`. `CheckType` and `Violation` live in `dev.maliks.ac.api` in the MaliksAC jar:
declare MaliksAC as a soft dependency if you use them at runtime.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| Good players get reach flags | Their ping is high or the server is lagging. Raise `max-reach` slightly, raise `max-ping-tolerance`, or raise the ping tolerance per millisecond. |
| Speed flags on a farm or an ice track | The player is on ice, in a vehicle or has a Speed potion. Those cases are already excluded; if a plugin moves players with `teleport`, make sure it uses `PlayerTeleportEvent`. |
| Auto-punish never fires | MaliksModeration is missing, `violations.auto-punish.enabled` is off, or `after` is higher than the level the player reaches. |
| Nobody sees alerts | Staff need `maliks.ac.notify` and must not have run `/ac alerts` to turn them off. |
| A player is never flagged | They hold `maliks.ac.bypass`, the world is in `disabled-worlds`, or `checks.enabled` is off. |
| "MaliksCore not found" | Install and enable MaliksCore first. |
