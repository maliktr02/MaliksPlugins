# MaliksOpt

Performance guardrails for MaliksPlugins: per-chunk entity caps, hopper throttling and tick
diagnostics that answer "why is the server slow?" without an external profiler.

**MaliksCore is required.** MaliksOpt uses the Core scheduler and message files. It does not use the
database, so there is no schema to migrate.

## Features

- Per-chunk caps for monsters, animals, water creatures, ambient creatures and dropped items.
- A combined cap per chunk, so a mix of groups cannot pile up either.
- `SpawnReason.CUSTOM` spawns are allowed by default, keeping mob plugins and quest systems working.
- Optional culling task that trims chunks left oversized by an earlier configuration, while never
  touching players, villagers, tamed animals, named entities, armour stands or passengers.
- Hopper throttle that cancels inventory moves happening too soon after the previous transfer
  through the same hopper, in both push and pull direction.
- `/opt status` with TPS, MSPT average/peak, spawns blocked, transfers delayed and per-world entity
  counts.
- `/opt chunks [world]` listing the ten chunks with the most entities.
- `OptService` API for other modules that want the same numbers.
- Bundled messages in all 31 locales, English (`en_us`) by default; players see their own client
  language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksOpt.jar` into `plugins/`.
2. Start the server. `plugins/MaliksOpt/config.yml` is created on first run.
3. Adjust the caps and the hopper interval, then run `/opt reload`.

MaliksOpt changes vanilla spawn behaviour only when a cap is reached. The default caps are generous
and only affect chunks that are already overloaded; the hopper interval defaults to the vanilla
8 ticks, so throttling is opt-in.

## Configuration

`plugins/MaliksOpt/config.yml`:

```yaml
config-version: 1

entity-limits:
  enabled: true
  monsters: 32
  animals: 24
  water: 16
  ambient: 8
  items: 200
  total: 256
  ignore-custom-spawns: true
  disabled-worlds: []
  cull:
    enabled: false
    interval-seconds: 60
    max-removals-per-cycle: 100

hopper-throttle:
  enabled: true
  interval-ticks: 8

monitor:
  sample-interval-ticks: 20
  window-samples: 15
```

| Key | Description |
| --- | --- |
| `entity-limits.enabled` | Master switch for every spawn cap. |
| `entity-limits.monsters` | Hostile mobs per chunk. `0` or a negative value disables the cap. |
| `entity-limits.animals` | Passive animals per chunk. |
| `entity-limits.water` | Water creatures per chunk. |
| `entity-limits.ambient` | Ambient creatures (bats) per chunk. |
| `entity-limits.items` | Dropped item entities per chunk. |
| `entity-limits.total` | Combined cap over all groups above. Entities in other groups (item frames, armour stands, boats, …) are not counted. |
| `entity-limits.ignore-custom-spawns` | Let spawns with `SpawnReason.CUSTOM` through, so plugins that intentionally spawn mobs keep working. |
| `entity-limits.disabled-worlds` | Worlds where the limits do not apply, matched case-insensitively. |
| `entity-limits.cull.enabled` | Periodically remove entities above the group caps. Off by default. |
| `entity-limits.cull.interval-seconds` | Seconds between cull passes. |
| `entity-limits.cull.max-removals-per-cycle` | Hard upper bound on removals per pass, keeping one tick short. |
| `hopper-throttle.enabled` | Master switch for the hopper cooldown. |
| `hopper-throttle.interval-ticks` | Minimum ticks between two transfers through one hopper. Vanilla is 8; raise it to slow hoppers down. |
| `monitor.sample-interval-ticks` | How often TPS and MSPT are sampled. |
| `monitor.window-samples` | Samples kept for the MSPT average and peak in `/opt status`. |

## Commands

| Command | Description |
| --- | --- |
| `/opt status` | TPS, MSPT, limit counters and per-world entity counts. |
| `/opt chunks [world]` | The ten loaded chunks with the most entities, in one world or across all worlds. |
| `/opt reload` | Reloads the configuration, limits, hopper throttle and messages. |

`/performance` is an alias for `/opt`. Counts are collected on the main thread when the command
runs, so `/opt status` on a very large server is a diagnostic action, not something to run every
second from a script.

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.opt.status` | op | `/opt status` and `/opt chunks`. |
| `maliks.opt.admin` | op | `/opt reload`. |

## How the limits work

The limiter listens to `CreatureSpawnEvent` and `ItemSpawnEvent`. At that point the chunk already
contains the new entity, so the limiter counts the chunk, excludes the entity itself, and cancels
the event when `group count + 1` or `total count + 1` would exceed the cap. No per-chunk bookkeeping
is stored, so the numbers cannot drift after a chunk unload, a plugin removal or a world edit.

The groups are derived from the Bukkit interfaces:

| Group | Source |
| --- | --- |
| Monster | `Enemy` and `Boss` entities, e.g. zombies, slimes, the ender dragon. |
| Animal | `Animals`, e.g. cows, wolves, horses. |
| Water | `WaterMob` that is not hostile, e.g. squid, dolphins. |
| Ambient | `Ambient`, e.g. bats. |
| Item | Dropped items (`EntityType.ITEM`). |
| Other | Everything else, including players, villagers, item frames, armour stands and boats. |

Because the groups come from the interfaces, new mobs added by a Minecraft update are classified
without a configuration change.

### Culling

Spawn limits only apply to new entities. If a world already contains oversized chunks, enable
`entity-limits.cull.enabled`. Every pass walks the loaded chunks, counts the groups, and removes the
difference between the group count and the group cap, up to `max-removals-per-cycle`.

The cull task never removes:

- players,
- villagers,
- tamed animals,
- entities with a custom name,
- armour stands,
- entities that are riding something.

Only the five group caps are culled; the combined `total` cap is a spawn guard. `Item` entities with
a custom name are protected by the same rule, which matches the behaviour of name-tagged drops.

On Folia the cull task is skipped, because walking every loaded chunk is not allowed from the global
region thread. The spawn limits and the hopper throttle are event-driven and stay active.

## How the hopper throttle works

`InventoryMoveItemEvent` fires for every inventory-to-inventory move in the same region. The
listener looks at the source inventory first and then the destination, and uses the first hopper it
finds:

- a hopper pushing into a chest has the hopper as its source,
- a hopper pulling from a chest has the hopper as its destination,
- hopper minecarts are tracked by entity UUID.

The move is cancelled when the hopper transferred an item less than `interval-ticks` ago. The item
stays in the source inventory and the hopper retries on its next vanilla cycle, so nothing is lost;
the transfer is delayed, not deleted.

The cooldown map is pruned when it grows beyond 4096 entries, dropping hoppers that have not moved
for several intervals, so breaking hoppers does not leak memory.

## Folia

Spawn limits and the hopper throttle are event-driven, so they work on Folia without changes. The
cull task and the per-chunk counts are skipped on Folia: `/opt status` still prints TPS, MSPT and the
counters, then explains that entity counts require Paper, and `/opt chunks` does the same. Run those
two diagnostics from a Paper server.

## Developer API

```java
OptService opt = api.services().find(OptService.class).orElse(null);
if (opt == null) {
    return; // MaliksOpt is not installed; skip the optional integration.
}

double[] tps = opt.tps();          // 1m, 5m, 15m
double mspt = opt.averageMspt();
long entities = opt.loadedEntities();
```

`OptService` also exposes `peakMspt()`, `blockedSpawns()`, `throttledHopperTransfers()`,
`trackedHoppers()`, `entityLimitsEnabled()`, `hopperThrottleEnabled()` and `loadedChunks()`.

`loadedEntities()` and `loadedChunks()` walk every loaded world and return `0` on Folia, where those
counts are unavailable. Call them from the main thread and cache the result if it is used in a
placeholder.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| Mobs stop spawning in a farm | The per-chunk cap is reached. Raise `entity-limits.monsters` or the relevant group, or add the world to `disabled-worlds`. |
| A mob plugin cannot spawn its boss | It uses `SpawnReason.CUSTOM` and `ignore-custom-spawns` is on; if it uses another reason, raise the cap for that group. |
| Hoppers feel slower than vanilla | `hopper-throttle.interval-ticks` is above 8. Lower it to 8 (or 0 to disable the throttle) and run `/opt reload`. |
| `/opt chunks` takes a moment | It walks every loaded chunk. Use `/opt chunks <world>` to limit the scan. |
| MSPT stays high while TPS is fine | TPS is a 1/5/15 minute average; a short spike shows in the MSPT peak first. Compare `averageMspt()` with `peakMspt()`. |
| "MaliksCore not found" | Install and enable MaliksCore first. |
