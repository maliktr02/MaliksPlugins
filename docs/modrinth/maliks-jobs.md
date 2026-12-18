# MaliksJobs

```yaml
name: MaliksJobs
slug: maliks-jobs
summary: XP jobs fed by activity statistics, with Vault pay and level bonuses, 31 locales.
categories: [gameplay]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Jobs that listen to your statistics.** MaliksJobs turns the MaliksStats
activity feed into XP and money for a selected job — it registers no block or
entity listeners of its own, so one activity event powers both your
leaderboards and your economy. Level rewards are idempotent through a claim
ledger, and job leaderboards are plain statistics queries.

## Why MaliksJobs?

- **Single source of truth.** Blocks mined, mobs killed, fish caught are
  counted once by MaliksStats; jobs subscribe to those events instead of
  duplicating listeners.
- **Crash-honest payouts.** Level-up rewards go through an idempotent claim
  ledger — restarts and duplicate events never pay twice.
- **No economy lock-in.** Money flows through Vault (MaliksEco or any Vault
  provider); without one, XP still works and nothing breaks.

## Features

- **Config-defined jobs** — counter patterns (exact ids or wildcards) mapped to
  XP and money, per-job level curves, caps and permission gates.
- **Per-level bonuses** — unlock permission nodes (attached live via Bukkit
  attachments) and level-up money rewards.
- **Chest-menu browser** — browse every job, read progress, join with a click.
- **Leaderboards** — `/jobs top <job>` served from mirrored Stats counters.
- **Admin tools** — `/jobs cheat` to fix progress, full tab completion.
- **31 locales** for its messages.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| Strongly recommended | MaliksStats (the XP source), Vault/MaliksEco (pay) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core)
   (and [MaliksStats](https://modrinth.com/plugin/maliks-stats) for earning).
2. Drop `MaliksJobs.jar` into `plugins/`.
3. Shape `jobs:` in the config, then `/jobs reload`.

## Commands

| Command | Description |
| --- | --- |
| `/jobs [browse]` | Open the job browser |
| `/jobs info [job]` | Job details and join button |
| `/jobs select <job>` / `/jobs leave` | Pick or drop your job |
| `/jobs top <job> [limit]` | XP leaderboard |
| `/jobs cheat <player> <job> <xp>` | Set XP (admin) |
| `/jobs reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.jobs.use` | true | Browse, select and level jobs |
| `maliks.jobs.top` | true | View job leaderboards |
| `maliks.jobs.admin` | op | Cheat and reload |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `flush-seconds` | `30` | Progress flush interval |
| `mirror-prefix` | `jobs-xp.` | Leaderboard counter prefix |
| `default-curve.*` | 100/50/50 | Base XP, growth XP, max level |
| `jobs.<id>.*` | — | Display, icon, sources, rewards, bonuses |

## Notes and limitations

- One job per player; only the selected job earns.
- Action money is summed per flush, not paid per action.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksJobs/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/jobs.md](../modules/jobs.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
