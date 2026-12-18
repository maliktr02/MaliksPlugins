# MaliksJobs

XP jobs for the suite, fed by MaliksStats instead of their own listeners.
Every block break, kill or fish is already a Stats counter increment; MaliksJobs
subscribes to that feed on the Core event bus and turns matching activity into
XP and Vault money for the player's selected job.

- Namespace: `maliks.jobs` · Jar: `MaliksJobs.jar`
- Depends on MaliksCore. MaliksStats feeds the activity (without it nothing
  earns), Vault/MaliksEco pays the money, MaliksPerms evaluates job gates and
  bonus nodes; all three are optional soft hooks.

## How XP flows

MaliksStats publishes every buffered increment as a `CounterIncrementedEvent`
(Core API). MaliksJobs listens on the Core event bus — it registers no block,
entity or fishing listeners of its own — and applies the selected job's source
table:

```
Stats increment  →  selected job  →  matching source pattern  →  XP + money
                  (jobs-xp.* events are ignored: they are this module's own
                   mirrored leaderboard counters, not player activity)
```

Progress is in-memory hot state; a timer flushes dirty rows to the database
every `flush-seconds`, and quitting flushes that player immediately. Money is
summed per player and paid once per flush through Vault, never per action.

## Jobs and sources

Jobs live in `config.yml`. A source binds a counter pattern — an exact Stats
counter id or one trailing wildcard — to XP and money per increment; exact ids
beat wildcards:

```yaml
jobs:
  miner:
    display: '<aqua>Miner</aqua>'
    icon: DIAMOND_PICKAXE
    level-up-money: 100.0
    pay-multiplier-per-level: 0.02
    sources:
      - counter: 'block.*'
        xp: 2
        money: 0.5
      - counter: 'block.DIAMOND_ORE'
        xp: 20
        money: 5.0
    bonus-permissions:
      10:
        - 'essentials.heal'
```

The XP curve is linear — level N to N+1 costs `base-xp + growth-xp * N`,
overridable per job — and `max-level` caps progress (XP stops accumulating at
the cap). `permission` locks a job behind a permission node.

## Level-ups and bonus permissions

A level-up pays `level-up-money` through the Core **claim ledger** with key
`jobs:<job>:level:<n>`, so a restart, a double event or a second server can
never pay the same level twice. Money is silent-safe: no Vault provider, no
payout, no crash.

`bonus-permissions.<level>` nodes are attached to the player with plain Bukkit
attachments whenever their level passes the threshold, and removed when they
leave the job. MaliksPerms' permissible treats attachment-granted nodes as
normal grants, so these bonuses work whether or not MaliksPerms is installed.

## Leaderboards

Earned XP is mirrored into the Stats counter `jobs-xp.<job>`, so
`/jobs top <job>` is a plain Stats leaderboard query and the totals survive
restarts through Stats' own storage. The mirror prefix is configurable and the
event consumer ignores it, which prevents any feedback loop.

## Commands

| Command | Description |
| --- | --- |
| `/jobs` / `/jobs browse` | Chest menu of all jobs |
| `/jobs info [job]` | Detail menu with progress and the join button |
| `/jobs select <job>` | Join a job (permission-gated jobs included) |
| `/jobs leave` | Leave the current job |
| `/jobs top <job> [limit]` | XP leaderboard for a job |
| `/jobs cheat <player> <job> <xp>` | Set XP and recompute the level (`maliks.jobs.admin`) |
| `/jobs reload` | Reload config and messages (`maliks.jobs.admin`) |

`/job` and `/j` are aliases.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.jobs.use` | true | Browse, select and level jobs |
| `maliks.jobs.top` | true | View job leaderboards |
| `maliks.jobs.admin` | op | `/jobs cheat` and `/jobs reload` |

Jobs may declare their own gate via `permission:` (checked on selection).

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `flush-seconds` | `30` | XP flush interval (clamped 5–600) |
| `mirror-prefix` | `jobs-xp.` | Counter prefix for leaderboard mirroring |
| `default-curve.base-xp` | `100` | XP from level 0 to 1 |
| `default-curve.growth-xp` | `50` | Extra XP per level step |
| `default-curve.max-level` | `50` | Level cap |
| `jobs.<id>.*` | — | Display, icon, permission, curve overrides, sources, rewards |

## Notes and limitations

- Only the **selected** job earns; one job per player, stored in
  `jobs_selection` and restored on join.
- Up to 20 dirty flush windows' money can be lost in a hard crash (the last
  flush wins); XP rows themselves flush on the same timer.
- Counter patterns match Stats counter ids (`block.STONE`, `kill.ZOMBIE`,
  `fish.SALMON`, `craft.*` …); see `/stats list` for what exists.
- Cheat writes mark the row dirty like normal XP; the next flush persists them.

## Troubleshooting

- **No XP anywhere** — MaliksStats is missing, or the player has no selected
  job (`/jobs browse` first).
- **Money never arrives** — no Vault economy provider is registered; XP still
  accrues.
- **A job pays nothing for an activity** — its pattern does not match the
  counter id Stats actually uses; check with `/stats <player> top`.
- **Bonus node not applied** — the level threshold is not reached, or another
  plugin replaced the player's permissions at check time.
