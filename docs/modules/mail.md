# MaliksMail

Offline messaging for the suite: messages live in the database, so they reach
players whenever they next join, and money can ride a message from sender to
recipient without ever touching the ground as an item.

- Namespace: `maliks.mail` · Jar: `MaliksMail.jar`
- Depends on MaliksCore. Money mail needs a Vault provider (MaliksEco or any
  Vault economy); without one, plain text mail still works.

## How money mail works

Money never sits in limbo twice:

```
/mail money bob 50  →  50 withdrawn from you NOW  →  row stored with 5000 cents
bob joins, /mail open 3  →  claimed flag flips (atomically)  →  50 deposited to bob
```

The payout claim is a single `UPDATE mail_messages SET claimed = 1 WHERE id = ?
AND claimed = 0`, so only one read ever wins the money — a double click, a
restart mid-read, or two servers sharing a database cannot pay twice. If the
deposit itself fails (no provider yet), the claim is released and bob can read
the mail again later.

Item attachments are deliberately **not** part of v1; item serialization is its
own decision, revisited with Backpack.

## Storage

Messages go to `mail_messages (id, sender, recipient, body, money_cents,
created_at, read_at, claimed)` through the Core migration path on SQLite,
MySQL or PostgreSQL. Money is stored in whole cents to dodge float drift. All
reads and writes are async; the inbox query is indexed by `(recipient, id)`.

## Commands

| Command | Description |
| --- | --- |
| `/mail send <player> <text>` | Message anyone who has ever joined |
| `/mail money <player> <amount>` | Withdraw now, recipient claims on first read |
| `/mail read [page]` | Paged inbox listing (newest first) |
| `/mail open <id>` | Read one message in full and claim its money |
| `/mail delete <id>` | Delete one of your messages |
| `/mail clear` | Delete your whole inbox |
| `/mail reload` | Reload config and messages (`maliks.mail.admin`) |

Unread mail is announced a couple of seconds after join (`notify-on-join`).

`/msgmail` and `/letter` are aliases.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.mail.use` | true | Send, read and delete own mail |
| `maliks.mail.admin` | op | `/mail reload` |

## Configuration

| Key | Default | Description |
| --- | --- | --- |
| `max-body-length` | `256` | Longest accepted message (clamped 10–1000) |
| `page-size` | `8` | Messages per `/mail read` page (clamped 1–50) |
| `notify-on-join` | `true` | Announce unread mail after join |

## Notes and limitations

- Deleting a message that still carries unclaimed money burns that money —
  delete with care; the sender is already withdrawn.
- Body text is stored and displayed as plain text; MiniMessage tags inside
  player-written bodies are not rendered.
- The sender name shown is resolved from the server's player cache at read
  time.

## Troubleshooting

- **`/mail money` refuses** — no Vault provider registered; text mail is
  unaffected.
- **Money mail reads but pays nothing** — the deposit failed (provider gone);
  the claim was released, so try again once an economy is up.
- **No join notice** — `notify-on-join: false`, or the mail was already read.
