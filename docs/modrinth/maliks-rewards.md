# MaliksRewards

```yaml
name: MaliksRewards
slug: maliks-rewards
summary: Daily streaks, condition rewards, quest objectives and redeem codes backed by an idempotent claim ledger, with a chest menu, Vault money, placeholders and 31 locales.
categories: [gameplay, economy, management]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
  - maliks-eco (optional)
```

---

Rewards that cannot be paid twice, configured in one file and explained to players in their own
language.

## What it does

- **Daily login rewards** — streaks, a configurable reset hour and time zone, and streak tiers that
  stack extra money, commands or messages on top of the base grant.
- **Condition-based rewards** — unlock by permission, playtime or minimum balance; trigger on join
  or claim manually; once, daily, weekly or monthly.
- **Quest objectives** — break blocks, kill mobs, craft items, vote (NuVotifier) or feed any custom
  objective through the API. Progress is period-scoped and can auto-claim on completion.
- **Redeem codes** — `/redeem <code>` with one use per player, optional global usage limit, expiry
  and permission.
- **Rewards menu** — `/rewards` opens a chest menu with today's daily reward, quest progress and
  condition rewards; click to claim without typing a command.
- **Idempotent by design** — every claim is a row in the MaliksCore claim ledger keyed by
  `(player, reward key, period key)`. A double click, a reconnect or two servers cannot pay twice.
- **Works with or without an economy** — money is paid through Vault when a provider is available;
  console commands and MiniMessage lines always work.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 |
| Required | MaliksCore |
| Optional | Vault or MaliksEco (money rewards), PlaceholderAPI, NuVotifier (vote objective) |

## Installation

1. Install MaliksCore.
2. Drop `MaliksRewards.jar` into `plugins/`.
3. Optionally add MaliksEco or another Vault economy provider.
4. Restart and edit `plugins/MaliksRewards/config.yml`.

## Commands

| Command | Description |
| --- | --- |
| `/rewards [menu]` | Open the rewards menu (aliases `/rw`, `/daily`) |
| `/rewards daily` | Claim today's daily reward |
| `/rewards streak` | Show your login streak |
| `/rewards claim <id>` | Claim a quest or condition reward |
| `/rewards reload` | Reload config and messages (admin) |
| `/rewards reset <player>` | Reset a player's reward data (admin) |
| `/redeem <code>` | Redeem a code |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.rewards.menu` | true | Open the rewards menu |
| `maliks.rewards.daily` | true | Claim the daily reward |
| `maliks.rewards.quests` | true | View and claim quests |
| `maliks.rewards.redeem` | true | Use `/redeem` |
| `maliks.rewards.admin` | op | Reload and reset |

## Configuration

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

conditional:
  veteran:
    trigger: manual
    period: once
    conditions:
      - type: playtime-minutes
        value: 60
    money: 500

quests:
  auto-claim: false
  entries:
    stone-miner:
      objective: break.stone
      target: 64
      period: daily
      money: 100

codes:
  WELCOME:
    max-uses: 100
    money: 250
```

- Money is paid through Vault; commands run from the console; messages support MiniMessage.
- Conditions accept `permission`, `playtime-minutes` and `balance-min`.
- Objectives accept `break.<material>`, `kill.<entity>`, `craft.<material>`, `vote` and custom keys.
- Codes are case-insensitive and support `max-uses` and ISO-8601 `expires`.

## Placeholders

- `%maliks_rewards_streak%` — current daily streak
- `%maliks_rewards_daily_claimed%` — `true` when today's reward was claimed
- `%maliks_rewards_daily_available%` — `true` when today's reward is still open

## Notes

- Daily, weekly and monthly periods follow `time-zone` and `daily.reset-hour`.
- Without a Vault economy provider, money grants are skipped with a console warning; commands and
  messages still run.
- NuVotifier is optional; votes feed the `vote` objective through the same pipeline as other quests.
- All data lives in the MaliksCore database: `core_claims`, `rewards_streaks`,
  `rewards_objectives` and `rewards_code_uses`.

## Localization

All 31 suite locales, English by default, per-player locales supported.

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/rewards.md

## License

MIT.
