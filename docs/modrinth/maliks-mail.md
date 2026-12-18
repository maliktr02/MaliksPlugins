# MaliksMail

```yaml
name: MaliksMail
slug: maliks-mail
summary: Offline messaging with once-claimable money attachments, database-backed, 31 locales.
categories: [administration, gameplay]
loaders: [paper, purpur, folia]
game-versions: [1.21.8, 1.21.9, 1.21.10, 1.21.11]
license: MIT
dependencies:
  - maliks-core (required)
```

---

**Mail that survives restarts — and pays exactly once.** MaliksMail stores
messages in the database so offline players get them on their next join, and
lets senders attach money through Vault: the recipient's first read claims the
payout atomically, so neither a double click nor a crash pays the same message
twice.

## Why MaliksMail?

- **Crash-honest money.** The payout is a single atomic claim flag on the
  message row — idempotent by construction, no ledger to reconcile.
- **Nothing is lost.** Messages and their money ride the normal Core storage
  (SQLite/MySQL/PostgreSQL), not in-memory mailboxes that die with the server.
- **Fits the suite.** Notices use the shared message service in all 31
  locales; money flows through Vault, so MaliksEco or any provider works.

## Features

- **Text mail to anyone** — `/mail send <player> <text>`, online or not.
- **Money attachments** — withdrawn from the sender immediately, claimed by
  the recipient on first read; a failed deposit releases the claim.
- **Paged inbox** — newest-first listing, full-text open view, unread notice
  shortly after join.
- **Housekeeping** — `/mail delete <id>` and `/mail clear`, always scoped to
  the recipient's own messages.
- **31 locales** for its messages.

Item attachments are intentionally out of scope for v1.

## Requirements

| Component | Requirement |
| --- | --- |
| Server | Paper 1.21.8 → 26.x, Purpur, Folia |
| Java | 21 on 1.21.x, 25+ on 26.x |
| Required | MaliksCore (same suite version) |
| For money mail | Any Vault economy (e.g. MaliksEco) |

## Installation

1. Install [MaliksPlugins MaliksCore](https://modrinth.com/plugin/maliks-core).
2. Drop `MaliksMail.jar` into `plugins/`.
3. Adjust `plugins/MaliksMail/config.yml`, then `/mail reload`.

## Commands

| Command | Description |
| --- | --- |
| `/mail send <player> <text>` | Message any player who has ever joined |
| `/mail money <player> <amount>` | Send money claimed on first read |
| `/mail read [page]` | Paged inbox |
| `/mail open <id>` | Open a message and claim its money |
| `/mail delete <id>` / `/mail clear` | Remove your mail |
| `/mail reload` | Reload config and messages (admin) |

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.mail.use` | true | Send, read and delete own mail |
| `maliks.mail.admin` | op | Reload |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `max-body-length` | `256` | Longest accepted message |
| `page-size` | `8` | Messages per inbox page |
| `notify-on-join` | `true` | Unread notice after join |

## Notes and limitations

- Deleting a message with unclaimed money forfeits that money.
- Money is stored in whole cents; Vault providers with finer precision round
  on claim.

## Localization

The module ships all 31 suite locales: `en_us` (default), `tr_tr`, `es_es`, `de_de`, `pt_br`,
`ru_ru`, `fr_fr`, `pl_pl`, `zh_cn`, `it_it`, `nl_nl`, `uk_ua`, `ko_kr`, `ja_jp`, `id_id`, `vi_vn`,
`cs_cz`, `hu_hu`, `sv_se`, `da_dk`, `no_no`, `fi_fi`, `ro_ro`, `el_gr`, `ar_sa`, `fa_ir`, `th_th`,
`hi_in`, `bg_bg`, `hr_hr` and `he_il`. Override any file in
`plugins/MaliksMail/messages/<locale>.yml`; missing keys fall back to `en_us`.

## Links

- Source and issues: [github.com/maliktr02/MaliksPlugins](https://github.com/maliktr02/MaliksPlugins)
- Full documentation: [docs/modules/mail.md](../modules/mail.md)
- MaliksCore: [modrinth.com/plugin/maliks-core](https://modrinth.com/plugin/maliks-core)

## License

MIT. See [LICENSE](../../LICENSE) for the full text and third-party licensing notes.
