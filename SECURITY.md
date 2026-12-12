# Security Policy

## Supported versions

Only the latest released version receives security fixes. Because every module shares one version
number, a fix is shipped for all modules at once.

| Version | Supported |
| --- | --- |
| Latest `v1.x` release | ✅ |
| Older releases | ❌ |

## Reporting a vulnerability

Please **do not** open a public issue for a security problem.

1. Use GitHub's **private vulnerability reporting** (Security tab → "Report a vulnerability"), or
2. Contact the maintainer directly if the advisory form is not available.

Include as much of the following as you can:

- Affected module and version (`/maliks version` output)
- Server implementation and version (Paper/Folia), Java version
- Reproduction steps or a proof of concept
- Impact assessment: data exposure, privilege escalation, remote code execution, denial of service
- Any suggested fix or mitigation

We aim to acknowledge a report within 48 hours and to provide an assessment within 7 days. Once a
fix is released, we will publish a GitHub Security Advisory and credit the reporter unless you ask
us not to.

## Scope

In scope:

- Balance manipulation or duplication in the economy (including through Vault)
- Permission bypass (`maliks.*` nodes), command injection or command spoofing
- SQL injection, unsafe dynamic SQL or cross-tenant data leakage
- Unsafe deserialization, path traversal or arbitrary file access
- Remote code execution through configuration files, messages or placeholders
- Supply-chain problems in the build (dependency confusion, tampered artifacts)

Out of scope:

- Issues that require an already-compromised server or full operator access
- Vulnerabilities in Paper, Vault or PlaceholderAPI themselves (report them upstream)
- Cosmetic issues, missing rate limits on intentionally public commands, or DoS that requires
  operator-level permissions
- Behaviour of third-party plugins that consume our API incorrectly

## Security design notes

- Money is stored as `numeric(19,2)` / `DECIMAL(19,2)` and handled as `BigDecimal`. No `double`
  arithmetic touches a balance.
- Transfers run inside one SQL transaction with row locks, and are guarded by an idempotency key
  table so a retried request cannot move funds twice.
- All SQL uses prepared statements with bound parameters; table or column names are never built
  from user input.
- The plugin never executes shell commands, never downloads code at runtime and never evaluates
  user-supplied expressions.
- Credentials live in `config.yml` on the server filesystem; they are never logged, never sent over
  the network by the plugin and never included in `/maliks doctor` output.

## Handling secrets in this repository

- Never commit server credentials, database passwords, RCON passwords, tokens or keystores.
- The smoke test uses a throwaway RCON password that only exists inside a temporary directory.
- If a secret is committed by accident, rotate it first, then rewrite history and force-push the
  affected branch with maintainer approval.
