# MaliksBackpack

```yaml
name: MaliksBackpack
slug: maliks-backpack
summary: Database-backed storage chests with free item movement, sized by config, 31 locales.
categories: [gameplay, storage]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Storage that behaves like a chest, persists like a database.** MaliksBackpack
opens ender-chest-style windows where players move items freely, while the
contents live in database rows — one YAML blob per slot. Closing the window,
logging out or stopping the server always hands the contents back exactly once
and rewrites the rows in a single transaction, so items survive deaths, worlds
and restarts.

## Why MaliksBackpack?

- **Vanilla feel.** The window is a real inventory, not a click menu: shift
  clicks, drags and number keys all work like an ender chest.
- **Nothing gets lost.** The contents callback fires exactly once per open —
  close, logout or shutdown — and saves for one player are chained, so a quick
  reopen never reads stale rows.
- **Not a world entity.** Hoppers, mobs and explosions can never reach the
  items.

## Features

- **Config-declared backpacks** — `backpacks.<id>` with MiniMessage title,
  1–6 rows and an optional extra permission; a usable `default` always exists.
- **Safe shrinking** — if stored items reach beyond a shrunken window, the
  window opens large enough to show them all.
- **Ender chest shortcut** — `/backpack ender` opens the vanilla ender chest.
- **Async everything** — loads and transactional saves run on the Core storage
  pool; shutdown waits for pending writes while the database is still alive.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (ships `VirtualInventoryService`) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksBackpack.jar` into `plugins/`.
3. Shape the backpacks in `plugins/MaliksBackpack/config.yml`, then `/bp reload`.

## Commands

| Command | Description |
| --- | --- |
| `/backpack` | Open the `default` backpack |
| `/backpack list` | List the backpacks you can open |
| `/backpack <name>` | Open one specific backpack |
| `/backpack ender` | Open the vanilla ender chest |
| `/backpack reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.backpack.use` | true | Open the backpacks the player has access to |
| `maliks.backpack.admin` | op | Reload |

## Notes and limitations

- Item blobs use Bukkit's public YAML item format and are bound to the server
  version family; restash before a major upgrade.
- The last closing write wins; avoid opening the same backpack on two servers
  at the same time.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksBackpack/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/backpack.md](../modules/backpack.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
