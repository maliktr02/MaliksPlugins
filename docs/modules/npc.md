# MaliksNpc

Static NPCs built only from public Bukkit and Paper APIs: each NPC is an
armour stand wearing a player head, so there are no fake players, no packets
and no NMS. Clicks can run commands or show messages, which makes NPCs the
menu entry points for the rest of the suite — `/shop`, `/rewards` and `/kits`
are plain commands from this module's point of view.

- Namespace: `maliks.npc` · Jar: `MaliksNpc.jar`
- Depends on MaliksCore (storage, messages, audit contract). No other module
  is required or coupled.

## Why armour stands?

The suite never sends player-info packets. Fake-player NPC modules collide
with anti-cheats (spoofed players look like packets exploits) and break when
Minecraft changes the protocol. An armour stand with a `SkullMeta` head is
vanilla mechanism every client renders, stays compatible from 1.21 to 26.x and
keeps MaliksAC free of false positives. The trade-off is honest: NPCs are
statues — they do not walk, emote or turn to face you.

## How it works

- Definitions live in `npc_npcs` (id, name, skin, action, position); the
  entities themselves are `persistent(false)` so the world file never keeps a
  copy — the database is the single source of truth.
- A guard task every 30 seconds and world-load events re-summon stands that
  went missing (chunk quirks, aggressive cleanup plugins).
- Stands are invulnerable, collide with nothing, cannot be equipped or damaged
  and are never culled for distance.
- The name shows as a floating hologram (MiniMessage) unless disabled.
- The skin is the player head of a Mojang account (`/npc skin <id> <player>`),
  served through Paper's profile API; unknown names simply show the default
  head.

## Click actions

| Action | Data | Effect |
| --- | --- | --- |
| `none` | — | The NPC is decoration only |
| `player` | command, without slash | Runs as the clicking player; `<player>` and `<uuid>` are substituted |
| `console` | command, without slash | Runs from the console; `<player>` and `<uuid>` are substituted |
| `message` | MiniMessage text | Sent to the clicking player |

Menu entry points are the `player` action: `/npc action mayor player shop
blocks` makes the NPC open the shop's category menu because `/shop blocks` is
a command. Click side and a per-player, per-NPC cooldown are configurable.

## Commands

All subcommands require `maliks.npc.admin`; creating and moving need a player
sender (position comes from you).

| Command | Description |
| --- | --- |
| `/npc create <id>` | Summon an NPC at your position and store it |
| `/npc remove <id>` | Remove the NPC and its stored row |
| `/npc move <id>` | Move an existing NPC to your position |
| `/npc setname <id> <name...>` | Set the MiniMessage hologram name |
| `/npc skin <id> [player]` | Set the head skin; omit or `none` to clear |
| `/npc action <id> <none\|player\|console\|message> [data...]` | Set the click action |
| `/npc list` | List every NPC with world and action |
| `/npc reload` | Reload config and messages, respawn every stand |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.npc.use` | true | Trigger NPCs |
| `maliks.npc.admin` | op | Access to `/npc` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `interaction.trigger` | `any` | Which click triggers an NPC: `any`, `left` or `right` |
| `interaction.cooldown-seconds` | `1` | Per-player, per-NPC trigger cooldown (`0` off) |
| `npc.hologram` | `true` | Show the name above the NPC |
| `npc.arms` | `true` | Give the armour stand visible arms |

NPC ids are lower-case (`a-z`, `0-9`, `_`, `-`, up to 32 characters).

## Notes and limitations

- Admin create/remove actions are recorded as `npc-create`/`npc-remove` audit
  events through the Core `AuditService` contract; MaliksAudit captures them
  when installed.
- NPCs stand at a fixed yaw; they never rotate toward the viewer.
- The head skin resolves through the profile cache; skins of players who never
  joined this server may take a moment or show the default head until Mojang
  data arrives.
- `maliks.npc.use` gates triggering; protection (no damage, no equipping, no
  pushing) applies to every NPC regardless of permission.

## Troubleshooting

- **The NPC is not where you stored it** — the stored world is not loaded
  (you see the `npc.world-missing` console note); load the world or `/npc move`
  it after joining there.
- **Clicks do nothing** — the action is `none`, the data is blank, or the
  trigger side is `left`/`right` while you click the other way; the cooldown
  silently drops rapid re-clicks.
- **A stand vanished after a restart** — give it up to 30 seconds; the guard
  task re-summons missing entities. If it never returns, its world is missing.
