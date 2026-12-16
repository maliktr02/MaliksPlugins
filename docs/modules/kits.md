# MaliksKits

Configurable kits with shared cooldowns, permission-scaled timers, one-time rewards, a `/kits`
preview menu and console commands, stored in the shared MaliksCore database so several servers
enforce the same cooldowns.

**MaliksCore is required.** MaliksKits uses Core's storage, message service, scheduler, service
registry and both the claim ledger (`ClaimService`) and chest menu service (`MenuService`); if the
claim or menu service is missing it disables itself instead of running half-configured.

## Features

- Kits configured under `kits.<id>` with a MiniMessage `display-name`, menu `icon`, item list,
  console commands and claim messages.
- Repeating kits with a per-kit cooldown. The last claim time lives in `kit_cooldowns` in Core's
  database and is updated in one transaction, so a double click or two servers cannot both claim
  the same window.
- Permission-scaled cooldowns through `cooldowns.tiers.<suffix>` and
  `maliks.kits.cooldown.<suffix>`; a player's lowest multiplier wins, values are clamped to
  `0.0`–`1.0`, and `maliks.kits.cooldown.bypass` skips cooldowns entirely.
- One-time kits (`one-time: true`) recorded in Core's claim ledger (`ClaimService`), so each
  player can claim them once; resetting a player revokes the ledger entry.
- `/kit [name]` claims a kit or, without arguments, lists every configured kit with its status.
- `/kits` opens a chest preview menu built from Core's `MenuService`; each icon shows the kit's
  state (ready, cooldown with remaining time, already claimed or locked) and an item preview, and
  clicking claims the kit.
- `/kitadmin reload` and `/kitadmin reset <player> [kit]` for staff.
- `KitService` API via Core's service registry.
- Bundled message files in all 31 locales, English (`en_us`) by default; players see their own
  client language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksKits.jar` into `plugins/`.
2. Start the server. No other plugin is required; Core ships the `ClaimService` and `MenuService`
   the kits use.
3. `plugins/MaliksKits/config.yml` is created on first run with three example kits (`starter`,
   `pvp`, `vip`), and the kits schema migration runs automatically on first start for SQLite,
   MySQL/MariaDB and PostgreSQL (`kit_cooldowns`).
4. Adjust cooldowns, items or permissions in `config.yml`, then run `/kitadmin reload` or restart.

## Commands

| Command | Description |
| --- | --- |
| `/kit` | List every configured kit with the player's status |
| `/kit [name]` | Claim a kit |
| `/kits` | Open the kit preview menu |
| `/kitadmin reload` | Reload config and messages (admin) |
| `/kitadmin reset <player> [kit]` | Clear all cooldowns (or one kit) for a player (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.kits.use` | true | Claim kits with `/kit` or the kit menu |
| `maliks.kits.menu` | true | Open the kit preview menu with `/kits` |
| `maliks.kits.cooldown.bypass` | op | Skip kit cooldowns |
| `maliks.kits.admin` | op | Use `/kitadmin` |

Each kit may set its own extra permission under `kits.<id>.permission`, for example
`maliks.kits.pvp` or `maliks.kits.vip`. Those nodes are not declared in `plugin.yml`, so they
default to false until granted by a permissions plugin. Cooldown tier permissions
(`maliks.kits.cooldown.<suffix>`) are defined by the keys under `cooldowns.tiers` and also default
to false.

## Configuration

`plugins/MaliksKits/config.yml`:

| Key | Default | Description |
| --- | --- | --- |
| `config-version` | `1` | Configuration schema version |
| `default-cooldown-seconds` | `3600` | Cooldown for kits that omit `cooldown-seconds` |
| `cooldowns.tiers.<suffix>` | `vip: 0.5`, `elite: 0.25` | Multiplier applied to a player with `maliks.kits.cooldown.<suffix>`; clamped to `0.0`–`1.0` |
| `kits.<id>.display-name` | kit id | MiniMessage name shown in menus; errors and claim messages show the kit id |
| `kits.<id>.icon` | `CHEST` | Material used in the `/kits` menu; invalid materials fall back to `CHEST` |
| `kits.<id>.cooldown-seconds` | default | Seconds between claims; `0` disables the cooldown; omit the key to use `default-cooldown-seconds` |
| `kits.<id>.permission` | `''` | Extra permission node required to claim the kit; empty means none |
| `kits.<id>.one-time` | `false` | Record the kit in Core's claim ledger so each player can claim it once |
| `kits.<id>.items` | `[]` | List of `{ material, amount, name, lore, enchantments }` entries |
| `kits.<id>.commands` | `[]` | Console commands run on claim; `<player>`, `<uuid>` and `<kit>` are replaced |
| `kits.<id>.messages` | `[]` | MiniMessage lines sent to the claiming player |

Kit ids are lower-cased and may contain `a-z`, `0-9`, `_` and `-` up to 32 characters; invalid
entries are ignored.

Item fields:

- `material` — Bukkit material name (case-insensitive); invalid materials and `AIR` are skipped.
- `amount` — stack size, clamped to `1`–`64`.
- `name` — optional MiniMessage display name; empty keeps the default item name.
- `lore` — optional list of MiniMessage lines.
- `enchantments` — map of enchantment key (for example `sharpness` or `minecraft:unbreaking`) to
  level. Unknown enchantments are logged and skipped.

## API

```java
KitService kits = api.services().find(KitService.class).orElse(null);
kits.status(player.getUniqueId(), "starter").thenAccept(status -> ...);
kits.claim(player.getUniqueId(), "starter").thenAccept(result -> ...);
```

`KitService` exposes `kitIds()`, `exists(kitId)`, `status(player, kitId)`,
`statuses(player)`, `claim(player, kitId)`, `reset(player, kitId)` and `resetAll(player)`.
`KitStatus` carries `kitId`, `oneTime`, `claimed`, `remainingMillis` and `ready()`;
`KitClaimResult` carries `status` (`CLAIMED`, `ON_COOLDOWN`, `ALREADY_CLAIMED`, `UNKNOWN`,
`NO_PERMISSION`), `kitId`, `remainingMillis` and `cooldownMillis`. MaliksKits does not register any
PlaceholderAPI placeholders.

## Notes

- Repeating kit cooldowns are shared across servers connected to the same database. One-time kits
  use Core's `core_claims` ledger with the reward key `kit:<id>` and period key `once`.
- The claim is recorded before the kit is handed out; items are given on the main thread. Leftover
  items that do not fit in the inventory are dropped at the player's feet. If the API is used for
  an offline player, items are skipped and a warning is logged while configured commands still run.
- `messages` on a kit is separate from the `kits.claimed` confirmation; both are sent unless the
  kit's `messages` list is empty.
- The `/kits` chest menu shows up to 28 kits (14 in the 27-slot layout); additional kits remain
  claimable with `/kit <name>`.
- Cooldown tiers only shorten cooldowns relative to the configured value: multipliers above `1.0`
  are clamped to `1.0`, and only multipliers below the player's current best are applied.
- `/kitadmin reset` resolves players by their cached name (online or previously joined), so a
  mistyped name is reported as unknown instead of creating an offline lookup.

## Localization

The module ships the same 31 locales as the rest of the suite: `en_us` (default), `tr_tr`, `es_es`,
`de_de`, `pt_br`, `ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`,
`id_id`, `vi_vn`, `cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`,
`fa_ir`, `th_th`, `hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksKits/messages/<locale>.yml`; missing keys fall back to `en_us`.
