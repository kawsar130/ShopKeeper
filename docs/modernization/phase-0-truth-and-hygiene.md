# Phase 0: Truth and hygiene

**Goal:** an agent that reads the docs gets correct facts and one command to verify its work. The three cheap, user-facing bugs are fixed, and a release can no longer be signed with the debug key.

**Size:** 1–2 days. **Prerequisites:** none. **Ends with:** every D-, T-05, R-01, U-01 and U-02 finding listed below is closed.

## Checklist

- [x] P0-01 Rewrite AGENTS.md as the single accurate entry point (#74)
- [x] P0-02 Turn CLAUDE.md, .cursorrules and copilot-instructions into pointers (#74)
- [x] P0-03 Replace docs/ARCHITECTURE.md with accurate architecture docs (#74)
- [x] P0-04 Trim README.md and CONTRIBUTING.md (#74)
- [x] P0-05 Correct the ADRs (#74)
- [x] P0-06 Archive planning docs and rewrite ROADMAP.md (#75)
- [x] P0-07 Fix CI_CD_WORKFLOW.md, SECURITY.md and the PR template (#74)
- [x] P0-08 Remove emoji, LaTeX and unverifiable claims from the remaining docs (#74)
- [x] P0-09 Prune `.agents/` (local, no PR)
- [x] P0-10 Remove stale worktrees and merged branches (local, no PR)
- [x] P0-11 Fail the release build when signing secrets are missing (#71)
- [x] P0-12 Give snackbar messages a typed severity (#72)
- [x] P0-13 Fix the `SpecCodeInputRow` expanded state (#72)
- [x] P0-14 Add one `qualityGate` command and use it everywhere (#73)
- [x] P0-15 Write the stable reference docs and the first playbooks (#76)

Suggested PR grouping:
- PR A: P0-11
- PR B: P0-12 and P0-13
- PR C: P0-14
- PR D: P0-01, P0-02, P0-03, P0-04, P0-05, P0-07, P0-08
- PR E: P0-06
- PR F: P0-15
- No PR: P0-09 and P0-10 are local cleanup.


---

## P0-01 Rewrite AGENTS.md as the single accurate entry point

**Fixes:** D-01, D-02, D-04, D-08, D-10, D-12, D-13, D-16
**Files:** `AGENTS.md`

**Change.** Rewrite AGENTS.md to the outline in [target-architecture.md §3](target-architecture.md#3-agentsmd-outline-phase-0). Specifically:
- Delete the version list. Link to `gradle/libs.versions.toml` and `app/build.gradle.kts`.
- Each rule gets three lines: the rule, why, and **Enforced by:**. Use the real test name, or write "review only (check planned in P1-04)". Do not claim enforcement that does not exist.
- Describe the screen pattern as it is today (ViewModels exposing StateFlows, screens collecting them) and link to the target contract as "in progress, Phase 2". Do not mention MVI or `UiEvent`.
- Invariant 2: ViewModels emit `UiText.StringResource` only. `DynamicString` is not allowed, which matches the existing test.
- Remove `SyncStatus.PENDING_SYNC`. Describe sync as: rows have `isPendingSync`; `ProductRepository` pushes in transactions of 200 with stock deltas; `SyncWorker` retries. Link to `docs/architecture/data-and-sync.md`.
- Commands: `./gradlew qualityGate` first (from P0-14), then the targeted tasks. Mark `android describe`/`android run` as needing the optional `android` CLI, or remove them.
- Add a "Trust order" line: code > tests > AGENTS.md > other docs.
- Add a "Current plan" line linking to `docs/modernization/README.md`.
- Remove the notice block added on 2026-12-04, because the facts are now correct.

**Done when**
- [x] AGENTS.md is 150 lines or fewer.
- [x] It has no emoji, no LaTeX and no version numbers.
- [x] Every rule has an "Enforced by" line, and each test name in it exists (`grep -n "fun \`" app/src/test/java/com/shopkeeper/architecture/*.kt`).
- [x] Every path in it exists (check with the script in **Verify**).

**Verify**
```bash
grep -oE '\(([a-zA-Z0-9_./-]+\.(kt|md|kts|toml|yml|rules))\)' AGENTS.md | tr -d '()' | while read p; do [ -e "$p" ] || echo "MISSING $p"; done
```


**Result (2026-12-05)**
- AGENTS.md is 111 lines and has 11 rules.
- Each rule names its tests, or says "review only" with the task that will add a check, and lists known violations.
- A script confirmed every test name and every path in it exists.
- Library versions are gone. Tool minimums (Node 24.12+, Java 21+) stay as prerequisites.
- The `android` CLI commands were removed.

---

## P0-02 Turn CLAUDE.md, .cursorrules and copilot-instructions into pointers

**Fixes:** D-10, T-05
**Files:** `CLAUDE.md`, `.cursorrules`, `.github/copilot-instructions.md`

**Change**
- `CLAUDE.md`: first line `@AGENTS.md` (Claude Code imports it), then only what is specific to Claude Code. For example: use `./gradlew qualityGate` before saying work is done, and where the project skills and agents live (after P1-09 and P1-10).
- `.cursorrules` and `copilot-instructions.md`: one line saying "Read AGENTS.md; it is the only source of project rules."

**Done when**
- [x] None of the three files repeats a rule that is in AGENTS.md.

---

## P0-03 Replace docs/ARCHITECTURE.md with accurate architecture docs

**Fixes:** D-02, D-03, D-05, D-06, D-07
**Files:** new `docs/architecture/overview.md`, `docs/architecture/data-and-sync.md`, `docs/architecture/firestore-schema.md`; delete `docs/ARCHITECTURE.md`, or turn it into a one-line link to `docs/architecture/overview.md`.

**Change**
- **`overview.md`:** describe the package layout as it is. Include:
  - The DI modules and what each provides.
  - The 3 activity-scoped ViewModels, labelled "current state; see Phase 2".
  - Flavors and build types as they actually are: LeakCanary in both debug variants, and Crashlytics in all variants with mapping upload off.
- **`data-and-sync.md`:** write this from `ProductRepository`, `ProductDao` and `FirestoreService`. Cover:
  - Shop scoping (`shopId`, `claimUnownedProducts`).
  - `isPendingSync`, plus `isDeleted`/`isDeletedLocally` tombstones.
  - `serverQuantity` + `quantityDelta` and how `confirmDeltaPush`/`confirmAbsolutePush`/`rebaseStock` work.
  - The transaction chunk of 200.
  - The conflated snapshot channel under `syncMutex`.
  - `prepareForLogout`, demo shops (`DEMO*` ids, local only) and `SyncWorker` retry.
  - The `SyncStatus` states and what triggers each.
  - A sequence diagram that uses only real method names.
- **`firestore-schema.md`:** cover `shops/{shopId}` fields (name, currency, ownerUid, ownerEmail, collaborators[]) and `shops/{shopId}/products/{productId}` fields, including the legacy major-unit price fields and why they are still written. For each operation, say who may do it, matching `firestore.rules`. Link to `firestore-tests/rules.test.mjs`.

**Done when**
- [x] Every class, method and field named in the three docs exists. Check with `grep -rn "<name>" app/src/main firestore.rules`.
- [x] There are no "<10ms" style claims.


**Result (2026-12-05)**
- New `docs/architecture/overview.md`, `data-and-sync.md`, `firestore-schema.md` and `release.md`; `docs/ARCHITECTURE.md` is deleted.
- A script checked every code symbol named in them against the source. The only names it couldn't find were ones the docs mark as planned or not existing.
- Writing them turned up two new findings: A-17 (CrashLogger is never called) and G-07 (Dependabot ignores Gradle).

---

## P0-04 Trim README.md and CONTRIBUTING.md

**Fixes:** D-01, D-08, D-17
**Files:** `README.md`, `CONTRIBUTING.md`

**Change**
- README: what the app does, screenshots (taken from the Roborazzi goldens), build prerequisites (JDK 21, Android SDK 37), how to build and run the `dev` flavor, and links to AGENTS.md and `docs/`.
- Remove the version badges, the file tree, the flavor table and the test count.
- CONTRIBUTING: keep branching, commit style (Conventional Commits), the PR flow and `./scripts/setup-git-hooks.sh`. Replace the copied rules and commands with links to AGENTS.md.

**Done when**
- [x] Neither file contains a library version, test count or file tree.

---

## P0-05 Correct the ADRs

**Fixes:** D-04, D-05, D-12
**Files:** `docs/adr/*`

**Change**
- Add `0006-product-sync-transactions-with-stock-deltas.md`: the decision made in #58 (transactions of 200, stock pushed as deltas, conditional write-backs). Mark ADR-0003 **Superseded by ADR-0006**.
- ADR-0002: replace "Enforced at compile-time" with the real checks (the money tests in the architecture test).
- ADR-0004: set status to **Accepted, partially implemented**. Note that the single-UiState/`UiEvent` part is not in the code and is planned in Phase 2 (ADR-0007).
- Update `docs/adr/README.md`: an index table with status, and a note that new ADRs use `docs/adr/_template.md` (create it with Context, Decision, Consequences, Enforced by).

**Done when**
- [x] No ADR claims a mechanism that does not exist.

---

## P0-06 Archive planning docs and rewrite ROADMAP.md

**Fixes:** D-11, D-16
**Files:** `docs/sprints/*`, `docs/V2_EVOLUTION_SPEC.md`, `docs/V2_COMMERCIAL_ROADMAP_SPEC.md`, `docs/reports/*`, `ROADMAP.md`

**Change**
- `git mv` the files into `docs/archive/`. Add one line at the top of each: `> Archived 2026-12-xx. Historical record; not current. See ROADMAP.md.`
- Delete `docs/sprints/PULL_REQUEST_TEMPLATE.md`; `.github/pull_request_template.md` is the only one.
- Rewrite ROADMAP.md as three lists, one line per item, each linking to a spec or ADR when one exists:
  - **Shipped:** the 1.1.0 features.
  - **In progress:** this modernization plan.
  - **Next:** the V2 ideas that still stand, such as CSV import, barcode scan, sales/stock log and staff PIN, each marked "needs spec".
- Remove absolute `file:///Users/...` paths wherever they appear.

**Done when**
- [x] `docs/` contains no plan with dates that have passed outside `docs/archive/`.
- [x] `grep -rn "file:///" docs README.md AGENTS.md` returns nothing, apart from this checklist, which quotes the pattern.

**Result (2026-12-05)**
- **Moved to `docs/archive/`:**
  - `docs/V2_EVOLUTION_SPEC.md`, `docs/V2_COMMERCIAL_ROADMAP_SPEC.md`;
  - `docs/sprints/` → `docs/archive/sprints/`;
  - `docs/reports/` → `docs/archive/reports/`.

  Each moved file starts with an "Archived" notice that links to ROADMAP.md and `docs/architecture/`. Their relative links were fixed for the new folder; two links to files deleted long ago (`build-apk.yml`, `RoomMigrationTest.kt`) stay broken as part of the record.
- `docs/sprints/PULL_REQUEST_TEMPLATE.md` is deleted.
- The old-repo `file:///` links became plain text.
- **ROADMAP.md, rewritten:**
  - releases (1.0.0 released; 1.1.0 on `main`, blocked on signing secrets);
  - what has shipped;
  - in progress (this plan; new features wait for Phase 2);
  - 11 ideas from the V2 plans, in a suggested order, each needing a spec.
- AGENTS.md's repository map marks `docs/archive/` as historical.
- The P0-08 sweep is now clean for every doc outside `docs/archive/` and `docs/modernization/`.

---

## P0-07 Fix CI_CD_WORKFLOW.md, SECURITY.md and the PR template

**Fixes:** D-09, D-16, D-17, D-18
**Files:** `docs/CI_CD_WORKFLOW.md` (move to `docs/architecture/release.md` + `CONTRIBUTING.md`), `SECURITY.md`, `.github/pull_request_template.md`

**Change**
- Describe exactly what `ci.yml`, `release.yml`, `codeql.yml` and `dependabot.yml` do: the steps, the Roborazzi verify, the aapt2 web-client-id check and the rules job.
- Remove the preview-sidecar `curl` and the test counts.
- SECURITY.md: supported version 1.1.x.
- PR template: one checkbox, "`./gradlew qualityGate` passes", plus a short rules checklist that links to AGENTS.md instead of copying it.

**Done when**
- [x] Every command in these files exists (run each with `--dry-run`, or check `./gradlew tasks --all | grep <task>`).


**Result (2026-12-05)**
- `docs/CI_CD_WORKFLOW.md` moved into `docs/architecture/release.md` (workflows, branch protection as checked through the GitHub API, versioning, signing) and CONTRIBUTING.md.
- `release.yml`'s error message now points to the new file.
- The PR template is shorter and points to AGENTS.md.
- SECURITY.md lists 1.1.x as supported. Its secret-scanning claims were checked through the GitHub API; the API-key-binding claim was removed because it couldn't be checked.

---

## P0-08 Remove emoji, LaTeX and unverifiable claims from the remaining docs

**Fixes:** D-14
**Files:** all non-archived `*.md`

**Verify**
```bash
grep -rnP '[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}]|\$\\|sub-10ms|<10ms|Enterprise' --include=*.md . | grep -v docs/archive | grep -v .claude/
```
- [x] The command returns nothing.


**Result (2026-12-05)**
- The sweep is clean for every doc except `ROADMAP.md` and the planning docs that P0-06 archives or rewrites (`docs/sprints/`, `docs/V2_*`, `docs/reports/`).
- `CHANGELOG.md`: only the title emoji and one "Enterprise" heading were changed; its history is otherwise kept as written.

---

## P0-09 Prune `.agents/`

**Fixes:** T-01, T-02, D-16
**Files:** `.agents/` (untracked, so this is local only)

**Change**
- Delete `.agents/agents/` (generic web personas). P1-09 replaces them with Android-specific agents in `.claude/agents/`.
- Delete `.agents/skills/`. The same Google Android skills are already installed at user level, so nothing is lost.
- If any skill must be pinned for this project, copy it into `.claude/skills/` and list it in AGENTS.md. Candidates: `edge-to-edge`, `adaptive`, `jetpack-compose-performance`, `testing-setup`, `r8-analyzer`, `play-policy-insights`.
- Add `.agents/` to `.gitignore` if any tool keeps recreating it.

**Done when**
- [x] `.agents/` is gone, or ignored and empty.

**Result (2026-12-05)**
- Deleted the untracked `.agents/` folder (3.9 MB: 28 copied skills, 3 generic personas). It was never committed.
- No skill was pinned for the project: the same skills are installed at user level.

---

## P0-10 Remove stale worktrees and merged branches

**Fixes:** T-04

**Change**
1. For each worktree, check for uncommitted or unpushed work first: `git -C .claude/worktrees/<name> status --short` and `git log main..<branch> --oneline`.
2. Remove the worktree: `git worktree remove .claude/worktrees/<name>`, then `git worktree prune`.
3. For local branches whose PR is merged (check with `gh pr list --state merged --head <branch>`), delete them with `git branch -D <branch>`.

**Done when**
- [x] `git worktree list` shows only the main checkout, apart from worktrees the Claude app keeps in its reuse pool.
- [x] `git branch` shows only `main` and active work.

**Result (2026-12-05)**
- **Worktrees:** the two sessions that owned the worktrees (PRs #68 and #65, both merged; worktrees clean, nothing unpushed) were archived. The app then detached both worktrees into its reuse pool ("kept ready for new sessions", 784 MB), which it reuses or removes by itself. Do not delete them by hand.
- **Branches:** deleted 18 local branches:
  - 16 pointed at the exact commit their merged PR (#36–#68) was built from;
  - 2 were already contained in `main`;
  - `claude/firestore-tests-dependabot-alerts` was behind its merged PR #65.

  Nothing on GitHub changed.

---

## P0-11 Fail the release build when signing secrets are missing

**Fixes:** R-01
**Files:** `app/build.gradle.kts`, `.github/workflows/release.yml`

**Change**
- Keep the debug-key fallback for local builds and CI builds, which run `assembleProdRelease` to check R8.
- When a Gradle property `-PrequireReleaseSigning=true` is set and any of the four values is missing, throw `GradleException("Release signing secrets missing: <names>")`.
- `release.yml` passes `-PrequireReleaseSigning=true`.
- Optionally, add a step after the build that checks the signing certificate is not the debug certificate (`apksigner verify --print-certs`, compared with the known debug SHA-256).

**Done when**
- [x] Without secrets, `./gradlew assembleProdRelease -PrequireReleaseSigning=true` fails with that message.
- [x] Without the flag, `./gradlew assembleProdRelease` still succeeds.

**Result (2026-12-04)**
- The flag also fails when the keystore path does not exist.
- `release.yml` now decodes the keystore from a `KEYSTORE_BASE64` secret, which replaces the old `KEYSTORE_FILE` secret; a path secret could never work on a fresh runner.
- After the build, a step rejects any APK/AAB that carries the debug certificate.
- Checked locally:
  - Without the flag, the build succeeds with the debug key and the certificate check rejects it.
  - With the flag and a test keystore, both the build and the check pass.
  - With the flag and a missing keystore, the build fails.

**Owner follow-up**
- The repository has no signing secrets set, so v1.0.0 was very likely signed with the debug key. The next `v*` tag will fail until `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` are added; `docs/CI_CD_WORKFLOW.md` explains how.
- Installs of v1.0.0 cannot update in place to a build signed with the real key. Testers need to uninstall first.

---

## P0-12 Give snackbar messages a typed severity

**Fixes:** U-01
**Files:** `ui/util/UiText.kt` (add `UserMessage`), `ProductViewModel`, `SettingsViewModel`, `MainActivity.ShopSnackbarHost`, the screens that collect the message flows

**Change**
- Add `data class UserMessage(val text: UiText, val kind: Kind) { enum class Kind { Success, Error, Info } }`.
- Change `toastMessage` and `message` to `Flow<UserMessage>`. Each emit site chooses the kind.
- Pass the kind to the snackbar through a custom `SnackbarVisuals` implementation.
- `ShopSnackbarHost` reads the kind; delete the word matching.
- Use theme colors (or the success token added in P1-05) for the icon tint.

**Done when**
- [x] `ShopSnackbarHost` contains no `contains(`.
- [x] A unit test asserts that a failed save emits `Kind.Error`.
- [x] A Roborazzi test covers an error snackbar in `bn`.

**Verify:** `./gradlew testProdDebugUnitTest verifyRoborazziProdDebug` (re-record only the new golden).

**Result (2026-12-05)**
- `UserMessage` and `ShopSnackbarVisuals` live in `ui/util/UserMessage.kt`.
- `ShopSnackbarHost` moved out of `MainActivity` into `ui/screens/components/ShopSnackbar.kt`, with a stateless `ShopSnackbar(message, kind)` that the screenshot tests render. This takes part of P2-05 early.
- Every emit site in `ProductViewModel` and `SettingsViewModel` chooses a kind:
  - The two cancel/empty cases are Info: "No products to export" and a cancelled re-authentication.
  - The barcode "coming soon" message is also Info.
- There is a new `status_info` string in en, bn and es.
- The Info icon uses `inverseOnSurface`, because `inversePrimary` is not set in the theme (U-06) and showed Material's default purple.
- New goldens: `shopSnackbar_success_light`, `shopSnackbar_info_dark`, `shopSnackbar_error_bengali`.

---

## P0-13 Fix the `SpecCodeInputRow` expanded state

**Fixes:** U-02
**Files:** `ui/screens/components/SpecCodeInputRow.kt`

**Change.** Do not key `rememberSaveable` on `code`. Initialise it once with `rememberSaveable { mutableStateOf(code.isNotEmpty()) }`, and collapse it only through an explicit user action.

**Done when**
- [x] Typing, then clearing the text keeps the field expanded.
- [x] A Compose UI test (Robolectric) covers this.

**Result (2026-12-05)**
- A code that arrives after the first composition also expands the field, through `LaunchedEffect`.
- `SpecCodeInputRowTest` has 3 tests: clearing typed text, clearing an existing code, and the hide button. Against the old code, the two clearing tests fail.

---

## P0-14 Add one `qualityGate` command and use it everywhere

**Fixes:** D-09, D-17, G-05, G-06
**Files:** `app/build.gradle.kts` or the root `build.gradle.kts`, `.githooks/pre-push`, `.github/workflows/ci.yml`, AGENTS.md, CONTRIBUTING.md

**Change**
- Register a root task `qualityGate` that depends on `:app:testProdDebugUnitTest`, `:app:verifyRoborazziProdDebug`, `:app:lintProdDebug` and `:app:assembleProdRelease`. Later phases add to it: Spotless, detekt, Kover.
- Add a lighter `quickCheck` task (unit tests + lint) for the pre-push hook if the full gate is too slow locally.
- Measure both and write the times in CONTRIBUTING.md.
- `ci.yml` runs `./gradlew qualityGate` in one step and keeps the aapt2 check and the rules job.
- Remove the hardcoded "25 tests" from `pre-push`.
- Document only `qualityGate` and `quickCheck` as the gates.

**Done when**
- [x] `./gradlew qualityGate` passes locally and in CI. In CI, PR #73's "Run Quality Gate" step passed in 4 min 16 s, with the web-client-id check and the rules job also green. The unit tests came from the build cache: an identical verify-mode run on `main`.
- [x] No doc lists a different gate. The archived planning docs (`docs/sprints/`, `docs/V2_*`) still show old commands; P0-06 archives them.

**Result (2026-12-05)**
- `qualityGate` and `quickCheck` are root tasks in `build.gradle.kts`.
- `qualityGate` depends on both `testProdDebugUnitTest` and `verifyRoborazziProdDebug`; Gradle runs the tests once, in verify mode.
- Checked that the gate fails when one golden is swapped: only `shopSnackbar_info_dark` failed.
- `ci.yml` runs `./gradlew qualityGate --continue` in one step. The aapt2 web-client-id check, the artifact uploads and the rules job are unchanged.
- The `release.yml` part of P1-07 is done early: releases now run `qualityGate` instead of tests and lint only.
- `pre-push` runs `quickCheck` and no longer prints a test count.
- AGENTS.md, CLAUDE.md, copilot-instructions, the PR template, CONTRIBUTING.md (with timings), README.md, ROADMAP.md, CI_CD_WORKFLOW.md and ADR-0005 name the two commands.
- Times on an Apple M3 with 8 GB RAM:
  - `qualityGate`: about 3 min 40 s from a clean build, about 5 min after a one-line change.
  - `quickCheck`: about 1 min 40 s after a one-line change.

---

## P0-15 Write the stable reference docs and the first playbooks

**Fixes:** D-15
**Files:** `docs/architecture/testing.md`, `i18n.md`, `release.md`, `glossary.md`, `design-system.md`; `docs/playbooks/add-a-product-field.md`, `add-a-string.md`, `add-a-room-migration.md`, `record-screenshots.md`

**Content each must have**
- **`testing.md`**:
  - The test types and folders: `src/test`, `src/sharedTest` (runs both on the JVM and on a device), `firestore-tests/`.
  - Robolectric + Roborazzi setup, and where goldens live (`app/src/test/snapshots/images`).
  - When to record and when to verify.
  - `FakeCloud`, and how to write a repository test.
  - The naming convention for tests.
- **`i18n.md`**:
  - The locales (en, bn, es) and the parity test.
  - Plurals vs format args.
  - Never concatenate strings.
  - How money, numbers and dates are formatted, and the current gaps (link U-10).
- **`release.md`**: versionCode/versionName bump, tag format `vX.Y.Z`, the secrets the release workflow needs, the `requireReleaseSigning` flag, and how to check the signature.
- **`glossary.md`**: minor units, Buying Price / Selling Price (and the code names `purchasePriceMinor`/`salesPriceMinor` until P3-09), spec code, low-stock threshold, Demo Mode, owner/collaborator, shop scoping, tombstone, pending sync, stock delta.
- **`design-system.md`**: the existing tokens and Shop* components, `ShopMotion` and its depth levels, and when to add a component instead of a one-off.
- **Playbooks**: written as numbered checklists, each ending with the verify command.
  - `add-a-product-field.md`: entity field → migration + schema export + migration test → domain model → `toFirestoreMap`/mapper → `firestore.rules` + `rules.test.mjs` + `FirestoreRulesSchemaTest` → form UI → strings in en/bn/es → screenshots → CHANGELOG.

**Done when**
- [x] Each file exists and is linked from AGENTS.md.
- [x] A dry run of `add-a-product-field.md` against an imaginary field touches every file it lists, with none missing.

**Result (2026-12-05)**
- **New reference docs:** `docs/architecture/testing.md`, `i18n.md`, `glossary.md`, `design-system.md`. `release.md` (written in P0-07) already had everything this task lists.
- **New playbooks:** `docs/playbooks/add-a-product-field.md`, `add-a-room-migration.md`, `add-a-string.md`, `record-screenshots.md`. All are linked from AGENTS.md's repository map.
- **Dry run:** every source file that touches the existing `lowStockThreshold` field is covered by a step in `add-a-product-field.md`. Its Firestore step names both parsing sites, `getProducts` and `observeProducts`.
- **AGENTS.md §6** now says that adding an optional product field follows the playbook instead of needing an ADR.
- **New findings:** U-17 (language choice probably not saved on API 24–32), U-18 (`1,500` typed as a price is saved as 1.50), A-18 (product parsing duplicated). They are added to P2-10 and P3-07.

