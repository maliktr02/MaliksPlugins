# MaliksStats

```yaml
name: MaliksStats
slug: maliks-stats
summary: Buffered activity counters, leaderboards and %maliksstats_*% placeholders for Paper, 31 locales.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**One listener, every statistic.** MaliksStats watches what players do —
blocks, kills, deaths, fishing, crafting, playtime — and turns it into
buffered, batched counters with day/week/month windows. Leaderboards are one
indexed query, placeholders never hit the database, and the rest of your suite
reads the same numbers through one API instead of stacking duplicate
listeners.

## Why MaliksStats?

- **Zero main-thread database.** Increments buffer in memory and flush as
  batched transactions; reads merge pending values so counters never go
  backwards.
- **Free period rotation.** Every window is its own row keyed by a date-sortable
  bucket — no cron jobs, no table swaps, and retention is one `DELETE`.
- **The suite's single activity listener.** Jobs, Scoreboard and addon plugins
  read `StatsService` instead of registering their own block and entity
  listeners.

## Features

- **Counters** — blocks, places, kills, deaths, fish, crafts, joins and a
  playtime clock that pauses for AFK players.
- **Leaderboards** — `/stats top block.STONE week 20` straight from an index.
- **Placeholders** — `%maliksstats_block.STONE_day%`, `%maliksstats_playtime-seconds_week%`,
  served from an async cache.
- **Custom counters** — any module can increment any id through the API.
- **Retention** — expired day/week/month windows purge nightly; lifetime
  totals never expire.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | PlaceholderAPI (`%maliksstats_*%` expansion) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksStats.jar` into `plugins/`.
3. Mine something, then `/stats` and `/stats top block.STONE`.

## Commands

| Command | Description |
| --- | --- |
| `/stats [player] [period]` | Counter overview (others need `maliks.stats.other`) |
| `/stats top <counter> [period] [limit]` | Leaderboard for one counter |
| `/statsadmin reload` | Reload config and messages (admin) |
| `/statsadmin wipe <player> [counter\|all]` | Delete counters (admin) |
| `/statsadmin counters` | List known counter ids (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.stats.use` | true | View own statistics and leaderboards |
| `maliks.stats.other` | op | View other players' statistics |
| `maliks.stats.admin` | op | Access to `/statsadmin` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `tracking.*` | `true` | per-listener toggles (blocks, kills, playtime…) |
| `flush-seconds` | `10` | buffer-to-database interval |
| `playtime-tick-seconds` | `60` | playtime clock precision |
| `retention-days` | `90` | expired window purge age (`0` keeps all) |

## Notes and limitations

- Only player-caused activity counts (no hopper mining, no piston kills).
- A hard kill can lose up to `flush-seconds` of buffered increments; clean
  restarts always flush.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksStats/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/stats.md](../modules/stats.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
