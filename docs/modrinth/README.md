# Modrinth publishing

One Modrinth project per module. This folder holds the copy that goes into each project page, so the
text is versioned with the code instead of living in a browser tab.

## Module pages

| File | Project | Required dependency | Optional integrations |
| --- | --- | --- | --- |
| `maliks-core.md` | [MaliksCore](https://modrinth.com/plugin/maliks-core) | — | — |
| `maliks-eco.md` | [MaliksEco](https://modrinth.com/plugin/maliks-eco) | MaliksCore | Vault, PlaceholderAPI |
| `maliks-rewards.md` | [MaliksRewards](https://modrinth.com/plugin/maliks-rewards) | MaliksCore | MaliksEco/Vault, PlaceholderAPI, NuVotifier |
| `maliks-perms.md` | [MaliksPerms](https://modrinth.com/plugin/maliks-perms) | MaliksCore | Vault, PlaceholderAPI, LuckPerms (import only) |
| `maliks-teleport.md` | [MaliksTeleport](https://modrinth.com/plugin/maliks-teleport) | MaliksCore | — |
| `maliks-kits.md` | [MaliksKits](https://modrinth.com/plugin/maliks-kits) | MaliksCore | — |
| `maliks-audit.md` | [MaliksAudit](https://modrinth.com/plugin/maliks-audit) | MaliksCore | — |
| `maliks-tab.md` | [MaliksTab](https://modrinth.com/plugin/maliks-tab) | MaliksCore | MaliksPerms (primary-group matching) |
| `maliks-shop.md` | [MaliksShop](https://modrinth.com/plugin/maliks-shop) | MaliksCore | Vault/MaliksEco, MaliksAudit (trade log) |
| `maliks-npc.md` | [MaliksNpc](https://modrinth.com/plugin/maliks-npc) | MaliksCore | MaliksAudit (admin actions) |
| `maliks-bridge.md` | [MaliksBridge](https://modrinth.com/plugin/maliks-bridge) | MaliksCore | DiscordSRV (the bot side), MaliksModeration (event source) |
| `maliks-moderation.md` | [MaliksModeration](https://modrinth.com/plugin/maliks-moderation) | MaliksCore | — |
| `maliks-opt.md` | [MaliksOpt](https://modrinth.com/plugin/maliks-opt) | MaliksCore | — |
| `maliks-ac.md` | [MaliksAC](https://modrinth.com/plugin/maliks-ac) | MaliksCore | MaliksModeration (auto-punish) |

Each file starts with a YAML metadata block (name, slug, summary, categories, loaders,
game-versions, license, dependencies) followed by the Markdown body. Copy the body into the
Modrinth description editor; the metadata block is for project settings and is mirrored in
`scripts/modrinth-projects.json` for `scripts/publish-modrinth.ps1`.

## Writing rules

- **Summary** must stay under 256 characters. Lead with what the module does, not with marketing
  adjectives; Modrinth truncates longer summaries.
- **Structure** each page as: short pitch → "Why this module?" → Features → Requirements table →
  Installation → Commands → Permissions → Configuration reference → Integrations/Placeholders/API
  → Notes/Limitations → Troubleshooting → Links → License.
- **Be accurate about requirements.** Every module requires MaliksCore of the same suite version.
  Only list an optional plugin when the module actually registers an integration or reads it.
- **Always document** every command, permission node (`maliks.<module>.<action>`), config key and
  placeholder the module adds. Keep the page in sync with `docs/modules/<module>.md` and the code.
- **License** is MIT, the same file as the repository root, including its third-party licensing
  notes.
- **Loader** is `paper`, `purpur` and `folia`. The suite uses `api-version: 1.21` and Paper API, so
  it does not run on Spigot.
- **Game versions** are `1.21.8` through `1.21.11` in project tags. Modrinth has no 26.x tag yet;
  the jars still run on Paper 26.x when Modrinth lists it. Update both the page metadata and
  `scripts/modrinth-projects.json` when new tags become available.
- **Dependencies** in the metadata block are informational; set the real required/optional
  dependencies on each Modrinth project page from `scripts/modrinth-projects.json`.
- **Version numbers** match the suite version and the release tag (`v1.2.0` → `1.2.0` on every
  project). While the suite version is frozen at `1.1.0-SNAPSHOT`, do not publish snapshot versions.
- **No unverifiable claims.** If a feature is experimental, Folia-limited or in-memory only (for
  example MaliksAC violation history), say so plainly.

## Per-release steps

1. Confirm the wave is authorized and update `version` in `gradle.properties`, commit and run the
   full build.
2. Tag `vX.Y.Z` and push; the `Release` workflow attaches every module JAR to the GitHub release.
3. Build locally if needed so `build/libs` contains the release JARs (the publisher reads them from
   there).
4. Dry run for every project (or a subset with `-Project`):

   ```powershell
   $env:MODRINTH_TOKEN = '...'
   ./scripts/publish-modrinth.ps1 -Version 1.2.0 -DryRun
   ./scripts/publish-modrinth.ps1 -Version 1.2.0 -Project maliks-core,maliks-perms -DryRun
   ```

5. Check the printed payloads, JAR names, dependencies and changelog, then publish:

   ```powershell
   ./scripts/publish-modrinth.ps1 -Version 1.2.0 -Publish
   ```

6. The changelog is extracted from `CHANGELOG.md` for that version and filtered to the module's
   block. Override it with `-ChangelogFile` when the release notes need manual wording.
7. After publishing, update each project page body from `docs/modrinth/<slug>.md` and confirm the
   dependencies/loaders/game versions on Modrinth.

Uploads are deliberately manual. CI keeps the token out of the repository, and a human confirms the
jar and the notes before a release becomes visible to thousands of servers. Never commit
`MODRINTH_TOKEN` or paste it into logs.

## Project page assets

- **Icon:** 256×256 PNG, square, readable at 64 px, consistent per-module colour accent.
- **Gallery:** at least three 16:9 images. The first one becomes the cover. Good subjects: a command
  in action, a chest menu, and a config file or `/maliks doctor` output.
- **Screenshots** are captured by the project owner; the repository ships no binary assets for
  them. Use dummy player names and no server IPs in screenshots.

## Pre-publish checklist

- [ ] `./gradlew build` is green and `verifyShadedJar` passed
- [ ] Every JAR in `scripts/modrinth-projects.json` exists for the release version
- [ ] `CHANGELOG.md` has a `## [X.Y.Z]` section with per-module headings
- [ ] Modrinth project pages exist for any newly added module (slugs match
      `scripts/modrinth-projects.json`)
- [ ] Page body matches the features, commands, permissions, config keys and placeholders in the
      release
- [ ] Required/optional dependencies and game versions/loaders are set on each project page
- [ ] `-DryRun` output reviewed; no secrets in the shell history or payload
