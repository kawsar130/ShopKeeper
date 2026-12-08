# Contributing to ShopKeeper

This guide covers setting up a machine and getting a change merged. The rules the code must follow, and the commands to check it, are in [AGENTS.md](AGENTS.md). Read that first; this file does not repeat it.

## Setup

1. **Install the prerequisites:**
   - JDK 21. The Gradle daemon is pinned to it in `gradle/gradle-daemon-jvm.properties`.
   - Android Studio, or the Android SDK command-line tools, with the platform named by `compileSdk` in `app/build.gradle.kts`.
   - Node.js 24.12 or newer, only if you change `firestore.rules`.
2. **Clone and build:**
   ```bash
   git clone https://github.com/kawsar130/ShopKeeper.git
   cd ShopKeeper
   ./scripts/setup-git-hooks.sh    # pre-push runs ./gradlew quickCheck; git blame skips formatting-only commits
   ./gradlew assembleDevDebug
   ```
3. **Firebase** (see the next section).

### Firebase

The app uses Firebase Authentication (Google sign-in) and Cloud Firestore.

- **Config file:** put your project's `google-services.json` in `app/`. Register both `com.shopkeeper` and `com.shopkeeper.dev` (the dev flavor) as Android apps, and download the file Firebase generates; don't edit it by hand.
- **Console setup:** in the Firebase console, enable Google sign-in and Cloud Firestore. Add the SHA-1 fingerprints of the keys you sign with:
  - `keystore/debug.keystore` for debug builds;
  - your release key for release builds.
- **Rules:** before deploying a change to `firestore.rules`, run its tests on the emulator, then deploy:
  ```bash
  cd firestore-tests && npm ci && npm test
  cd .. && npx -y firebase-tools@latest deploy --only firestore:rules
  ```
  [docs/architecture/firestore-schema.md](docs/architecture/firestore-schema.md) describes the data and the rules.

### Signing

Debug builds use `keystore/debug.keystore`, which is committed on purpose. Release builds read the signing values from environment variables or from `keystore.properties`; copy `keystore.properties.example` to create it. Without them, a local release build falls back to the debug key (for testing only). Never commit `keystore.properties` or a release keystore. Full details, including the CI secrets and the `-PrequireReleaseSigning=true` flag, are in [docs/architecture/release.md](docs/architecture/release.md).

## Making a change

1. **Branch from an up-to-date `main`:**
   ```bash
   git switch main && git pull --ff-only
   git switch -c fix/short-description
   ```
   - Branch names: `feat/…`, `fix/…`, `chore/…`, or `modernize/p<phase>-<nn>-<slug>` for a task from [docs/modernization/](docs/modernization/README.md).
   - Keep a branch to one task.
2. **Make the change.** Follow [AGENTS.md](AGENTS.md), including its definition of done.
3. **Commit with [Conventional Commits](https://www.conventionalcommits.org/):**
   - `feat:`, `fix:`, `docs:`, `build:`, `test:`, `refactor:`, `perf:`, `chore:`;
   - optionally with a scope, e.g. `fix(sync): keep in-flight edits pending`;
   - explain *why* in the body.
4. **Run the gate.** CI runs the same command:
   ```bash
   ./gradlew qualityGate
   ```
   - The pre-push hook runs the faster subset, `./gradlew quickCheck` (formatting, detekt, unit tests with coverage floors, and lint).
   - If a coverage floor fails, add tests for the code you changed. The floors only go up: when coverage rises, raise the floor in `app/build.gradle.kts` to the new value rounded down.
   - If formatting fails, run `./gradlew spotlessApply` and commit the result.
   - If you changed `firestore.rules`, also run `cd firestore-tests && npm ci && npm test`; CI runs it as a separate job.
5. **Open a pull request** against `main` and fill in the template.
   - `main` requires the `Test, Lint & Release Compilation` and `Firestore Rules (Emulator)` checks to pass, and the branch must be up to date.
   - PRs are squash-merged.

### How long the gate takes

Measured on an Apple M3 with 8 GB RAM, with the Gradle daemon already running (2026-12-05). Times vary from run to run.

| Command | Clean build, no build cache | After a one-line code change | Nothing changed |
| :--- | :--- | :--- | :--- |
| `./gradlew qualityGate` | about 3 min 40 s | about 5 min | about 2 s |
| `./gradlew quickCheck` | n/a | about 1 min 40 s | about 3 s |

## Formatting

All Kotlin and Gradle Kotlin scripts are formatted by ktlint, run through Spotless.
- `./gradlew spotlessApply` formats everything.
- `spotlessCheck` (part of `quickCheck` and `qualityGate`) fails on anything unformatted.
- The rules live in `.editorconfig`, where each deviation from ktlint's `android_studio` style is explained. Android Studio and IntelliJ read the same file.

**Formatting-only changes** (whitespace, wrapping, import order) go in their own PR. After it is merged, add the commit that landed on `main` to `.git-blame-ignore-revs` in a follow-up PR. PRs are squash-merged, so the SHA is only known after the merge. `./scripts/setup-git-hooks.sh` makes `git blame` skip them, and GitHub does the same automatically. Lines that were only re-indented are traced back fully with `git blame -w`.

## Android Lint

`./gradlew lintProdDebug` is part of both gates.
- **Warnings fail the build** (`warningsAsErrors`).
- **The baseline:** issues that existed when this was turned on are listed in `app/lint-baseline.xml` and are ignored until fixed. After fixing one, run `./gradlew updateLintBaselineProdDebug` and commit the shorter file. Never regenerate the baseline to hide a new warning.
- **Switched off:** checks that depend on what was released, not on the code: `NewerVersionAvailable`, `GradleDependency`, `AndroidGradlePluginVersion` and `OldTargetApi`.

## detekt

`./gradlew detekt` is part of both gates. It covers Kotlin code smells and complexity (long methods, deep nesting, broad `catch`), plus the [Compose rules](https://mrmans0n.github.io/compose-rules/rules/): no ViewModel passed down through composables, modifier parameters, stable collections, present-tense event names, private previews and more.

- **Configuration:** `config/detekt/detekt.yml`. It lists only the differences from detekt's defaults, each with its reason.
- **Baseline:** findings that existed when detekt was added are in `config/detekt/baseline.xml`. Fix them over time and regenerate the baseline with `./gradlew detektBaseline`. Never add a new finding to it.
- **Report:** `build/reports/detekt/detekt.html`. In CI it is uploaded as the `detekt-report` artifact when the job fails.

## Screenshot tests

Screenshot tests (Roborazzi) compare UI against the goldens in `app/src/test/snapshots/images/`.

1. When you change UI on purpose, re-record only the affected tests:
   ```bash
   ./gradlew recordRoborazziProdDebug --tests '*CanonicalComponentsScreenshotTest.productCard*'
   ```
2. Look at every new or changed image before committing it, and mention visual changes in the PR.
3. If `qualityGate` fails on a screenshot you did not mean to change, the difference images are in `app/build/outputs/roborazzi/`. In CI they are uploaded as the `roborazzi-diffs` artifact.

## Releases

Maintainers cut releases by tagging `main`. See [docs/architecture/release.md](docs/architecture/release.md).

## Code of conduct and security

Everyone taking part follows the [Code of Conduct](CODE_OF_CONDUCT.md). Report vulnerabilities privately, as described in [SECURITY.md](SECURITY.md).
