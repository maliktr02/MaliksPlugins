# MaliksBackpack

Database-backed storage chests you can actually rearrange: the window behaves
like an ender chest (free item movement) while the contents live in database
rows, so they survive deaths, worlds and restarts.

- Namespace: `maliks.backpack` · Jar: `MaliksBackpack.jar`
- Depends on MaliksCore (the `VirtualInventoryService` and the storage pool).

## How the window works

```
/backpack          →  rows loaded  →  virtual chest opens (contents as items)
you move items     →  vanilla rules; the window is not a menu
you close / quit   →  one save: rows for the backpack are replaced in a
                      single transaction (last closed window wins)
server stops       →  open windows are closed and their saves awaited
                      before the database shuts down
```

Windows are opened through Core's `VirtualInventoryService`, which guarantees
the contents come back exactly once — close, logout or shutdown — so items can
never be lost in a forgotten window. The window itself is not a world entity:
hoppers, mobs and explosions cannot reach it.

## Storage

Items live in `backpack_items (owner, backpack, slot, item)` with one YAML
blob per slot, created through the Core migration path on SQLite, MySQL or
PostgreSQL. A save deletes and rewrites the player's rows for one backpack
inside a single transaction. Blobs use `YamlConfiguration` item serialization,
so they are bound to the server version family; corrupt blobs decode to empty.

## Commands

| Command | Description |
| --- | --- |
| `/backpack` | Open the `default` backpack |
| `/backpack list` | List the backpacks you can open |
| `/backpack <name>` | Open one specific backpack |
| `/backpack ender` | Open the vanilla ender chest |
| `/backpack reload` | Reload config and messages (`maliks.backpack.admin`) |

`/bp` and `/bag` are aliases.

## Permissions

| Node | Default | Description |
| --- | --- | --- |
| `maliks.backpack.use` | true | Open the backpacks the player has access to |
| `maliks.backpack.admin` | op | `/backpack reload` |

## Configuration

Backpacks are declared under `backpacks.<id>`:

| Key | Default | Description |
| --- | --- | --- |
| `display` | `<dark_green>id</dark_green>` | MiniMessage window title |
| `rows` | `6` | 1–6 chest rows (clamped); a shrunk window still grows back to show stored rows |
| `permission` | none | Optional extra node required on top of `maliks.backpack.use` |

The shipped config defines an open `default` backpack (6 rows) and a
`gold` one gated behind `maliks.backpack.gold`. Deleting the whole section
still leaves a usable `default`.

## Notes and limitations

- Items only live in the database while the window is closed; the last
  closing write wins, so two servers should not open the same backpack at the
  same time.
- Opening a window while one is already open asks you to close the current
  window first; reopening after closing is safe (saves are chained per player).
- Item blobs are version-bound like MaliksAuction's; collect and restash
  before a major server upgrade.
- The vanilla ender chest (`/backpack ender`) is owned by the server; this
  module only opens it.

## Troubleshooting

- **"update MaliksCore" on enable** — `VirtualInventoryService` ships with
  Core 1.3+; update the core jar.
- **"could not be saved" message** — the database rejected the write; the
  items are still in your open window history on the server log, stay online
  and the next close retries.
- **Items vanished after shrinking rows** — they did not: the window simply
  grows back to the largest stored slot; set the rows back.
