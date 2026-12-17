# MaliksScoreboard

```yaml
name: MaliksScoreboard
slug: maliks-scoreboard
summary: Animated per-player sidebars with per-group layouts, 31 locales.
categories: [utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Sidebars that play nice.** MaliksScoreboard paints animated, per-player
sidebars using only public Bukkit APIs — no packets, no NMS — so your tab-list
plugin, your quests and your HUD keep working. Layouts live in one config
file, values arrive asynchronously, and nothing touches the database.

## Why MaliksScoreboard?

- **No main-board hijacking.** Every player gets a personal scoreboard, and
  MaliksTab's team prefixes simply follow to the new board.
- **Never blocks the main thread.** Balances and statistics are fetched in the
  background; the sidebar always paints the last completed snapshot.
- **Safe placeholders.** Values are substituted before MiniMessage parsing —
  a statistic or balance can never inject markup into your sidebar.

## Features

- **Animated lines** — one line can hold several frames that rotate on the
  refresh timer.
- **Per-group layouts** — a different sidebar for each MaliksPerms primary
  group, with a shared default.
- **Rich placeholders** — players, ping, TPS, world time and date, `%group%`,
  `%balance%` (Vault) and `%maliksstats_<counter>[_<period>]%`.
- **Instant toggle** — `/scoreboard toggle` hides the sidebar for the session.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | MaliksPerms, Vault/MaliksEco, MaliksStats |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksScoreboard.jar` into `plugins/`.
3. Edit `layouts:` and watch the sidebar update after `/scoreboard reload`.

## Commands

| Command | Description |
| --- | --- |
| `/scoreboard [toggle]` | Hide or show the sidebar |
| `/scoreboard slots` | Show the active layout and refresh rate |
| `/scoreboard reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.scoreboard.use` | true | See the sidebar and toggle it |
| `maliks.scoreboard.admin` | op | `/scoreboard reload` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Render sidebars at all |
| `title` | gradient title | Sidebar title, MiniMessage |
| `refresh-ticks` | `40` | Ticks between refreshes |
| `layouts.default` | empty | Default line list |
| `layouts.groups.<group>` | none | Per-group line list |

## Notes and limitations

- Values may show `-` for one refresh cycle after join (async fetch).
- The toggle is per session; the sidebar is visible again at the next login.
- Third-party sidebars written to the shared main board are not visible on
  personal boards.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksScoreboard/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/scoreboard.md](../modules/scoreboard.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
