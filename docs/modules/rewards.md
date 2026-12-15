# MaliksRewards

Daily login rewards with streaks, condition-based rewards, quest-style objectives and redeem codes,
all backed by the MaliksCore claim ledger so no reward is ever paid twice.

**MaliksCore is required.** MaliksRewards also uses the Core claim and menu services; if either is
missing it disables itself instead of running half-configured. Vault, MaliksEco, PlaceholderAPI and
NuVotifier are optional integrations discovered at runtime.

## Features

- Daily login rewards with a streak counter, configurable reset hour and time zone, and streak
  tiers whose grants stack on top of the base grant.
- Condition-based rewards with `join` or `manual` triggers, gated by `permission`,
  `playtime-minutes` or `balance-min`, on `once`, `daily`, `weekly` or `monthly` periods.
- Quest objectives: `break.<material>`, `kill.<entity>`, `craft.<material>`, `vote` (NuVotifier) and
  custom keys fed through the API, with optional auto-claim and period-scoped progress.
- `/redeem <code>` codes with one use per player, optional global usage limit, expiry and permission.
- `/rewards` chest menu showing today's daily reward, quest progress and condition rewards.
- Every claim goes through the Core claim ledger (`ClaimService`), keyed by
  `(player, reward key, period key)`; a double click, reconnect or second server cannot pay twice.
- Money through Vault, console commands and MiniMessage lines, with `<player>`, `<uuid>`, `<streak>`,
  `<period>`, `<quest>`, `<reward>` and `<code>` placeholders.
- PlaceholderAPI expansion `%maliks_rewards_*%`.
- Bundled message files in all 31 locales, English (`en_us`) by default; players see their own
  client language when `messages.player-locale` is enabled.

## Installation

1. Copy `MaliksCore.jar` and `MaliksRewards.jar` into `plugins/`.
2. Optionally add `MaliksEco.jar` (or another Vault economy provider) for money rewards,
   PlaceholderAPI for placeholders and NuVotifier for vote objectives.
3. Start the server. `plugins/MaliksRewards/config.yml` is created on first run.
4. The rewards schema migration runs automatically on first start for SQLite, MySQL/MariaDB and
   PostgreSQL.

## Commands

| Command | Description |
| --- | --- |
| `/rewards` / `/rewards menu` | Opens the rewards menu. Aliases: `/rw`, `/daily`. |
| `/rewards daily` | Claims today's daily reward. |
| `/rewards streak` | Shows your current login streak. |
| `/rewards claim <id>` | Claims a completed quest or an eligible condition reward. |
| `/rewards reload` | Reloads config and messages. Requires `maliks.rewards.admin`. |
| `/rewards reset <player>` | Removes a player's reward claims, streak and code uses. Requires `maliks.rewards.admin`. |
| `/redeem <code>` | Redeems a code. |

## Permissions

| Permission | Default | Description |
| --- | --- | --- |
| `maliks.rewards.menu` | true | Open the rewards menu. |
| `maliks.rewards.daily` | true | Claim the daily reward. |
| `maliks.rewards.quests` | true | View and claim quests. |
| `maliks.rewards.redeem` | true | Use `/redeem`. |
| `maliks.rewards.admin` | op | Reload configuration and reset players. |

Each daily, condition, quest and code entry can also name its own `permission` node; an empty value
means everyone.

## Configuration

`plugins/MaliksRewards/config.yml`:

```yaml
config-version: 1

time-zone: UTC
auto-claim-on-join: true
join-delay-ticks: 20

daily:
  enabled: true
  reset-hour: 0
  permission: ''
  money: 100
  commands: []
  messages:
    - '<green>Daily reward claimed! Streak: <white><streak></white></green>'
  streak-tiers:
    - streak: 3
      money: 50
    - streak: 7
      money: 150
      commands: []

conditional:
  veteran:
    trigger: manual
    period: once
    permission: ''
    conditions:
      - type: playtime-minutes
        value: 60
    money: 500
    commands: []
    messages:
      - '<green>Veteran reward claimed!</green>'

quests:
  auto-claim: false
  entries:
    stone-miner:
      objective: break.stone
      target: 64
      period: daily
      permission: ''
      money: 100
      commands: []
      messages: []

codes:
  WELCOME:
    max-uses: 100
    expires: ''
    permission: ''
    money: 250
    commands: []
    messages: []
```

| Key | Description |
| --- | --- |
| `time-zone` | Zone used to calculate daily, weekly and monthly periods; invalid values fall back to `UTC`. |
| `auto-claim-on-join` | Run the join logic (daily claim and join-triggered condition rewards) after join. |
| `join-delay-ticks` | Delay before the join logic runs, so the player is fully loaded. |
| `daily.reset-hour` | Hour (0-23) at which a new daily period begins. |
| `daily.enabled` | Master switch for daily rewards. |
| `daily.streak-tiers` | Extra grants for streaks; every tier at or below the current streak is added to the base grant. |
| `conditional.<id>.trigger` | `join` grants automatically on join when conditions match; `manual` needs `/rewards claim <id>` or the menu. |
| `conditional.<id>.period` | `once`, `daily`, `weekly` or `monthly`. |
| `conditional.<id>.conditions` | List of `{ type, value }`; types are `permission`, `playtime-minutes` and `balance-min`. All must match. |
| `quests.auto-claim` | Claim completed quests automatically as soon as the target is reached. |
| `quests.entries.<id>.objective` | `break.<material>`, `kill.<entity>`, `craft.<material>`, `vote`, or any custom key fed through the API. |
| `quests.entries.<id>.target` | Progress required to complete the quest (at least 1). |
| `quests.entries.<id>.period` | `once`, `daily`, `weekly` or `monthly`; progress resets with each period, and the reward can be claimed once per period. |
| `codes.<CODE>.max-uses` | Global usage cap; `0` means unlimited. |
| `codes.<CODE>.expires` | ISO-8601 instant such as `2026-12-31T23:59:59Z`; empty means never. |

Each daily, condition, quest and code block accepts `money`, `commands` and `messages`. Write money
as a string or number; it is parsed as `BigDecimal` and paid through Vault. Commands run from the
console after the claim row is inserted.

> Codes are stored upper-cased. `/redeem welcome` and `/redeem WELCOME` are the same code.

## Join flow

When `auto-claim-on-join` is enabled, after `join-delay-ticks` the plugin:

1. Attempts the daily reward. If today's reward was already claimed, the player is not told again.
2. Attempts every `conditional` reward with `trigger: join`. Only a successful claim is announced.

## PlaceholderAPI

When PlaceholderAPI is installed, the `maliks_rewards` expansion is registered automatically:

| Placeholder | Description |
| --- | --- |
| `%maliks_rewards_streak%` | Current daily streak (0 when never claimed). |
| `%maliks_rewards_daily_claimed%` | `true` when today's daily reward was claimed. |
| `%maliks_rewards_daily_available%` | `true` when today's daily reward is still open. |

Values come from a cache refreshed on join, after each daily claim and on reload.

## Developer API

Resolve `dev.maliks.rewards.api.RewardsService` from the Core service registry:

```java
RewardsService rewards = api.services().find(RewardsService.class).orElse(null);
if (rewards == null) {
    return; // MaliksRewards is not installed.
}

rewards.addObjectiveProgress(player.getUniqueId(), "vote", 1)
        .thenRun(() -> api.scheduler().runSync(() -> player.sendMessage("Progress saved!")));
```

### Contract

```java
CompletableFuture<DailyStatus> dailyStatus(UUID player);
CompletableFuture<DailyClaimResult> claimDaily(UUID player);
CompletableFuture<List<QuestStatus>> quests(UUID player);
CompletableFuture<QuestClaimResult> claimQuest(UUID player, String questId);
CompletableFuture<CodeResult> redeemCode(UUID player, String code);
CompletableFuture<Void> addObjectiveProgress(UUID player, String objective, long amount);
```

`addObjectiveProgress` also works for objectives no built-in listener feeds, such as
`custom.vote` or a stat from another plugin, and triggers auto-claim when configured.

### ObjectiveTracker

Quest progress goes through `dev.maliks.api.objective.ObjectiveTracker`. MaliksRewards registers its
own JDBC implementation (`rewards_objectives`) only when no other module has already registered a
tracker, so a future MaliksStats can provide the shared implementation without either module
depending on the other.

## Data model

| Table | Purpose |
| --- | --- |
| `core_claims` | Core claim ledger (`uuid`, `reward_key`, `period_key` primary key, timestamp). |
| `rewards_streaks` | Last daily period and current streak per player. |
| `rewards_objectives` | Quest objective counters per `(uuid, objective, period_key)`. |
| `rewards_code_uses` | Global usage count per code. |

Rewards migration files: `db/sqlite/V1__init.sql`, `db/mysql/V1__init.sql`,
`db/postgres/V1__init.sql`. Core claims live in `maliks-core/common`: `db/<dialect>/V1__claims.sql`.

## Consistency and safety

- The claim ledger primary key makes reward grants idempotent; the streak row is only updated by the
  request that inserted the claim.
- Code usage is reserved with a conditional `UPDATE ... WHERE uses < ?` (or an upsert for unlimited
  codes). If the reservation fails, the player's claim row is revoked so the code can still be
  redeemed after a top-up.
- Quest progress increments run inside a transaction so the returned amount includes the increment
  that was just applied.
- All storage work is asynchronous; grants and messages hop back to the main thread through the Core
  scheduler.

## Optional integrations

- **Vault / MaliksEco** — the economy provider is looked up on each grant, so either load order
  works. Without an economy provider, money grants are skipped and a warning is logged.
- **NuVotifier** — the vote event is loaded reflectively; when present, votes add progress to the
  `vote` objective. Without it, `/redeem` codes cover the same use case.
- **PlaceholderAPI** — expansion registered when present.

## Troubleshooting

| Symptom | Cause and fix |
| --- | --- |
| "MaliksCore not found" or claim/menu services missing | Install a MaliksCore build that includes the claim and menu services; it must load before MaliksRewards. |
| Money rewards are not paid | No Vault economy provider is installed or no provider accepted the deposit; check the console warning. |
| Daily reward is still locked after claiming | The daily period uses `time-zone` and `daily.reset-hour`. Check both values. |
| Quest progress does not move | Confirm the objective string matches the event, e.g. `break.stone` for stone blocks or `kill.zombie` for zombies. |
| A code is rejected as exhausted | The global `max-uses` limit was reached. Raise it or issue a new code. |
| `/rewards reset` cannot find a player | The player must be online or cached on the server. |

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Core documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/core.md
