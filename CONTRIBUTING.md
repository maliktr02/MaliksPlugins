# Contributing

Thanks for taking the time to contribute. This document describes the rules that keep the suite
consistent, reviewable and safe to ship.

## Development environment

- **JDK 21** or newer
- The committed Gradle wrapper (`./gradlew`) — you do not need a local Gradle installation
- Any IDE with Java 21 support (IntelliJ IDEA or VS Code with the Java extension pack)

```bash
./gradlew build
./gradlew test
./gradlew spotlessApply
```

## Branching and commits

- `main` is protected: pull requests only, no direct pushes.
- Branch names: `feat/eco-tax`, `fix/core-reload`, `docs/readme`.
- Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/):
  `feat(eco): add transfer tax`, `fix(core): reset message cache on reload`.
- Keep commits focused. A commit that mixes a refactor with a behaviour change is hard to review
  and hard to revert.

## Code rules

- Java 21 language features are welcome. Sources are compiled with `release = 21`.
- When adding a dependency that is not provided by Paper:
  1. Pin the version in `gradle/libs.versions.toml`.
  2. Relocate it inside `shadowJar` so it cannot clash with another plugin.
  3. Never shade libraries that Paper already provides (Adventure, Gson, SnakeYAML, Guava).
- Never block the main thread on database or network I/O. Use the asynchronous `MaliksStorage`
  API and hop back with `api.scheduler().runSync(...)` only to talk to the server.
- Paper-specific classes belong in `maliks-core/plugin`. Code in `maliks-core/common` must stay
  Paper-free and unit-testable.
- A new module may only depend on `maliks-core:api` at compile time. Integration between modules
  goes through `MaliksServices`, never through direct class references.
- Keep comments, Javadoc and log messages in English.

## Database changes

- Schema changes are always a **new** migration. Never edit a migration that has shipped.
- Provide one file per dialect: `db/sqlite/VN__name.sql`, `db/mysql/...`, `db/postgres/...`.
- Stay backwards compatible. Prefer adding a column plus a data backfill over dropping a column.
- Add a test that runs the migration twice and asserts it is idempotent.

## Tests

- New business logic requires a unit test.
- Economy, storage and concurrency changes must cover race conditions, not just the happy path.
- Real-server verification: `./scripts/smoke-test.ps1` (Windows) or the `integration.yml`
  workflow (Linux).

## Pull request checklist

- [ ] `./gradlew build` is green
- [ ] `./gradlew spotlessApply` was run
- [ ] New commands and permissions are documented in `docs/`
- [ ] New message keys exist in `messages/en_us.yml` and in every one of the 30 other bundled
      locales (`tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`,
      `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`, `sv_se`, `da_dk`,
      `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`, `hr_hr`,
      `he_il`). Keep the MiniMessage tags identical between the English text and each translation;
      `MessageServiceTest` fails the build otherwise.
- [ ] `CHANGELOG.md` is updated
- [ ] Breaking changes or migration notes are called out in the PR description
- [ ] No secrets, tokens or server credentials are committed

## Repository security settings

Maintainers should keep the following GitHub settings enabled; they are part of the project's
security posture even though they cannot be expressed in a committed file:

- Branch protection on `main`: require pull requests, require status checks (`build`,
  `integration`, `CodeQL`, `Dependency review`, `Scorecard`), require linear history, block force
  pushes.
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

Use the issue templates under `.github/ISSUE_TEMPLATE`. Include the output of `/maliks doctor`,
the affected module versions and the server/Java version; it removes most of the back and forth.
