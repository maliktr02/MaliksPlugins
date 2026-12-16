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

**Rewards that cannot be paid twice, configured in one file and explained to players in their own
language.** Daily streaks, condition rewards, quests and redeem codes all run on Core's claim
ledger.

## Why MaliksRewards?

- **Idempotent by design.** Every claim is a row in Core's `core_claims` ledger keyed by
  `(player UUID, reward key, period key)`. A double click, reconnect or second server cannot pay
  twice.
- **No extra economy plugin needed.** Money is paid through Vault when a provider (MaliksEco or
  another Vault economy) is present; console commands and MiniMessage messages always work.
- **Player-facing polish.** `/rewards` opens a chest menu with today's daily reward, quest progress
  and condition rewards — click to claim without typing commands.
- **Translates itself.** All 31 suite locales, with each player seeing messages in their own client
  language.

## Features

- **Daily login rewards** — streaks, configurable reset hour and time zone, and streak tiers whose
  grants stack on top of the base grant.
- **Condition-based rewards** — unlock by permission, playtime or minimum balance; trigger on join
  or claim manually; once, daily, weekly or monthly periods.
- **Quest objectives** — break blocks, kill mobs, craft items, vote (NuVotifier) or feed any custom
  objective through the API. Progress is period-scoped and can auto-claim on completion.
- **Redeem codes** — `/redeem <code>` with one use per player, optional global usage limit, expiry
  and permission.
- **Rewards menu** — `/rewards` opens a chest menu with daily status, quest progress and condition
  rewards.
- **Vault money** — optional; without a provider, money grants are skipped with a warning while
  commands and messages still run.
- **API and placeholders** — `RewardsService` via Core's service registry plus
  `%maliks_rewards_streak%`, `%maliks_rewards_daily_claimed%` and
  `%maliks_rewards_daily_available%`.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Optional | Vault economy (MaliksEco or another provider) for money rewards, PlaceholderAPI, NuVotifier for the `vote` objective |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksRewards.jar` into `plugins/`.
3. Optionally install [MaliksEco](https://modrinth.com/plugin/maliks-eco) or another Vault economy
   provider for money rewards.
4. Restart and edit `plugins/MaliksRewards/config.yml`.
5. Run `/rewards` in game to open the menu.

If MaliksCore's claim or menu service is unavailable, MaliksRewards disables itself instead of
running half-configured.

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
      messages:
        - '<green>Quest complete: <white>Stone Miner</white>!</green>'
    zombie-hunter:
      objective: kill.zombie
      target: 10
      period: daily
      money: 150

codes:
  WELCOME:
    max-uses: 100
    expires: ''
    permission: ''
    money: 250
    commands: []
    messages:
      - '<green>Welcome! Your code was redeemed.</green>'
```

### Configuration reference

| Section | Details |
| --- | --- |
| `time-zone` | Java time zone used for daily, weekly and monthly period keys. |
| `auto-claim-on-join` / `join-delay-ticks` | Run daily and join-triggered rewards shortly after join. |
| `daily` | Base grant (`money`, `commands`, `messages`), optional `permission`, `reset-hour` (0–23) and stacking `streak-tiers`. |
| `conditional.<id>` | `trigger: join` or `manual`; `period: once`, `daily`, `weekly` or `monthly`; conditions: `permission`, `playtime-minutes`, `balance-min`. |
| `quests` | `auto-claim` plus entries keyed by quest id with `objective`, `target`, `period` and grants. Objectives: `break.<material>`, `kill.<entity>`, `craft.<material>`, `vote` or custom keys via the API. |
| `codes.<CODE>` | `max-uses` (0 = unlimited), ISO-8601 `expires`, optional `permission` and grants. Codes are case-insensitive; keys are upper-cased automatically. |

Grant fields:

- `money` — paid through Vault; skipped with a console warning if no provider is installed.
- `commands` — console commands; `<player>`, `<uuid>`, `<streak>`, `<period>` are replaced.
- `messages` — MiniMessage lines sent to the player; `<streak>` is replaced in daily messages.

Commands must be operator-authored; player chat is never interpolated into a command template.

## How claim periods work

- Daily/weekly/monthly periods are calculated from `time-zone` and `daily.reset-hour`. Changing
  either shifts future period keys; existing claims remain recorded and are not paid again for the
  same key.
- A reward claim is recorded in Core's claim ledger (`core_claims`) together with
  `rewards_streaks`, `rewards_objectives` and `rewards_code_uses`. If the ledger insert conflicts,
  nothing is granted.
- Multiple servers sharing one MaliksCore database share the same claim ledger, so a player cannot
  claim the same daily reward on two servers.

## Placeholders

| Placeholder | Description |
| --- | --- |
| `%maliks_rewards_streak%` | Current daily login streak |
| `%maliks_rewards_daily_claimed%` | `true` when today's reward has been claimed |
| `%maliks_rewards_daily_available%` | `true` when today's reward is still available |

## Integrations and API

- **Vault / MaliksEco** — money grants; no compile dependency on MaliksEco.
- **PlaceholderAPI** — placeholders above.
- **NuVotifier** — optional; votes advance the `vote` objective through the same pipeline as other
  quests.
- **MaliksRewards API** — `dev.maliks.rewards.api.RewardsService` registered through Core's service
  registry for status queries, manual claims, code redemption and custom objectives.

## Localization

All 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`, `ru_ru`, `fr_fr`,
`pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`, `cs_cz`, `hu_hu`,
`sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`, `hi_in`, `bg_bg`,
`hr_hr`, `he_il`. Override files in `plugins/MaliksRewards/messages/`. Players see their own client
language when `messages.player-locale` is enabled.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| Money reward not paid | Install a Vault economy provider (for example MaliksEco) and check the console for a warning. |
| `/rewards` menu does not open | Ensure MaliksCore is enabled; Rewards disables itself if Core's menu or claim service is missing. |
| Quest progress not advancing | Confirm the objective string (`break.stone`, `kill.zombie`, …), the material/entity name and the period scope. |
| Code rejected | Codes are case-insensitive; check `max-uses`, `expires`, the code's optional `permission` and whether the player already redeemed it. |
| Daily resets at the wrong hour | Set `time-zone` and `daily.reset-hour` to match your community. |

## Links

- Source and issues: https://github.com/maliktr02/MaliksPlugins
- Documentation: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/modules/rewards.md
- Roadmap: https://github.com/maliktr02/MaliksPlugins/blob/main/docs/roadmap.md

## License

MIT — see the repository `LICENSE` file for scope and third-party notices.
