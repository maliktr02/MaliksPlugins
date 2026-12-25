# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project adheres to
[Semantic Versioning](https://semver.org/).

Because every module shares one version number, a release entry describes the suite as a whole and
notes which module changed.

## [Unreleased]

### Added

**Modules**

- **MaliksStats** — the suite's single activity listener: `block.*`, `place.*`, `kill.*`, `death`,
  `fish.*`, `craft.*`, `join` and a pausable `playtime-seconds` clock, stored per
  `(player, counter, period, bucket)` with lifetime/day/ISO-week/month windows. Increments buffer
  in memory and flush as batched transactions; leaderboards are one indexed query and period
  rotation needs no job. The Core API gains the `StatsService`/`StatsPeriod` contract with the
  findOrNoop pattern, `/stats` and `/statsadmin` serve overviews, leaderboards and wipes, and
  `%maliksstats_*%` answers from an async cache.
- **MaliksChat** — permission-gated chat channels (global/local/staff out of the box) with
  per-primary-group MiniMessage formats, MaliksPerms prefixes/suffixes as trusted tags and
  radius-based local delivery. The vanilla chat event is rewritten, never cancelled: the
  MaliksModeration filter keeps running first and the MaliksBridge relay still sees exactly one
  final line. `@Name` mentions ping online players; `/chat <channel|list|reload>` manages the
  last-join-per-player state stored in `chat_channels`.
- **MaliksScoreboard** — animated per-player sidebars on personal Bukkit scoreboards: public API
  only, so MaliksTab's team-based tab prefixes keep working on the new board. Layouts are
  config-only with per-primary-group overrides, one line may hold several rotating frames, and
  slow values (`%balance%` via Vault, `%maliksstats_*%` via `StatsService`) are fetched
  asynchronously and painted from the last completed snapshot. `/scoreboard <toggle|slots|reload>`
  controls the sidebar without any database.
- **MaliksAFK** — idle detection from movement (distance-thresholded), commands, chat, interaction and damage; transitions broadcast, ping the player with a configurable sound and pause/resume the MaliksStats playtime clock through `StatsService.setPlaytimePaused`. The Core API gains the `AfkService` contract (findOrNoop) so teleport and mail consumers can ask who is away; `/afk` toggles manually, `maliks.afk.bypass` exempts, and the module is config-only with in-memory state.
- **MaliksJobs** — config-driven XP jobs fed by the Stats activity feed: counter patterns (exact ids or one wildcard) map Stats counters to XP and Vault money per action, a linear curve levels players up, and level-up rewards pay through the Core claim ledger so neither a crash nor a duplicated event pays twice. Only the selected job earns; progress buffers in memory, flushes on a timer, and per-level bonus permissions ride Bukkit attachments that the MaliksPerms permissible honours. `/jobs browse|info|select|leave|top|cheat|reload` with chest menus, mirrored `jobs-xp.<job>` counters so `/jobs top` is a plain Stats leaderboard, and all 31 locales ship. The Core API gains the `CounterIncrementedEvent` record (additive), published by MaliksStats on every buffered increment, and MaliksStats now feeds that activity bus.
- **MaliksMail** — database-backed offline messaging with money attachments: `/mail send` reaches any player who has ever joined, `/mail money` withdraws through Vault immediately and rides the message row in cents, and the recipient's first read flips an atomic claimed flag before the deposit so a double read or a crash pays at most once (a failed deposit unclaims for a retry). Paged inbox, unread notice shortly after join, `/mail open|delete|clear` with ownership-scoped deletes, and all 31 locales ship. Item attachments are deliberately out of scope for the first release.
- **MaliksAuction** — a player-to-player market where items live inside listing rows (YAML blobs, never dropped entities) and money moves through Vault in escrow: purchases and bids withdraw immediately, outbid players are refunded in the same operation, and every ownership change is an atomic compare-and-set so a race or a crash can leave money claimable but never duplicated. Buy-now and timed auctions (`30m`/`2h`/`3d`), a configurable bid step and seller tax, per-player listing limits, an async expiry sweeper, and chest menus that show the real listed items. `/ah browse|sell <price> [bin|duration]|collect|cancel <id>|remove <id>|inspect <id>|reload`; collected items only leave the database when they fit the inventory, admins can take down any listing (bidder refunded, seller collects) and inspect any listing from chat or console, and all 31 locales ship.

- **MaliksBackpack** — database-backed storage chests you can rearrange: Core's new additive `VirtualInventoryService` opens ender-chest-style windows (9–54 slots, free vanilla item movement, never a world entity), and one YAML-blob-per-slot rows under `backpack_items` are replaced in a single transaction whenever the window closes — close, logout or shutdown, exactly one save per open, chained per player so a quick reopen never reads stale rows. Backpacks are config-declared (`backpacks.<id>`: MiniMessage title, 1–6 rows, optional permission) with a usable `default` always present, a shrunk window grows back to show stored rows, `/backpack ender` opens the vanilla ender chest, and all 31 locales ship.

**Core API**

- The Core API gains the additive `dev.maliks.api.inventory.VirtualInventoryService` contract: a
  virtual inventory (9–54 slots) where vanilla item movement is allowed and the final contents are
  handed back to the caller exactly once — on window close, logout or server shutdown — so
  consumers can persist a real storage-backed container without touching an anvil-sized hack.
  The window never exists as a world entity, so hoppers, mobs and explosions cannot reach it.

**Documentation**

- `docs/commands.md` collects every suite command on one page; `docs/development.md` collects the
  build, layout, CI and versioning guides. The README slims to an overview with links.
- MkDocs Material site published to GitHub Pages from `docs/` on every `main` update.
- The site homepage (`docs/index.md`) now mirrors the README module table, so the published docs
  list the 1.3.0 modules and MaliksBackpack instead of stopping at 1.2.0.

**CI**

- `locales.yml` verifies every bundled locale file matches its `en_us` key set and MiniMessage
  tag set (`scripts/verify-locales.py`).
- `api-compat.yml` runs japicmp on the Core API against the latest release tag, so binary
  incompatible public API changes fail the build.
- The integration matrix verifies Paper `26.4` alongside `26.3`; `26.2` rotated out.

### Changed

- README is now an overview: the per-module prose lives only on the module pages under
  `docs/modules`, one page per module.


## [1.2.0] - 2026-12-17

### Added

**MaliksCore**

- Claim service (`ClaimService`, `JdbcClaimService`) with a primary-key ledger table
  (`core_claims`) so a reward can be granted at most once per `(player, reward key, period key)`
  even across servers or concurrent requests. Supports claim, check, history, single revoke and
  revoke-all, and detects unique violations on SQLite, MySQL and PostgreSQL.
- Menu service (`MenuService`, `PaperMenuService`) with a fluent `Menu` builder, fill item, click
  and drag cancellation, per-player back history and quit cleanup.
- `ObjectiveTracker` API contract for quest-style progress counters.

**MaliksRewards**

- Daily login rewards with streaks, a configurable reset hour and time zone, and streak tiers that
  stack on top of the base grant.
- Condition-based rewards triggered on join or manually, gated by permission, playtime or minimum
  balance, with `once`, `daily`, `weekly` and `monthly` periods.
- Quest-style objectives (`break.<material>`, `kill.<entity>`, `craft.<material>`, `vote` and custom
  keys fed through the API) with optional auto-claim; progress uses the Core `ObjectiveTracker` and
  falls back to a bundled JDBC tracker when no other module provides one.
- `/redeem <code>` redeem codes with per-player single use, global usage limits, expiry and optional
  permission.
- `/rewards` chest menu, `/rewards daily`, `/rewards streak`, `/rewards claim <id>`,
  `/rewards reload` and `/rewards reset <player>`, plus the `RewardsService` API.
- Money grants paid through Vault when a provider is available, console commands, MiniMessage
  lines, optional NuVotifier vote hook and a PlaceholderAPI expansion (`%maliks_rewards_streak%`,
  `%maliks_rewards_daily_claimed%`, `%maliks_rewards_daily_available%`).
- Rewards schema migration (`rewards_streaks`, `rewards_objectives`, `rewards_code_uses`) for
  SQLite, MySQL/MariaDB and PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/rewards.md`.

**MaliksTeleport**

- Homes with `/sethome [name]`, `/home [name]`, `/delhome <name>` and a `/homes` chest menu,
  with per-player limits (`homes.default-limit`), numeric tiers `maliks.teleport.homes.<n>`,
  `maliks.teleport.homes.unlimited` and update-safe saves that do not count against the limit.
- Warps with `/warp [name]`, `/setwarp <name> [permission]`, `/delwarp <name>` and a `/warps`
  menu with optional per-warp permissions and permission filtering.
- Teleport requests `/tpa <player>`, `/tpahere <player>`, `/tpaccept [player]` and
  `/tpdeny [player]`, kept in memory with expiry and an outgoing request limit.
- Per-world spawns with `/spawn` and `/setspawn`, falling back to the primary world's spawn,
  plus `/rtp` safe random teleport with world-border, unsafe-block and passable-space checks.
- Configurable warmup, cooldown, move tolerance and damage cancellation for every teleport,
  skipped by `maliks.teleport.bypass`, and `/tpadmin reload`.
- `TeleportService` API with `Home`, `Warp` and `SpawnPoint` records.
- Teleport schema migration (`teleport_homes`, `teleport_warps`, `teleport_spawns`) for SQLite,
  MySQL/MariaDB and PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/teleport.md`.

**MaliksKits**

- Configurable kits under `kits.<id>` with MiniMessage display names and icons, items with names,
  lore and enchantments, console commands (`<player>`, `<uuid>`, `<kit>`) and claim messages.
- Repeating kit cooldowns stored in the shared database (`kit_cooldowns`), checked and updated in
  one transaction, with per-kit `cooldown-seconds`, `default-cooldown-seconds`, tier multipliers
  under `cooldowns.tiers` mapped to `maliks.kits.cooldown.<suffix>` and
  `maliks.kits.cooldown.bypass`.
- One-time kits recorded in Core's claim ledger, with `/kitadmin reset <player> [kit]` to clear
  cooldowns and revoke one-time claims.
- `/kit [name]` claims and status listing, `/kits` clickable preview menu built on Core's
  `MenuService`, `/kitadmin reload`, and the `KitService` API.
- Kits schema migration (`kit_cooldowns`) for SQLite, MySQL/MariaDB and PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/kits.md`.

**MaliksCore (audit API)**

- `AuditService` contract in `dev.maliks.api.audit` with `AuditType` (config-toggle keys) and the
  self-truncating `AuditEvent` record; `AuditService.findOrNoop` lets any module record without a
  hard dependency, falling back to a no-op when MaliksAudit is absent.

**MaliksAudit**

- Records block breaks and places, chat, commands, container opens (chest, barrel, hopper,
  shulker box), deaths with killer, joins/leaves, teleports and game-mode changes, each behind a
  `log.<type>` toggle; container, game-mode and economy logging start disabled.
- Punishments (`PunishmentAppliedEvent`/`PunishmentRevokedEvent`) and balance changes
  (`BalanceChangeEvent`) are captured from the Core event bus; other modules can record custom
  events through the Core `AuditService` contract.
- Asynchronous storage: a bounded in-memory queue drained in batched transactions every
  `flush-interval-seconds`, drop-oldest with a warning on overflow, and a synchronous drain
  (max five seconds) on shutdown.
- Retention task deleting rows older than `retention-days` every `purge-interval-minutes`
  (`0` disables purging).
- `/audit <player> [type] [limit]` for recent history, `/audit block <x> <y> <z>` for
  position-indexed block history, `/auditadmin reload` and `/auditadmin purge [days]`.
- Audit schema migration (`audit_events`, `block_history`) for SQLite, MySQL/MariaDB and
  PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/audit.md`.

**MaliksTab**

- Animated per-viewer player-list header and footer using Paper's
  `sendPlayerListHeaderAndFooter` API: MiniMessage frames on independent
  rotation timers with `%players%`, `%max_players%`, `%ping%`, `%world%` and
  `%tps%` placeholders.
- Group prefixes and suffixes applied with scoreboard teams on every viewer's
  scoreboard, so same-group players list as one block without packets, NMS or
  reflection; entries are cleaned up on quit and teams unregistered on
  disable.
- Group resolution prefers the MaliksPerms primary group through the Core
  `PermsService` contract, falls back to `maliks.tab.group.<id>` permission
  nodes and finally to the `default` group.
- `/tab reload` to reload config and messages and refresh every tab instantly.
- No storage: everything is rebuilt from `config.yml`; bundled message files in
  all 31 locales; docs in `docs/modules/tab.md`.

**MaliksShop**

- Chest-menu shop on Core's `MenuService`: category overview, per-category buy menus (click buys
  one, shift-click buys sixteen) and a sell menu that only lists sellable materials actually in
  the viewer's inventory (left-click sells all, right-click one).
- Vault-backed money (works with MaliksEco or any provider) with a no-op fallback that keeps the
  shop politely closed when no economy is installed.
- Dynamic pricing: each price moves with the item's net traded amount (bought minus sold) within
  `min-multiplier`/`max-multiplier` clamps and decays toward the base price every
  `decay-interval-hours`; `dynamic-step: 0` keeps an item static.
- Per-player purchase limits per `daily`, `hourly` or `none` period with a `reset-hour`, counters
  cached in memory, preloaded on join and written through to `shop_purchases` asynchronously.
- `/shop [category|sell]` and `/shopadmin reload`, `/shopadmin reset <player> [item]` and
  `/shopadmin prices reset [item]`.
- Trades recorded through the Core `AuditService` contract (`shop-buy`/`shop-sell`); the main
  thread never waits on the database.
- Shop schema migration (`shop_market`, `shop_purchases`) for SQLite, MySQL/MariaDB and
  PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/shop.md`.

**MaliksNpc**

- Armour-stand NPCs with player-head skins (SkullMeta owner profiles), hologram names and full
  protection: no damage, no equipping, no pushing, never culled — public API only, no fake
  players, no packets, no NMS.
- Click actions run a command as the player, a command from the console or a MiniMessage reply,
  with `<player>` and `<uuid>` substitution; configurable trigger side and per-player cooldown.
- Entities are non-persistent and rebuilt from `npc_npcs` on start, world load and a 30-second
  guard task, so the database is the single source of truth.
- `/npc create|remove|move|setname|skin|action|list|reload`; create and remove recorded through
  the Core `AuditService` contract.
- Npc schema migration (`npc_npcs`) for SQLite, MySQL/MariaDB and PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/npc.md`.

**MaliksBridge**

- DiscordSRV-soft feeds: punishment applied/revoked events from the Core event bus and an
  optional plain-text chat relay forwarded to a DiscordSRV channel — the suite never holds a
  Discord bot token of its own.
- The only class touching DiscordSRV and its relocated JDA types is constructed behind an
  installed-plugin check; without DiscordSRV a no-op sink answers every call and the classes are
  never loaded, so the jar is safe in the default set.
- Discord-native markdown formats with `{placeholder}` substitution, channel selection via
  DiscordSRV's main or optional channels, and delivery failures logged, never thrown.
- `/bridge status|test|reload`; reload re-picks the forwarder and rebuilds subscriptions.
- Bundled message files in all 31 locales; docs in `docs/modules/bridge.md`.

**MaliksCore (permissions API)**

- `PermsService` read-only API contract in `dev.maliks.api.perms`, with `PermissionContext`,
  `PermissionCheck` and `GroupData`.

**MaliksPerms**

- Standalone permissions engine with groups, weight, prefix/suffix, cycle-safe inheritance,
  explicit allow/deny nodes, `*` / `foo.*` / `foo*` wildcards, `world` and `server` contexts and
  node expiry.
- Bukkit enforcement through a custom `Permissible` injected on join, with `unmapped-permissions`
  (`bukkit`, `true`, `false`) and `op-bypass`.
- Tracks with `/perms user promote|demote`, and `/perms group|user|track|list` administration
  commands with tab completion.
- Multi-server sync through a shared `perms_version` row and `sync-interval-seconds` polling.
- Vault permission provider, PlaceholderAPI expansion (`%maliks_perms_prefix%`,
  `%maliks_perms_suffix%`, `%maliks_perms_group%`, `%maliks_perms_groups%`,
  `%maliks_perms_weight%`, `%maliks_perms_has_<node>%`).
- `/perms import luckperms` using LuckPerms' public API through reflection, with no compile
  dependency.
- Permissions schema migration (`perms_groups`, `perms_inheritance`, `perms_nodes`,
  `perms_players`, `perms_user_groups`, `perms_tracks`, `perms_track_groups`, `perms_version`) for
  SQLite, MySQL/MariaDB and PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/perms.md`.

## [1.1.0] - 2026-12-13

### Added

**Suite-wide**

- 31 bundled locales for every module: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
  `ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`,
  `vi_vn`, `cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`,
  `fa_ir`, `th_th`, `hi_in`, `bg_bg`, `hr_hr` and `he_il`.
- Per-player locales: with the new `messages.player-locale` option players see messages in their
  own client language, while the console keeps the server default.
- Locale fallback chain (selected locale → language alias → default locale → `en_us`), normalisation
  of tags such as `pt-BR`, `zh_hans_cn` and `nb`, and a test that keeps every locale in key and
  MiniMessage-tag parity.

**MaliksModeration**

- Permanent and temporary bans, mutes and warnings, recorded kicks, and revocation by player name
  or punishment id.
- Async pre-login ban enforcement and an in-memory mute cache primed on join.
- Chat filter with blocked words (leet-speak and repeated-character normalisation), regular
  expressions, domain-aware link blocking, capital-letter and spam checks, and optional auto-mute.
- `/ban`, `/tempban`, `/unban`, `/mute`, `/tempmute`, `/unmute`, `/kick`, `/warn`, `/warnings`,
  `/history` and `/mod reload`.
- `PunishmentService` API with `PunishmentAppliedEvent` and `PunishmentRevokedEvent`, used by the
  anti-cheat bridge.
- `mod_punishments` migration for SQLite, MySQL/MariaDB and PostgreSQL.
- Bundled message files in all 31 locales; docs in `docs/modules/moderation.md`.

**MaliksOpt**

- Per-chunk caps for monsters, animals, water creatures, ambient creatures, dropped items and a
  combined total, enforced on `CreatureSpawnEvent` and `ItemSpawnEvent`.
- Optional culling task that trims oversized chunks while protecting players, villagers, tamed
  animals, named entities, armour stands and passengers.
- Hopper throttle based on `InventoryMoveItemEvent`, covering both push and pull direction and
  tracking hopper minecarts by UUID.
- `/opt status`, `/opt chunks [world]` and `/opt reload`, plus the `OptService` API.
- Bundled message files in all 31 locales; docs in `docs/modules/opt.md`.

**MaliksAC**

- Reach, attack-rate, killaura and speed checks built on the Bukkit event bus, with ping-tolerant
  reach and a consecutive-move threshold that ignores knockback.
- Per-check violation levels with configurable decay, staff alerts that each player can toggle, and
  a bounded history for `/ac violations`.
- Optional auto-punish through `PunishmentService` (`ban`, `mute`, `warn`, `kick`) with a duration
  and a reason template, plus optional setbacks.
- `/ac status`, `/ac violations`, `/ac reset`, `/ac alerts` and `/ac reload`, plus the `AcService`
  API.
- Bundled message files in all 31 locales; docs in `docs/modules/ac.md`.

## [1.0.0] - 2026-12-13

### Added

**MaliksCore**

- HikariCP-backed asynchronous storage for SQLite, MySQL/MariaDB and PostgreSQL.
- Versioned migration runner with a `maliks_schema_migrations` tracking table and per-dialect SQL
  files.
- MiniMessage message service with bundled `tr` and `en` locales, per-module message registration
  and reload support.
- Type-safe asynchronous event bus where a failing listener cannot break other listeners.
- Paper/Folia compatible scheduler abstraction.
- Service registry for optional cross-module integration.
- Central `/maliks` command (`version`, `modules`, `doctor`, `reload`), alias `/mlks`.
- `/maliks doctor` diagnostics covering server, Java, Folia, storage health, TPS, memory and
  loaded modules.

**MaliksEco**

- `BigDecimal` balance handling with atomic SQL updates and row locking.
- Idempotent transfers backed by the `eco_transfers` table.
- Complete transaction audit trail in `eco_transactions`.
- `/balance`, `/pay`, `/baltop` and `/eco give|take|set|reset` commands with permission checks.
- Vault economy provider registered at highest priority and a PlaceholderAPI expansion exposing
  `%maliks_balance%`, `%maliks_balance_raw%` and `%maliks_currency%`.
- Configurable currency key and display names, starting balance, maximum balance, minimum transfer
  amount, transfer tax and baltop size.
- Graceful shutdown: unregisters services and the placeholder expansion, closes the event
  subscription and clears the balance cache.

**Build and tooling**

- Gradle 9.9.3 wrapper, Kotlin DSL `build-logic` composite build with `maliks.java` and
  `maliks.paper-plugin` convention plugins, and a shared version catalog.
- Spotless formatting enforced as part of `check`.
- `shadowJar` relocation of HikariCP and Caffeine, plus a `verifyShadedJar` task that fails the
  build if duplicate entries would break Paper's plugin remapper.
- Unit tests for economy math, concurrent withdrawals, idempotency, migration idempotency and JDBC
  storage transactions.
- Current dependency set: HikariCP 7.1.0, Caffeine 3.3.1, PostgreSQL 42.7.15, SQLite 3.55.0.0,
  JUnit 6.1.3 and AssertJ 3.27.7. MariaDB Connector/J stays on the 3.5 line until the 4.x TLS
  defaults can be adopted safely.

**CI and repository hygiene**

- `build.yml`: compile, format check and unit tests on JDK 21.
- `integration.yml`: boots real Paper servers (1.21.8, 1.21.11, 26.2, 26.3) in Docker, loads the
  jars and asserts commands work over RCON.
- `release.yml`: builds from a `v*` tag, attaches the jars and a zip bundle to the GitHub release.
- `codeql.yml`: static analysis on push, pull request and a weekly schedule.
- `dependency-review.yml`: blocks pull requests that introduce high or critical advisories.
- `scorecard.yml`: OpenSSF Scorecard analysis published weekly, on push to `main` and on branch
  protection changes.
- Every workflow action is pinned to a full commit SHA and every workflow declares least-privilege
  `permissions`; `actions/checkout` runs with `persist-credentials: false`.
- Dependabot for Gradle and GitHub Actions, PR and issue templates, `.gitattributes` line-ending
  policy and a PowerShell smoke test.
