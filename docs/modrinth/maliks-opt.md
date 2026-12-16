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

**Performance guardrails you can see and tune, not a black box that rewrites your world.**
MaliksOpt caps runaway entity density and hopper spam, then shows you exactly what it blocked so
you can decide whether a limit is right.

## Why MaliksOpt?

- **No database overhead.** Stateless and keeps no tables — all settings live in one YAML file.
- **Does not break mob plugins.** Plugin-driven spawns (`SpawnReason.CUSTOM`) bypass caps by
  default, so holograms, quest mobs, bosses and mob plugins keep working.
- **Culling is opt-in.** Per-chunk spawn limits are enough for most servers; periodic culling is
  available for already-overcrowded worlds and disabled by default.
- **You can measure the effect.** `/opt status` and `/opt chunks` report blocked spawns, throttled
  hopper transfers, TPS, MSPT and the worst chunks.

## Features

- **Per-chunk entity caps** — separate limits for monsters, animals, water creatures, ambient
  creatures, dropped items and a combined total, enforced on spawn, per chunk, per world.
- **Plugin-friendly** — `ignore-custom-spawns: true` lets `SpawnReason.CUSTOM` bypass caps.
- **Optional culling** — periodically trims oversized chunks while protecting players, villagers,
  tamed animals, named entities, armour stands and passengers. Not available on Folia (per-chunk
  spawn limits stay active).
- **Hopper throttle** — limits how often one hopper may move items, covering both push and pull and
  tracking hopper minecarts by UUID.
- **Diagnostics** — `/opt status` reports TPS, MSPT, blocked spawns, delayed hopper transfers and
  entities per world; `/opt chunks` shows the worst chunks.
- **No database** — MaliksOpt is stateless and keeps no tables, so it adds nothing to your storage
  load.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version; scheduler and messages only) |
| Database | None for MaliksOpt |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksOpt.jar` into `plugins/`.
3. Run `/opt status` to see the current picture before changing any limit.
4. Edit `plugins/MaliksOpt/config.yml` if needed and run `/opt reload`.

## Commands

| Command | Description |
| --- | --- |
| `/opt status` | TPS, MSPT, caps and hopper throttle (alias `/performance`) |
| `/opt chunks [world]` | Chunks with the most entities |
| `/opt reload` | Reload limits and configuration |

Root command `/opt`, alias `/performance`.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.opt.status` | op | View diagnostics |
| `maliks.opt.admin` | op | Reload configuration |

## Configuration

`plugins/MaliksOpt/config.yml`:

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

  # Worlds where the limits do not apply (lower-case names).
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
  # How often TPS and MSPT are sampled (20 ticks = 1 second).
  sample-interval-ticks: 20
  # Samples kept for the average and peak shown by /opt status.
  window-samples: 15
```

| Key | Description |
| --- | --- |
| `entity-limits.*` | Per-chunk caps; `0` or `-1` disables an individual cap. |
| `entity-limits.total` | Combined safety cap across all tracked groups. |
| `entity-limits.ignore-custom-spawns` | When true, `SpawnReason.CUSTOM` spawns bypass caps. |
| `entity-limits.disabled-worlds` | Lower-case world names where limits do not apply. |
| `cull.enabled` / `interval-seconds` / `max-removals-per-cycle` | Opt-in periodic trimming, pass frequency and per-pass removal bound. |
| `hopper-throttle.enabled` / `interval-ticks` | Hopper transfer throttle; vanilla is 8 ticks, higher slows hoppers. |
| `monitor.sample-interval-ticks` / `window-samples` | TPS/MSPT sampling cadence and window size. |

## Tuning advice

- Start with the defaults and watch `/opt status` for a day. The blocked-spawn counter tells you
  whether the caps actually matter on your server.
- A `total` below the sum of the groups is fine: it is the safety net that stops one chunk from
  holding every category at once.
- Only enable `cull` if an existing world already has runaway chunks. New worlds do not need it. On
  Folia, culling is skipped with a console warning; spawn limits still work.
- Hopper `interval-ticks` above 8 slows item movement. That is often the point, but farms notice.
- A cap of `0` or `-1` disables that category; use `disabled-worlds` for worlds that need free
  spawning (for example a farm or minigame world).

## API for developers

MaliksOpt registers `dev.maliks.opt.api.OptService` in Core's service registry for modules or
plugins that want the same numbers `/opt status` prints: `tps()`, `averageMspt()`, `peakMspt()`,
`blockedSpawns()`, `throttledHopperTransfers()`, `trackedHoppers()`, `loadedEntities()` and
`loadedChunks()`. All methods are main-thread safe; `loadedEntities()` walks worlds and should be
treated as a diagnostic call.

## Compatibility and notes

- Paper 1.21.8 → 26.x, Purpur and Folia are supported. On Folia, `loadedEntities()` and
  `loadedChunks()` return `0` and culling is unavailable; per-chunk limits and hopper throttling
  stay active.
- MaliksOpt needs no database and creates no tables.
- Keep MaliksOpt on the same suite version as MaliksCore.

## Localization

All 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`,
`pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`,
`sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`,
`hr_hr`, `he_il`. Override files in `plugins/MaliksOpt/messages/`.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/opt.md
- Roadmap: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/roadmap.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
