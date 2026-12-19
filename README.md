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
  <a href="https://maliktr02.github.io/MaliksPlugins/"><img alt="Docs" src="https://img.shields.io/badge/Docs-GitHub%20Pages-294c80"></a>
  <a href="https://scorecard.dev/viewer/?uri=github.com/maliktr02/MaliksPlugins"><img alt="OpenSSF Scorecard" src="https://api.securityscorecards.dev/projects/github.com/maliktr02/MaliksPlugins/badge"></a>
</p>

## Modules

| Module | Responsibility | Status |
| --- | --- | --- |
| [MaliksCore](docs/modules/core.md) | Storage, schema migrations, messages, event bus, scheduler, service registry, claim ledger, menus, permissions API, `/maliks` command | ✅ v1.0 |
| [MaliksEco](docs/modules/eco.md) | Auditable player economy with Vault and PlaceholderAPI integration | ✅ v1.0 |
| [MaliksRewards](docs/modules/rewards.md) | Daily streaks, condition rewards, quest objectives, `/redeem` codes and rewards menu | ✅ v1.2 |
| [MaliksPerms](docs/modules/perms.md) | Standalone permissions: groups, inheritance, contexts, tracks, Vault, PlaceholderAPI, LuckPerms import | ✅ v1.2 |
| [MaliksTeleport](docs/modules/teleport.md) | Homes, warps, TPA, spawn, safe random teleport with warmups, cooldowns and chest menus | ✅ v1.2 |
| [MaliksKits](docs/modules/kits.md) | Configurable kits with shared cooldowns, permission tiers, one-time rewards and a preview menu | ✅ v1.2 |
| [MaliksAudit](docs/modules/audit.md) | Block, chat, command, container and session history with `/audit` queries and retention purge | ✅ v1.2 |
| [MaliksTab](docs/modules/tab.md) | Animated tab header/footer and group prefixes/suffixes via scoreboard teams, public APIs only | ✅ v1.2 |
| [MaliksShop](docs/modules/shop.md) | Menu-driven buy/sell with dynamic market prices and per-player purchase limits | ✅ v1.2 |
| [MaliksNpc](docs/modules/npc.md) | Armour-stand NPCs with player-head skins and click actions, public APIs only | ✅ v1.2 |
| [MaliksStats](docs/modules/stats.md) | Buffered activity counters, leaderboards, playtime clock and `%maliksstats_*%` placeholders | ✅ v1.3 |
| [MaliksScoreboard](docs/modules/scoreboard.md) | Animated per-player sidebars with per-group layouts and async-fed `%balance%`/`%maliksstats_*%` values | ✅ v1.3 |
| [MaliksAFK](docs/modules/afk.md) | Idle detection that pauses the Stats playtime clock and announces away/return, bypass-perm aware | ✅ v1.3 |
| [MaliksJobs](docs/modules/jobs.md) | XP jobs fed by Stats activity with Vault pay, per-level bonuses and leaderboards | ✅ v1.3 |
| [MaliksMail](docs/modules/mail.md) | Offline messaging with money attachments; payouts are claimed exactly once, 31 locales | ✅ v1.3 |
| [MaliksAuction](docs/modules/auction.md) | Escrowed player market: buy-now and timed auctions, items stored in database rows, 31 locales | ✅ v1.3 |
| [MaliksBackpack](docs/modules/backpack.md) | Database-backed storage chests with free item movement, sized by config, 31 locales | ✅ v1.4 |
| [MaliksChat](docs/modules/chat.md) | Permission-gated channels, per-group formats, radius chat and @mentions on the vanilla event | ✅ v1.3 |
| [MaliksBridge](docs/modules/bridge.md) | DiscordSRV-soft punishment and chat feeds; no bot token of its own | ✅ v1.2 |
| [MaliksModeration](docs/modules/moderation.md) | Punishments, chat filter, player history, punishment API for the anti-cheat | ✅ v1.1 |
| [MaliksOpt](docs/modules/opt.md) | Per-chunk entity caps, hopper throttling, TPS/MSPT diagnostics | ✅ v1.1 |
| [MaliksAC](docs/modules/ac.md) | Reach, attack-rate, killaura and speed checks with optional auto-punish | ✅ v1.1 |

To run a module you only need **MaliksCore** plus that module's jar. Modules never depend on each
other at compile time; optional integrations are discovered at runtime through the
`MaliksServices` registry, so a missing module degrades gracefully instead of breaking startup.

Each module's page under [docs/modules](docs/modules) documents its commands, permissions,
configuration keys, placeholders and API. All commands are also on one page:
[docs/commands.md](docs/commands.md).

## Why MaliksPlugins?

- **Zero conflicts.** One `maliks.*` permission namespace, one command layout, one config dialect
  and one database pool managed by MaliksCore.
- **Paper-first performance.** The main thread never waits on the database; hot-path reads answer
  from in-memory snapshots. Scheduler access maps to region schedulers on Folia.
- **One jar, wide support.** The same artifact runs on Paper **1.21.8 → 26.3**, Java 21 or 25+;
  public APIs only — no NMS, no packets, no reflection.
- **Money and rewards that cannot double-pay.** `BigDecimal` economy with audited, idempotent
  transfers, and a claim ledger keyed by `(player, key, period)`.
- **One audit log for the suite.** Any module records through Core's `AuditService` contract and
  degrades to a no-op when MaliksAudit is absent.
- **Speaks your players' language.** All 31 locales ship in every module.
- **Tested beyond unit tests.** CI boots real Paper servers on four versions and drives them over
  RCON; a japicmp job guards the public API; every locale file is diffed against English.

## Quick start

1. Drop `MaliksCore.jar` into your server's `plugins/` directory.
2. Add the modules you want: `MaliksEco.jar`, `MaliksRewards.jar`, `MaliksPerms.jar`,
   `MaliksTeleport.jar`, `MaliksKits.jar`, `MaliksAudit.jar`, `MaliksTab.jar`, `MaliksShop.jar`,
   `MaliksNpc.jar`, `MaliksStats.jar`, `MaliksChat.jar`, `MaliksScoreboard.jar`, `MaliksAFK.jar`, `MaliksJobs.jar`, `MaliksMail.jar`, `MaliksAuction.jar`, `MaliksBackpack.jar`, `MaliksBridge.jar`, `MaliksModeration.jar`,
   `MaliksOpt.jar` and/or `MaliksAC.jar`.
3. Restart the server.
4. Run `/maliks doctor` to confirm storage, Java, Folia and TPS status.
5. Run `/maliks modules` to see which modules loaded and registered their services.

SQLite is used by default and needs no setup; MySQL, MariaDB and PostgreSQL are configured in the
`storage` block of `plugins/MaliksCore/config.yml`. Schema migrations apply automatically and are
recorded, so they never run twice. Each module keeps its own config and message files under
`plugins/<Module>/`.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.3 (Purpur and Folia supported) |
| Java | 21 on 1.21.x servers, 25+ on 26.x servers |
| Database | SQLite (zero configuration), MySQL 8+, MariaDB 10.6+, PostgreSQL 14+ |
| Optional | Vault, PlaceholderAPI, NuVotifier, LuckPerms (import source), DiscordSRV (Bridge) |

## Documentation

- Every command: [docs/commands.md](docs/commands.md)
- Per-module guides: [docs/modules](docs/modules)
- Building, project layout, CI and releases: [docs/development.md](docs/development.md)
- Roadmap and release policy: [docs/roadmap.md](docs/roadmap.md)
- Contributing: [CONTRIBUTING.md](CONTRIBUTING.md) · Security: [SECURITY.md](SECURITY.md)
- Changes: [CHANGELOG.md](CHANGELOG.md)

Every module ships the same 31 locales with per-player client locales and per-module overrides in
`plugins/<Module>/messages/`; partial translations fall back cleanly. Details in
[docs/development.md](docs/development.md).

## License

[MIT](LICENSE)
