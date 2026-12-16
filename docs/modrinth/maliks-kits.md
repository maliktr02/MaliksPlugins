# MaliksKits

```yaml
name: MaliksKits
slug: maliks-kits
summary: Configurable kits with shared cooldowns, permission-scaled timers, one-time rewards, /kits preview menu, console commands and 31 locales.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Kits that are easy to configure, fair on cooldowns and in sync across servers.** Repeating or
one-time kits with items, enchantments, console commands, permission tiers and a clickable preview
menu, translated into 31 languages.

## Why MaliksKits?

- **Shared cooldowns.** Repeating kit timers live in Core's database and are recorded in one
  transaction, so a double click or a second server cannot hand out the same kit twice.
- **Fair tiers.** VIP and Elite style ranks get shorter cooldowns through simple permission
  multipliers, and staff with bypass never wait.
- **One-time kits without double pays.** One-time kits use Core's idempotent claim ledger, and
  `/kitadmin reset` revokes the claim cleanly.
- **A real preview menu.** `/kits` shows each kit's icon, state, cooldown and item list; clicking
  claims it.
- **Translates itself.** All 31 suite locales, with each player seeing messages in their own
  client language.

## Features

- **Kits** — `kits.<id>` with MiniMessage display name, menu icon, item list (`material`, `amount`,
  `name`, `lore`, `enchantments`), console commands (`<player>`, `<uuid>`, `<kit>`) and claim
  messages.
- **Cooldowns** — `default-cooldown-seconds`, per-kit `cooldown-seconds` (0 disables), tier
  multipliers under `cooldowns.tiers` mapped to `maliks.kits.cooldown.<suffix>`, and
  `maliks.kits.cooldown.bypass`.
- **One-time kits** — `one-time: true` records the claim in Core's claim ledger so each player can
  claim the kit once.
- **Preview menu** — `/kits` shows ready, cooldown, claimed and locked states plus the item list;
  click to claim.
- **Commands** — `/kit`, `/kit [name]`, `/kits`, `/kitadmin reload` and
  `/kitadmin reset <player> [kit]`.
- **API** — `KitService` via Core's service registry.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | None |

No Vault, PlaceholderAPI or economy plugin is required. If Core's claim or menu service is
missing, MaliksKits disables itself instead of running half-configured.

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksKits.jar` into `plugins/`.
3. Start the server. `plugins/MaliksKits/config.yml` is created on first run with example kits and
   the schema migration (`kit_cooldowns`) runs automatically.
4. Edit the kits, run `/kitadmin reload`, and try `/kit starter` or `/kits`.

## Commands

| Command | Description |
| --- | --- |
| `/kit` | List every configured kit with your status |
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

Each kit can require an extra permission node under `kits.<id>.permission` (for example
`maliks.kits.pvp` or `maliks.kits.vip`). These nodes are not declared in `plugin.yml` and default
to false until granted. Cooldown tiers use `maliks.kits.cooldown.<suffix>` and also default to
false.

## Configuration

`plugins/MaliksKits/config.yml`:

| Key | Default | Description |
| --- | --- | --- |
| `config-version` | `1` | Configuration schema version |
| `default-cooldown-seconds` | `3600` | Cooldown for kits that omit `cooldown-seconds` |
| `cooldowns.tiers.<suffix>` | see config | Multiplier for `maliks.kits.cooldown.<suffix>`; clamped to `0.0`–`1.0` |
| `kits.<id>.display-name` | kit id | MiniMessage name shown in menus |
| `kits.<id>.icon` | `CHEST` | Material used in the `/kits` menu |
| `kits.<id>.cooldown-seconds` | default | Seconds between claims; `0` disables the cooldown; omit for the default |
| `kits.<id>.permission` | `''` | Extra permission node required to claim the kit |
| `kits.<id>.one-time` | `false` | Record the claim in Core's ledger so it can only be claimed once |
| `kits.<id>.items` | `[]` | List of `{ material, amount, name, lore, enchantments }` entries |
| `kits.<id>.commands` | `[]` | Console commands run on claim; `<player>`, `<uuid>` and `<kit>` are replaced |
| `kits.<id>.messages` | `[]` | MiniMessage lines sent to the player on claim |

Default cooldown tiers: `vip: 0.5`, `elite: 0.25`. A player's lowest multiplier wins. Item
amounts are clamped to `1`–`64`; invalid materials and `AIR` are skipped, and unknown enchantments
are logged and skipped. Kit ids are lower-cased and may contain `a-z`, `0-9`, `_` and `-` up to 32
characters.

## API

```java
KitService kits = api.services().find(KitService.class).orElse(null);
kits.status(player.getUniqueId(), "starter").thenAccept(status -> ...);
kits.claim(player.getUniqueId(), "starter").thenAccept(result -> ...);
```

`KitService` methods: `kitIds()`, `exists(kitId)`, `status(player, kitId)`, `statuses(player)`,
`claim(player, kitId)`, `reset(player, kitId)`, `resetAll(player)`. Results use the `KitStatus`
and `KitClaimResult` records and the `KitClaimStatus` enum. MaliksKits does not register any
PlaceholderAPI placeholders.

## Notes and limitations

- Repeating kit cooldowns are stored in the shared database (`kit_cooldowns`), so every server
  connected to the same database enforces the same cooldowns.
- One-time kits use Core's claim ledger with the reward key `kit:<id>` and period `once`.
- Leftover items that do not fit in the player's inventory are dropped at their feet.
- The `/kits` menu displays up to 28 kits (14 in the 27-slot layout); other kits stay claimable
  through `/kit <name>`.
- Cooldown tier multipliers above `1.0` are clamped to `1.0`; tiers only shorten cooldowns.
- `/kitadmin reset` resolves players by cached name (online or previously joined).

## Troubleshooting

- **`/kit` says no kits are configured** — every `kits.<id>` key was invalid or the config file is
  empty. Kit ids must be lowercase letters, digits, `_` or `-` up to 32 characters.
- **A kit cannot be claimed** — check that the player has `maliks.kits.use` and the kit's
  `permission` node, if set.
- **Items are missing from a claimed kit** — the material name is invalid or set to `AIR`; those
  entries are skipped at load time. Check the server log for skipped enchantments.
- **A player still has a cooldown after a reset** — run `/kitadmin reset <player>` using a name the
  server has cached (online or previously joined), or reset the specific kit.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksKits/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/kits.md](../modules/kits.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
