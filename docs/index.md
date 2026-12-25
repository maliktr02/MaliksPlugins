# MaliksPlugins

A modular, high-performance plugin suite for modern Paper servers, designed from the ground up
instead of being bolted onto a legacy all-in-one plugin.

Every module owns a single problem domain, shares the same code quality bar, configuration
dialect and permission scheme, and can be installed **only when you actually need it**. The suite
tracks Minecraft as it rolls: the same artifacts run on **Paper 1.21.8 → 26.4** — and on every
minor in between — with Java 21 or 25+, on Paper, Purpur and Folia, using only public
Paper/Bukkit APIs: no NMS, no reflection, no version-specific code.

To run a module you only need **MaliksCore** plus that module's jar. Modules never depend on each
other at compile time; optional integrations are discovered at runtime through the
`MaliksServices` registry, so a missing module degrades gracefully instead of breaking startup.

## Modules

| Module | Responsibility | Status |
| --- | --- | --- |
| [MaliksCore](modules/core.md) | Storage, schema migrations, messages, event bus, scheduler, service registry, claim ledger, menus, permissions API, `/maliks` command | ✅ v1.0 |
| [MaliksEco](modules/eco.md) | Auditable player economy with Vault and PlaceholderAPI integration | ✅ v1.0 |
| [MaliksRewards](modules/rewards.md) | Daily streaks, condition rewards, quest objectives, `/redeem` codes and rewards menu | ✅ v1.2 |
| [MaliksPerms](modules/perms.md) | Standalone permissions: groups, inheritance, contexts, tracks, Vault, PlaceholderAPI, LuckPerms import | ✅ v1.2 |
| [MaliksTeleport](modules/teleport.md) | Homes, warps, TPA, spawn, safe random teleport with warmups, cooldowns and chest menus | ✅ v1.2 |
| [MaliksKits](modules/kits.md) | Configurable kits with shared cooldowns, permission tiers, one-time rewards and a preview menu | ✅ v1.2 |
| [MaliksAudit](modules/audit.md) | Block, chat, command, container and session history with `/audit` queries and retention purge | ✅ v1.2 |
| [MaliksTab](modules/tab.md) | Animated tab header/footer and group prefixes/suffixes via scoreboard teams, public APIs only | ✅ v1.2 |
| [MaliksShop](modules/shop.md) | Menu-driven buy/sell with dynamic market prices and per-player purchase limits | ✅ v1.2 |
| [MaliksNpc](modules/npc.md) | Armour-stand NPCs with player-head skins and click actions, public APIs only | ✅ v1.2 |
| [MaliksStats](modules/stats.md) | Buffered activity counters, leaderboards, playtime clock and `%maliksstats_*%` placeholders | ✅ v1.3 |
| [MaliksScoreboard](modules/scoreboard.md) | Animated per-player sidebars with per-group layouts and async-fed `%balance%`/`%maliksstats_*%` values | ✅ v1.3 |
| [MaliksAFK](modules/afk.md) | Idle detection that pauses the Stats playtime clock and announces away/return, bypass-perm aware | ✅ v1.3 |
| [MaliksJobs](modules/jobs.md) | XP jobs fed by Stats activity with Vault pay, per-level bonuses and leaderboards | ✅ v1.3 |
| [MaliksMail](modules/mail.md) | Offline messaging with money attachments; payouts are claimed exactly once, 31 locales | ✅ v1.3 |
| [MaliksAuction](modules/auction.md) | Escrowed player market: buy-now and timed auctions, items stored in database rows, 31 locales | ✅ v1.3 |
| [MaliksChat](modules/chat.md) | Permission-gated channels, per-group formats, radius chat and @mentions on the vanilla event | ✅ v1.3 |
| [MaliksBackpack](modules/backpack.md) | Database-backed storage chests with free item movement, sized by config, 31 locales | ✅ v1.4 |
| [MaliksBridge](modules/bridge.md) | DiscordSRV-soft punishment and chat feeds; no bot token of its own | ✅ v1.2 |
| [MaliksModeration](modules/moderation.md) | Punishments, chat filter, player history, punishment API for the anti-cheat | ✅ v1.1 |
| [MaliksOpt](modules/opt.md) | Per-chunk entity caps, hopper throttling, TPS/MSPT diagnostics | ✅ v1.1 |
| [MaliksAC](modules/ac.md) | Reach, attack-rate, killaura and speed checks with optional auto-punish | ✅ v1.1 |

## Why MaliksPlugins?

- **Zero conflicts.** One `maliks.*` permission namespace, one command layout, one config dialect
  and one database pool managed by MaliksCore.
- **Paper-first performance.** The main thread never waits on the database; hot-path reads answer
  from in-memory snapshots. Scheduler access maps to region schedulers on Folia.
- **Money and rewards that cannot double-pay.** `BigDecimal` economy with audited, idempotent
  transfers, and a claim ledger keyed by `(player, key, period)`.
- **One audit log for the suite.** Any module records through Core's `AuditService` contract and
  degrades to a no-op when MaliksAudit is absent.
- **Speaks your players' language.** All 31 locales ship in every module.
- **Tested beyond unit tests.** CI boots real Paper servers on four versions and drives them over
  RCON; a japicmp job guards the public API; every locale file is diffed against English.

## Quick start

1. Drop `MaliksCore.jar` into your server's `plugins/` directory.
2. Add the modules you want, then restart the server.
3. Run `/maliks doctor` to confirm storage, Java, Folia and TPS status.
4. Run `/maliks modules` to see which modules loaded and registered their services.

SQLite is used by default and needs no setup; MySQL, MariaDB and PostgreSQL are configured in the
`storage` block of `plugins/MaliksCore/config.yml`.

## Where to go next

- Every command on one page: [Commands](commands.md)
- Per-module configuration, permissions, placeholders and APIs: the [Modules](modules/core.md) pages
- Building, project layout, CI and releases: [Development](development.md)
- What is coming next: [Roadmap](roadmap.md)

Releases, source and issues live at
[github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins).
