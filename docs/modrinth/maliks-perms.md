# MaliksPerms

```yaml
name: MaliksPerms
slug: maliks-perms
summary: Standalone groups, inheritance, contexts, tracks, wildcard nodes and expiry with Bukkit enforcement, Vault, PlaceholderAPI, multi-server sync, LuckPerms import and 31 locales.
categories: [management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**A permissions plugin that owns its own engine instead of wrapping another one.** Every Bukkit
permission check is answered from an in-memory snapshot, so checks stay fast while changes are
persisted to your shared database and synced across servers.

## Why MaliksPerms?

- **Standalone engine.** Not built on LuckPerms and no compile dependency on it — MaliksPerms is
  complete on its own. LuckPerms is only an optional read-only import source.
- **Predictable resolution.** Explicit nodes beat wildcards, explicit denies win ties, and user
  nodes are evaluated before groups and inherited parents.
- **Real Bukkit enforcement.** Injects a custom `Permissible` on join so every plugin's
  `hasPermission` call is answered without patching other plugins.
- **Multi-server ready.** Every write bumps a shared `perms_version` row; other servers reload the
  snapshot only when something changed.

## Features

- **Groups** — weight, display name, prefix, suffix and cycle-safe multi-level inheritance.
- **Nodes** — explicit allow and deny for groups and players, `*`, `foo.*` and `foo*` wildcards,
  optional `world`/`server` contexts and optional expiry.
- **Tracks** — `/perms user promote|demote` walks a player through an ordered list of groups.
- **Bukkit enforcement** — `unmapped-permissions` chooses what happens when no node matches:
  `bukkit` (defer to permission defaults, attachments and OP), `true` (allow) or `false` (deny).
  Optional `op-bypass` makes operators pass every check.
- **Vault provider** — registers at highest priority when Vault is installed; writes are bounded
  by a timeout.
- **PlaceholderAPI** — prefix, suffix, primary group, effective groups, weight and per-node checks.
- **Multi-server sync** — shared `perms_version` row polled every `sync-interval-seconds`.
- **LuckPerms import** — `/perms import luckperms` reads groups, users, nodes and inheritance through
  LuckPerms' public API via reflection and replaces MaliksPerms data in one operation.
- **All three databases** — SQLite, MySQL/MariaDB and PostgreSQL migrations ship in the JAR.
- **31 locales** — English default, per-player client locales.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | Vault (permission provider), PlaceholderAPI (placeholders), LuckPerms (import source only) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksPerms.jar` into `plugins/`.
3. Optionally add Vault and PlaceholderAPI. If you plan to migrate, keep LuckPerms installed for
   the first boot only.
4. Restart. `plugins/MaliksPerms/config.yml` is created and the `default` group is created
   automatically.
5. Assign groups and nodes with `/perms`.

> **Do not run MaliksPerms alongside another permissions plugin that patches Bukkit checks** (for
> example LuckPerms) on the same server. Use LuckPerms only as an import source: run
> `/perms import luckperms`, remove LuckPerms, then restart.

## Commands

All commands require `maliks.perms.admin`. Root command `/perms`, alias `/mlksperms`.

| Command | Description |
| --- | --- |
| `/perms list` | List all groups with weight, prefix, suffix and parent count |
| `/perms group info <group>` | Show a group, its parents and nodes |
| `/perms group create <group>` | Create a group |
| `/perms group delete <group>` | Delete a group and its inheritance, nodes and memberships |
| `/perms group setweight <group> <weight>` | Set group weight (higher wins prefixes/suffixes) |
| `/perms group setprefix <group> <text...>` | Set group prefix |
| `/perms group setsuffix <group> <text...>` | Set group suffix |
| `/perms group add <group> <node> <true\|false> [world]` | Add or update a node on a group |
| `/perms group remove <group> <node> [world]` | Remove a node from a group |
| `/perms group inherit <group> <parent>` | Make `<group>` inherit from `<parent>` (cycles rejected) |
| `/perms group uninherit <group> <parent>` | Remove an inheritance edge |
| `/perms user info <player>` | Show primary group, groups and nodes |
| `/perms user set <player> <node> <true\|false> [world]` | Add or update a player node |
| `/perms user unset <player> <node> [world]` | Remove a player node |
| `/perms user addgroup <player> <group>` | Add a player to a group |
| `/perms user removegroup <player> <group>` | Remove a player from a group |
| `/perms user setprimary <player> <group>` | Set the player's primary group |
| `/perms user promote <player> <track>` | Move the player to the next group on a track |
| `/perms user demote <player> <track>` | Move the player back one group on a track |
| `/perms track list <track>` | Show the ordered groups of a track |
| `/perms track create <track>` | Create a track |
| `/perms track delete <track>` | Delete a track |
| `/perms track add <track> <group>` | Append a group to a track |
| `/perms track remove <track> <group>` | Remove a group from a track |
| `/perms import luckperms` | Replace MaliksPerms data with LuckPerms data |
| `/perms reload` | Reload config, messages and snapshot |

`<player>` must be online or cached on the server. Group, track and node names are trimmed and
lower-cased; group names may contain letters, digits, `_`, `-` and `.`.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.perms.admin` | op | Use `/perms` and all subcommands |

## Configuration

```yaml
config-version: 1

# Value matched against the "server" permission context. Empty uses the server's own name.
server-name: ''

# Group every player implicitly belongs to.
default-group: default

# Behaviour when no node matches: bukkit | true | false
unmapped-permissions: bukkit

# When true, operators always pass checks.
op-bypass: true

# How often (seconds) to poll the shared version row. 0 disables polling.
sync-interval-seconds: 10
```

| Key | Description |
| --- | --- |
| `server-name` | Value matched against the `server` context. Empty uses the server's configured name. |
| `default-group` | Group every player belongs to implicitly, including players with no row yet; created on startup. |
| `unmapped-permissions` | `bukkit` defers to Bukkit defaults/attachments/OP; `true` grants; `false` denies. |
| `op-bypass` | Operators pass every check before node evaluation when true. |
| `sync-interval-seconds` | Poll interval for multi-server sync; `0` disables polling while `/perms reload` still refreshes locally. |

## How resolution works

1. **Normalize** — the requested permission is lower-cased.
2. **Match** — a node matches when it equals the permission, is `*`, ends with `.*` and prefixes
   it, or ends with `*` and prefixes it. The most specific match wins (exact node > longest
   wildcard); on a tie, an explicit deny wins.
3. **Sources** — user nodes first, then the primary group, extra groups and all inherited parents
   (depth-first, cycle-safe). The highest-ranked match across sources decides. The `default-group`
   is a fallback only when the player has no primary group.
4. **Context** — nodes with `world=<name>` or `server=<name>` only apply when the check context
   matches. Bukkit checks use the player's current world and the configured server name; the API
   accepts an explicit context.
5. **Expiry** — nodes with a passed expiry no longer match.
6. **Fallback** — if nothing matches, `op-bypass`, then `unmapped-permissions` decide. With
   `bukkit`, the default Bukkit permissible answers so permission defaults and attachments keep
   working.

Prefixes and suffixes: user nodes named `prefix.<text>` / `suffix.<text>` win; between groups the
highest weight wins. Nodes preserve case after `prefix.` / `suffix.` while permission nodes are
lower-cased.

## Tracks

A track is an ordered list of groups. `promote` adds the first group on the track the player does
not already hold (directly or through inheritance) and makes it the primary group. `demote` removes
the last group on the track the player holds and falls back to the previous group (or
`default-group` for the first step).

## Placeholders

When PlaceholderAPI is installed, the `maliks_perms` expansion is registered:

| Placeholder | Description |
| --- | --- |
| `%maliks_perms_prefix%` | Effective prefix (legacy `&` codes converted to `§`) |
| `%maliks_perms_suffix%` | Effective suffix |
| `%maliks_perms_group%` | Primary group name |
| `%maliks_perms_primary_group%` | Same as `group` |
| `%maliks_perms_groups%` | Comma-separated effective groups, including inherited parents |
| `%maliks_perms_weight%` | Weight of the primary group |
| `%maliks_perms_has_<node>%` | `true` when the node is explicitly granted in the server context |

## Data model

All data lives in the shared MaliksCore database:

| Table | Purpose |
| --- | --- |
| `perms_groups` | Group name, display name, weight, prefix and suffix |
| `perms_inheritance` | `(group_name, parent_name)` edges |
| `perms_nodes` | Group and user nodes with value, context and expiry |
| `perms_players` | Player UUID, last username and primary group |
| `perms_user_groups` | Extra group memberships |
| `perms_tracks` | Track names |
| `perms_track_groups` | Ordered groups per track |
| `perms_version` | Shared version row for multi-server sync |

## Notes and limitations

- Every read is an immutable snapshot; writes go to the database and then rebuild the snapshot.
- Inheritance cycles are rejected before writing and ignored defensively during traversal.
- Deleting a group removes its edges, nodes, memberships and track entries.
- `/perms import luckperms` wraps the import in one operation; if reading LuckPerms fails, existing
  MaliksPerms data is left untouched. The configured `default-group` is recreated if the import did
  not include it.
- Vault is optional. Without Vault, Bukkit enforcement and the `/perms` commands still work.
- MaliksPerms is not a chat formatter. Use its prefix/suffix placeholders or Vault in your chat
  plugin.

## Localization

All 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`,
`pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`,
`sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`,
`hr_hr`, `he_il`. Override files in `plugins/MaliksPerms/messages/`; players see their own client
language when `messages.player-locale` is enabled.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| Permission denied despite a wildcard grant | An explicit `false` node for the exact permission or a more specific wildcard wins. Check `/perms user info` and `/perms group info`. |
| Permission granted although no node exists | `op-bypass` (player is OP) or `unmapped-permissions: true` is active. Use `bukkit` or `false`. |
| World/server-specific node never applies | Check the context value and `server-name` in config. |
| Changes on one server do not reach another | Both servers must share the same database, `sync-interval-seconds` must be > 0, and both must be running. |
| `/perms import luckperms` says LuckPerms is missing | LuckPerms must be installed on that server to read its data; remove it after the import. |

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/perms.md
- Roadmap: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/roadmap.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
