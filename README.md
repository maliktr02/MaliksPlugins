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
| [MaliksCore](docs/modules/core.md) | Storage, schema migrations, messages, event bus, scheduler, service registry, `/maliks` command | ✅ v1.0 |
| [MaliksEco](docs/modules/eco.md) | Auditable player economy with Vault and PlaceholderAPI integration | ✅ v1.0 |
| [MaliksRewards](docs/modules/rewards.md) | Daily streaks, condition rewards, quest objectives and `/redeem` codes | 🚧 next |
| [MaliksModeration](docs/modules/moderation.md) | Punishments, chat filter, player history, punishment API for the anti-cheat | 🚧 v1.1 |
| [MaliksOpt](docs/modules/opt.md) | Per-chunk entity caps, hopper throttling, TPS/MSPT diagnostics | 🚧 v1.1 |
| [MaliksAC](docs/modules/ac.md) | Reach, attack-rate, killaura and speed checks with optional auto-punish | 🚧 v1.1 |

To run a module you only need **MaliksCore** plus that module's jar. Modules never depend on each
other at compile time; optional integrations are discovered at runtime through the
`MaliksServices` registry, so a missing module degrades gracefully instead of breaking startup.

## Why MaliksPlugins?

- **Zero conflicts.** Every module shares the `maliks.*` permission namespace, one command layout
  and one database connection pool.
- **Paper-first performance.** The main thread never waits on the database. All I/O is asynchronous
  and every balance mutation is a single atomic SQL transaction.
- **Folia ready.** Scheduler access goes through an abstraction that maps to paper region schedulers
  on Folia and to the main thread on Paper.
- **One jar, wide support.** The same artifact runs on Paper **1.21.8 → 26.3**. It is compiled
  against the `1.21` API surface, so servers running Java 21 and servers running Java 25 are both
  covered.
- **Auditable economy.** Every balance change is recorded, transfers are idempotent, and money is
  handled as `BigDecimal` instead of `double`.
- **Tested beyond unit tests.** CI boots real Paper servers, loads the jars and drives them over
  RCON on every release.
- **Guardrails without guesswork.** Per-chunk entity caps, a hopper throttle and `/opt status` make
  lag sources visible before they turn into a restart.

## Quick start

1. Drop `MaliksCore.jar` into your server's `plugins/` directory.
2. Add the modules you want, for example `MaliksEco.jar`, `MaliksRewards.jar`,
   `MaliksModeration.jar`, `MaliksOpt.jar` and `MaliksAC.jar`.
3. Restart the server.
4. Run `/maliks doctor` to confirm storage, Java, Folia and TPS status.

SQLite is used by default and needs no setup. To use MySQL, MariaDB or PostgreSQL, edit the
`storage` block in `plugins/MaliksCore/config.yml`. Schema migrations are applied automatically on
startup and are recorded in the `maliks_schema_migrations` table, so they never run twice.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.3 (Folia supported) |
| Java | 21 on 1.21.x servers, 25+ on 26.x servers |
| Database | SQLite (bundled), MySQL 8+, MariaDB 10.6+, PostgreSQL 14+ |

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

Artifacts:

```
maliks-core/plugin/build/libs/MaliksCore-<version>.jar
maliks-eco/build/libs/MaliksEco-<version>.jar
maliks-rewards/build/libs/MaliksRewards-<version>.jar
maliks-moderation/build/libs/MaliksModeration-<version>.jar
maliks-opt/build/libs/MaliksOpt-<version>.jar
maliks-ac/build/libs/MaliksAC-<version>.jar
```

Useful tasks:

```bash
./gradlew spotlessApply      # apply formatting
./gradlew test               # unit tests only
./gradlew :maliks-eco:build  # build a single module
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
├── common/    JDBC storage, migration runner, event bus (unit tested, Paper-free)
└── plugin/    Paper bootstrap, /maliks command, message service, scheduler
maliks-eco/    Economy module (commands, Vault bridge, placeholders)
maliks-rewards/  Daily streaks, condition rewards, quests, redeem codes
maliks-moderation/  Punishments, chat filter, history commands
maliks-opt/    Entity caps, hopper throttle, diagnostics command
maliks-ac/     Reach, attack-rate, killaura and speed checks
build-logic/   Gradle convention plugins shared by every module
docs/          Per-module documentation
scripts/       Developer tooling (smoke test)
```

The split matters: `common` contains the interesting logic and compiles without Paper, which keeps
tests fast and the design honest. `plugin` only wires Paper specifics.

## Development

- Public API: `maliks-core/api`. External modules compile against this module only.
- Shared infrastructure: `maliks-core/common`.
- Build logic: `build-logic`, one convention plugin pair used by every module.

See [CONTRIBUTING.md](CONTRIBUTING.md) for coding rules, commit conventions and the pull request
checklist, and [SECURITY.md](SECURITY.md) for responsible disclosure. Planned modules and the
release policy live in [docs/roadmap.md](docs/roadmap.md); the Modrinth copy for each module lives in
[docs/modrinth](docs/modrinth).

## Versioning

The whole suite shares a single SemVer version. A `v1.0.0` tag marks a set of mutually compatible
module builds, and all modules are always released together. See [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE)
