# MaliksAFK

```yaml
name: MaliksAFK
slug: maliks-afk
summary: Idle detection that pauses your playtime stats, with announcements, 31 locales.
categories: [utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Away means away.** MaliksAFK watches real input — distance-based movement,
commands, chat, interaction, damage — and marks idle players as away. AFK
minutes stop counting as playtime in MaliksStats, the server sees who left and
returned, and other suite modules can ask `AfkService` who is currently away.

## Why MaliksAFK?

- **Honest playtime:** transitions pause the MaliksStats clock through the
  Core API contract, so leaderboards count play, not tabs left open.
- **Never touches the player:** no teleports, no forced actions — a flag, a
  sound and a broadcast.
- **Tuned detection:** movement only counts after a configurable distance, so
  turning around in place does not keep AFK players "active".

## Features

- **Input-based idle detection** with configurable timeout and check interval.
- **Announcements** — server broadcast plus a configurable ping sound at both
  transitions.
- **Manual toggle** — `/afk` sets or clears your state instantly.
- **Bypass permission** — staff never get marked automatically.
- **Cross-module contract** — Core API `AfkService` for teleport checks, mail
  notices and scoreboard badges.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | MaliksStats (pauses its playtime clock while away) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksAFK.jar` into `plugins/`.
3. Set `timeout-seconds` and walk away — literally.

## Commands

| Command | Description |
| --- | --- |
| `/afk` | Toggle your away state |
| `/afk reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.afk.use` | true | Toggle AFK manually |
| `maliks.afk.bypass` | false | Never be marked automatically |
| `maliks.afk.admin` | op | `/afk reload` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `timeout-seconds` | `300` | Idle seconds before AFK |
| `check-interval-ticks` | `20` | Ticks between idle checks |
| `move-threshold-blocks` | `1.0` | Travel distance that counts as activity |
| `announcements.broadcast` | `true` | Broadcast transitions |
| `announcements.sound-id` | `entity.enderman.teleport` | Ping sound |

## Notes and limitations

- State is in memory: after a restart everyone is active again.
- A manual `/afk` ends with the next input.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksAFK/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/afk.md](../modules/afk.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
