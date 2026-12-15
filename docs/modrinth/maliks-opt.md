# MaliksOpt

```yaml
name: MaliksOpt
slug: maliks-opt
summary: Per-chunk entity caps, a configurable hopper throttle and live TPS/MSPT diagnostics — performance guardrails you can see, measure and tune.
categories: [optimization, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

Performance guardrails you can see and tune, not a black box that rewrites your world.

## What it does

- **Per-chunk entity caps** — separate limits for monsters, animals, water creatures, ambient
  creatures, dropped items and a combined total. Enforced on spawn, per chunk, per world.
- **Plugin-friendly** — spawns marked `SpawnReason.CUSTOM` bypass the caps by default, so mob
  plugins, holograms, quest systems and boss bars keep working.
- **Optional culling** — periodically trims oversized chunks while protecting players, villagers,
  tamed animals, named entities, armour stands and passengers. Off by default; caps alone are enough
  for most servers.
- **Hopper throttle** — limits how often one hopper may move items, covering both push and pull and
  tracking hopper minecarts by UUID.
- **Diagnostics you can act on** — `/opt status` reports TPS, MSPT, blocked spawns, delayed hopper
  transfers and entities per world; `/opt chunks` shows the worst chunks.
- **No database** — MaliksOpt is stateless and keeps no tables, so it adds nothing to your storage
  load.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 |
| Required | MaliksCore (scheduler and messages only) |

## Installation

1. Install MaliksCore.
2. Drop `MaliksOpt.jar` into `plugins/`.
3. Run `/opt status` to see the current picture before changing any limit.

## Commands

| Command | Description |
| --- | --- |
| `/opt status` | TPS, MSPT, caps and hopper throttle (alias `/performance`) |
| `/opt chunks [world]` | Chunks with the most entities |
| `/opt reload` | Reload limits and configuration |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.opt.status` | op | View diagnostics |
| `maliks.opt.admin` | op | Reload configuration |

## Configuration

```yaml
config-version: 1

entity-limits:
  enabled: true

  # Caps are per chunk. Set a value to 0 or -1 to disable that cap.
  monsters: 32
  animals: 24
  water: 16
  ambient: 8
  items: 200
  # Combined cap over every tracked group above.
  total: 256

  # Let plugin-driven spawns (SpawnReason.CUSTOM) bypass the caps.
  ignore-custom-spawns: true

  disabled-worlds: []

  cull:
    enabled: false
    interval-seconds: 60
    max-removals-per-cycle: 100

hopper-throttle:
  enabled: true
  # Minimum ticks between two transfers through the same hopper.
  # Vanilla is 8 ticks; raise it to slow hoppers down.
  interval-ticks: 8

monitor:
  sample-interval-ticks: 20
  window-samples: 15
```

## Tuning advice

- Start with the defaults and watch `/opt status` for a day. The blocked-spawn counter tells you
  whether the caps actually matter on your server.
- A `total` below the sum of the groups is fine: it is the safety net that stops one chunk from
  holding every category at once.
- Only enable `cull` if an existing world already has runaway chunks. New worlds do not need it.
- Hopper `interval-ticks` above 8 slows item movement. That is often the point, but farms notice.

## Localization

All 31 suite locales, English by default, per-player locales supported.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/opt.md

## License

MIT.
