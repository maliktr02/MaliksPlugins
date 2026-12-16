# MaliksTeleport

Homes, warps, teleport requests, spawn and safe random teleport in one lightweight module, stored in
the shared MaliksCore database so several servers can share homes, warps and spawns.

**MaliksCore is required.** MaliksTeleport uses Core's storage, message service, scheduler, service
registry and menu service; if the menu service is missing it disables itself instead of running
half-configured.

## Features

- Per-player homes with `/sethome [name]`, `/home [name]`, `/delhome <name>` and a `/homes` chest
  menu. Creating a home counts against a per-player limit; updating an existing home never does.
- Home limits: `homes.default-limit` for everyone, `maliks.teleport.homes.<n>` raises the limit to
  `n` (checked from `homes.permission-ceiling` downwards) and `maliks.teleport.homes.unlimited`
  bypasses the limit.
- Server warps with `/warp [name]`, `/setwarp <name> [permission]`, `/delwarp <name>` and a
  `/warps` chest menu. A warp can require an extra permission node, and the menu hides warps the
  player cannot use when `warps.filter-by-permission` is enabled.
- Teleport requests: `/tpa <player>`, `/tpahere <player>`, `/tpaccept [player]` and
  `/tpdeny [player]`. Requests live in memory, expire after `tpa.request-timeout-seconds` and are
  capped per sender by `tpa.max-outgoing`.
- Spawn points per world with `/spawn` and `/setspawn`; `/spawn` falls back to the primary world's
  spawn when the current world has none.
- Safe random teleport with `/rtp`: picks a random point inside the world border, checks the
  configured unsafe blocks and requires two air/passable blocks to stand in.
- Warmup and cooldown for every teleport (homes, warps, spawn, rtp and accepted requests), skipped
  for players with `maliks.teleport.bypass`. Moving too far, taking damage or being teleported
  cancels a warmup.
- `TeleportService` API via Core's service registry.
- Bundled message files in all 31 locales, English (`en_us`) by default; players see their own
  client language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksTeleport.jar` into `plugins/`.
2. Start the server. No other plugin is required; Core ships the `MenuService` the menus use.
3. `plugins/MaliksTeleport/config.yml` is created on first run, and the teleport schema migration
   runs automatically on first start for SQLite, MySQL/MariaDB and PostgreSQL (`teleport_homes`,
   `teleport_warps`, `teleport_spawns`).

## Commands

| Command | Description |
| --- | --- |
| `/sethome [name]` | Save or update a home at your location (default name from config) |
| `/home [name]` | Teleport to one of your homes |
| `/delhome <name>` | Delete one of your homes |
| `/homes` | Open the homes menu |
| `/warp [name]` | Teleport to a warp, or open the warp menu without arguments |
| `/setwarp <name> [permission]` | Create or update a warp at your location (admin) |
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
| `maliks.teleport.homes.<n>` | false | Raise the home limit to `n` (checked up to `homes.permission-ceiling`) |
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

A warp created with `/setwarp <name> <permission>` additionally requires that permission node to
use.

## Configuration

`plugins/MaliksTeleport/config.yml`:

| Key | Default | Description |
| --- | --- | --- |
| `homes.default-limit` | `3` | Homes a player may create without extra permissions |
| `homes.permission-ceiling` | `100` | Highest numeric tier checked for `maliks.teleport.homes.<n>` |
| `homes.default-name` | `home` | Home name used when no argument is given |
| `homes.max-name-length` | `16` | Maximum home name length (1–32) |
| `warps.max-name-length` | `32` | Maximum warp name length (1–64) |
| `warps.filter-by-permission` | `true` | Hide warps the player cannot use from `/warps` |
| `teleport.warmup-seconds` | `3` | Delay before a teleport completes; `0` disables warmup |
| `teleport.cooldown-seconds` | `5` | Delay before the next teleport; `0` disables cooldown |
| `teleport.cancel-on-move` | `true` | Cancel a warmup when the player moves too far |
| `teleport.cancel-on-damage` | `true` | Cancel a warmup when the player takes damage |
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
| `rtp.unsafe-blocks` | list | Blocks that make a candidate location unsafe; invalid entries are ignored |

Home and warp names are lower-cased and may contain `a-z`, `0-9`, `_` and `-`.

## API

```java
TeleportService teleport = api.services().find(TeleportService.class).orElse(null);
teleport.homes(uuid).thenAccept(homes -> ...);
teleport.warps().thenAccept(warps -> ...);
teleport.spawnFor("world_nether", "world").thenAccept(spawn -> ...);
```

`TeleportService` exposes `homes(uuid)`, `home(uuid, name)`, `warps()`, `warp(name)`,
`spawn(world)`, `spawnFor(world, fallbackWorld)`, `homeLimit(player)`, `isTeleporting(uuid)`,
`cancelTeleport(uuid)` and `clearHomes(uuid)`. Records `Home`, `Warp` and `SpawnPoint` carry the
stored coordinates and rotation.

## Notes

- Teleport requests are in memory only; a restart clears pending requests.
- Warmups and cooldowns are tracked per player in memory and reset on restart.
- `/rtp` checks the world border, avoids liquids, fire, cactus, powder snow, portals and the
  configured `unsafe-blocks`, and requires two passable blocks above a solid block.
- World names are stored as-is; if a world is not loaded when a home or warp is used, the player
  receives the `teleport.world-missing` message.
- No PlaceholderAPI expansion is registered by this module.

## Localization

The module ships the same 31 locales as the rest of the suite: `en_us` (default), `tr_tr`, `es_es`,
`de_de`, `pt_br`, `ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`,
`id_id`, `vi_vn`, `cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`,
`fa_ir`, `th_th`, `hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksTeleport/messages/<locale>.yml`; missing keys fall back to `en_us`.
