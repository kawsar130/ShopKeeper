@AGENTS.md

# Claude Code notes

AGENTS.md (imported above) holds every project rule. This file adds only what is specific to Claude Code.

- Before saying a change is done, run `./gradlew qualityGate` and report the result. It takes a few minutes, so run it in the background.
- Run `./gradlew spotlessApply` before committing Kotlin changes; `qualityGate` fails on unformatted code. The hook below formats each file you edit, but run it anyway for files changed another way.
- For modernization work, follow `docs/modernization/README.md`: one task per PR, tick its boxes and update the progress table in the same PR.
- Never edit `app/schemas/*.json` or `app/src/main/generated/**` by hand; they are generated. `.claude/settings.json` denies file edits there.

## Project skills (`.claude/skills/`)

Each skill says when to use it and then sends you through its playbook in `docs/playbooks/`; it has no steps of its own, so fix the playbook, not the skill, when a step changes.

- **`add-screen`:** a new screen (navigation destination), built to the screen contract with its tests and screenshots. Runs the `android-reviewer` agent before the PR.
- **`add-product-field`:** a new optional product field (Room, Firestore, UI). Runs the `migration-reviewer` agent before the PR.
- **`room-migration`:** any `@Entity` change. Runs the `migration-reviewer` agent before the PR.
- **`record-screenshots`:** a UI change that should change a golden, a new screenshot test, or a screenshot failure.
- **`release`:** publishing a version. Runs only when the user asks (`/release`), because it pushes a tag.

Google's Firebase skills (`firebase-firestore`, `firestore-rules-creation`, `firebase-security-rules-auditor`, `firebase-auth-basics`, `firebase-crashlytics`) are links into `.agents/skills/`, pinned in `skills-lock.json`. They are generic: AGENTS.md wins. A `firestore.rules` change still needs an ADR first and passing `firestore-tests/`; never deploy the rules (any `firebase deploy`, including through `npx firebase-tools`) unless the user asks.

## Project agents (`.claude/agents/`)

- **`android-reviewer`:** before opening a PR, ask it to review the branch. It reads AGENTS.md and reports findings as `path:line` with the rule broken. Read-only.
- **`migration-reviewer`:** whenever an entity, `AppDatabase`, `ProductDao`, `FirestoreService.toFirestoreMap()` or `firestore.rules` changes. It walks the migration and product-field playbooks and lists what is missing. Read-only.
- **`test-writer`:** when new logic needs tests or a coverage floor fails. It follows `docs/architecture/testing.md`, runs the tests and reports how coverage moved.

The agents point to AGENTS.md, the playbooks and the architecture docs instead of copying them, so update those docs, not the agents, when a rule changes.

## Project settings (`.claude/settings.json`)

Shared with everyone who opens the repo in Claude Code. Personal overrides go in `.claude/settings.local.json`, which is git-ignored.

- **Allowed without a prompt:** the gate and check commands (`qualityGate`, `quickCheck`, `spotlessApply`, `spotlessCheck`, `detekt`, `testProdDebugUnitTest`, `lintProdDebug`, the Roborazzi and Kover tasks, `assembleDevDebug`), read-only git (`status`, `diff`, `log`, `show`), and `npm ci` / `npm test` for `firestore-tests/`.
- **Always asks:** `git push`, `git tag`, `gh release`, `firebase deploy`, and release builds (`assembleProdRelease`, `bundle*`, `publish*`).
- **Denied:** file edits in `app/schemas/` and `app/src/main/generated/`.
- **Hook:** after every Edit or Write of a `.kt` or `.kts` file, `.claude/hooks/format-kotlin.sh` formats that file with the project's ktlint rules.
  - It uses the ktlint CLI if the installed version matches `gradle/libs.versions.toml` (about 0.3 s).
  - Otherwise it runs Spotless on that one file through the Gradle daemon: about 2 s when the daemon is warm, longer on the first run.
  - It never fails an edit.
