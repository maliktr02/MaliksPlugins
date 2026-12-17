# Development guide

How to build the suite, how the repository is laid out and how CI and releases work. Coding rules,
commit conventions and the pull request checklist live in
[CONTRIBUTING.md](https://github.com/maliktr02/MaliksPlugins/blob/main/CONTRIBUTING.md); planned
modules and the release policy live in [roadmap.md](roadmap.md).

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
maliks-shop/        Menu-driven shop, dynamic prices, purchase limits
maliks-npc/         Armour-stand NPCs with head skins and click actions
maliks-bridge/      DiscordSRV-soft punishment and chat feeds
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

- Public API: `maliks-core/api`. External modules compile against this module only.
- Shared infrastructure: `maliks-core/common`.
- Build logic: `build-logic`, one convention plugin pair used by every module.
- New modules follow the same package layout (`dev.maliks.<module>`), ship their own database
  migrations per dialect and their own 31 locale files, and register optional integrations through
  `MaliksServices` rather than hard dependencies.

## CI and releases

| Workflow | What it does |
| --- | --- |
| `build.yml` | Format check, unit tests and shaded jar builds on JDK 21 |
| `integration.yml` | Boots real Paper servers (1.21.8, 1.21.11, 26.2, 26.3) in Docker, loads every jar and asserts commands work over RCON |
| `locales.yml` | Verifies every bundled locale file matches its `en_us` key set and MiniMessage tag set (`scripts/verify-locales.py`) |
| `api-compat.yml` | japicmp of `maliks-core/api` against the latest release tag; binary-incompatible API changes fail |
| `docs.yml` | Builds the MkDocs Material site from `docs/` and publishes it to GitHub Pages |
| `release.yml` | Builds from a `v*` tag and attaches the jars plus a zip bundle to the GitHub release |
| `codeql.yml` · `dependency-review.yml` · `scorecard.yml` | Static analysis, dependency advisories, OpenSSF Scorecard |

Modrinth uploads are manual and deliberate; see [modrinth/README.md](modrinth/README.md) and
`scripts/modrinth-projects.json`.

## Localization workflow

The English files under `plugins/<Module>/messages` sources (`src/main/resources/messages/en_us.yml`)
are the single source of truth. The 30 translated files are generated from aligned translation
tables, and `locales.yml` rejects a PR whose locale file gains, loses or retag-mismatches any key
against `en_us`. Literal command arguments and subcommands stay untranslated everywhere.

## Versioning

The whole suite shares a single SemVer version. A `v1.0.0` tag marks a set of mutually compatible
module builds, and all modules are always released together. Feature waves move the minor version,
fixes move the patch version, and breaking changes are reserved for a major release. See
[CHANGELOG.md](https://github.com/maliktr02/MaliksPlugins/blob/main/CHANGELOG.md) and
[roadmap.md](roadmap.md).
