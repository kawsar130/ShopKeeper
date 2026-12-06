@AGENTS.md

# Claude Code notes

AGENTS.md (imported above) holds every project rule. This file adds only what is specific to Claude Code.

- Before saying a change is done, run `./gradlew qualityGate` and report the result. It takes a few minutes, so run it in the background.
- Run `./gradlew spotlessApply` before committing Kotlin changes; `qualityGate` fails on unformatted code. The hook below formats each file you edit, but run it anyway for files changed another way.
- For modernization work, follow `docs/modernization/README.md`: one task per PR, tick its boxes and update the progress table in the same PR.
- Never edit `app/schemas/*.json` or `app/src/main/generated/**` by hand; they are generated. `.claude/settings.json` denies file edits there.

## Project settings (`.claude/settings.json`)

Shared with everyone who opens the repo in Claude Code. Personal overrides go in `.claude/settings.local.json`, which is git-ignored.

- **Allowed without a prompt:** the gate and check commands (`qualityGate`, `quickCheck`, `spotlessApply`, `spotlessCheck`, `detekt`, `testProdDebugUnitTest`, `lintProdDebug`, the Roborazzi and Kover tasks, `assembleDevDebug`), read-only git (`status`, `diff`, `log`, `show`), and `npm ci` / `npm test` for `firestore-tests/`.
- **Always asks:** `git push`, `git tag`, `gh release`, `firebase deploy`, and release builds (`assembleProdRelease`, `bundle*`, `publish*`).
- **Denied:** file edits in `app/schemas/` and `app/src/main/generated/`.
- **Hook:** after every Edit or Write of a `.kt` or `.kts` file, `.claude/hooks/format-kotlin.sh` formats that file with the project's ktlint rules.
  - It uses the ktlint CLI if the installed version matches `gradle/libs.versions.toml` (about 0.3 s).
  - Otherwise it runs Spotless on that one file through the Gradle daemon: about 2 s when the daemon is warm, longer on the first run.
  - It never fails an edit.
