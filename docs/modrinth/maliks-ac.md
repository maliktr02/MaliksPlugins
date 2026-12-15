# MaliksAC

```yaml
name: MaliksAC
slug: maliks-ac
summary: Lightweight event-based anti-cheat with reach, attack-rate, killaura and speed checks, readable violation history and optional automatic punishments.
categories: [management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
  - maliks-moderation (optional)
```

---

A small, transparent anti-cheat that explains itself. Every flag has a reason you can read before
you act on it.

## What it does

- **Reach** — ping-tolerant distance checks between the attacker's eyes and the target's box, so a
  lag spike is not treated as cheating.
- **Attack rate** — per-player CPS windows with a configurable ceiling.
- **Killaura** — counts distinct targets inside a short window. Hitting one mob repeatedly is
  normal; rotating between many entities in a few hundred milliseconds is not.
- **Speed** — consecutive movement above a per-tick budget, ignoring single knockbacks so a
  legitimate boost is not a flag.
- **Violation levels** — per-check levels with configurable decay, so one bad tick is a note, not a
  ban.
- **Staff alerts** — holders of `maliks.ac.notify` hear about every flag; `/ac alerts` toggles them
  per player.
- **Violation history** — `/ac violations <player>` shows the bounded recent history behind a level.
- **Automatic punishments** — optional, routed through MaliksModeration's `PunishmentService`
  (`ban`, `mute`, `warn`, `kick`) with a duration and a reason template.
- **Event based, not packet level** — it runs on the Bukkit event bus, so it stays stable across
  Paper versions and does not fight server internals.

## Honest scope

MaliksAC never sees the raw client stream. It is a first line of defence for small and mid-sized
servers, not a replacement for a packet-level solution. It favours a low false-positive rate over
catching every cheat, which is the trade most servers actually want.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 |
| Required | MaliksCore |
| Optional | MaliksModeration (automatic punishments) |

## Installation

1. Install MaliksCore.
2. Drop `MaliksAC.jar` into `plugins/`.
3. Run `/ac status`, then watch the alerts for a few days before enabling auto-punish.

## Commands

| Command | Description |
| --- | --- |
| `/ac status` | Checks, TPS, auto-punish state and flags since startup |
| `/ac violations <player>` | Recent violations for a player |
| `/ac reset <player>` | Reset violation levels |
| `/ac alerts` | Toggle staff alerts for yourself |
| `/ac reload` | Reload configuration |

Alias: `/maliksac`.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.ac.command` | op | Status and violations |
| `maliks.ac.admin` | op | Reset levels and reload |
| `maliks.ac.notify` | op | Receive staff alerts |
| `maliks.ac.bypass` | op | Skip every check |

## Configuration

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

## Recommended rollout

1. Leave `auto-punish.enabled: false` and `cancel: false` for a week.
2. Read `/ac violations` for the players who flag most often. Confirm the flags are real.
3. If a check produces false positives on your server, raise that threshold rather than disabling
   the whole system.
4. Only then enable `cancel` on the checks you trust, and last of all auto-punish.

## Localization

All 31 suite locales, English by default, per-player locales supported.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/ac.md

## License

MIT.
