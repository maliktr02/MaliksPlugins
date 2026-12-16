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

**A small, transparent anti-cheat that explains itself.** Every flag has a reason you can read
before you act on it — designed for servers that prefer a low false-positive rate over catching
every possible cheat.

## Why MaliksAC?

- **Event-based and stable.** Runs on the Bukkit event bus instead of manipulating packets, so it
  keeps working across Paper versions and does not fight server internals.
- **Ping-aware thresholds.** Reach allows extra distance per millisecond of ping, speed ignores
  single knockbacks, and violation levels decay over time.
- **Optional punishments, not automatic bans.** Auto-punish is off by default and routes through
  MaliksModeration's `PunishmentService` when you enable it.
- **Staff stay in control.** Alerts are toggleable per staff member and `/ac violations` shows the
  recent history behind a level.

## Features

- **Reach** — ping-tolerant distance checks between the attacker's eyes and the target's box, so a
  lag spike is not treated as cheating.
- **Attack rate** — per-player CPS windows with a configurable ceiling.
- **Killaura** — counts distinct targets inside a short window. Hitting one mob repeatedly is
  normal; rotating between many entities in a few hundred milliseconds is not.
- **Speed** — consecutive movement above a per-tick budget, ignoring single knockbacks so a
  legitimate boost is not flagged.
- **Violation levels** — per-check levels with configurable decay, so one bad tick is a note, not
  a ban.
- **Staff alerts** — holders of `maliks.ac.notify` hear about every flag; `/ac alerts` toggles
  them per player.
- **Violation history** — `/ac violations <player>` shows the bounded recent history behind a
  level.
- **Automatic punishments** — optional, routed through MaliksModeration (`ban`, `mute`, `warn`,
  `kick`) with a duration and a reason template.
- **No database** — MaliksAC keeps bounded state in memory and creates no tables.

## Honest scope

MaliksAC never sees the raw client stream. It is a first line of defence for small and mid-sized
servers, not a replacement for a packet-level anti-cheat. It favours a low false-positive rate over
catching every cheat, which is the trade most servers actually want.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | MaliksModeration (automatic punishments) |
| Database | None for MaliksAC |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Optionally install
   [MaliksModeration](https://modrinth.com/plugin/maliks-moderation) if you want automatic
   punishments.
3. Drop `MaliksAC.jar` into `plugins/`.
4. Restart and run `/ac status`, then watch alerts for a few days before enabling auto-punish.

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
| `maliks.ac.command` | op | View status and violations |
| `maliks.ac.admin` | op | Reset levels and reload |
| `maliks.ac.notify` | op | Receive staff alerts |
| `maliks.ac.bypass` | op | Skip every check |

## Configuration

`plugins/MaliksAC/config.yml`:

```yaml
config-version: 1

checks:
  enabled: true
  # Worlds where no check runs (lower-case names).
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
| `checks.enabled` | Master switch for all checks. |
| `checks.disabled-worlds` | Lower-case world names where checks do not run. |
| `checks.reach.max-reach` | Allowed eye-to-hitbox distance before ping tolerance. |
| `reach.ping-tolerance-per-ms` / `max-ping-tolerance` | Extra reach allowed per ms of ping and its upper bound. |
| `checks.attack-rate.max-cps` / `window-ms` | Attack count ceiling in the window. |
| `checks.killaura.max-targets` / `window-ms` | Distinct targets allowed in the window. |
| `checks.speed.max-blocks-per-tick` / `min-consecutive-moves` | Horizontal speed budget and required consecutive overspeed moves. |
| `checks.*.cancel` / `speed.setback` | Cancel the hit / teleport the player back instead of only flagging. |
| `violations.decay-seconds` | Idle seconds before a player's level for one check resets. |
| `violations.auto-punish.*` | Enable/disable, trigger level, punishment `type` (`BAN`, `MUTE`, `WARN`, `KICK`), duration and reason template. Requires MaliksModeration. |

## Recommended rollout

1. Leave `auto-punish.enabled: false` and `cancel: false` for a week.
2. Read `/ac violations` for the players who flag most often. Confirm the flags are real.
3. If a check produces false positives on your server, raise that threshold rather than disabling
   the whole system.
4. Only then enable `cancel` on the checks you trust, and last of all auto-punish.

If auto-punish is enabled but MaliksModeration is missing, flags are logged and no punishment is
applied.

## API for developers

`dev.maliks.ac.api.AcService` is registered in Core's service registry:

```java
AcService ac = api.services().find(AcService.class).orElse(null);
int reachLevel = ac == null ? 0 : ac.violations(uuid, CheckType.REACH);
```

It exposes `tps()`, `violations(uuid, check)`, `recentViolations(uuid, limit)`,
`alertsEnabled(uuid)`, `setAlertsEnabled(uuid, enabled)` and `resetViolations(uuid)`.

## Notes

- MaliksAC uses MaliksModeration's `PunishmentService`, so bans/mutes/warnings from auto-punish
  appear in `/history` and are enforced by MaliksModeration.
- Violation history is bounded in memory; it resets when the server restarts. It is diagnostic
  history, not a permanent audit log.
- `maliks.ac.bypass` skips every check for that player.
- No database tables are created.

## Localization

All 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`,
`pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`,
`sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`,
`hr_hr`, `he_il`. Override files in `plugins/MaliksAC/messages/`.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| No alerts arrive | Your account needs `maliks.ac.notify` and `/ac alerts` must be enabled for you. |
| A player is flagged while lagging | Raise `checks.reach.max-ping-tolerance` or `max-reach`; check `/ac violations` for context. |
| Auto-punish does nothing | Install MaliksModeration and confirm `auto-punish.enabled: true`; check the console for a missing-service warning. |
| A check never flags | Confirm it is enabled, the world is not in `disabled-worlds`, and the player does not have `maliks.ac.bypass`. |
| Players report false speed flags | Raise `max-blocks-per-tick` or `min-consecutive-moves`; leave `setback` off until tuned. |

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/ac.md
- Roadmap: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/roadmap.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
