# CI, branches and releases

This page covers how changes reach `main` and how a release is built and published. The commands to run locally are in [`AGENTS.md`](../../AGENTS.md) and [`CONTRIBUTING.md`](../../CONTRIBUTING.md).

## Branches

- **`main`:** always releasable. Protected on GitHub (checked 2026-12-06):
  - a pull request is required, with zero approvals, so a solo maintainer can merge their own green PR;
  - two status checks must pass, and the branch must be up to date with `main`:
    - `Test, Lint & Release Compilation` (`./gradlew qualityGate`);
    - `Firestore Rules (Emulator)` (the `firestore.rules` tests). It runs on every PR, so it never blocks a PR that did not touch the rules;
  - the rules apply to admins too;
  - force pushes and branch deletion are blocked.

  These settings live in GitHub, not in the repository. If you rename either CI job, update the required checks in the same PR, or every PR will wait for a check that never reports.
  To read them: `gh api repos/kawsar130/ShopKeeper/branches/main/protection`.
- **Work branches:** short-lived, branched from `main`, merged by squash:
  - `feat/<name>`, `fix/<name>`, `chore/<name>`;
  - `modernize/p<phase>-<nn>-<slug>` for tasks from the modernization plan.
- **Commit messages:** [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `docs:`, `build:`, `test:`, `chore:`, `refactor:`, `perf:`), optionally scoped, e.g. `fix(sync): ...`.

## Local hook

Run `./scripts/setup-git-hooks.sh` once per clone. It points `core.hooksPath` at `.githooks/`, whose `pre-push` hook runs `./gradlew quickCheck` (formatting, detekt, unit tests with coverage floors, and lint). `git push --no-verify` skips it in an emergency.

## Workflows

| Workflow | Runs on | What it does |
| :--- | :--- | :--- |
| `ci.yml`, job `Test, Lint & Release Compilation` | every PR to `main`, pushes to `main` | 1. `./gradlew qualityGate --continue`.<br>2. Checks the release APK still contains `default_web_client_id`; without it, Google sign-in fails.<br>3. Uploads the lint report and the release APK; on failure, also the test reports and Roborazzi diffs. |
| `ci.yml`, job `Firestore Rules (Emulator)` | same | `npm ci && npm test` in `firestore-tests/`, on the Firestore emulator. |
| `codeql.yml` | PRs and pushes to `main`, and weekly (Monday 04:00 UTC) | CodeQL analysis for `actions` and `java-kotlin`. |
| `release.yml` | a pushed `v*` tag, or a manual run | 1. `./gradlew qualityGate`.<br>2. Decodes the release keystore.<br>3. Builds the APK and AAB with `-PrequireReleaseSigning=true`.<br>4. Refuses to continue if either is signed with the debug certificate.<br>5. Publishes a GitHub Release with the APK, AAB and R8 mapping file. |
| `dependabot.yml` | monthly | Update PRs for the Gradle libraries and plugins (`gradle/libs.versions.toml`, the Gradle wrapper), GitHub Actions and the `firestore-tests` npm packages, so about three to five PRs a month, merged in one sitting.<br>Gradle updates come in one grouped PR (`gradle-libraries`). The Android Gradle Plugin, Hilt and Google sign-in come one PR each, because their updates often need code changes. Security updates are separate and arrive when an advisory appears.<br>Ignored until the project can take them, as `dependabot.yml` explains: Compose rules 0.5+ (need detekt 2) and Kotlin 2.5+ (Hilt and CodeQL don't support it yet).<br>Each must pass the required checks; a Compose or Robolectric update may move screenshots, which are re-recorded in that PR only once the change is understood. |

Every action is pinned to a full commit SHA, with the version in a comment.

## Versioning

- `versionCode` and `versionName` are set in `app/build.gradle.kts` (`defaultConfig`).
- For every release: increase `versionCode` by one, and set `versionName` to the new [Semantic Version](https://semver.org/).
- Move the `[Unreleased]` notes in `CHANGELOG.md` under the new version heading, in the same PR.
- Tag the merged commit `vX.Y.Z`, matching `versionName`.

## Making a release

The step-by-step checklist is the [make-a-release playbook](../playbooks/make-a-release.md). In short:

1. **Prepare.** Merge a PR that bumps the version and updates `CHANGELOG.md`.
2. **Tag the release PR's merge commit** by its SHA, so a later PR cannot slip into the release:
   ```bash
   git switch main && git pull --ff-only
   sha=$(gh pr view <release-pr-number> --json mergeCommit --jq .mergeCommit.oid)
   git tag -a v1.2.0 "$sha" -m "Release v1.2.0"
   git push origin v1.2.0
   ```
3. **Check the run.** Watch the "Production Release Pipeline" run. It publishes the GitHub Release itself.

## Signing

The release workflow needs four repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
| :--- | :--- |
| `KEYSTORE_BASE64` | The release keystore, base64-encoded: `base64 -i release.keystore \| pbcopy` on macOS, `base64 -w0 release.keystore` on Linux. |
| `KEYSTORE_PASSWORD` | Keystore password. |
| `KEY_ALIAS` | Key alias. |
| `KEY_PASSWORD` | Key password. |

- **With the flag:** `-PrequireReleaseSigning=true` makes the build fail if any signing value is missing, or if the keystore file does not exist. The release workflow always passes it.
- **Without the flag:** local builds and CI's R8 check still fall back to `keystore/debug.keystore`. Such builds are for testing only and must never be distributed.
- **Locally:** the same four values can come from environment variables (`KEYSTORE_FILE` holding a path, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or from `keystore.properties` (see `keystore.properties.example`). Never commit either file or a keystore.
- **Checking a build's signature:**
  ```bash
  "$ANDROID_HOME"/build-tools/<version>/apksigner verify --print-certs app/build/outputs/apk/prod/release/*.apk
  ```
  The debug certificate's SHA-256 is `7b6ee4192b4f1f4a846ad2a8935d2c259de04535eaac757d142df9098f9ae280`. A release must not show it.

As of 2026-12-05 the repository has no signing secrets, so the next tag will fail until they are added. v1.0.0 was very likely signed with the debug key; phones with it installed must uninstall before installing a build signed with the real key.
