# MaliksTab

Animated tab header/footer and group prefixes/suffixes in the player list,
built entirely on public Paper and Bukkit APIs — no packets, no NMS, no
reflection.

- Namespace: `maliks.tab` · Jar: `MaliksTab.jar`
- Depends on MaliksCore. MaliksPerms is picked up at runtime when installed.

## How it renders

### Header and footer

The pair is sent with Paper's `sendPlayerListHeaderAndFooter` API. Each section
rotates through MiniMessage frames on its own timer; the pair is always sent
together so an update on one side never blanks the other. Rendering is per
viewer, so placeholders resolve individually.

| Placeholder | Value |
| --- | --- |
| `%players%` | Players currently online |
| `%max_players%` | Server slot count |
| `%ping%` | The viewer's own ping in milliseconds |
| `%world%` | The viewer's world name |
| `%tps%` | Server TPS, one decimal (Paper API) |

A disabled section sends empty components, which clears a previously sent
header/footer.

### Prefixes, suffixes and grouping

Group decoration uses scoreboard teams, the vanilla mechanism every client
shows in the tab list. For each configured group the module registers one team
(`mt0`, `mt1`, …) on **every online viewer's scoreboard** and puts the player's
entry into the team that matches their group. Consequences:

- Players in the same group are listed as one block; within a team the client
  orders entries by name. The exact team ordering is decided by the client.
- Sidebar plugins keep their own scoreboards and objectives: teams live
  alongside them, and a scoreboard nobody views is dropped from tracking.
- On quit the entry is removed from every tracked board; on disable every team
  the module created is unregistered, so nothing lingers.

### Group resolution

Precedence, top wins:

1. **MaliksPerms installed:** the player's primary group, matched against the
   configured group ids case-insensitively.
2. **Permission nodes:** the first group in configuration order whose
   `maliks.tab.group.<id>` node the player has (any permissions plugin can
   grant these).
3. The group named `default`, when configured.

If nothing matches, the player keeps the vanilla tab entry.

## Commands

| Command | Description |
| --- | --- |
| `/tab reload` | Reload config and messages, then refresh every tab instantly |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.tab.admin` | op | Use `/tab` |
| `maliks.tab.group.<id>` | false | Membership of a tab group without MaliksPerms; granted by your permissions plugin, not declared in `plugin.yml` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `header.enabled` / `footer.enabled` | `true` | Send the section at all |
| `header.interval-ticks` / `footer.interval-ticks` | `120` | Ticks between frames (clamped to `20`–`1200`) |
| `header.frames` / `footer.frames` | see config | MiniMessage lines; blank frames are skipped, no usable frame disables the section |
| `names.enabled` | `true` | Apply group prefixes/suffixes |
| `names.refresh-ticks` | `40` | Group re-check interval (clamped to `10`–`1200`) |
| `names.groups.<id>.prefix` | `''` | MiniMessage prefix shown in the tab |
| `names.groups.<id>.suffix` | `''` | MiniMessage suffix shown in the tab |

Group ids are lower-cased and may contain `a-z`, `0-9`, `_` and `-` up to 32
characters; invalid ids are skipped at load. Groups are matched in
configuration order.

## Notes and limitations

- Tab decoration involves no protocol code, which also means the module cannot
  override what the client itself decides: exact team ordering in the list and
  per-player ping *colors* are client-side behavior. `%ping%` exposes the
  number to your footer instead.
- Team names are `mt<index>`. If another plugin already registered a team with
  the same name, that team is reused and decorated; rename the other plugin's
  team if that is unwanted.
- Group changes appear within `names.refresh-ticks`; permission plugins that
  push updates are picked up on the next tick, no event bridge needed.
- The module stores nothing: no database, no files, everything is rebuilt from
  config on every reload and restart.
- MaliksTab registers no PlaceholderAPI placeholders and exposes no API
  service; configure it and stay out of its way.

## Troubleshooting

- **Prefixes show for some players but not others** — a plugin is replacing
  those players' scoreboards between refreshes; raise `names.refresh-ticks`
  coverage by lowering the interval, or check which plugin calls
  `player.setScoreboard`.
- **Nothing in the header/footer** — every frame was blank after trimming, or
  the section is `enabled: false`; a section with no usable frame is disabled
  by design.
- **Old header stays after disabling** — disabling and `/tab reload` sends an
  empty pair, so the old text clears; if it does not, another plugin owns the
  tab footer and sends it more often.
