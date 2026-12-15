# MaliksModeration

```yaml
name: MaliksModeration
slug: maliks-moderation
summary: Bans, mutes, warnings, kicks and a configurable chat filter, with a complete punishment history you can still read months later.
categories: [management, social, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

Everything needed to keep a server civil, with a record of every decision.

## What it does

- **Punishments** — permanent and temporary bans, mutes and warnings, plus recorded kicks. Revoke by
  player name or by punishment id.
- **Ban enforcement before join** — bans are checked asynchronously during pre-login, so a banned
  player never reaches a world, a chunk or the entity list.
- **Chat filter** — blocked words with leet-speak and repeated-character normalisation, regular
  expressions, domain-aware link blocking with an allow-list, capital-letter detection and a spam
  limiter. Optional automatic mute when a player keeps tripping it.
- **History that answers questions** — `/history` and `/warnings` show type, actor, duration, date
  and status, so a staff decision is still explainable months later.
- **Staff notifications** — holders of `maliks.mod.notify` see punishments as they happen.
- **An API for other plugins** — `PunishmentService` plus `PunishmentAppliedEvent` and
  `PunishmentRevokedEvent`. This is what lets MaliksAC punish automatically instead of only alerting.
- **Mute cache** — primed on join, so a muted player cannot sneak a message in while the database is
  being read.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 |
| Required | MaliksCore |

## Installation

1. Install MaliksCore.
2. Drop `MaliksModeration.jar` into `plugins/`.
3. Restart and try `/warn <player> Testing`.

## Commands

| Command | Description |
| --- | --- |
| `/ban <player> [reason]` | Permanent ban |
| `/tempban <player> <duration> [reason]` | Temporary ban |
| `/unban <player\|id>` | Revoke a ban |
| `/mute <player> [reason]` | Mute |
| `/tempmute <player> <duration> [reason]` | Temporary mute |
| `/unmute <player\|id>` | Revoke a mute |
| `/kick <player> [reason]` | Kick |
| `/warn <player> [reason]` | Record a warning |
| `/warnings <player> [limit]` | List warnings |
| `/history <player> [limit]` | Full punishment history |
| `/mod reload` | Reload configuration and messages |

Durations accept `30m`, `1d12h`, `2w` and combinations of them.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.mod.ban` | op | Permanently ban players |
| `maliks.mod.tempban` | op | Temporarily ban players |
| `maliks.mod.unban` | op | Revoke bans |
| `maliks.mod.mute` | op | Mute players |
| `maliks.mod.tempmute` | op | Temporarily mute players |
| `maliks.mod.unmute` | op | Revoke mutes |
| `maliks.mod.kick` | op | Kick online players |
| `maliks.mod.warn` | op | Warn players |
| `maliks.mod.warnings` | op | View warnings |
| `maliks.mod.history` | op | View punishment history |
| `maliks.mod.notify` | op | Receive staff notifications |
| `maliks.mod.bypass` | op | Bypass the chat filter (mutes still apply) |
| `maliks.mod.admin` | op | Reload configuration |

## Configuration

```yaml
config-version: 1

server-name: 'server'

punishment:
  default-reason: 'No reason given'
  max-reason-length: 200
  kick-on-ban: true
  notify-staff: true

chat-filter:
  enabled: true
  blocked-words: []
  blocked-patterns: []
  block-links: true
  allowed-domains: [youtube.com, youtu.be, twitch.tv, github.com]

  caps:
    enabled: true
    min-length: 8
    max-percent: 70

  spam:
    enabled: true
    window-seconds: 5
    max-messages: 5
    # Automatically mute a spammer for this many seconds; 0 disables it.
    auto-mute-seconds: 0
```

`server-name` is stored with every punishment, so two servers that share one database can still tell
their records apart.

## Notes

- The chat filter is deliberately conservative. Tune `blocked-words` and `allowed-domains` for your
  community before enabling auto-mute.
- MaliksModeration does not format chat. If you install MaliksChat, that module owns the format and
  Moderation keeps the filter and the punishments.

## Localization

All 31 suite locales, English by default, per-player locales supported.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/moderation.md

## License

MIT.
