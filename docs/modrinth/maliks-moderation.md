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

**Everything needed to keep a server civil, with a record of every decision.** Permanent and
temporary punishments, a conservative chat filter, pre-login ban enforcement and a searchable
history.

## Why MaliksModeration?

- **Every action is recorded.** Type, target, actor, reason, duration, timestamp and revocation
  state live in one table, so a staff decision is still explainable months later.
- **Bans stop players before the world loads.** Bans are checked asynchronously during pre-login.
- **A chat filter you can tune.** Blocked words normalise leet-speak and repeated characters,
  regex patterns are supported, links are domain-checked against an allow-list, and caps/spam
  limits sit on top.
- **Other plugins can punish through it.** `PunishmentService` plus applied/revoked events power
  MaliksAC's optional automatic punishments.

## Features

- **Punishments** — permanent and temporary bans, mutes and warnings, plus recorded kicks. Revoke
  by player name or by punishment id.
- **Ban enforcement before join** — a banned player never reaches a world, a chunk or the entity
  list.
- **Chat filter** — blocked words (case-insensitive, leet-speak and repeated-character aware),
  regular expressions, domain-aware link blocking with an allow-list, capital-letter detection and a
  spam limiter. Optional automatic mute when a player keeps tripping it.
- **History that answers questions** — `/history` and `/warnings` show type, actor, duration, date
  and status.
- **Staff notifications** — holders of `maliks.mod.notify` see punishments as they happen.
- **Mute cache** — primed on join so a muted player cannot sneak a message in while the database is
  being read.
- **Event-based API** — `PunishmentService`, `PunishmentAppliedEvent` and `PunishmentRevokedEvent`
  for other plugins and modules.
- **Shared-database ready** — every punishment stores `server-name`, so multiple servers can tell
  their records apart.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksModeration.jar` into `plugins/`.
3. Restart and try `/warn <player> Testing`.
4. Review `plugins/MaliksModeration/config.yml` and add your `blocked-words` / `allowed-domains`.

## Commands

| Command | Description |
| --- | --- |
| `/ban <player> [reason]` | Permanent ban |
| `/tempban <player> <duration> [reason]` | Temporary ban |
| `/unban <player\|id>` | Revoke a ban by name or punishment id |
| `/mute <player> [reason]` | Mute |
| `/tempmute <player> <duration> [reason]` | Temporary mute |
| `/unmute <player\|id>` | Revoke a mute by name or id |
| `/kick <player> [reason]` | Kick an online player |
| `/warn <player> [reason]` | Record a warning |
| `/warnings <player> [limit]` | List warnings |
| `/history <player> [limit]` | Full punishment history |
| `/mod reload` | Reload configuration and messages |

Durations accept `30m`, `1d12h`, `2w` and combinations of them (`s`, `m`, `h`, `d`, `w`).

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

`plugins/MaliksModeration/config.yml`:

```yaml
config-version: 1

# Stored with every punishment so a shared database can tell servers apart.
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
  allowed-domains:
    - youtube.com
    - youtu.be
    - twitch.tv
    - github.com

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

| Key | Description |
| --- | --- |
| `server-name` | Label stored with each punishment; use a distinct value per server sharing one database. |
| `punishment.default-reason` | Used when staff omit a reason. |
| `punishment.max-reason-length` | Longer reasons are truncated. |
| `punishment.kick-on-ban` | Kick an online player immediately after banning. |
| `punishment.notify-staff` | Notify `maliks.mod.notify` holders about punishments. |
| `chat-filter.blocked-words` | Literal words matched case-insensitively with simple leet-speak and repeated-character handling. |
| `chat-filter.blocked-patterns` | Case-insensitive regex patterns matched against the raw message. Invalid patterns are logged and skipped. |
| `chat-filter.block-links` / `allowed-domains` | Reject URLs unless their domain is allow-listed. |
| `caps.*` / `spam.*` | Capital-letter and message-rate limits; `auto-mute-seconds: 0` disables automatic mute. |

## API for other plugins

Resolve `dev.maliks.api.moderation.PunishmentService` from Core's service registry to create,
revoke, query and expire punishments. `PunishmentAppliedEvent` and `PunishmentRevokedEvent` are
published on Core's event bus. MaliksAC uses this service for optional auto-punish.

## Notes

- The chat filter is deliberately conservative. Tune `blocked-words` and `allowed-domains` for your
  community before enabling auto-mute.
- Muted players cannot chat; `maliks.mod.bypass` skips the filter but never bypasses an active mute.
- MaliksModeration does **not** format chat. Pair it with a chat formatter of your choice.
- Punishment data is stored in the MaliksCore database (`moderation_punishments` and related
  tables) with per-dialect migrations for SQLite, MySQL/MariaDB and PostgreSQL.

## Localization

All 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`,
`pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`,
`sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`,
`hr_hr`, `he_il`. Override files in `plugins/MaliksModeration/messages/`; players see their own
client language when `messages.player-locale` is enabled.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| A banned player can still join | Confirm MaliksCore and MaliksModeration are enabled and the ban row exists in `/history <player>`. |
| A tempban/tempmute duration is rejected | Use `<number><unit>` with `s`, `m`, `h`, `d` or `w`; combine units like `1d12h`. |
| Chat filter blocks too much | Raise thresholds or narrow `blocked-patterns`; check the console for invalid regex warnings. |
| Unban/unmute cannot find the player | Use the punishment id printed by `/history <player>`, or the player's cached name. |

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/moderation.md
- Roadmap: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/roadmap.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
