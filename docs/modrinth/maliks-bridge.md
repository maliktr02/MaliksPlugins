# MaliksBridge

```yaml
name: MaliksBridge
slug: maliks-bridge
summary: DiscordSRV-soft punishment and chat feeds for MaliksPlugins; no bot token of its own.
categories: [gameplay, management, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
  - discordsrv (optional)
```

---

**Discord feeds without a second bot.** MaliksBridge never talks to Discord
itself: DiscordSRV owns the bot connection, the channels and the account
links. The module subscribes to the MaliksPlugins event bus — punishments
applied and revoked — and optionally to chat, then hands Discord-formatted
lines to a DiscordSRV channel. Without DiscordSRV it is perfectly silent.

## Why MaliksBridge?

- **One token, one bridge.** Running your own Discord bot alongside DiscordSRV
  means duplicate messages, duplicated rate limits and two things to secure.
  This module reuses the connection you already trust.
- **Every punishment, in one channel.** The feed listens on the suite's event
  bus, so bans, mutes, warnings and revocations — from MaliksModeration or
  anything else that publishes those events — land in your staff channel with
  actor, reason and duration.
- **Harmless when absent.** No DiscordSRV, no linking, no delivery errors: a
  no-op sink answers every call and the DiscordSRV classes are never loaded,
  so the jar is safe in the default set.

## Features

- **Punishment feeds** — applied and revoked punishments with actor, target,
  reason and duration wording (`permanent`, `3d 4h`, `45m`).
- **Optional chat relay** — plain-text chat lines for setups where DiscordSRV's
  own chat bridge is off (off by default; enabling both doubles messages).
- **Channel selection** — DiscordSRV's main channel or any of its optional
  channels by name.
- **Discord-native formats** — markdown and `:emoji:` shortcodes, substituted
  with simple `{placeholder}` tokens.
- **Admin command** — `/bridge status`, `/bridge test [text]`,
  `/bridge reload`.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | DiscordSRV 1.28+ (the bot side); MaliksModeration (publishes the punishment events) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core) and configure [DiscordSRV](https://modrinth.com/plugin/discordsrv).
2. Drop `MaliksBridge.jar` into `plugins/`.
3. Check the wiring with `/bridge status` and prove delivery with `/bridge test`.

## Commands

| Command | Description |
| --- | --- |
| `/bridge status` | DiscordSRV presence, Discord readiness, channel and toggles (admin) |
| `/bridge test [text]` | Send a test line to the configured channel (admin) |
| `/bridge reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.bridge.admin` | op | Access to `/bridge` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `discord.punishments` | `true` | Forward punishments applied and revoked |
| `discord.chat` | `false` | Relay in-game chat (only if DiscordSRV's own bridge is off) |
| `discord.channel` | `''` | DiscordSRV channel name; empty means the main channel |
| `formats.punishment-applied` | markdown | Placeholders: `{actor} {verb} {target} {reason} {duration} {type}` |
| `formats.punishment-revoked` | markdown | Placeholders: `{actor} {target} {reason} {type}` |
| `formats.chat` | markdown | Placeholders: `{player} {message}` |

## Notes and limitations

- The module never holds a bot token or opens a Discord connection; DiscordSRV
  must be configured first.
- Duration wording is deliberately English — it is written to Discord, not to
  players.
- Chat relay off by default to avoid duplicates with DiscordSRV's own bridge.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksBridge/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/bridge.md](../modules/bridge.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
