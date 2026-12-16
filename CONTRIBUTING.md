# Contributing

Thanks for taking the time to contribute. This document describes the rules that keep the suite
consistent, reviewable and safe to ship.

## Ways to help

- Report bugs and request features with the issue templates under `.github/ISSUE_TEMPLATE`.
  Include `/maliks doctor` output, `/maliks modules`, the affected module versions and your
  server/Java version.
- Improve one of the 31 bundled locale files (keep MiniMessage tags identical to `en_us.yml`).
- Improve documentation, Modrinth copy under `docs/modrinth/` or the smoke test.
- Send focused pull requests for fixes and features. Security problems go through
  [SECURITY.md](SECURITY.md), never a public issue or PR.

## Development environment

- **JDK 21** or newer (the build compiles with `options.release = 21`; Paper 26.x servers need
  Java 25 at runtime, but building works on JDK 21).
- The committed Gradle wrapper (`./gradlew` on Linux/macOS, `gradlew.bat` on Windows) — no local
  Gradle installation is needed.
- Any IDE with Java 21 support (IntelliJ IDEA or VS Code with the Java extension pack).
- Optional: Docker or a local Paper server for the real-server smoke test, and PowerShell 5+ for
  `scripts/smoke-test.ps1`.

Set `JAVA_HOME` to a JDK 21 installation if your default `java` is newer or older than 21. On
Windows PowerShell:

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat build --no-daemon --console=plain
```

Common tasks:

```bash
./gradlew build                  # compile, format check, unit tests, shaded JARs
./gradlew spotlessApply          # apply the Eclipse formatter
./gradlew test                   # unit tests only
./gradlew :maliks-core:api:test  # one module's tests
./gradlew build --no-daemon      # recommended on Windows / fresh CI checkouts
```

`spotlessApply` and `build` should normally be separate invocations. If Gradle configuration cache
gets confused after editing `build-logic`, run `./gradlew --stop` and remove `build-logic/build`.

## Branching and commits

- `main` is protected: pull requests only, no direct pushes. Keep pull requests small and
  reviewable.
- Branch names: `feat/eco-tax`, `fix/core-reload`, `docs/readme`, `feat/teleport-homes`.
- Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/):
  `feat(eco): add transfer tax`, `fix(core): reset message cache on reload`,
  `docs(modrinth): refresh project pages`.
- **Prefer several small, focused commits over one large dump.** A commit that mixes a refactor
  with a behaviour change, or code with unrelated docs, is hard to review and hard to revert. Code,
  docs/locale updates and CI updates can land as separate commits in the same PR.
- Do not rewrite other people's commits or force-push shared branches.

## Versioning policy

- The whole suite shares one version in `gradle.properties` (`version=1.1.0-SNAPSHOT` while the
  current wave is in development). **Do not bump the version in feature or fix pull requests** —
  maintainers decide registration and tagging after a wave is complete.
- A feature is a minor release, a bug/security fix is a patch, and a breaking change (`2.0.0`) is
  reserved for a major release. Docs, CI, locale and refactor changes bump nothing.
- See [docs/roadmap.md](docs/roadmap.md) for the wave plan. When the version is frozen, keep it
  frozen; do not add release tags or Modrinth version numbers yourself.

## Code rules

- Java 21 language features are welcome. Sources compile with `release = 21` and
  `-Xlint:all,-processing,-serial,-this-escape`; fix warnings or suppress them narrowly with a
  comment.
- Formatting is enforced by Spotless (Eclipse formatter, tabs, trimmed whitespace, final newline).
  Run `./gradlew spotlessApply` before pushing; `./gradlew build` runs the format check.
- When adding a dependency that is not provided by Paper:
  1. Pin the version in `gradle/libs.versions.toml`.
  2. Add it to `shadowJar` and relocate it so it cannot clash with another plugin.
  3. Never shade libraries that Paper already provides (Adventure, Gson, SnakeYAML, Guava).
  4. Optional APIs (Vault, PlaceholderAPI, LuckPerms, NuVotifier, …) stay `compileOnly` or
     reflective and must never become hard dependencies.
- Never block the main thread on database or network I/O. Use the asynchronous `MaliksStorage` API
  and hop back with `api.scheduler().runSync(...)` only to talk to the server.
- Paper-specific classes belong in the module's plugin/bootstrap package or `maliks-core/plugin`.
  Code in `maliks-core/common` and the MaliksPerms `engine` package must stay Paper-free and
  unit-testable.
- A new module may only depend on `maliks-core:api` at compile time. Integration between modules
  goes through `MaliksServices` (`ClaimService`, `MenuService`, `ObjectiveTracker`, `PermsService`,
  `PunishmentService`, …), never through direct class references.
- Listeners and commands must handle reloads safely: re-read settings, rebuild caches, and cancel
  or restart scheduler tasks and database polls so two copies never run at once.
- Keep comments, Javadoc, log messages, config comments and commit messages in **English**. Only
  `messages/*.yml` translations carry other languages.
- Do not log secrets, full database URLs with credentials, or raw player private data.

## Adding or changing a module

Follow the layout used by `maliks-rewards`, `maliks-perms` and the older modules:

1. Create `maliks-<name>/src/main/java/dev/maliks/<name>/…` with `Maliks<Name>Plugin` as the main
   class, and add `include(":maliks-<name>")` to `settings.gradle.kts`.
2. Add `build.gradle.kts` using `id("maliks.paper-plugin")`, `base { archivesName.set("Maliks<Name>") }`,
   `compileOnly(project(":maliks-core:api"))`, and only test/compileOnly extras you need.
3. Add `plugin.yml` (`depend: [MaliksCore]`, optional `softdepend`, correct commands, permissions
   under `maliks.<module>.*`, `folia-supported: true`) and a commented `config.yml` with a
   `config-version`.
4. Keep all data in Core's shared datasource, with migrations under
   `src/main/resources/db/{sqlite,mysql,postgres}/V1__init.sql` (and subsequent versions) and a
   unique module namespace for the migration runner.
5. Add `messages/en_us.yml` and all 30 other bundled locale files under
   `src/main/resources/messages/`. Keys and MiniMessage tags must match `en_us.yml` exactly.
6. Register the plugin with `/maliks modules` through Core's module discovery (no manual edits to
   `/maliks`), and expose optional integrations only when the other plugin/service is present.
7. Add unit tests for the non-Paper logic (engine/services/parsers), especially SQL and concurrency
   paths.
8. Update: `README.md` module table, `docs/modules/<name>.md`, `docs/modrinth/maliks-<name>.md`,
   `docs/modrinth/README.md`, `docs/roadmap.md`, `CHANGELOG.md` under `[Unreleased]`,
   `scripts/modrinth-projects.json`, `scripts/smoke-test.ps1`, and the jar lists/checks in
   `.github/workflows/{build,integration,release}.yml`.

## Database changes

- Schema changes are always a **new** migration. Never edit a migration that has shipped.
- Provide one file per dialect: `db/sqlite/VN__name.sql`, `db/mysql/...`, `db/postgres/...`.
- Stay backwards compatible. Prefer adding a column plus a data backfill over dropping a column.
- Reserved words and identifier limits differ between SQLite, MySQL/MariaDB and PostgreSQL; check
  all three dialect files and any dialect-specific `ON CONFLICT` / upsert syntax.
- Add a test that runs the migration twice and asserts it is idempotent. Storage tests use SQLite
  in-memory/temporary files.

## Localization

- Locale identifiers use underscore form in file names and config values: `en_us`, `tr_tr`,
  `pt_br`, `zh_cn`, `he_il`, … (31 locales total, lowercase).
- `en_us.yml` is the source of truth. Every module ships all 31 files with identical keys and
  identical MiniMessage tags (placeholders such as `<player>` must remain in the translation).
- Never add untranslated English text as a placeholder unless it is intentional (for example
  command syntax or a brand name).
- Core's `MessageServiceTest` enforces 31 unique locales, alias resolution and key/tag parity for
  the Core bundle. When you edit a module bundle, run a parity check (or add a matching test) before
  opening the PR.
- Players see messages in their own client locale when `messages.player-locale` is enabled; test
  that your new message key resolves through the fallback chain `player locale → language alias →
  default locale → en_us`.

## Tests

- New business logic requires a unit test. Bug fixes should come with a regression test.
- Economy, storage, permissions and concurrency changes must cover race conditions and failure
  paths, not just the happy path.
- Real-server verification: `./scripts/smoke-test.ps1` (Windows, builds everything first) or the
  `integration.yml` GitHub Actions workflow (Linux, Paper 1.21.8 / 1.21.11 / 26.2 / 26.3).
- The integration workflow runs on pull requests that touch module/build paths,
  `workflow_dispatch` and a weekly schedule; a plain push to `main` does **not** trigger it. Run it
  manually when validating a release wave.
- Do not commit generated `build/` output, local server folders, `paper-*.jar` or logs.

## Pull request checklist

- [ ] `./gradlew build` is green and `./gradlew spotlessApply` was run
- [ ] Version in `gradle.properties` is unchanged unless a maintainer asked for a release bump
- [ ] New commands, permissions (`maliks.<module>.<action>`), config keys and placeholders are
      documented in `docs/modules/` and the matching `docs/modrinth/` page
- [ ] New message keys exist in `messages/en_us.yml` and in all 30 other bundled locales with
      identical tags
- [ ] `CHANGELOG.md` is updated under `[Unreleased]` (when the change is user-visible)
- [ ] Database changes ship per-dialect migrations and an idempotency test
- [ ] Optional integrations degrade gracefully when the other plugin is absent
- [ ] `scripts/smoke-test.ps1` and the workflow jar lists were updated if a module was added
- [ ] Breaking changes or migration notes are called out in the PR description
- [ ] No secrets, tokens, RCON passwords, database credentials or server files are committed
- [ ] Screenshots/log excerpts use dummy data, not real player names or private server details

## Repository security settings

Maintainers should keep the following GitHub settings enabled; they are part of the project's
security posture even though they cannot be expressed in a committed file:

- Branch protection on `main`: require pull requests, require the status checks (`Build`, `CodeQL`,
  `Dependency review`, `Scorecard`, and `Integration` where it runs on PRs), require linear history,
  block force pushes.
- **Dependabot alerts** and **Dependabot security updates** enabled.
- **Secret scanning** and **push protection** enabled.
- **Private vulnerability reporting** enabled so [SECURITY.md](SECURITY.md) has a working channel.
- **Grouped security updates** enabled so advisories arrive as one pull request instead of many.
- Actions restricted to verified marketplace publishers, with "Require approval for first-time
  contributors" enabled.

The committed workflows already cover part of this posture, so keep them working:

- Every `uses:` entry is pinned to a full commit SHA with the human-readable version in a trailing
  comment. Dependabot rewrites both when it opens an update, so review the SHA, not only the tag.
- `permissions` is set explicitly per workflow and per job; the default token starts read-only and
  is escalated only where a job genuinely needs it.
- `actions/checkout` runs with `persist-credentials: false`, so the token is not left behind in
  `.git/config` for later steps.
- `dependency-review.yml` blocks pull requests that introduce a high or critical advisory and
  comments the findings on the pull request. It reads the repository's dependency graph, so
  **Dependency graph** must stay enabled under Settings → Code security and analysis; without it
  the job fails with `Forbidden - .../dependency-review`.
- `scorecard.yml` publishes the OpenSSF Scorecard result weekly and on every push to `main`, so
  regressions in branch protection or dependency hygiene show up in code scanning.

## Reporting bugs and requesting features

Use the issue templates under `.github/ISSUE_TEMPLATE`. Include the output of `/maliks doctor` and
`/maliks modules`, the affected module versions, and the server/Java version; it removes most of
the back and forth. For security issues, follow [SECURITY.md](SECURITY.md) instead.
