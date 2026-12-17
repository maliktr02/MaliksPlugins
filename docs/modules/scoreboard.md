# MaliksScoreboard

Animated sidebars for the suite, built entirely on public Bukkit scoreboard
APIs — no packets, no NMS. Every tracked player gets a personal scoreboard;
the sidebar is one objective on it.

- Namespace: `maliks.scoreboard` · Jar: `MaliksScoreboard.jar`
- Depends on MaliksCore. MaliksPerms (groups), Vault/MaliksEco (balance) and
  MaliksStats (counters) are read when present; the sidebar works without them.

## How the board works

On join MaliksScoreboard creates a personal `Scoreboard`, registers a dummy
objective titled with MiniMessage, assigns it to the player and paints the
layout. Because the board is personal, sidebar lines can differ per player.

This does not fight MaliksTab: its name-tag refresh recreates its teams on
whatever board a player currently views, so tab prefixes reappear on the new
board within one refresh cycle. Other scoreboard plugins that insist on the
shared main board will not see their sidebar after the switch — that is the
price of per-player content without packets.

Every refresh tick (`refresh-ticks`) the service repaints: frames rotate,
placeholders are substituted, and each line is written as a score entry with a
blank number format. Expensive values are **not** fetched in the paint: a
background task fills a snapshot (balance, statistics) and the paint always
uses the last completed one, so a slow database delays a value by one cycle
instead of stalling the sidebar.

## Layouts

`layouts.default` is the list every player without a group layout sees;
`layouts.groups.<group>` overrides it for a MaliksPerms primary group. Each
entry is either a MiniMessage string or a list of strings that rotate:

```yaml
layouts:
  default:
    - '<gray>Online: <white>%players%<gray>/<white>%max_players%'
    -
      - '<aqua>Visit <white>play.example.org</white>'
      - '<gradient>Join our Discord!</gradient>'
  groups:
    vip:
      - '<gold>★ VIP ★'
```

Layouts longer than fifteen lines are truncated (the client cannot show more)
and the console warns once at load.

## Placeholders

| Placeholder | Source |
| --- | --- |
| `%players%` / `%max_players%` | online and max player count |
| `%ping%` | the viewer's ping in milliseconds |
| `%world%` | the viewer's world name |
| `%tps%` | server TPS, rounded |
| `%time%` / `%date%` | world time (`HH:mm`) and server date |
| `%group%` | MaliksPerms primary group, `default` without it |
| `%balance%` | Vault economy (e.g. MaliksEco), `-` without one |
| `%maliksstats_<counter>[_<period>]%` | MaliksStats counter; period `all` (default), `day`, `week` or `month` |

Duration counters (`*-seconds`) render as `1h 05m`. Placeholder values are
substituted **before** MiniMessage parsing, so a fetched value can never
inject markup.

## Commands

| Command | Description |
| --- | --- |
| `/scoreboard` / `/scoreboard toggle` | Hide or show the sidebar |
| `/scoreboard slots` | Print the active layout, line count and refresh rate |
| `/scoreboard reload` | Reload config and messages (`maliks.scoreboard.admin`) |

`/sb` and `/side` are aliases.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.scoreboard.use` | true | See the sidebar and toggle it |
| `maliks.scoreboard.admin` | op | `/scoreboard reload` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Render sidebars at all |
| `title` | gradient `Maliks Server` | Sidebar title, MiniMessage |
| `refresh-ticks` | `40` | Ticks between refreshes (clamped 10–600) |
| `layouts.default` | empty | Default line list |
| `layouts.groups.<group>` | none | Per-primary-group line list |

## Notes and limitations

- Config-only: no database, nothing to migrate.
- Values arrive asynchronously: a freshly joined player may see `-` for
  `%balance%` or `%maliksstats_*%` for one refresh cycle.
- The toggle is session-wide, not persisted: the sidebar is visible again at
  the next login.
- Third-party plugins that write sidebars to the shared main board are not
  visible on personal boards.

## Troubleshooting

- **No sidebar at all** — `enabled` is false in the config, or a plugin
  joined later replaced the player's board; `/scoreboard toggle` re-checks.
- **A value stays `-`** — its provider is missing: `%balance%` needs a Vault
  economy, `%maliksstats_*%` needs MaliksStats; counters that never incremented
  show `0` once MaliksStats is present.
- **Tab prefixes disappeared forever** — MaliksTab is absent or crashed; the
  board switch itself only moves the teams, Tab recreates them.
