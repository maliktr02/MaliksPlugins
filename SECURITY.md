# Security Policy

MaliksPlugins takes security reports seriously, especially for the economy, permissions and
reward-claim code paths where a bug can duplicate money, escalate privileges or corrupt data on a
live server.

## Supported versions

Only the latest published release and the current `main` development snapshot receive security
fixes. All modules share one suite version, so a fix ships for every module together.

| Version | Supported |
| --- | --- |
| Latest published release (`v1.1.x` line) | ✅ Security fixes |
| `main` (`1.1.0-SNAPSHOT` development builds) | ✅ Best effort, fix first |
| Older releases and unversioned forks | ❌ |

Because modules share one database schema and version number, do not mix module JARs from
different suite versions. Upgrade or roll back the whole `plugins/Maliks*.jar` set together.

## Reporting a vulnerability

Please **do not** open a public issue, discussion or pull request for a suspected vulnerability.

Preferred channel:

1. Use GitHub's **private vulnerability reporting**:
   **Security** tab → **Report a vulnerability** on
   <https://github.com/maliktr02/MaliksPlugins/security/advisories/new>.
2. If the advisory form is unavailable, open a minimal public issue that only asks the maintainer
   for a private contact channel; do not include exploit details, affected servers or player data.

Include as much of the following as you can:

- Affected module(s), suite version and the exact JAR names; `/maliks version`, `/maliks modules`
  and `/maliks doctor` output help.
- Server implementation and version (Paper, Purpur, Folia; 1.21.8 → 26.x), Java version, database
  type and version, and any installed optional plugins (Vault, PlaceholderAPI, LuckPerms,
  NuVotifier).
- Relevant configuration keys with secrets removed (`op-bypass`, `unmapped-permissions`,
  storage settings, permission nodes, reward codes, chat-filter settings).
- Step-by-step reproduction, a proof of concept, or a minimal test case.
- Impact assessment: data exposure, privilege escalation, balance duplication, reward duplication,
  remote code execution, denial of service, or cross-server leakage.
- Any suggested fix, mitigation or workaround.

**Never include** database passwords, RCON passwords, API tokens, private player data or
unredacted `config.yml` secrets in a report. If a secret was exposed publicly, rotate it
immediately.

### What to expect

| Stage | Target |
| --- | --- |
| Acknowledgement of the report | Within 48 hours |
| Initial assessment and severity triage | Within 7 days |
| Status update while a fix is in progress | At least every 7 days |
| Coordinated disclosure | Default 90 days, or earlier once a fixed release is available |

Once a fix is released we publish a GitHub Security Advisory, credit the reporter unless they ask to
stay anonymous, and reference the fixed version. We follow coordinated disclosure: please give us a
reasonable window to ship a fix before publishing details.

## Scope

### In scope

- **MaliksEco:** balance manipulation, negative or fractional amount bypasses, transfer
  duplication, tax or limit bypasses, race conditions in concurrent `/pay` or SQL updates, and
  Vault-provider inconsistencies.
- **MaliksRewards:** claiming a daily, condition, quest or redeem-code reward more than once per
  period, ledger bypass, code-limit/expiry/permission bypass, quest-progress forgery, and
  cross-server claim races.
- **MaliksPerms:** permission bypass through wildcard/context/expiry/inheritance/track resolution,
  unauthorized `/perms` mutations, Vault or PlaceholderAPI bridge bypass, snapshot/sync races that
  grant a stale permission, unsafe LuckPerms import handling, and failure to restore the Bukkit
  `Permissible` on disable or quit.
- **MaliksModeration:** punishment bypass (ban/mute evasion, temp duration mis-parsing), chat
  filter bypass that is unexpectedly trivial, unauthorized history access, and pre-login ban
  enforcement gaps.
- **MaliksCore:** SQL injection, migration runner issues, unsafe dynamic SQL, path traversal in
  message/config loading, permission-boundary gaps in `/maliks`, claim-ledger duplication,
  menu-click bypass or item theft through menus, and service/API exposure to unauthorized plugins.
- **All modules:** unsafe deserialization, arbitrary file read/write, remote code execution through
  configuration, message or placeholder handling, command injection in operator-configured
  console commands, secret leakage in logs or diagnostics, and supply-chain problems in the build
  (dependency confusion, tampered artifacts, unpinned actions).

### Out of scope

- Issues that require an already-compromised server, console access, filesystem access or full
  operator permissions.
- Deliberate administrator configuration, including `op-bypass: true`, `unmapped-permissions: true`
  or a wildcard `*` grant to a player who should not have it.
- Missing rate limits on intentionally public commands or features explicitly documented as
  best-effort.
- Vulnerabilities in Paper, Purpur, Folia, LuckPerms, Vault, PlaceholderAPI, NuVotifier or other
  third-party software. Report those upstream; we will update our integration when a fix is
  available.
- Behaviour of third-party plugins that misuse the Maliks API, bypass our snapshots directly, or
  run conflicting permission plugins alongside MaliksPerms.
- Cosmetic issues, typos in translations, or feature requests. Use regular issues for those.

## Security design notes

### Database and SQL

- All SQL uses prepared statements with bound parameters. Table and column names are constants;
  no identifier or clause is built from player or command input.
- Storage runs on an asynchronous executor; the main server thread does not execute database I/O.
- Schema changes only run through versioned migrations recorded in `maliks_schema_migrations`.
  Migration files are loaded from the plugin classpath.
- Database credentials are read from `plugins/MaliksCore/config.yml`, never logged, never sent over
  the network by the plugin and never included in `/maliks doctor` output.

### Economy and claims

- Money is stored as `DECIMAL(19,2)` / `numeric(19,2)` and handled with `BigDecimal`; no `double`
  arithmetic touches a balance.
- Transfers run inside one SQL transaction with row locking and are guarded by an idempotency key
  table, so a retried request cannot move funds twice.
- Reward claims are written to Core's `core_claims` ledger with a unique key on
  `(player UUID, reward key, period key)`. A duplicate insert is a normal "already claimed" result,
  even across double clicks, reconnects and multiple servers sharing one database.
- Console commands in reward and kit configuration are operator-authored templates. Only
  server-validated values (player name, UUID, streak or period identifiers) are substituted; raw
  chat input is never interpolated into a command template.

### Permissions

- MaliksPerms resolves every check from an immutable in-memory snapshot built from the database.
  Explicit denies win ties over wildcard grants; an exact node beats a broader wildcard.
- The Bukkit enforcement hook replaces the player's `Permissible` on join and restores the original
  on quit/disable. The reflective field access is wrapped so a failed injection does not leave a
  half-patched player and is logged instead of silently granting access.
- Vault write calls are bounded by a timeout and return `false` on timeout instead of blocking the
  caller or throwing into another plugin.
- The LuckPerms importer only calls LuckPerms' public API through reflection. It does not load
  remote code, does not write to LuckPerms data and treats unavailable/unsupported API shapes as a
  failed import without touching existing MaliksPerms data.
- Multi-server sync compares the shared `perms_version` row and reloads the local snapshot when it
  changes. `server-name` and world contexts are evaluated per check.

### Anti-cheat and moderation

- MaliksAC is event-based and never handles raw network packets; it is explicitly documented as a
  first-line filter, not a packet-level anti-cheat.
- Chat-filter patterns and blocked words come from administrator configuration. User-supplied
  regular expressions are never compiled from chat messages or player input.
- Bans are checked asynchronously during pre-login so a banned player is rejected before entering a
  world.

### Process and supply chain

- The production plugins never execute shell commands, never download code at runtime and never
  evaluate player-supplied expressions.
- Runtime libraries are shaded and, where needed, relocated; `verifyShadedJar` fails the build on
  duplicate entries. Signature and metadata files from dependencies are stripped from shaded JARs.
- GitHub Actions are pinned to full commit SHAs, run with least-privilege `permissions`,
  `persist-credentials: false`, CodeQL analysis, Dependency Review, OpenSSF Scorecard and Dependabot
  updates.

## Handling secrets in this repository

- Never commit server credentials, database passwords, RCON passwords, API tokens, Modrinth tokens
  or keystores. Configuration examples must use placeholders such as `''` or `<your-password>`.
- The smoke test uses a throwaway RCON password that only exists inside a temporary directory.
- The Modrinth publisher reads `MODRINTH_TOKEN` from the environment at runtime and never writes it
  to disk.
- If a secret is committed by accident:
  1. Rotate or revoke the secret first; assume it is compromised.
  2. Remove it from the working tree and rewrite history (`git filter-repo` or equivalent) with
     maintainer approval.
  3. Force-push the affected branch only after coordinating with collaborators, and notify anyone
     who may have cloned the repository.
- If you suspect a published JAR was tampered with, open a private vulnerability report and compare
  checksums against the GitHub release assets.
