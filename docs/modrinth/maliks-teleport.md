# MaliksTeleport

```yaml
name: MaliksTeleport
slug: maliks-teleport
summary: Homes, warps, safe random teleport, spawn and teleport requests with warmups, cooldowns, chest menus, shared database storage and 31 locales.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Every teleport command your players expect, with warmups, cooldowns and shared storage across
servers.** Homes, warps, TPA, spawn and safe random teleport, configured in one file and translated
into 31 languages.

## Why MaliksTeleport?

- **One module instead of five.** Homes, warps, TPA, spawn and random teleport share one config,
  one permission namespace and one database schema, so there are no overlapping commands or
  conflicting plugins.
- **Shared storage.** Homes, warps and spawns live in Core's database, so a player's `/home`
  works on every server connected to the same SQLite, MySQL/MariaDB or PostgreSQL instance.
- **Fair teleports.** Warmup, cooldown, move tolerance and damage cancellation are configurable;
  `maliks.teleport.bypass` skips them for staff.
- **Chest menus built in.** `/homes` and `/warps` render clickable menus through Core's
  `MenuService`, respecting each warp's extra permission.
- **Translates itself.** All 31 suite locales, with each player seeing messages in their own client
  language.

## Features

- **Homes** — `/sethome [name]`, `/home [name]`, `/delhome <name>` and `/homes`. Updating an
  existing home does not count against the limit; creating one does.
- **Home limits** — `homes.default-limit`, numeric tiers `maliks.teleport.homes.<n>` checked up to
  `homes.permission-ceiling`, and `maliks.teleport.homes.unlimited`.
- **Warps** — `/warp [name]`, `/setwarp <name> [permission]`, `/delwarp <name>` and `/warps`.
  Per-warp permission nodes and optional menu filtering.
- **Teleport requests** — `/tpa`, `/tpahere`, `/tpaccept [player]` and `/tpdeny [player]` with
  expiry and a per-sender outgoing limit. Pending requests are kept in memory.
- **Spawn** — `/spawn` and `/setspawn` per world, with fallback to the primary world's spawn.
- **Safe random teleport** — `/rtp` picks a point inside the world border, avoids liquids, fire,
  cactus, powder snow, portals and any configured unsafe blocks, and requires two passable blocks.
- **Warmup and cooldown** — every teleport waits `teleport.warmup-seconds`; moving more than
  `teleport.move-tolerance` blocks, taking damage or being teleported cancels it; cooldowns apply
  after a successful teleport.
- **API** — `TeleportService` via Core's service registry for other plugins.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | None |

No Vault, PlaceholderAPI or economy plugin is required. If Core's menu service is missing,
MaliksTeleport disables itself instead of running half-configured.

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksTeleport.jar` into `plugins/`.
3. Start the server. `plugins/MaliksTeleport/config.yml` is created on first run and the schema
   migration (`teleport_homes`, `teleport_warps`, `teleport_spawns`) runs automatically.
4. Set a warp with `/setwarp spawn` and a spawn with `/setspawn`, then try `/rtp` or `/homes`.

## Commands

| Command | Description |
| --- | --- |
| `/sethome [name]` | Save or update a home at your location |
| `/home [name]` | Teleport to one of your homes |
| `/delhome <name>` | Delete one of your homes |
| `/homes` | Open the homes menu |
| `/warp [name]` | Teleport to a warp, or open the warp menu without arguments |
| `/setwarp <name> [permission]` | Create or update a warp (admin) |
| `/delwarp <name>` | Delete a warp (admin) |
| `/warps` | Open the warp menu |
| `/tpa <player>` | Ask to teleport to another player |
| `/tpahere <player>` | Ask another player to teleport to you |
| `/tpaccept [player]` | Accept the latest or a specific request |
| `/tpdeny [player]` | Deny the latest or a specific request |
| `/spawn` | Teleport to the current world's spawn (or the primary world's) |
| `/setspawn` | Set the current world's spawn to your location (admin) |
| `/rtp` | Teleport to a random safe location |
| `/tpadmin reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.teleport.home` | true | Use `/home` |
| `maliks.teleport.sethome` | true | Use `/sethome` |
| `maliks.teleport.delhome` | true | Use `/delhome` |
| `maliks.teleport.homes` | true | Open `/homes` |
| `maliks.teleport.homes.<n>` | false | Raise the home limit to `n` (up to `homes.permission-ceiling`) |
| `maliks.teleport.homes.unlimited` | op | Bypass the home limit |
| `maliks.teleport.warp` | true | Use `/warp` and `/warps` |
| `maliks.teleport.setwarp` | op | Use `/setwarp` |
| `maliks.teleport.delwarp` | op | Use `/delwarp` |
| `maliks.teleport.tpa` | true | Use `/tpa` |
| `maliks.teleport.tpahere` | true | Use `/tpahere` |
| `maliks.teleport.tpaccept` | true | Use `/tpaccept` |
| `maliks.teleport.tpdeny` | true | Use `/tpdeny` |
| `maliks.teleport.spawn` | true | Use `/spawn` |
| `maliks.teleport.setspawn` | op | Use `/setspawn` |
| `maliks.teleport.rtp` | true | Use `/rtp` |
| `maliks.teleport.bypass` | op | Skip warmup and cooldown |
| `maliks.teleport.admin` | op | Use `/tpadmin` |

Warps created with `/setwarp <name> <permission>` also require that permission node to use.

## Configuration

`plugins/MaliksTeleport/config.yml`:

| Key | Default | Description |
| --- | --- | --- |
| `config-version` | `1` | Configuration schema version |
| `homes.default-limit` | `3` | Homes a player may create without extra permissions |
| `homes.permission-ceiling` | `100` | Highest numeric tier checked for `maliks.teleport.homes.<n>` |
| `homes.default-name` | `home` | Home name used when `/sethome` or `/home` has no argument |
| `homes.max-name-length` | `16` | Maximum home name length (1–32) |
| `warps.max-name-length` | `32` | Maximum warp name length (1–64) |
| `warps.filter-by-permission` | `true` | Hide warps the player cannot use from `/warps` |
| `teleport.warmup-seconds` | `3` | Delay before a teleport completes; `0` disables warmup |
| `teleport.cooldown-seconds` | `5` | Delay before the next teleport; `0` disables cooldown |
| `teleport.cancel-on-move` | `true` | Cancel warmup when the player moves too far |
| `teleport.cancel-on-damage` | `true` | Cancel warmup when the player takes damage |
| `teleport.move-tolerance` | `0.5` | Blocks a player may move during warmup before it cancels |
| `tpa.enabled` | `true` | Allow `/tpa` and `/tpahere` |
| `tpa.request-timeout-seconds` | `60` | Seconds before an unanswered request expires (minimum 5) |
| `tpa.max-outgoing` | `3` | Maximum pending requests a player may send (1–100) |
| `spawn.enabled` | `true` | Allow `/spawn` |
| `rtp.enabled` | `true` | Allow `/rtp` |
| `rtp.center-x` | `0.0` | X coordinate of the random teleport area center |
| `rtp.center-z` | `0.0` | Z coordinate of the random teleport area center |
| `rtp.min-radius` | `100` | Minimum distance from the center |
| `rtp.max-radius` | `5000` | Maximum distance from the center (always at least min + 1) |
| `rtp.attempts` | `32` | Candidate locations tried before giving up (1–512) |
| `rtp.disabled-worlds` | `[]` | Worlds where `/rtp` is disabled (case-insensitive) |
| `rtp.unsafe-blocks` | see config | Blocks that make a candidate location unsafe; invalid entries are ignored |

Default `rtp.unsafe-blocks`: `LAVA`, `WATER`, `FIRE`, `SOUL_FIRE`, `CAMPFIRE`, `SOUL_CAMPFIRE`,
`MAGMA_BLOCK`, `CACTUS`, `SWEET_BERRY_BUSH`, `POWDER_SNOW`, `WITHER_ROSE`, `NETHER_PORTAL`.

Home and warp names are lower-cased and may contain `a-z`, `0-9`, `_` and `-`.

## API

```java
TeleportService teleport = api.services().find(TeleportService.class).orElse(null);
teleport.homes(uuid).thenAccept(homes -> ...);
teleport.warps().thenAccept(warps -> ...);
teleport.spawnFor("world_nether", "world").thenAccept(spawn -> ...);
```

`TeleportService` methods: `homes(uuid)`, `home(uuid, name)`, `warps()`, `warp(name)`,
`spawn(world)`, `spawnFor(world, fallbackWorld)`, `homeLimit(player)`, `isTeleporting(uuid)`,
`cancelTeleport(uuid)`, `clearHomes(uuid)`. Results use the `Home`, `Warp` and `SpawnPoint`
records. MaliksTeleport does not register any PlaceholderAPI placeholders.

## Notes and limitations

- Teleport requests, warmups and cooldowns are kept in memory; a restart clears pending requests
  and running warmups.
- World names are stored as-is. If a stored world is not loaded, the player receives a
  `world-missing` message instead of a failed teleport.
- `teleport.warmup-seconds` and `teleport.cooldown-seconds` do not apply to players with
  `maliks.teleport.bypass`.
- `/rtp` uses the current world only; use `rtp.disabled-worlds` to block worlds such as the Nether
  or End.
- All locations require the players' client and server to agree on the world name; renaming a
  world disconnects existing homes and warps for that world.

## Troubleshooting

- **`/home` says the world is missing** — the stored world is not loaded on this server. Rename the
  world back or delete and recreate the home.
- **A warp is missing from `/warps`** — either the warp requires a permission the player lacks and
  `warps.filter-by-permission` is `true`, or the name is wrong.
- **Teleports never finish** — check `teleport.warmup-seconds`; moving more than
  `teleport.move-tolerance` blocks or taking damage cancels the warmup by design.
- **`/rtp` fails immediately** — increase `rtp.attempts`, widen `rtp.max-radius`, or check whether
  the world is listed in `rtp.disabled-worlds` or surrounded by unsafe blocks.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksTeleport/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/teleport.md](../modules/teleport.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
