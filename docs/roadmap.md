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
| 1.2.0 | Core claim + menu services, **MaliksRewards**, **MaliksPerms**, **MaliksTeleport**, **MaliksKits**, **MaliksAudit**, **MaliksTab**, **MaliksShop**, **MaliksNpc**, **MaliksBridge** | Everything built between releases joins one public wave; modules do not each take a minor of their own |
| 1.3.0 | **MaliksStats**, **MaliksChat** | Stats feeds Rewards objectives; Chat renders Perms prefixes |
| 2.0.0 | MaliksPack (custom items), Crates, and the Auth decision | Breaking changes collect here |

Nothing inside a wave takes a version of its own; the wave ships once, when all its modules are
green. The build order inside 1.2.0 is a work order, not a release order: Audit → Tab → Shop →
Npc → Bridge. Audit goes first because later modules log through it; Tab is the most independent;
Shop reuses Eco and the menu service; Npc builds on Shop/Rewards menus; Bridge lands last because
it touches chat and moderation at the same time.

## Modules

| Module | State | Notes |
| --- | --- | --- |
| MaliksCore | shipped | Storage, migrations, messages, event bus, scheduler, services |
| MaliksEco | shipped | BigDecimal economy, idempotent transfers, Vault, PAPI |
| MaliksModeration | shipped | Punishments, filter, history, punishment API |
| MaliksOpt | shipped | Entity caps, hopper throttle, diagnostics |
| MaliksAC | shipped | Event-based reach, attack rate, killaura, speed |
| MaliksRewards | shipped (1.2.0) | Daily streaks, condition rewards, quests, codes |
| MaliksPerms | shipped (1.2.0) | Standalone groups, inheritance, tracks, contexts, Vault provider, LuckPerms import |
| MaliksTeleport | shipped (1.2.0) | Homes, warps, tpa, spawn, rtp |
| MaliksKits | shipped (1.2.0) | Shared cooldowns, permission tiers, one-time kits, preview menu |
| MaliksAudit | shipped (1.2.0) | Block/command/chat/session history, `/audit` queries, retention purge |
| MaliksTab | shipped (1.2.0) | Tab header/footer, group sorting, prefix/suffix, ping |
| MaliksShop | shipped (1.2.0) | Menu-driven buy/sell, dynamic prices, purchase limits |
| MaliksNpc | shipped (1.2.0) | Static NPCs on public API only, click actions, menu entry points |
| MaliksBridge | shipped (1.2.0) | DiscordSRV-soft chat and punishment bridge; no bot token of its own |
| MaliksStats | planned (1.3.0 wave) | Counters per period, leaderboards, placeholders; `StatsService` contract in Core API |
| MaliksChat | planned (1.3.0 wave) | Channels, group formats, mentions; filtering stays in Moderation |
| MaliksScoreboard | planned (1.3.0 wave) | Animated sidebar via scoreboard objectives, per-group layouts, config-only |
| MaliksJobs | planned (1.3.0 wave) | Job XP fed by Stats counters, Vault income, level bonuses through Perms |
| MaliksAFK | planned (1.3.0 wave) | Idle detection, anons through Chat formats, pauses the Stats playtime clock |
| MaliksMail | planned (1.3.0 wave) | Offline messages and money attachments, once-claimable through the Core ledger |
| MaliksAuction | planned (1.3.0 wave) | Player-to-player market with escrowed Vault money, items stored in the database |
| MaliksBackpack | planned (1.4.0) | Database-backed storage chests with free item movement through Core's `VirtualInventoryService` |
| MaliksPack | planned 2.0.0 | Custom items through item model definitions and resource pack handling |
| MaliksAuth | undecided | Separate security surface; see below |
| MaliksBoosters / Broadcast | undecided | 1.4.0 candidates after the 1.3.0 wave settles |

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
- **Audit is the suite's single log target.** The `AuditService` contract lives in the Core API;
  MaliksAudit implements it. Shop, Npc and Bridge record through the contract and fall back to a
  no-op when Audit is absent, so no module ever hard-depends on Audit.
- **MaliksNpc stays on the public API.** NPCs are armour stands with player heads; no NMS and no
  fake-player packets. That keeps MaliksAC free of spoofed-player false positives and keeps the
  1.21 → 26.x compatibility promise intact.
- **MaliksBridge does not own a bot.** Discord access goes through DiscordSRV as a soft dependency:
  chat is bridged both ways, punishments sync through `PunishmentService`, and account linking stays
  in DiscordSRV. Without DiscordSRV the module reports itself disabled and changes nothing.
- **MaliksPack is deferred to 2.0.0.** Full custom items need item model definitions, a resource
  pack pipeline and a client-side asset story; none of that fits the "small jar, no shaded
  dependencies" rule without its own design round.
- **The 1.3.0 wave is Stats, Chat, Scoreboard, Jobs, AFK, Mail and Auction, in that order.**
  Stats first because it is the counter and playtime clock the others read; Jobs scores XP from
  Stats counters instead of registering its own block and entity listeners; AFK pauses the Stats
  clock; Chat carries the formatting, mentions and anons that Mail and AFK reuse.
- **Stats and Mail money flows are ledger-backed.** The `StatsService` read contract lives in the
  Core API like `AuditService`, and Mail attachments plus Auction escrow go through the Core claim
  ledger so a payout, refund or collect happens at most once per row.
- **Auction stores items in the database, never as entities.** Serialized item stacks, plain
  stacks only — the same serialization discipline MaliksShop's sell side uses — with expiry
  handled by a scheduler sweep instead of dropped-item physics.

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

- Every pull request boots `Core + the module under review` on all four Paper versions.
- The full suite boots on `1.21.11` and `26.4` weekly and on every release candidate.
- A pull request must stay under 30 minutes of CI.
