# MaliksPerms

Standalone permissions, groups, inheritance, tracks and contexts for Paper servers. MaliksPerms
resolves every Bukkit permission check from an in-memory snapshot, exposes a Vault permission
provider and a PlaceholderAPI expansion, and can import existing groups and players from LuckPerms
in one command.

**MaliksCore is required.** MaliksPerms is not built on LuckPerms and has no compile-time
dependency on it; Vault, PlaceholderAPI and LuckPerms are optional integrations discovered at
runtime.

## Features

- Groups with weight, display name, prefix and suffix, plus multi-level inheritance with cycle
  detection.
- Permission nodes for groups and players with explicit allow/deny, `*`, `foo.*` and `foo*`
  wildcards, optional `world` and `server` contexts, and optional expiry timestamps.
- Resolution order: user nodes first, then the primary group, extra groups and inherited parents.
  An exact node beats a wildcard, and an explicit deny beats a broader grant.
- Tracks (`/perms user promote|demote`) that walk a player through an ordered list of groups.
- Bukkit enforcement through a custom `Permissible` injected on join: every plugin's
  `hasPermission` call is answered by MaliksPerms without patching other plugins.
- Vault permission provider and PlaceholderAPI expansion (`%maliks_perms_*%`).
- Multi-server sync: every write bumps a shared `perms_version` row and each server polls it every
  `sync-interval-seconds`, so a change made on one server reaches the others without a restart.
- LuckPerms import (`/perms import luckperms`) through LuckPerms' public API, using reflection so
  there is no compile dependency.
- Bundled message files in all 31 locales, English (`en_us`) by default; players see their own
  client language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksPerms.jar` into `plugins/`.
2. Optionally add Vault and an economy/permissions consumer, PlaceholderAPI for placeholders, or
   LuckPerms if you plan to import from it.
3. Start the server. `plugins/MaliksPerms/config.yml` is created on first run and the `default`
   group is created automatically.
4. The permissions schema migration runs on first start for SQLite, MySQL/MariaDB and PostgreSQL.

> Do not run MaliksPerms alongside another permissions plugin that also injects Bukkit permission
> checks (for example LuckPerms) on the same server. Use LuckPerms only as an import source: run
> the import while LuckPerms is installed, then remove LuckPerms and restart.

## Commands

All commands require `maliks.perms.admin`. The root command is `/perms`, alias `/mlksperms`.

| Command | Description |
| --- | --- |
| `/perms list` | Lists all groups with weight, prefix, suffix and parent count. |
| `/perms group info <group>` | Shows a group, its parents and its nodes. |
| `/perms group create <group>` | Creates a group. |
| `/perms group delete <group>` | Deletes a group and its inheritance, nodes and memberships. |
| `/perms group setweight <group> <weight>` | Sets the group weight (higher wins for prefixes/suffixes). |
| `/perms group setprefix <group> <text...>` | Sets the group prefix (MiniMessage or legacy colour codes). |
| `/perms group setsuffix <group> <text...>` | Sets the group suffix. |
| `/perms group add <group> <node> <true\|false> [world]` | Adds or updates a node on a group; optional `world` context. |
| `/perms group remove <group> <node> [world]` | Removes a node from a group. |
| `/perms group inherit <group> <parent>` | Makes `<group>` inherit from `<parent>`; cycles are rejected. |
| `/perms group uninherit <group> <parent>` | Removes an inheritance edge. |
| `/perms user info <player>` | Shows a player's primary group, groups and nodes. |
| `/perms user set <player> <node> <true\|false> [world]` | Adds or updates a node on a player. |
| `/perms user unset <player> <node> [world]` | Removes a node from a player. |
| `/perms user addgroup <player> <group>` | Adds a player to a group. |
| `/perms user removegroup <player> <group>` | Removes a player from a group. |
| `/perms user setprimary <player> <group>` | Sets the player's primary group. |
| `/perms user promote <player> <track>` | Moves the player to the next group on the track. |
| `/perms user demote <player> <track>` | Moves the player back one group on the track. |
| `/perms track create <track>` | Creates a track. |
| `/perms track delete <track>` | Deletes a track. |
| `/perms track add <track> <group>` | Appends a group to a track. |
| `/perms track remove <track> <group>` | Removes a group from a track. |
| `/perms track list <track>` | Shows the ordered groups of a track. |
| `/perms import luckperms` | Replaces all MaliksPerms data with groups and users read from LuckPerms. |
| `/perms reload` | Reloads config, messages and the permission snapshot. |

`<player>` must be online or cached on the server (`Bukkit.getOfflinePlayerIfCached`). Group,
track and node names are trimmed and lower-cased; group names may contain letters, digits, `_`,
`-` and `.`.

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.perms.admin` | op | Use `/perms` and all of its subcommands. |

## Configuration

`plugins/MaliksPerms/config.yml`:

```yaml
config-version: 1

# Name used for the "server" permission context. Empty uses the server's own name.
server-name: ''

# Group every player implicitly belongs to.
default-group: default

# What happens when no node matches a permission check:
#   bukkit - defer to Bukkit (permission defaults, attachments, OP)
#   true   - grant
#   false  - deny
unmapped-permissions: bukkit

# When true, server operators always pass permission checks.
op-bypass: true

# How often (seconds) to check the shared database version row for changes
# written by another server. 0 disables the check.
sync-interval-seconds: 10
```

| Key | Description |
| --- | --- |
| `server-name` | Value matched against the `server` context. When empty, the server's own name is used. |
| `default-group` | Group every player belongs to implicitly, including players without a database row. Created on startup if missing. |
| `unmapped-permissions` | Behaviour when no node matches: `bukkit` defers to Bukkit's default/attachment/OP logic, `true` grants, `false` denies. |
| `op-bypass` | When true, operators pass every check before node evaluation, matching vanilla behaviour. |
| `sync-interval-seconds` | Poll interval for multi-server synchronisation. `0` disables polling; `/perms reload` still refreshes locally. |

## How permissions are resolved

1. **Wildcards and exact nodes.** The requested permission is lower-cased. A node matches when it
   equals the permission, is `*`, ends with `.*` and prefixes the permission, or ends with `*` and
   prefixes the permission. The most specific node wins (exact node > longest wildcard); on a tie,
   an explicit deny wins.
2. **Sources.** User nodes are evaluated first, then nodes of the primary group, the player's extra
   groups and all inherited parents (depth-first, cycle-safe). The highest-ranked match across all
   sources decides.
3. **Context.** A node with `world=<name>` or `server=<name>` only applies when the check's context
   matches. Bukkit checks use the player's current world and the configured server name; the API
   accepts an explicit `PermissionContext`.
4. **Expiry.** A node with a non-zero expiry no longer matches after that instant.
5. **Fallback.** If no node matches, `op-bypass` (operators), then `unmapped-permissions` decide.
   With `bukkit`, the default Bukkit permissible answers, so permission defaults and attachments
   keep working.

Prefixes and suffixes use the same sources: a user node named `prefix.<text>` or `suffix.<text>`
wins over group values; between groups the group with the higher `weight` wins, and a group's
`prefix`/`suffix` column is compared with its nodes by weight and specificity.

## Tracks

A track is an ordered list of groups. `promote` adds the first group on the track the player does
not already hold (directly or through inheritance) and makes it the primary group. `demote` removes
the last group on the track the player holds and falls back to the previous group on the track (or
`default-group` for the first step).

## Vault

When Vault is installed, MaliksPerms registers itself as the Vault permission provider at highest
priority (`getName()` returns `MaliksPerms`). Read calls are answered from the snapshot; writes go
through the engine with a five-second timeout and return `false` on timeout instead of throwing
into the calling plugin. World arguments map to the `world` context.

## PlaceholderAPI

When PlaceholderAPI is installed, the `maliks_perms` expansion is registered automatically:

| Placeholder | Description |
| --- | --- |
| `%maliks_perms_prefix%` | Effective prefix (legacy `&` codes converted to `§`). |
| `%maliks_perms_suffix%` | Effective suffix. |
| `%maliks_perms_group%` | Primary group name. |
| `%maliks_perms_primary_group%` | Same as `group`. |
| `%maliks_perms_groups%` | Comma-separated effective groups, including inherited parents. |
| `%maliks_perms_weight%` | Weight of the primary group. |
| `%maliks_perms_has_<node>%` | `true` when a node explicitly grants `<node>` in the server context. |

## Developer API

Resolve `dev.maliks.api.perms.PermsService` from the Core service registry:

```java
PermsService perms = api.services().find(PermsService.class).orElse(null);
if (perms == null) {
    return; // MaliksPerms is not installed.
}

boolean canFly = perms.has(player.getUniqueId(), "essentials.fly",
        new PermissionContext(player.getWorld().getName(), "lobby-1"));
String prefix = perms.prefix(player.getUniqueId(), PermissionContext.EMPTY).orElse("");
```

### Contract

```java
PermissionCheck check(UUID player, String permission, PermissionContext context);
boolean has(UUID player, String permission, PermissionContext context);
Optional<String> prefix(UUID player, PermissionContext context);
Optional<String> suffix(UUID player, PermissionContext context);
String primaryGroup(UUID player);
Set<String> groups(UUID player);
Optional<GroupData> group(String name);
Set<String> groupNames();
CompletableFuture<Void> reload();
```

`PermissionCheck` is `TRUE`, `FALSE` or `UNDEFINED`, so callers can tell "explicitly denied" from
"not configured". Lookups are lock-free snapshot reads and never block on the database; writes are
performed by the `/perms` command or through the MaliksPerms engine.

## Data model

| Table | Purpose |
| --- | --- |
| `perms_groups` | Group name, display name, weight, prefix and suffix. |
| `perms_inheritance` | `(group_name, parent_name)` edges. |
| `perms_nodes` | Nodes for groups and users: holder type/id, node, value, context, expiry. |
| `perms_players` | Player UUID, last known username and primary group. |
| `perms_user_groups` | Extra group memberships per player. |
| `perms_tracks` | Track names. |
| `perms_track_groups` | Ordered groups per track (`position`). |
| `perms_version` | Shared version row used for multi-server sync. |

Migration files: `db/sqlite/V1__init.sql`, `db/mysql/V1__init.sql`, `db/postgres/V1__init.sql`.
Context strings are canonical (`key=value` pairs sorted by key and joined with `;`), so identical
contexts always map to the same primary key on every database.

## Consistency and safety

- Every read is served from an immutable snapshot; writes go to the database and then rebuild the
  snapshot, so a failed write never leaves a half-updated cache.
- Inheritance cycles are rejected before the row is written, and snapshots ignore cycles defensively
  during traversal.
- Deleting a group removes its inheritance edges, nodes, memberships and track entries.
- Multi-server sync compares the `perms_version` row and reloads only when it changed.
- `/perms import luckperms` replaces groups, users, nodes and memberships in one operation; if
  reading LuckPerms fails, existing data is left untouched. The `default-group` is recreated after
  the import if the imported data did not contain it.

## Optional integrations

- **Vault** — permission provider registered when Vault is present.
- **PlaceholderAPI** — expansion registered when PlaceholderAPI is present.
- **LuckPerms** — read-only import source loaded reflectively; no compile dependency.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| "MaliksCore not found" | Install MaliksCore; it must load before MaliksPerms (`depend` in `plugin.yml`). |
| A permission is denied although a group grants it with a wildcard | An explicit `false` node for the exact permission or a more specific wildcard wins. Check `/perms user info` and `/perms group info`. |
| A permission is granted although no node exists | `op-bypass` (player is OP) or `unmapped-permissions: true` is active. Use `bukkit` or `false` to change the fallback. |
| A world/server-specific node never applies | Check the `world`/`server` context string and `server-name` in config. |
| Changes on one server do not reach another | Both servers must use the same database, `sync-interval-seconds` must be above `0`, and both must be running. |
| `/perms import luckperms` reports LuckPerms is missing | LuckPerms must be installed on this server to read its data; remove it after the import. |

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Core documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/core.md
