# MaliksNpc

```yaml
name: MaliksNpc
slug: maliks-npc
summary: Armour-stand NPCs with player-head skins and click actions, public APIs only, 31 locales.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**NPCs that never break your anti-cheat.** MaliksNpc builds every NPC from the
public API: an armour stand wearing a player head — no fake players, no
packets, no NMS. Clicks run commands or show messages, so a village mayor can
open the shop menu and a guide can post your warp, and the module keeps
working across Minecraft versions.

## Why MaliksNpc?

- **No spoofed players.** Fake-player NPC mods make anti-cheats flag real
  players and die on every protocol change. Armour stands are vanilla
  mechanism: MaliksAC stays quiet and 1.21 → 26.x compatibility holds.
- **The database is the truth.** Entities are rebuilt from the `npc_npcs`
  table after restarts, world reloads or over-eager cleanup plugins — you
  never lose an NPC to a chunk bug.
- **Entry points for your whole suite.** A click can run any command, so NPCs
  open the menus of MaliksShop, MaliksRewards or MaliksKits without any module
  depending on another.

## Features

- **Player-head skins** — any Mojang account as the NPC face through Paper's
  profile API.
- **Click actions** — run as the player, run from the console or reply in
  MiniMessage, with `<player>` and `<uuid>` placeholders.
- **Admin-friendly** — `/npc create` at your feet, `/npc setname`, `/npc skin`,
  `/npc action`, `/npc move`, `/npc list`; protected against damage, pushing
  and equipping.
- **Self-healing** — a guard task and world-load hooks re-summon lost stands;
  configurable trigger side and cooldown.
- **Audit trail** — create and remove actions land in MaliksAudit's log when
  installed.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | MaliksAudit (admin actions in the audit log) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksNpc.jar` into `plugins/`.
3. Stand where the NPC belongs and run `/npc create mayor`.
4. Give it a face and a job: `/npc skin mayor Notch`,
   `/npc action mayor player shop blocks`, then click it.

## Commands

| Command | Description |
| --- | --- |
| `/npc create <id>` | Summon and store an NPC at your position (admin) |
| `/npc remove <id>` | Remove an NPC (admin) |
| `/npc move <id>` | Move an NPC to you (admin) |
| `/npc setname <id> <name...>` | Set the hologram name (admin) |
| `/npc skin <id> [player]` | Set or clear the head skin (admin) |
| `/npc action <id> <type> [data]` | Set the click action (admin) |
| `/npc list` | List every NPC (admin) |
| `/npc reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.npc.use` | true | Trigger NPCs |
| `maliks.npc.admin` | op | Access to `/npc` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `interaction.trigger` | `any` | `any`, `left` or `right` click triggers |
| `interaction.cooldown-seconds` | `1` | Per-player, per-NPC cooldown |
| `npc.hologram` | `true` | Floating name above the NPC |
| `npc.arms` | `true` | Visible arms on the armour stand |

## Notes and limitations

- NPCs are statues: fixed yaw, no walking or emoting — that is the honest
  price of staying on the public API.
- Skins resolve through the profile cache; rare or offline names may show the
  default head until Mojang data arrives.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksNpc/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/npc.md](../modules/npc.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
