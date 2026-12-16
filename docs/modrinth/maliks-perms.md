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

A permissions plugin that owns its own engine instead of wrapping another one. It answers every
Bukkit permission check from an in-memory snapshot, so checks stay fast while every change is
persisted to the shared database.

## What it does

- **Groups and inheritance** — weight, prefix, suffix, display name and cycle-safe multi-level
  inheritance.
- **Nodes** — explicit allow and deny for groups and players, `*`, `foo.*` and `foo*` wildcards,
  optional `world`/`server` contexts and optional expiry. Exact nodes beat wildcards and explicit
  denies win ties.
- **Tracks** — `/perms user promote|demote` walks a player through an ordered list of groups.
- **Bukkit enforcement** — injects a custom `Permissible` on join so every plugin's
  `hasPermission` call is answered by MaliksPerms. When no node matches, `unmapped-permissions`
  chooses between Bukkit defaults (`bukkit`), always allow (`true`) or always deny (`false`), with
  optional operator bypass.
- **Vault provider** — registers at highest priority when Vault is installed.
- **PlaceholderAPI** — `%maliks_perms_prefix%`, `%maliks_perms_suffix%`, `%maliks_perms_group%`,
  `%maliks_perms_groups%`, `%maliks_perms_weight%` and `%maliks_perms_has_<node>%`.
- **Multi-server sync** — every write bumps a shared version row; each server polls it on a
  configurable interval and reloads only when something changed.
- **LuckPerms import** — `/perms import luckperms` reads groups, users, nodes and inheritance from
  LuckPerms through its public API and replaces MaliksPerms data. No compile dependency on
  LuckPerms.
- **All three databases** — SQLite, MySQL/MariaDB and PostgreSQL migrations ship with the jar.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 |
| Required | MaliksCore |
| Optional | Vault, PlaceholderAPI, LuckPerms (import source only) |

## Installation

1. Install MaliksCore.
2. Drop `MaliksPerms.jar` into `plugins/`.
3. Optionally add Vault and PlaceholderAPI.
4. Restart and edit `plugins/MaliksPerms/config.yml`.

## Commands

| Command | Description |
| --- | --- |
| `/perms list` | List groups |
| `/perms group info\|create\|delete\|setweight\|setprefix\|setsuffix\|add\|remove\|inherit\|uninherit ...` | Manage groups, nodes and inheritance |
| `/perms user info\|set\|unset\|addgroup\|removegroup\|setprimary\|promote\|demote ...` | Manage players |
| `/perms track list\|create\|delete\|add\|remove ...` | Manage tracks |
| `/perms import luckperms` | Import from LuckPerms |
| `/perms reload` | Reload config, messages and snapshot |

Alias: `/mlksperms`.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.perms.admin` | op | Use `/perms` and all subcommands |

## Configuration

```yaml
config-version: 1

server-name: ''
default-group: default
unmapped-permissions: bukkit
op-bypass: true
sync-interval-seconds: 10
```

- `server-name` — value used for the `server` context.
- `default-group` — group every player belongs to implicitly; created on first start.
- `unmapped-permissions` — `bukkit`, `true` or `false`.
- `op-bypass` — operators always pass checks when true.
- `sync-interval-seconds` — multi-server version poll interval; `0` disables polling.

## Placeholders

- `%maliks_perms_prefix%` — effective prefix
- `%maliks_perms_suffix%` — effective suffix
- `%maliks_perms_group%` — primary group
- `%maliks_perms_groups%` — comma-separated effective groups
- `%maliks_perms_weight%` — weight of the primary group
- `%maliks_perms_has_<node>%` — `true` when explicitly granted

## Notes

- Prefixes and suffixes: user nodes named `prefix.<text>` / `suffix.<text>` win; between groups the
  highest weight wins.
- All data lives in the MaliksCore database: `perms_groups`, `perms_inheritance`, `perms_nodes`,
  `perms_players`, `perms_user_groups`, `perms_tracks`, `perms_track_groups` and `perms_version`.
- Do not run another permissions plugin that patches Bukkit checks alongside MaliksPerms; use
  LuckPerms only as an import source.
- Every write updates a shared version row so multiple servers stay in sync.

## Localization

All 31 suite locales, English by default, per-player locales supported.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/perms.md

## License

MIT.
