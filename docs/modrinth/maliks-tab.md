# MaliksTab

```yaml
name: MaliksTab
slug: maliks-tab
summary: Animated tab header/footer with placeholders and per-group prefixes/suffixes through scoreboard teams, public APIs only, 31 locales.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**A tab list that looks right without protocol hacks.** MaliksTab animates the
player-list header and footer with MiniMessage frames and decorates player names
with per-group prefixes and suffixes using plain scoreboard teams — no packets,
no NMS, no reflection, and sidebar plugins keep working.

## Why MaliksTab?

- **Public APIs only.** The header/footer use Paper's player-list API; the
  name tags use scoreboard teams, the vanilla mechanism every client renders.
  That means no compatibility breakage when Minecraft updates the protocol.
- **Safe beside scoreboard plugins.** Teams are applied on each viewer's
  scoreboard next to existing objectives, so sidebar and score plugins are
  untouched.
- **Plays nice with MaliksPerms.** With MaliksPerms installed, prefixes follow
  each player's primary group automatically; without it, group membership is a
  plain permission node any permissions plugin can grant.
- **Per-viewer rendering.** Placeholders like your own ping or world resolve
  individually for every player looking at the tab.

## Features

- **Animated header/footer** — MiniMessage frames rotated on independent
  timers, with `%players%`, `%max_players%`, `%ping%`, `%world%` and `%tps%`
  placeholders.
- **Group prefixes and suffixes** — one scoreboard team per configured group;
  same-group players are listed as one block.
- **Group resolution** — MaliksPerms primary group first, then
  `maliks.tab.group.<id>` permission nodes, then the `default` group.
- **Clean shutdown** — entries are removed on quit and every team is
  unregistered on disable.
- **Commands** — `/tab reload` refreshes config, messages and every open tab.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | MaliksPerms (primary-group matching) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksTab.jar` into `plugins/`.
3. Start the server; `plugins/MaliksTab/config.yml` is created with an example
   animated header and four groups (`admin`, `mod`, `vip`, `default`).
4. Edit the frames and prefixes, then `/tab reload`.

## Commands

| Command | Description |
| --- | --- |
| `/tab reload` | Reload config and messages and refresh every tab (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.tab.admin` | op | Use `/tab` |
| `maliks.tab.group.<id>` | false | Group membership when MaliksPerms is not installed; granted by your permissions plugin |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `header.enabled` / `footer.enabled` | `true` | Send the section |
| `header.interval-ticks` / `footer.interval-ticks` | `120` | Ticks between frames (`20`–`1200`) |
| `header.frames` / `footer.frames` | see config | MiniMessage frames; blank frames are skipped |
| `names.enabled` | `true` | Apply group prefixes/suffixes |
| `names.refresh-ticks` | `40` | Group re-check interval (`10`–`1200`) |
| `names.groups.<id>.prefix` / `.suffix` | `''` | MiniMessage decoration shown in the tab |

## Notes and limitations

- Exact team ordering inside the tab list is decided by the client; the module
  groups players per team but cannot force a global sort order — that is what
  protocol hacks do, and this module refuses to use them.
- Per-player ping *colors* in the list are client-side; use the `%ping%`
  placeholder in your footer instead.
- Team names are `mt<index>`; if another plugin already owns such a team it is
  reused and decorated.
- No database, no files, no PlaceholderAPI expansion: everything rebuilds from
  `config.yml` on reload.

## Troubleshooting

- **Some players miss their prefix** — another plugin replaces their scoreboard
  between refreshes; lower `names.refresh-ticks` or check who calls
  `player.setScoreboard`.
- **Empty header/footer** — a section whose frames are all blank is disabled by
  design; put at least one non-blank frame in it.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksTab/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/tab.md](../modules/tab.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
