# MaliksChat

```yaml
name: MaliksChat
slug: maliks-chat
summary: Chat channels, per-group formats, local radius chat and @mentions, 31 locales.
categories: [general, utility]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Channels without replacing chat.** MaliksChat adds global, local and staff
channels with per-group formats and @mention pings by rewriting Minecraft's own
chat event instead of cancelling it. Your moderation filter still runs first,
your Discord relay still sees exactly one final line per message, and players
cannot inject colors or tags.

## Why MaliksChat?

- **Plays well with others.** The vanilla event survives: filter → channel →
  relay in that order, so other chat-aware plugins keep working instead of
  fighting over a cancelled event.
- **Safe by construction.** Player names and message text are always inserted
  as plain text. Only server-side configuration (formats, group prefixes) can
  carry MiniMessage tags.
- **Groups, not guesswork.** Formats follow the player's primary group from
  MaliksPerms, with its prefix and suffix rendered as real styled tags.

## Features

- **Channels** — permission-gated ids, unlimited or radius-limited delivery,
  per-channel formats and per-group overrides.
- **@mentions** — exact-name pings with a configurable sound; no pings for
  offline players or for the sender.
- **Persistence** — your last channel is remembered across restarts and
  restored asynchronously at login.
- **Roles out of the box** — `global` (everyone), `local` (64 blocks),
  `staff` (op), all editable in one config file.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | MaliksPerms (prefixes, suffixes, group formats) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksChat.jar` into `plugins/`.
3. Talk normally, then `/chat list` and `/chat staff`.

## Commands

| Command | Description |
| --- | --- |
| `/chat <channel>` | Join a channel (needs its permission) |
| `/chat list` | List channels and your join state |
| `/chat reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.chat.use` | true | Talk and switch channels |
| `maliks.chat.channel.<name>` | per channel | Talk and listen in one channel |
| `maliks.chat.admin` | op | `/chat reload` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `default-channel` | `global` | Fallback channel |
| `channels.<id>.format` | `<white><player></white>: <message>` | Line format |
| `channels.<id>.radius` | `0` | Delivery radius in blocks (`0` unlimited) |
| `channels.<id>.group-formats.<group>` | none | Per-group format override |
| `mentions.sound` | `entity.experience_orb.pickup` | Mention ping sound |

## Notes and limitations

- Per server only: cross-server chat is not part of this module.
- Chat filtering is intentionally left to MaliksModeration; this module
  decides who sees a line and how it looks.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksChat/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/chat.md](../modules/chat.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
