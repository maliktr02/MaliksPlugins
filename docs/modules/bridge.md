# MaliksBridge

Discord feeds for the suite without ever holding a bot token. DiscordSRV owns
the Discord connection, the channel mapping and account linking; MaliksBridge
only formats lines and hands them to a DiscordSRV channel. Without DiscordSRV
installed every feed stays silently idle, so the jar is safe to keep in the
default set.

- Namespace: `maliks.bridge` · Jar: `MaliksBridge.jar`
- Depends on MaliksCore (event bus, messages). Soft-depends on DiscordSRV and
  MaliksModeration. No database of its own.

## How it works

- **Punishment feeds** subscribe to the Core event bus
  (`PunishmentAppliedEvent` / `PunishmentRevokedEvent`). Anything that
  publishes those events — MaliksModeration today, future modules tomorrow —
  lands in Discord; the module never links MaliksModeration's classes.
- **Chat relay** listens to Paper's `AsyncChatEvent`, flattens the Adventure
  component to plain text and sends the configured format. DiscordSRV already
  bridges chat by default, so this relay is **off by default** and only meant
  for setups where DiscordSRV's own bridge is disabled — enabling both
  duplicates every message.
- **Delivery** goes through DiscordSRV's public API and its bundled (relocated)
  JDA: `getMainTextChannel()` or one of the optional channels, `canTalk()` and
  a queued `sendMessage`. Bus events already arrive off the main thread, so
  sends never block the tick loop, and delivery failures are logged, never
  thrown.
- **Classloading safety**: the single class that touches DiscordSRV types is
  only constructed while DiscordSRV is installed and enabled; otherwise a
  no-op sink answers every call and the DiscordSRV classes are never loaded.

## Commands

All subcommands require `maliks.bridge.admin`.

| Command | Description |
| --- | --- |
| `/bridge status` | DiscordSRV presence, Discord readiness, channel and feed toggles |
| `/bridge test [text]` | Send a test line to the configured channel |
| `/bridge reload` | Reload config and messages, re-pick the forwarder |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.bridge.admin` | op | Access to `/bridge` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `discord.punishments` | `true` | Forward punishments applied and revoked |
| `discord.chat` | `false` | Relay in-game chat (only if DiscordSRV's own chat bridge is off) |
| `discord.channel` | `''` | DiscordSRV channel name; empty means the main channel |
| `formats.punishment-applied` | discord markdown | `{actor} {verb} {target} {reason} {duration} {type}` |
| `formats.punishment-revoked` | discord markdown | `{actor} {target} {reason} {type}` |
| `formats.chat` | discord markdown | `{player} {message}` |

Discord formats are plain text with `{placeholder}` substitution — Discord
renders the markdown (`**bold**`, `:gavel:` emoji shortcodes) directly; they
are deliberately not MiniMessage.

## Notes and limitations

- The punishment feed follows the Core bus, not MaliksModeration directly; a
  server publishing the same events from another plugin gets the same feed.
- Revoked punishment names are resolved from the online list or the server
  profile cache; a never-seen uuid shows as `#<short-id>`.
- Duration wording is compact English (`permanent`, `3d 4h`, `45m`) because it
  is written to Discord, not to players.
- This module never contacts Discord on its own: no token, no websocket, no
  rate-limit bookkeeping — all of that is DiscordSRV's job.

## Troubleshooting

- **`/bridge status` says Discord: no** — DiscordSRV is missing, disabled or
  still starting; its token is invalid; or the configured channel name does
  not match any DiscordSRV channel (fix the name or leave it empty).
- **Messages doubled** — DiscordSRV's own chat bridge is on while
  `discord.chat` is also enabled; turn one of them off.
- **No punishment lines** — nothing publishes the Core punishment events on
  this server (MaliksModeration missing) or `discord.punishments` is off;
  `/bridge test` isolates the delivery path itself.
