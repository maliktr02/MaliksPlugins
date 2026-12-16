# Modrinth publishing

One Modrinth project per module. This folder holds the copy that goes into each project page, so the
text is versioned with the code instead of living in a browser tab.

## Files

| File | Purpose |
| --- | --- |
| `maliks-core.md` | Project page for MaliksCore |
| `maliks-eco.md` | Project page for MaliksEco |
| `maliks-rewards.md` | Project page for MaliksRewards |
| `maliks-perms.md` | Project page for MaliksPerms |
| `maliks-moderation.md` | Project page for MaliksModeration |
| `maliks-opt.md` | Project page for MaliksOpt |
| `maliks-ac.md` | Project page for MaliksAC |

Each file starts with a metadata block (name, slug, summary, categories, dependencies) and then the
Markdown body. Copy the body into the Modrinth description field; the metadata block is for the
project settings and for `scripts/publish-modrinth.ps1`.

## Rules

- **Summary** stays under 256 characters. Modrinth truncates longer ones.
- **Body** is Markdown. Tables, code fences and headings all render.
- **License** is MIT, the same file as the repository root.
- **Loader** is `paper`, `purpur` and `folia`. The suite uses `api-version: 1.21` and Paper API, so it
  does not run on Spigot.
- **Game versions** are `1.21.8` through `1.21.11`. Modrinth has no 26.x tag yet; the jars still run
  there. Add the tag once Modrinth lists it.
- **Dependencies**: every module requires MaliksCore. MaliksRewards additionally has MaliksEco as
  an optional dependency, and MaliksAC has MaliksModeration as an optional dependency.
- **Version numbers** match the suite version and the tag (`v1.2.0` → `1.2.0` on every project).

## Per-release steps

1. Update `version` in `gradle.properties`, commit, tag `vX.Y.Z`, push.
2. Wait for the `Release` workflow; the jars land on the GitHub release.
3. Build once locally to get the jars in `build/libs` (the script reads them from there).
4. Dry run:

   ```powershell
   $env:MODRINTH_TOKEN = '...'
   ./scripts/publish-modrinth.ps1 -Version 1.2.0 -DryRun
   ```

5. Check the printed payloads, then publish:

   ```powershell
   ./scripts/publish-modrinth.ps1 -Version 1.2.0 -Publish
   ```

6. The changelog is extracted from `CHANGELOG.md` for that version. Override it with `-ChangelogFile`
   when the release notes need manual wording.

Uploads are deliberately manual. CI keeps the token out of the repository, and a human confirms the
jar and the notes before a release becomes visible to thousands of servers.

## Icons and gallery

- Icon: 256×256 PNG, square, readable at 64 px.
- Gallery: at least three 16:9 images. The first one becomes the cover. Good subjects: a command in
  action, a menu, and a config file.
- Screenshots are captured by the project owner; the repository ships no binary assets for them.
