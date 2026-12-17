# MaliksPlugins

A modular, high-performance plugin suite for modern Paper servers, designed from the ground up
instead of being bolted onto a legacy all-in-one plugin.

Every module owns a single problem domain, shares the same code quality bar, configuration
dialect and permission scheme, and can be installed **only when you actually need it**.

<p>
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white">
  <img alt="Paper 1.21.8+" src="https://img.shields.io/badge/Paper-1.21.8%20%E2%86%92%2026.3-1f8ceb">
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-green">
  <a href="https://github.com/maliktr02/MaliksPlugins/actions/workflows/build.yml"><img alt="Build" src="https://github.com/maliktr02/MaliksPlugins/actions/workflows/build.yml/badge.svg"></a>
  <a href="https://github.com/maliktr02/MaliksPlugins/actions/workflows/integration.yml"><img alt="Integration" src="https://github.com/maliktr02/MaliksPlugins/actions/workflows/integration.yml/badge.svg"></a>
  <a href="https://scorecard.dev/viewer/?uri=github.com/maliktr02/MaliksPlugins"><img alt="OpenSSF Scorecard" src="https://api.securityscorecards.dev/projects/github.com/maliktr02/MaliksPlugins/badge"></a>
</p>

## Modules

| Module | Responsibility | Status |
| --- | --- | --- |
| [MaliksCore](docs/modules/core.md) | Storage, schema migrations, messages, event bus, scheduler, service registry, claim ledger, menus, permissions API, `/maliks` command | ✅ v1.0 |
| [MaliksEco](docs/modules/eco.md) | Auditable player economy with Vault and PlaceholderAPI integration | ✅ v1.0 |
| [MaliksRewards](docs/modules/rewards.md) | Daily streaks, condition rewards, quest objectives, `/redeem` codes and rewards menu | 🚧 1.2.0 wave |
| [MaliksPerms](docs/modules/perms.md) | Standalone permissions: groups, inheritance, contexts, tracks, Vault, PlaceholderAPI, LuckPerms import | 🚧 1.2.0 wave |
| [MaliksTeleport](docs/modules/teleport.md) | Homes, warps, TPA, spawn, safe random teleport with warmups, cooldowns and chest menus | 🚧 1.2.0 wave |
| [MaliksKits](docs/modules/kits.md) | Configurable kits with shared cooldowns, permission tiers, one-time rewards and a preview menu | 🚧 1.2.0 wave |
| [MaliksAudit](docs/modules/audit.md) | Block, chat, command, container and session history with `/audit` queries and retention purge | 🚧 1.2.0 wave |
| [MaliksTab](docs/modules/tab.md) | Animated tab header/footer and group prefixes/suffixes via scoreboard teams, public APIs only | 🚧 1.2.0 wave |
| [MaliksShop](docs/modules/shop.md) | Menu-driven buy/sell with dynamic market prices and per-player purchase limits | 🚧 1.2.0 wave |
| [MaliksNpc](docs/modules/npc.md) | Armour-stand NPCs with player-head skins and click actions, public APIs only | 🚧 1.2.0 wave |
| [MaliksBridge](docs/modules/bridge.md) | DiscordSRV-soft punishment and chat feeds; no bot token of its own | 🚧 1.2.0 wave |
| [MaliksModeration](docs/modules/moderation.md) | Punishments, chat filter, player history, punishment API for the anti-cheat | ✅ v1.1 |
| [MaliksOpt](docs/modules/opt.md) | Per-chunk entity caps, hopper throttling, TPS/MSPT diagnostics | ✅ v1.1 |
| [MaliksAC](docs/modules/ac.md) | Reach, attack-rate, killaura and speed checks with optional auto-punish | ✅ v1.1 |

To run a module you only need **MaliksCore** plus that module's jar. Modules never depend on each
other at compile time; optional integrations are discovered at runtime through the
`MaliksServices` registry, so a missing module degrades gracefully instead of breaking startup.

## What each module gives you

### MaliksCore — the foundation

- Asynchronous storage on SQLite, MySQL/MariaDB or PostgreSQL with a versioned migration runner.
- MiniMessage message service with 31 bundled locales, per-player client locales and per-module
  overrides in `plugins/<Module>/messages/`.
- Paper/Folia scheduler abstraction, type-safe async event bus, service registry.
- Shared services used by other modules: the idempotent claim ledger (`ClaimService`), chest menu
  builder (`MenuService`), objective tracker API (`ObjectiveTracker`) and the read-only permissions
  API (`PermsService`).
- `/maliks` (alias `/mlks`) with `version`, `modules`, `doctor` and `reload`.

### MaliksRewards — rewards that cannot be paid twice

- Daily login rewards with streaks, reset hour, time zone and stacking streak tiers.
- Condition-based rewards gated by permission, playtime or minimum balance, on `once`, `daily`,
  `weekly` or `monthly` periods, triggered on join or claimed manually.
- Quest objectives (`break.<material>`, `kill.<entity>`, `craft.<material>`, `vote` through
  NuVotifier, or custom keys through the API) with optional auto-claim.
- `/redeem <code>` codes with per-player use, global usage limits, expiry and permission.
- `/rewards` chest menu, `RewardsService` API and `%maliks_rewards_*%` placeholders.
- Every claim is a row in the Core claim ledger keyed by `(player, reward key, period key)`, so a
  double click, reconnect or second server cannot grant twice.

### MaliksPerms — standalone permissions

- Groups with weight, prefix, suffix and cycle-safe inheritance; explicit allow/deny nodes with
  `*`, `foo.*` and `foo*` wildcards, `world`/`server` contexts and node expiry.
- Exact nodes beat wildcards and explicit denies win ties; user nodes are evaluated before groups
  and inherited parents.
- Tracks (`/perms user promote|demote`) walking players through an ordered group list.
- Bukkit enforcement through a custom `Permissible` injected on join, with configurable fallback
  for unmapped permissions (`bukkit`, `true`, `false`) and optional operator bypass.
- Vault permission provider and PlaceholderAPI expansion (`%maliks_perms_*%`).
- Multi-server sync through a shared `perms_version` row with a configurable poll interval.
- `/perms import luckperms` reads groups, users, nodes and inheritance from LuckPerms using
  reflection; MaliksPerms has no compile dependency on LuckPerms and is not built on top of it.

### MaliksTeleport — teleports that stay in sync

- Homes with per-player limits, permission tiers and unlimited bypass, plus a `/homes` chest menu.
- Warps with optional per-warp permissions and a filtered `/warps` menu.
- `/tpa`, `/tpahere`, `/tpaccept` and `/tpdeny` with expiry and an outgoing request limit.
- Per-world spawns with primary-world fallback and safe random teleport via `/rtp`.
- Warmup, cooldown, move tolerance and damage cancellation, all configurable, with
  `maliks.teleport.bypass` for staff.
- Homes, warps and spawns live in Core's shared database so multiple servers see the same
  locations; `TeleportService` exposes them through the service registry.

### MaliksKits — kits without double claims

- Kits defined under `kits.<id>` with MiniMessage names, menu icons, items (including names, lore
  and enchantments), console commands and claim messages.
- Repeating cooldowns stored in Core's shared database and updated transactionally, so double
  clicks and multiple servers enforce the same timer.
- Permission tiers under `cooldowns.tiers` mapped to `maliks.kits.cooldown.<suffix>`, plus
  `maliks.kits.cooldown.bypass` for staff.
- One-time kits recorded in Core's claim ledger, with `/kitadmin reset <player> [kit]` to revoke
  them.
- `/kit [name]` listing and claims, a clickable `/kits` preview menu built on Core's
  `MenuService`, and the `KitService` API.

### MaliksAudit — know what happened, when and by whom

- Records block changes, chat, commands, container opens, deaths, joins/leaves, teleports,
  game-mode changes, punishments and balance changes; each type has its own config toggle.
- Block history lives in a position-indexed table, so `/audit block <x> <y> <z>` stays fast even
  on busy servers; everything else goes to `/audit <player> [type] [limit]`.
- Recording is fully asynchronous: a bounded queue plus batched transactional flushes, with the
  oldest records dropped (and warned about) only if the database falls behind.
- Retention purge by `retention-days` and `/auditadmin purge [days]`; other modules log through
  Core's `AuditService` contract without depending on this jar.

### MaliksTab — a tab list without protocol hacks

- Animated, per-viewer header/footer sent with Paper's player-list API: MiniMessage frames with
  `%players%`, `%max_players%`, `%ping%`, `%world%` and `%tps%` placeholders.
- Group prefixes and suffixes applied with scoreboard teams — no packets, no NMS — so sidebar
  plugins keep their scoreboards and Minecraft updates can't break the module.
- Groups follow the player's MaliksPerms primary group when installed and otherwise any
  `maliks.tab.group.<id>` node; same-group players are listed as one block.
- `/tab reload` refreshes config, messages and every open tab; teams are cleaned up on quit and
  on disable.

### MaliksShop — a market you can watch move

- Chest-menu shop on Core's `MenuService`: categories, per-item menus, buy one or shift-buy
  sixteen, and a sell menu that only lists what is actually in your inventory.
- Dynamic pricing moves each price with the net traded amount within configured multiplier
  clamps and pulls back toward the base price on a decay timer; per-item `dynamic-step: 0`
  keeps it static.
- Per-player purchase limits per daily, hourly or never-resetting period, counters cached in
  memory and persisted to `shop_purchases`; `/shopadmin reset <player> [item]` clears them.
- Money flows through Vault (pair it with MaliksEco), trades are written to the audit log
  through Core's `AuditService` contract, and the main thread never waits on the database.

### MaliksNpc — NPCs without protocol hacks

- Every NPC is an armour stand wearing a player head — no fake players, no packets, no NMS — so
  anti-cheats stay quiet and the 1.21 → 26.x compatibility promise holds.
- Click actions run a command as the player, a command from the console or a MiniMessage reply;
  shop/rewards/kits menus become NPC entry points through plain commands.
- Definitions live in the database and entities are re-summoned after restarts, world reloads or
  cleanup plugins; stands are invulnerable and cannot be equipped.
- `/npc create/remove/move/setname/skin/action/list/reload`; admin actions land in MaliksAudit.

### MaliksBridge — Discord feeds, one bridge only

- DiscordSRV owns the bot connection; this module only formats punishment and chat lines and hands
  them to a DiscordSRV channel — the suite never holds a Discord token of its own.
- Punishment feeds ride the Core event bus, so anything publishing the punishment events shows up
  in Discord without any module coupling.
- Optional chat relay for setups with DiscordSRV's own bridge off; without DiscordSRV installed
  every feed stays silently idle, so the jar is safe in the default set.
- `/bridge status/test/reload`; markdown-first Discord formats with simple `{placeholder}` tokens.

### MaliksModeration — clear rules, recorded actions

- Permanent and temporary bans, mutes and warnings, recorded kicks, revocation by name or id and
  async pre-login ban enforcement.
- Chat filter with blocked words, regex, domain-aware link blocking, caps and spam checks, plus
  optional auto-mute.
- `/ban`, `/tempban`, `/unban`, `/mute`, `/tempmute`, `/unmute`, `/kick`, `/warn`, `/warnings`,
  `/history` and `/mod reload`, with a `PunishmentService` API.

### MaliksOpt — visible performance guardrails

- Per-chunk caps for monsters, animals, water/ambient creatures, dropped items and a combined total.
- Optional culling task that protects players, villagers, tamed animals, named entities, armour
  stands and passengers.
- Hopper throttle covering both push and pull direction, including hopper minecarts.
- `/opt status`, `/opt chunks [world]`, `/opt reload` and the `OptService` API.

### MaliksAC — event-based anti-cheat

- Reach, attack-rate, killaura and speed checks built on the Bukkit event bus.
- Per-check violation levels with decay, staff alerts each player can toggle, bounded history.
- Optional auto-punish through `PunishmentService` (`ban`, `mute`, `warn`, `kick`) and setbacks.
- `/ac status`, `/ac violations`, `/ac reset`, `/ac alerts`, `/ac reload` and the `AcService` API.

## Why MaliksPlugins?

- **Zero conflicts.** Every module shares the `maliks.*` permission namespace, one command layout,
  one config dialect and one database connection pool managed by MaliksCore.
- **Paper-first performance.** The main thread never waits on the database. All I/O is asynchronous
  and every module answers hot-path reads from an in-memory snapshot or cache.
- **Folia ready.** Scheduler access goes through an abstraction that maps to paper region schedulers
  on Folia and to the main thread on Paper.
- **One jar, wide support.** The same artifact runs on Paper **1.21.8 → 26.3**. It is compiled
  against the `1.21` API surface, so servers running Java 21 and servers running Java 25 are both
  covered.
- **Auditable economy.** Every balance change is recorded, transfers are idempotent, and money is
  handled as `BigDecimal` instead of `double`.
- **Rewards without double pays.** The claim ledger's primary key makes every reward grant
  idempotent across reconnects, double clicks and multiple servers.
- **Permissions without lock-in.** MaliksPerms is its own engine with Bukkit, Vault and
  PlaceholderAPI bridges, and it can import an existing LuckPerms setup in one command.
- **Teleports that stay in sync.** MaliksTeleport stores homes, warps and spawns in the shared
  database, so players keep their `/home` and `/warp` across servers.
- **Kits with shared cooldowns.** MaliksKits records kit timers in the same database, so a player
  cannot claim on one server and immediately claim again on another.
- **One audit log for the suite.** Any module can record through Core's `AuditService` contract;
  when MaliksAudit is installed the events land in its tables, otherwise they are dropped without
  a single line of integration code changing.
- **Tested beyond unit tests.** CI boots real Paper servers, loads the jars and drives them over
  RCON on every release.
- **Speaks your players' language.** All 31 locales ship in every module; players see messages in
  their own client language.

## Quick start

1. Drop `MaliksCore.jar` into your server's `plugins/` directory.
2. Add the modules you want: `MaliksEco.jar`, `MaliksRewards.jar`, `MaliksPerms.jar`,
   `MaliksTeleport.jar`, `MaliksKits.jar`, `MaliksAudit.jar`, `MaliksTab.jar`, `MaliksShop.jar`,
   `MaliksNpc.jar`, `MaliksBridge.jar`, `MaliksModeration.jar`, `MaliksOpt.jar` and/or `MaliksAC.jar`.
3. Restart the server.
4. Run `/maliks doctor` to confirm storage, Java, Folia and TPS status.
5. Run `/maliks modules` to see which modules loaded and registered their services.

SQLite is used by default and needs no setup. To use MySQL, MariaDB or PostgreSQL, edit the
`storage` block in `plugins/MaliksCore/config.yml`. Schema migrations are applied automatically on
startup and are recorded in the `maliks_schema_migrations` table, so they never run twice.

Each module creates its own config under `plugins/<Module>/config.yml` and its own message files
under `plugins/<Module>/messages/`. A typical rewards setup only needs
`plugins/MaliksRewards/config.yml`; a permissions setup starts with a working `default` group and is
managed through `/perms`.

## Commands at a glance

| Command | Module | Purpose |
| --- | --- | --- |
| `/maliks <version\|modules\|doctor\|reload>` | Core | Suite status and diagnostics (alias `/mlks`) |
| `/balance`, `/pay`, `/baltop`, `/eco ...` | Eco | Player economy and administration |
| `/rewards ...`, `/redeem <code>` | Rewards | Daily rewards, quests, condition rewards, codes and a chest menu |
| `/perms ...` | Perms | Users, groups, tracks, import and reload (alias `/mlksperms`) |
| `/sethome`, `/home`, `/homes`, `/warp`, `/warps`, `/tpa`, `/spawn`, `/rtp` | Teleport | Homes, warps, teleport requests, spawn and safe random teleport |
| `/kit`, `/kits`, `/kitadmin` | Kits | Claim kits, preview the kit menu and manage cooldowns |
| `/audit <player> [type] [limit]`, `/audit block <x> <y> <z>`, `/auditadmin ...` | Audit | Search audit and block history, reload, purge |
| `/tab reload` | Tab | Reload tab configuration and refresh every player list |
| `/shop [category|sell]`, `/shopadmin ...` | Shop | Browse, buy and sell; reload and reset counters |
| `/npc <create|remove|move|setname|skin|action|list|reload>` | Npc | Manage armour-stand NPCs and their click actions |
| `/bridge <status|test|reload>` | Bridge | Inspect the Discord wiring, send a test line, reload |
| `/ban`, `/mute`, `/warn`, `/history`, `/mod ...` | Moderation | Punishments and chat moderation |
| `/opt status`, `/opt chunks`, `/opt reload` | Opt | Lag diagnostics and entity caps |
| `/ac status`, `/ac violations`, `/ac alerts`, `/ac reload` | AC | Anti-cheat checks and staff alerts |

See each module page under [docs/modules](docs/modules) for full command tables, permissions,
configuration keys, placeholders and APIs.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.3 (Purpur and Folia supported) |
| Java | 21 on 1.21.x servers, 25+ on 26.x servers |
| Database | SQLite (zero configuration, driver provided by Paper), MySQL 8+, MariaDB 10.6+, PostgreSQL 14+ |
| Optional | Vault, PlaceholderAPI, NuVotifier (Rewards vote objective), LuckPerms (Perms import source) |

## Localization

Every module ships the same 31 locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`.

With `messages.player-locale: true` (the default) each player sees messages in their own client
language. Language-only tags such as `pt`, `zh` or `nb` resolve to the shipped regional variant, and
anything unknown falls back to `messages.locale`. Server owners can override any file in
`plugins/<Module>/messages/<locale>.yml`; missing keys fall back to the default locale and then to
`en_us`, so a partial translation never shows a broken message.

## Building

Requirements: **JDK 21+**. The Gradle wrapper is committed, so no local Gradle installation is
needed.

```bash
./gradlew build
```

Artifacts (one shaded jar per module; `-plain`, `-sources` and `-javadoc` jars are not needed on a
server):

```
maliks-core/plugin/build/libs/MaliksCore-<version>.jar
maliks-eco/build/libs/MaliksEco-<version>.jar
maliks-rewards/build/libs/MaliksRewards-<version>.jar
maliks-perms/build/libs/MaliksPerms-<version>.jar
maliks-teleport/build/libs/MaliksTeleport-<version>.jar
maliks-kits/build/libs/MaliksKits-<version>.jar
maliks-audit/build/libs/MaliksAudit-<version>.jar
maliks-tab/build/libs/MaliksTab-<version>.jar
maliks-shop/build/libs/MaliksShop-<version>.jar
maliks-npc/build/libs/MaliksNpc-<version>.jar
maliks-bridge/build/libs/MaliksBridge-<version>.jar
maliks-moderation/build/libs/MaliksModeration-<version>.jar
maliks-opt/build/libs/MaliksOpt-<version>.jar
maliks-ac/build/libs/MaliksAC-<version>.jar
```

Useful tasks:

```bash
./gradlew spotlessApply          # apply formatting
./gradlew test                   # unit tests only
./gradlew :maliks-perms:build    # build a single module
```

Real-server smoke test (downloads Paper, loads the jars, drives commands over RCON, inspects the
log):

```powershell
./scripts/smoke-test.ps1
./scripts/smoke-test.ps1 -PaperVersion 26.3 -Build 273
```

## Project layout

```
maliks-core/
├── api/       Public contracts with no Paper dependency at the type level
├── common/    JDBC storage, migration runner, claim ledger, event bus (unit tested, Paper-free)
└── plugin/    Paper bootstrap, /maliks command, message service, menu service, scheduler
maliks-eco/         Economy module (commands, Vault bridge, placeholders)
maliks-rewards/     Daily streaks, condition rewards, quests, redeem codes, rewards menu
maliks-perms/       Standalone permissions engine, Bukkit/Vault/PAPI bridges, LuckPerms import
maliks-teleport/    Homes, warps, TPA, spawn, safe random teleport, chest menus
maliks-kits/        Kits, cooldown tiers, one-time claims, preview menu
maliks-audit/       Audit trail: block/chat/command/session history, queries, retention purge
maliks-tab/         Tab header/footer animation, scoreboard-team group prefixes/suffixes
maliks-moderation/  Punishments, chat filter, history commands
maliks-opt/         Entity caps, hopper throttle, diagnostics command
maliks-ac/          Reach, attack-rate, killaura and speed checks
build-logic/        Gradle convention plugins shared by every module
docs/               Per-module documentation, roadmap and Modrinth copy
scripts/            Developer tooling (smoke test, Modrinth publisher)
```

The split matters: `common` and the MaliksPerms engine package contain the interesting logic and
compile without Paper, which keeps tests fast and the design honest. Each plugin class only wires
Paper specifics.

## CI and releases

- `build.yml` — format check, unit tests and shaded jar builds on JDK 21.
- `integration.yml` — boots real Paper servers (1.21.8, 1.21.11, 26.2, 26.3) in Docker, loads every
  jar and asserts commands work over RCON.
- `release.yml` — builds from a `v*` tag and attaches the jars plus a zip bundle to the GitHub
  release.
- `codeql.yml`, `dependency-review.yml` and `scorecard.yml` cover static analysis, dependency
  advisories and OpenSSF Scorecard.

Modrinth uploads are manual and deliberate; see [docs/modrinth/README.md](docs/modrinth/README.md)
and `scripts/modrinth-projects.json`.

## Development

- Public API: `maliks-core/api`. External modules compile against this module only.
- Shared infrastructure: `maliks-core/common`.
- Build logic: `build-logic`, one convention plugin pair used by every module.
- New modules follow the same package layout (`dev.maliks.<module>`), ship their own database
  migrations per dialect and their own 31 locale files, and register optional integrations through
  `MaliksServices` rather than hard dependencies.

See [CONTRIBUTING.md](CONTRIBUTING.md) for coding rules, commit conventions and the pull request
checklist, and [SECURITY.md](SECURITY.md) for responsible disclosure. Planned modules and the
release policy live in [docs/roadmap.md](docs/roadmap.md); the Modrinth copy for each module lives in
[docs/modrinth](docs/modrinth).

## Versioning

The whole suite shares a single SemVer version. A `v1.0.0` tag marks a set of mutually compatible
module builds, and all modules are always released together. Feature waves move the minor version,
fixes move the patch version, and breaking changes are reserved for a major release. See
[CHANGELOG.md](CHANGELOG.md) and [docs/roadmap.md](docs/roadmap.md).

## License

[MIT](LICENSE)
