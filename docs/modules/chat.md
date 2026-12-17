# MaliksChat

Channels, per-group formats and mentions for the suite. MaliksChat does not
replace Minecraft's chat: it rewrites the vanilla `AsyncChatEvent` in place,
so the rest of the ecosystem keeps seeing exactly one chat event per message.

- Namespace: `maliks.chat` · Jar: `MaliksChat.jar`
- Depends on MaliksCore (storage, messages, scheduler). MaliksPerms is read
  when present; chat works without it.

## How delivery works

Paper fires `AsyncChatEvent` on a worker thread. MaliksChat listens at `HIGH`
priority, `ignoreCancelled = true`, and then:

1. resolves the sender's active channel and the format for its primary group;
2. replaces the viewer set with the players allowed to see that channel;
3. installs a `ChatRenderer` that renders the formatted line.

Nothing is cancelled. MaliksModeration's filter runs at `LOW`, before this, and
its `cancel` therefore still stops the message entirely. MaliksBridge's relay
runs at `MONITOR`, after this, and relays the message that players actually
read. Order is the whole design: filter → channel → relay.

## Channels

A channel is an id, a display name, a format and an optional radius. Ids are
lower-case, at most 16 characters, and the talk-and-listen permission is
always `maliks.chat.channel.<id>`:

| Channel | Radius | Default permission | Intent |
| --- | --- | --- | --- |
| `global` | unlimited | `true` | the ordinary server chat |
| `local` | 64 blocks | `true` | roleplay and nearby players |
| `staff` | unlimited | `op` | staff-only coordination |

Radius limits delivery to players in the sender's world within that many
blocks; the sender always sees their own line. A player whose channel
permission is revoked mid-session falls back to the default channel instead of
sending into silence.

Formats accept `<prefix>`, `<suffix>`, `<player>`, `<channel>` and `<message>`.
Prefix and suffix come from MaliksPerms and are resolved as trusted components,
so their MiniMessage tags work. The player name and the message body are always
inserted as plain text: a player cannot inject colors, tags or clicks.

## Commands

| Command | Description |
| --- | --- |
| `/chat <channel>` | Join a channel (needs its permission) |
| `/chat list` | List every channel and whether you can join |
| `/chat reload` | Reload config and messages (`maliks.chat.admin`) |

`/channel` is an alias. Your last channel is stored per player and restored on
join; if the stored channel no longer exists you start in the default one.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.chat.use` | true | Talk and switch channels |
| `maliks.chat.channel.<name>` | per channel | Talk and listen in one channel |
| `maliks.chat.admin` | op | `/chat reload` |

## Mentions

`@Name` pings a player whose name matches exactly, case-insensitively, with the
default `entity.experience_orb.pickup` sound. The sender is never pinged, a
token that is too short or too long to be a Minecraft name is ignored, and
mentions of offline players do nothing. Toggle with `mentions.enabled`, change
the cue with `mentions.sound` (a namespaced or vanilla key), `volume` and
`pitch`.

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `default-channel` | `global` | Channel used at join and as fallback |
| `channels.<id>.display` | the id | MiniMessage name shown in chat and listings |
| `channels.<id>.format` | `<white><player></white>: <message>` | Line format |
| `channels.<id>.group-formats.<group>` | none | Format override per primary group |
| `channels.<id>.radius` | `0` | Delivery radius in blocks (`0` unlimited) |
| `channels.<id>.default` | `false` | Mark this channel as the fallback |
| `mentions.enabled` | `true` | Enable mention sounds |
| `mentions.sound` | `entity.experience_orb.pickup` | Sound played to mentioned players |
| `mentions.volume` / `mentions.pitch` | `0.6` / `1.4` | Sound parameters |

Channel ids that are malformed, and channels whose section is missing, are
skipped at load time; a configuration that defines no usable channel still
delivers a single `global` channel.

## Notes and limitations

- No proxy awareness: chat is per server. Cross-server chat is a separate
  design decision tracked in the roadmap.
- Content filtering deliberately lives in MaliksModeration; this module only
  decides who sees a line and how it looks.
- Messages are rendered per line, so a placeholder added by PlaceholderAPI in
  a format resolves from whatever is cached at that moment.
- Channel state is one row per player in `chat_channels`; the join lookup is
  asynchronous and never blocks the login.

## Troubleshooting

- **Nobody sees your message** — your active channel has a radius and nobody
  is close, or your permission for that channel was revoked; `/chat list`
  shows the current channel.
- **Colors in your message** — they cannot happen: player input is plain text
  by design. Colors in prefixes and channel names come from configuration.
- **The mention sound is missing** — the sound key is unknown, which the
  console reports once at reload; mentions then stay silent.
