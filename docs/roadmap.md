# Roadmap

Status: living document. Update it when a decision changes, not when a commit lands.

## Version policy

- **A feature is a minor release, a fix is a patch.** A new module or a visible feature never ships
  as `1.1.1`; that number is reserved for a real bug or security fix.
- **Commits do not decide versions, waves do.** Small pieces of work join the next wave instead of
  taking a version of their own.
- **No breaking change outside a major.** Config key removals, permission renames and behaviour
  changes belong to `2.0.0`.
- **At most one minor per month.** If a wave slips, it slips; the version does not move.
- **Docs, CI, locales and refactors do not bump anything.** They ride along with the next wave.

| Situation | Version |
| --- | --- |
| Bug or security fix in released code | `1.1.1`, `1.1.2`, … |
| New module or visible feature | `1.2.0`, `1.3.0`, … |
| Docs, CI, translation, refactor only | next wave, no version |
| Config or API break | `2.0.0` |

## Waves

| Version | Contents | Why together |
| --- | --- | --- |
| 1.1.0 | Moderation, Opt, AC, 31 locales | Released |
| 1.2.0 | Core claim + menu services, **MaliksRewards** | The services are only proven by a real consumer |
| 1.3.0 | **MaliksPerms** | The most invasive module; it deserves a version alone |
| 1.4.0 | **MaliksTeleport**, **MaliksKits** | Both reuse the menu and claim services |
| 1.5.0 | **MaliksStats**, **MaliksChat** | Stats feeds Rewards objectives; Chat renders Perms prefixes |
| 2.0.0 | Shop, Crates, and the Auth decision | Breaking changes collect here |

## Modules

| Module | State | Notes |
| --- | --- | --- |
| MaliksCore | shipped | Storage, migrations, messages, event bus, scheduler, services |
| MaliksEco | shipped | BigDecimal economy, idempotent transfers, Vault, PAPI |
| MaliksModeration | shipped | Punishments, filter, history, punishment API |
| MaliksOpt | shipped | Entity caps, hopper throttle, diagnostics |
| MaliksAC | shipped | Event-based reach, attack rate, killaura, speed |
| MaliksRewards | in development (1.2.0 wave, unreleased) | Daily streaks, condition rewards, quests, codes |
| MaliksPerms | in development (1.3.0 wave, unreleased) | Standalone groups, inheritance, tracks, contexts, Vault provider, LuckPerms import |
| MaliksTeleport | in development (1.4.0 wave, unreleased) | Homes, warps, tpa, spawn, rtp |
| MaliksKits | in development (1.4.0 wave, unreleased) | Shared cooldowns, permission tiers, one-time kits, preview menu |
| MaliksStats | planned 1.5.0 | Counters, leaderboards, placeholders |
| MaliksChat | planned 1.5.0 | Format, channels, mentions; filtering stays in Moderation |
| MaliksAuth | undecided | Separate security surface; see below |

## Decisions

- **MaliksPerms is standalone.** It does not depend on LuckPerms and does not build on it. It does
  offer a one-command import so a server can migrate.
- **MaliksAuth keeps its name in code and files**, so the module id, package and jar are consistent
  from day one even while the release plan is open.
- **Modrinth uploads are manual.** `scripts/publish-modrinth.ps1` never runs from CI; a human
  confirms the jar and the notes.
- **Auth is a separate security surface.** Storing credentials means Argon2id, rate limits, session
  binding and a disclosure process. If it ships, it ships late and with its own review, not inside a
  feature wave.

## Rewards design notes

- Every claim is a row in `reward_claims` with a unique `(uuid, reward_key, period_key)`. A double
  click, a reconnect or two servers cannot pay twice.
- Quest progress goes through an `ObjectiveTracker` interface in the Core API. MaliksStats provides
  one implementation; Rewards falls back to its own counters, so the two modules stay optional to
  each other.
- Vote rewards are optional. If NuVotifier is present, vote events feed the same objective tracker as
  every other quest. Without it, `/redeem` codes cover the same use case.

## Operational limits

Each new jar widens CI: the integration matrix boots four Paper versions, the smoke test loads every
jar, the release bundle grows and every module carries 31 locale files.

- From the sixth module on, only `1.21.11` and `26.3` boot the full suite.
- `1.21.8` and `26.2` boot Core plus the module under test.
- A pull request must stay under 30 minutes of CI.
