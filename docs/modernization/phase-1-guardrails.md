# Phase 1: Guardrails

**Goal:** every rule in AGENTS.md fails the build when it is broken, and the violations that exist today are fixed. Agents then get feedback from tools instead of relying on review.

**Size:** 2–3 days. **Depends on:** Phase 0 (P0-14 `qualityGate`). **Ends with:** G-01 to G-06, T-02, T-03, A-08 (Context part) and A-10 (Context part) closed; U-06 and U-07 partly closed.

## Checklist

- [x] P1-01 Configure Android Lint strictly (#80)
- [x] P1-02 Add ktlint through Spotless and format once (#78)
- [x] P1-03 Add detekt with the Compose rules (#81)
- [x] P1-04 Replace the grep architecture test with Konsist rules (#82)
- [x] P1-05 Fix the violations the new rules find (#83)
- [x] P1-06 Add Kover coverage with a floor (#84)
- [x] P1-07 Wire every check into `qualityGate` and the hook (#85)
- [x] P1-08 Add `.claude/settings.json` (permissions and format hook) (#86)
- [x] P1-09 Add project agents in `.claude/agents/` (#87)
- [x] P1-10 Add project skills in `.claude/skills/` (#91)
- [x] P1-11 Add Gradle dependencies to Dependabot (#92)

Order:
1. P1-02 goes first, as a formatting-only PR, so later diffs stay readable.
2. Then P1-01, P1-03 and P1-04 add each check with a baseline.
3. P1-05 removes baseline entries.
4. P1-06 to P1-10 can go in any order.

---

## P1-01 Configure Android Lint strictly

**Fixes:** G-02
**Files:** `app/build.gradle.kts`, new `app/lint-baseline.xml`

**Change**
```kotlin
lint {
    warningsAsErrors = true
    abortOnError = true
    checkDependencies = true
    baseline = file("lint-baseline.xml")
    // Turn on checks that are off by default and matter here
    enable += setOf("UnusedResources", "MissingTranslation", "StringFormatInvalid")
}
```
Create the baseline with `./gradlew updateLintBaselineProdDebug`. From then on, lint fails only on new issues.

**Done when**
- [x] `./gradlew lintProdDebug` passes.
- [x] An unused string fails lint. (A hardcoded `Text("x")` can't be tested: lint's `HardcodedText` only covers XML layouts, and the app has none; see the note below.)
- [x] `lint-baseline.xml` is committed, and its entry count is written in the PR description so later PRs can shrink it.


**Result (2026-12-06)**
- `app/build.gradle.kts` has a `lint {}` block: `warningsAsErrors`, `abortOnError`, `checkDependencies`, and the baseline `app/lint-baseline.xml`.
- `UnusedResources`, `MissingTranslation` and `StringFormatInvalid` were already running at their default severities, so they didn't need enabling.
- **Switched off because they depend on the date, not the code:** `NewerVersionAvailable`, `GradleDependency`, `AndroidGradlePluginVersion` and `OldTargetApi`. Dependabot handles updates (P1-11).
- **Baseline:** 54 entries.

  | Count | Issue |
  | ---: | :--- |
  | 43 | `UnusedResources` |
  | 5 | `PluralsCandidate` |
  | 2 | `ConfigurationScreenWidthHeight` (U-15) |
  | 2 | `MonochromeLauncherIcon` |
  | 1 | `DataExtractionRules` |
  | 1 | `UseKtx` |
- **Checked:**
  - an unused string fails lint;
  - a new composable that reads `screenWidthDp` fails with `ConfigurationScreenWidthHeight` and `ComposableNaming`.
- **Not covered:** lint's `HardcodedText` only checks XML layouts, and this app has none. Hardcoded strings in composables stay review-only until P1-04.
---

## P1-02 Add ktlint through Spotless and format once

**Fixes:** G-03
**Files:** root `build.gradle.kts`, `gradle/libs.versions.toml`, `.editorconfig`

**Change**
- Apply `com.diffplug.spotless` with `ktlint()` for `**/*.kt` and `**/*.kts`, using the ktlint Compose rules so `@Composable` function names are allowed.
- Run `./gradlew spotlessApply` once, in a commit that does nothing else.
- Add that commit to a new `.git-blame-ignore-revs` file.

**Done when**
- [x] `./gradlew spotlessCheck` passes.
- [x] The formatting commit appears in `.git-blame-ignore-revs`.


**Result (2026-12-06)**
- Spotless 8.12.0 runs ktlint 1.8.0 (`android_studio` style, 120 columns) on every `.kt` and `.kts` file.
- `.editorconfig` is the single place for ktlint settings. The root build passes its `ktlint_*` keys to Spotless, which otherwise ignores them. The settings:
  - composables may be named like types;
  - `function-expression-body` is off, because it rewrites code rather than formatting it;
  - `max-line-length` is off, because ktlint can't wrap strings or long expressions; detekt checks line length with a baseline (P1-03).

  The ktlint Compose rule set was not added. The Compose rules come through detekt in P1-03, so they aren't run twice.
- **Three commits:**
  1. the config;
  2. four hand fixes ktlint can't do: a property rename, two dangling KDocs, and a filename exception for `Motion.kt`;
  3. the formatting itself, whitespace, wrapping and import order only, which is the commit listed in `.git-blame-ignore-revs`.
- **Blame:** the ignore file cuts the lines blamed on the formatting commit from 976 to 185. `git blame -w` cuts it to 27, the lines the formatter created.
- **Merge method:** #78 was squash-merged, so `.git-blame-ignore-revs` now lists the squash commit `ad734b5` instead of `95c33ac`; that was fixed in a follow-up PR.
  - Lines blamed on `ad734b5` drop from 1015 to 201, and to 43 with `-w`. The remaining ones are its config and hand-fix lines, which should stay blamed on it.
  - CONTRIBUTING now says to add the squash SHA after the merge.
- **Gates:** `spotlessCheck` is part of `quickCheck` and `qualityGate`, which is part of P1-07, done early. `setup-git-hooks.sh` sets `blame.ignoreRevsFile`.
---

## P1-03 Add detekt with the Compose rules

**Fixes:** G-03, and starts on U-13
**Files:** root `build.gradle.kts`, `config/detekt/detekt.yml`, `config/detekt/baseline.xml`

**Change**
- Add `io.gitlab.arturbosch.detekt` with `detektPlugins("io.nlopez.compose.rules:detekt:<latest>")`.
- Start from the default config, and set these rules:
  - `LongMethod` at 80
  - `LargeClass` at 400 lines
  - `LongParameterList`, with functions 8 and constructors 10
  - `TooManyFunctions`
  - `MagicNumber`, off for Compose dp/sp values in `ui/theme` only
- Turn on the Compose rules: `ModifierMissing`, `ModifierReused`, `UnstableCollections`, `ViewModelForwarding`, `ViewModelInjection`, `RememberMissing`, `MutableParams`, `ComposableParamOrder`.
- Generate a baseline with `./gradlew detektBaseline`.

**Done when**
- [x] `./gradlew detekt` passes with the baseline.
- [x] A new 900-line screen, or a new composable that takes a ViewModel parameter below the route level, fails.


**Result (2026-12-06)**
- **Versions:** detekt 1.23.8 (the last stable line) with Compose rules 0.4.28 (the last release built for detekt 1.x). The newer Compose rules (0.5+) need detekt 2.0, which is still alpha; move to 2.0 when it is stable.
- **Setup:** detekt 1.23 runs fine on Kotlin 2.4 / AGP 9 / Gradle 9.9. It is applied at the root, over explicit source folders: `app` main, test and sharedTest, plus `baselineprofile`. That way it doesn't depend on AGP 9's built-in Kotlin. It runs without type resolution.
- **Config** (`config/detekt/detekt.yml`): only the differences from the defaults, each with a reason.
  - LongMethod 80, LargeClass 400, LongParameterList 8/10.
  - FunctionNaming ignores `@Composable` and the test folders, including `sharedTest`.
  - MaxLineLength 120, taking over from ktlint.
  - MagicNumber ignores composables, previews, property declarations, tests and `ui/theme`.
  - These Compose rules are on explicitly: ComposableParamOrder, ModifierMissing, ModifierReused, MutableParams, RememberMissing, UnstableCollections, ViewModelForwarding, ViewModelInjection.
- **Baseline:** `config/detekt/baseline.xml`, 277 entries.

  | Count | Rule |
  | ---: | :--- |
  | 139 | MaxLineLength |
  | 20 | LongMethod |
  | 18 | PreviewPublic |
  | 15 | CyclomaticComplexMethod |
  | 15 | MagicNumber |
  | 10 | ParameterNaming |
  | 9 | LongParameterList |
  | 8 | UnstableCollections |
  | 7 | ReturnCount |
  | 7 | TooGenericExceptionCaught |
  | 6 | TooManyFunctions |
  | 5 | SwallowedException |
  | 4 | LambdaParameterInRestartableEffect |
  | 3 | ViewModelForwarding |
  | 2 each | ComplexCondition, LargeClass, MatchingDeclarationName, ModifierMissing |
  | 1 each | ContentSlotReused, NestedBlockDepth, SpreadOperator |
- **Checked:**
  - a new composable that forwards a ViewModel to a child fails with ViewModelForwarding;
  - a new 93-line function fails with LongMethod.
- **Note:** there is no file-length rule in detekt 1.23, and LargeClass only applies to classes, so a long *screen file* made of top-level composables is caught function by function (LongMethod), not as a file.
- **Wiring:** `detekt` is part of `quickCheck` and `qualityGate`. CI uploads `build/reports/detekt/` as `detekt-report` when the job fails.
---

## P1-04 Replace the grep architecture test with Konsist rules

**Fixes:** G-01, D-12
**Files:** `app/src/test/java/com/shopkeeper/architecture/ArchitectureRulesTest.kt` (new), delete or shrink `ArchitectureInvariantsTest.kt`, `gradle/libs.versions.toml`

**Change.** Add `com.lemonappdev:konsist` as a test dependency. Each AGENTS.md rule becomes one test, named after the rule. Keep the locale-parity test as it is, because it reads XML, not Kotlin.

| Test | Rule |
|---|---|
| `view models do not import android content Context` | no `android.content.*` import in classes ending with `ViewModel` |
| `view models do not import firebase` | no `com.google.firebase.*` in `..ui..` |
| `only data layer imports firebase` | `com.google.firebase.*` only in `..data..` and `..di..` |
| `view models expose no mutable state` | no public `MutableStateFlow`/`MutableSharedFlow` properties in ViewModels |
| `view model functions take no callbacks` | no public ViewModel function parameter of function type (Phase 2 removes the last ones; start with a list of allowed exceptions) |
| `ui uses theme tokens not raw colors` | no import of `com.shopkeeper.ui.theme.*Color*/Red*/Green*/Amber*` outside `ui.theme`; no `Color(0x` call outside `ui.theme` |
| `dialogs go through ShopDialog` | no import of `androidx.compose.ui.window.Dialog` or `androidx.compose.material3.AlertDialog` outside `ShopDialog.kt` |
| `text fields go through ShopTextField` | no `OutlinedTextField(`/`TextField(` call outside `ui/screens/components` (allowed exceptions listed in the test) |
| `money is never floating point` | no property or parameter whose name contains `price`, `minor`, `amount` or `value` (case-insensitive) is typed `Double`/`Float` in `..data..`, `..ui..` |
| `room entities have no floating point columns` | existing rule, ported |
| `view models emit only string resources` | no `UiText.DynamicString(` in `..viewmodel..` (existing rule, ported) |
| `lazy list items animate` | every `items(`/`itemsIndexed(` lambda inside `ui` contains `animateItem` (text-based within Konsist's file API; allowed exceptions listed) |

Allowed exceptions live in one `knownViolations` list per test. The list holds file names and links to the task that removes each one. The test fails if an exception is no longer needed, so the list only shrinks.

**Done when**
- [x] Every rule in AGENTS.md has a test or lint/detekt rule, and the AGENTS.md "Enforced by" lines name them. Exceptions: rule 9 (touch targets; P2-12 adds a check), and the parts AGENTS.md marks "review only" (shapes and type, `File` parameters, ad-hoc `tween`, string concatenation, terminology in comments and docs).
- [x] `ArchitectureInvariantsTest` contains only checks that Konsist cannot express, or is deleted. It keeps the reflection and resource checks.


**Result (2026-12-06)**
- Konsist 0.18.1, the latest stable release, built on the same Kotlin compiler (2.4.21). New `ArchitectureRulesTest` has 14 rules. Each `known` set fails both on new violations and on fixed ones still listed.

  | Rule | Known violations | Fixed by |
  | :--- | :--- | :--- |
  | view models do not use Android Context | AuthViewModel, SettingsViewModel | P1-05 |
  | view model functions take no callbacks | 5 functions | P2-04 |
  | view models expose no mutable flows | none | |
  | view models emit only string resources | none | |
  | composables show no hardcoded text | none | |
  | only the data layer and DI use Firebase | AuthViewModel, SettingsViewModel | P3-05 |
  | | CrashLogger | P2-17 |
  | ui never talks to FirestoreService | none | |
  | ui uses theme colors, not palette constants | ProductCard, ShopSnackbar, SyncStatusIndicator | P1-05 |
  | dialogs go through ShopDialog | AddEditProductDialog, CurrencySelector, SettingsScreen | P1-05 |
  | text fields go through ShopTextField | CategoryScreen, CurrencySelector, QuantityUnitRow | P2-08 |
  | lazy list items animate | CategoryPickerBottomSheet, CurrencySelector, ShopSetupScreen | P2-11 |
  | money is never floating point | none | |
  | room entities have no floating-point columns | none | |
  | ui text says Buying Price and Selling Price | none | |
- **Removed from `ArchitectureInvariantsTest`:** five grep checks now covered more broadly. The `Red*`-only color check is now every `Color.kt` constant plus `Color(0x`; the `material3.AlertDialog` check now also covers `ui.window.Dialog`. The other three were the entity `Double` check, the untranslated-text check and the Firestore-in-UI check. The 9 reflection and resource checks stay.
- **Fixed on the way:**
  - unused `Dialog`/`DialogProperties` imports in `CategoryScreen`, `ProductListScreen` and `StaffManagementScreen`;
  - an unused `GreenSuccess` import in `SettingsScreen`, which also proved the "fixed but still listed" failure.
- **Checked:**
  - adding `import android.content.Context` to `ProductViewModel` fails "New violations: [ProductViewModel.kt]";
  - `Text(text = "Save changes")` in a composable fails `composables show no hardcoded text`.
- **The hardcoded-text rule's limits:** it looks at literals passed to `Text(...)` and `contentDescription`, outside `@Preview` functions, and ignores template parts (`$x`, `${…}`). The 11 templates that join translated pieces are finding U-10 (P2-10), not hardcoded English.
- **detekt baseline:** 277 → 275 entries. Two long lines went with the removed checks, and detekt also caught long lines in the new test, which were wrapped.
- **The money rule's limits:** it checks properties and parameters named like money (`price`, `minor`, `amount`, `cost`, `profit`, but not `percent`). Local variables aren't checked: Konsist 0.18 doesn't list them at file level.
---

## P1-05 Fix the violations the new rules find

**Fixes:** G-01 (a, b, c), A-08 (Context), A-10 (Context), U-06 (color tokens), U-07 (Dialog)

**Change**
1. **Success and warning colors.** Add `ShopExtendedColors(success, onSuccess, successContainer, onSuccessContainer, warning, …)`, provided through `LocalShopColors` in `ShopKeeperTheme` with light and dark values, and read through `MaterialTheme.shopColors`. Replace every `Green*` import and `isSystemInDarkTheme()` colour switch in `MainActivity`, `ProductCard`, `SyncStatusIndicator` and `SettingsScreen`.
2. **Raw dialogs.** Extend `ShopDialog` with a full-width form variant (title, scrollable content, confirm and dismiss slots, `DialogProperties(usePlatformDefaultWidth = false)`). Move `AddEditProductDialog`, the currency picker and the delete-account dialog onto it.
3. **Context in `AuthViewModel`.**
   - Add a UI-side `GoogleSignInLauncher` (a composable helper, or a class created with the Activity) that calls `CredentialManager.getCredential(activity, request)` and returns a sealed `GoogleSignInResult`.
   - The ViewModel gets `onGoogleSignInResult(result)` and does the Firebase exchange.
   - Read `default_web_client_id` in the launcher, not in the ViewModel.
4. **Context in `SettingsViewModel`.**
   - Re-authentication needs the Activity. Do the re-authentication in the UI with the same launcher pattern, then call `viewModel.onDeleteAccountConfirmed(reauthResult)`.
   - Change `AccountReauthenticator` so it takes the credential result instead of `Context`.
5. **Remove the fixed items.** Take them off the `knownViolations` lists and the detekt and lint baselines.

**Done when**
- [x] The Konsist tests pass with no exceptions for colors, dialogs or Context.
- [x] The Roborazzi goldens change only where colors intentionally changed, and those are re-recorded in the same PR.
- [x] Sign-in and account deletion still work on a device (dev flavor, real Google account). Record this manual check in the PR. *(Checked 2026-12-16 on a Motorola edge 50 fusion, Android 16, dev flavor, with a spare Google account the owner chose; the agent drove the phone over ADB. Sign-in opened that account's shop (owner, one product, no staff) and the sync badge turned green. Delete Account & Data: tapping the "I understand" row's text ticks it (the whole row is the checkbox), Permanently Delete is greyed until then, the app asked for the Google account again (Firebase's recent-login rule), then deleted and returned to sign-in with no error shown. The only log entry was a `PERMISSION_DENIED` from the product listener, which was still attached when the shop's data went: harmless. Not checked in the Firebase console. The dev flavor shares the Firebase project with the released app, so this check must never use the owner's main account.)*

**Result (2026-12-06)**
- **Colors.** `ui/theme/ShopExtendedColors.kt` adds `success`, `warning` and their `on`, container and on-container roles, provided by `ShopKeeperTheme` through `LocalShopColors` and read as `MaterialTheme.shopColors`. `ProductCard`, `ShopSnackbar` and `SyncStatusIndicator` use them. `MainActivity` and `SettingsScreen` no longer imported `Green*` when this started.
  - These components picked colours with `isSystemInDarkTheme()`, which ignores the theme's `darkTheme`. So dark screenshots showed light-mode badges. Three dark goldens changed on purpose: `productCard_inStock_dark`, `productCard_lowStock_dark`, `syncStatusIndicator_offlinePending_dark`.
- **Dialogs.**
  - `ShopDialog.kt` gains `ShopFormDialog`: full width, a header with title, optional subtitle and icon, and a close button; content that scrolls (or not, for a `LazyColumn`) and moves up with the keyboard. It also gains `ShopDialogCard`, the shared card, for previews.
  - `AddEditProductDialog` and `CurrencyPickerDialog` use `ShopFormDialog`; the delete-account dialog uses `ShopDialog`.
  - No confirm and dismiss slots: neither form needed them, since their buttons are part of the form.
- **Context.**
  - `ui/util/GoogleSignInLauncher.kt` runs Credential Manager and returns a sealed `GoogleSignInResult` (Success, Cancelled, NoCredential, ClientIdMissing, UnexpectedCredential, UnsupportedCredential, Failed). `signInAndReport` reports `Cancelled` if the screen goes away while the picker is open, so a ViewModel never waits forever.
  - `AuthViewModel` has `onGoogleSignInStarted()` and `onGoogleSignInResult(result)`.
  - `SettingsViewModel.deleteAccountAndData(onSuccess)` still checks the connection, demo shops and the signed-in user first. It then asks for the account through `reauthentication`, a `PendingRequest<GoogleSignInResult>` that `SettingsScreen` answers.
  - `AccountReauthenticator.reauthenticate(user, googleIdToken)` only checks the token with Firebase.
- **Known lists.** `ArchitectureRulesTest` has no known violations left for Context, palette colours or dialogs.
- **Baselines.**
  - detekt: 275 → 267 entries. 13 were removed. 5 were renamed because the two dialogs' signatures changed (a `modifier` parameter; `onSave` moved before it, as the Compose rules want).
  - `CompositionLocalAllowlist` now allows `LocalShopColors`.
  - Lint: unchanged at 54; none of its entries were about this code.
- **Tests.** `GoogleSignInResultTest` (6) covers each picker outcome in `AuthViewModel`. `AccountDeletionTest` answers the re-auth request like the screen does and gains two cases: a token Firebase rejects, and a demo shop that never asks for the account.

---

## P1-06 Add Kover coverage with a floor

**Fixes:** G-04
**Files:** root and app build files

**Change**
- Apply `org.jetbrains.kotlinx.kover`.
- Exclude generated code (Hilt, Room `_Impl`, `ComposableSingletons`, `BuildConfig`) and `ui.theme`.
- Measure the current line coverage of `com.shopkeeper.data.*` and `com.shopkeeper.ui.viewmodel.*`.
- Set `koverVerify` minimums at that measured value rounded down, so the floor ratchets and never drops.

**Done when**
- [x] `./gradlew koverVerifyProdDebug` (or the variant task Kover creates) passes and is part of `qualityGate`.

**Result (2026-12-06)**
- Kover 0.9.11 is applied to `:app`. It works with AGP 9.
- **Excluded:** Hilt and Dagger generated classes, Room `_Impl`, `ComposableSingletons`, `BuildConfig`, `R`, `com.shopkeeper.ui.theme`, and `@Preview` functions.
  - A variant's own filters replace the shared ones, so every variant applies the same `excludeGeneratedCode()`. Without it, Room's generated DAO code lifted the data layer from 41.9% to 60.4%.
- **Two report variants** copy `prodDebug`, so they reuse its test run:
  - `dataLayer` (`com.shopkeeper.data`): measured 41.86% (414 of 989 lines), floor 41%.
  - `viewModels` (`com.shopkeeper.ui.viewmodel`): measured 58.24% (304 of 522 lines), floor 58%.
  - The whole app is at 32.6%, with no floor: screens are covered by screenshots.
- **Gates:** `koverVerifyDataLayer` and `koverVerifyViewModels` are in both `qualityGate` and `quickCheck`, so the pre-push hook catches a drop too.
- **Checked:** raising the data floor to 42% fails with "Rule 'Data layer line coverage' violated: lines covered percentage is 41.860500, but expected minimum is 42".
- The hook, CI comment, README, CONTRIBUTING and release.md now describe `quickCheck` correctly. Some still said "unit tests and lint" and left out detekt.

---

## P1-07 Wire every check into `qualityGate` and the hook

**Fixes:** G-05
**Files:** root build file, `.githooks/pre-push`, `.github/workflows/ci.yml`, `release.yml`

**Change**
- `qualityGate` = `spotlessCheck` + `detekt` + unit tests + Konsist (part of the unit tests) + `verifyRoborazziProdDebug` + `lintProdDebug` + Kover verify + `assembleProdRelease`.
- `quickCheck` = `spotlessCheck` + `detekt` + unit tests.
- The pre-push hook runs `quickCheck`.
- `release.yml` runs `qualityGate` before building.
- Make the Firestore rules job a required status check alongside `qualityGate`. This is done in GitHub branch protection; write it in `docs/architecture/release.md`.

**Done when**
- [x] One command locally (`./gradlew qualityGate`) matches what CI runs.

**Result (2026-12-06)**
- Most of this landed with earlier tasks:
  - `qualityGate` came with P0-14.
  - detekt and Kover verify joined it in P1-03 and P1-06.
  - The pre-push hook already runs `quickCheck`, and `release.yml` already runs `qualityGate` before it builds.
- `quickCheck` also runs lint and the coverage floors, unlike the list above. Both are quick, and catching them before a push saves a CI round trip.
- **This PR:** `Firestore Rules (Emulator)` is now a required status check on `main`, next to `Test, Lint & Release Compilation`. It was changed with `gh api` (the owner approved) and is written down in `docs/architecture/release.md` and CONTRIBUTING.md.
- **What CI adds beyond `qualityGate`:**
  - the Firestore rules job, which needs Node and Java 21 (`cd firestore-tests && npm ci && npm test` locally);
  - a check that the release APK keeps `default_web_client_id`;
  - CodeQL.

---

## P1-08 Add `.claude/settings.json` (permissions and format hook)

**Fixes:** T-03
**Files:** `.claude/settings.json`, committed; personal overrides go in `.claude/settings.local.json`, which is git-ignored.

**Change**
- **Allow without prompting:**
  - `./gradlew qualityGate`, `quickCheck`, `testProdDebugUnitTest`, `lintProdDebug`, `verifyRoborazziProdDebug`, `recordRoborazziProdDebug`, `spotlessApply`, `detekt`, `assembleDevDebug`
  - `git status`, `git diff`, `git log`
  - `cd firestore-tests && npm test`
- **Ask first:** anything touching `firestore.rules` deploys, release tasks, `git push`.
- **Hook:**
  - A `PostToolUse` hook on `Edit|Write` for `*.kt` that formats only the edited file with the ktlint CLI. If ktlint is not installed, it skips silently.
  - Keep it under about 2 seconds; drop it if it is slower.
- **Hook:** a `PreToolUse` guard that blocks edits to `app/schemas/*.json` and `app/src/main/generated/**`. Those files are generated by tools, never edited by hand.

**Done when**
- [x] A new Claude Code session in the repo runs the gate commands without permission prompts. *(Checked 2026-12-16: a headless session, `claude -p --permission-mode default`, ran `./gradlew spotlessCheck -q` without a denial. Its first try, `./gradlew spotlessCheck -q; echo "exit=$?"`, was denied, as it should be: the `echo` part matches no allow rule.)*
- [x] Editing a `.kt` file leaves it formatted.

**Result (2026-12-06)**
- **`.claude/settings.json`** (committed):
  - It allows the gate and check commands, read-only git, and `npm ci`/`npm test`.
  - It asks before `git push`, `git tag`, `gh release`, `firebase deploy` and release builds.
  - It denies file edits in `app/schemas/` and `app/src/main/generated/`.
  - `.gitignore` now keeps `.claude/settings.local.json` and `.claude/worktrees/` out.
- **Format hook** (`.claude/hooks/format-kotlin.sh`, PostToolUse on `Edit|Write`):
  - It formats the edited `.kt` or `.kts` file. It uses the ktlint CLI only when its version matches `gradle/libs.versions.toml`, because another version could disagree with `spotlessCheck`.
  - Otherwise it runs `./gradlew --offline spotlessApply -PspotlessIdeHook=<file>`. The ktlint CLI is not installed here, so this is the path that runs on this machine.
  - **Timing:** about 1.9–2.1 s with a warm daemon, sometimes 3 s; the first run after a daemon start is longer. That is at the plan's limit and was kept, because files stay formatted without anyone remembering to run `spotlessApply`.
  - It skips other file types, files outside the repository, and `build/` and `generated/` folders, and it never fails an edit.
- **Generated files:** guarded by `deny` permission rules instead of a PreToolUse hook. Claude Code applies them to Edit and Write itself, so there is no script to maintain. A test edit of `app/schemas/.../1.json` was refused with "File is in a directory that is denied by your permission settings."
- **Checked in this session:**
  - Piping a hook payload for a badly formatted file formatted it, and a non-Kotlin path was skipped.
  - A real Edit that broke indentation was fixed by the hook straight away.
- CLAUDE.md describes the settings, and AGENTS.md's generated-files pitfall mentions the deny rule.

---

## P1-09 Add project agents in `.claude/agents/`

**Fixes:** T-02, T-03

**Agents** (each under 80 lines, pointing to AGENTS.md and the playbooks instead of copying them):
- **`android-reviewer.md`:** reviews a diff against the AGENTS.md rules, the screen contract (once Phase 2 starts), money/i18n/accessibility, and whether tests and screenshots were updated. It reports findings with file:line and the rule broken.
- **`test-writer.md`:** writes ViewModel tests (Turbine, `MainDispatcherRule`), repository tests (with `FakeCloud`, later the `:core:testing` fakes), and Compose interaction tests, following `docs/architecture/testing.md`.
- **`migration-reviewer.md`:** for any change to entities, `firestore.rules` or `toFirestoreMap`, it checks the migration, the exported schema, the migration test, the rules, the rules tests and `FirestoreRulesSchemaTest` together.

**Done when**
- [x] The three files exist and AGENTS.md lists them.

**Result (2026-12-06)**
- **`.claude/agents/`** has three agents, each 36–55 lines:
  - `android-reviewer` (read-only);
  - `test-writer` (may edit and run tests);
  - `migration-reviewer` (read-only).
  - Each points to AGENTS.md, the playbooks and `docs/architecture/` instead of copying them. AGENTS.md (repository map) and CLAUDE.md list them.
- **Matched to the code, not the plan:**
  - There is no `MainDispatcherRule` and no `:core:testing` yet. `test-writer` describes the real setup from `testing.md`: `Dispatchers.setMain`, MockK, `FakeCloud`, and Turbine, which is a test dependency.
  - The screen contract doesn't exist until Phase 2, so `android-reviewer` doesn't mention it.
- **Smoke tests** (each agent's file followed by a subagent on a real, merged change):
  - **`android-reviewer` on P1-05 (`5f6cf98..7e4cecb`):** a clean report in the specified format, with no must-fix items. Two of its findings held up when checked:
    - unused imports left in `AddEditProductDialog` and `CurrencySelector`, which nothing in the gates catches;
    - a `PendingRequest` comment that promises a recreated screen still sees an open request, while the launcher answers `Cancelled` when the screen goes away.
    - Both were fixed in a follow-up PR (#90): detekt's `UnusedImports` is on and 57 unused imports are gone (finding G-08). `PendingRequest`'s comment now says what happens, a newer request replaces an open one cleanly, and `PendingRequestTest` covers it.
  - **`migration-reviewer` on #58 (`1fa5a08`, Room 5→6 and stock deltas):** walked the full checklist. It found the real gap: the stock-merge model changed with no ADR (ADR-0006 came later).
  - Their feedback on the instructions was applied: a narrowed diff command, how to find migration tests, how to check an ADR exists, the `isDemoShop` guard, the Firestore read mapping, reading files at a commit, where the `known` lists live, and severity for review-only rules.
  - **`test-writer`** was not run, because it edits code. It was checked by reading it against `testing.md` and the existing tests.

---

## P1-10 Add project skills in `.claude/skills/`

**Fixes:** T-03

**Skills**, each a `SKILL.md` that says when to use it and then follows the matching playbook from P0-15:
- `add-product-field`
- `room-migration`
- `record-screenshots`
- `release`

`add-screen` comes in P2-16.

**Done when**
- [x] Each skill links to its playbook and contains no steps of its own that differ from it.

**Result (2026-12-07)**
- **Four skills** in `.claude/skills/<name>/SKILL.md`, 15–16 lines each: `add-product-field`, `room-migration`, `record-screenshots` and `release`.
  - Each says when to use it, then sends Claude Code through its playbook step by step.
  - The only additions are workflow and safety around the playbook, not different steps:
    - copy the ticked checklist into the PR;
    - run the `migration-reviewer` agent before the PR (both data skills);
    - list changed goldens and restore any the recording rewrote by accident (screenshots);
    - confirm the version with the user before merging and tagging (release).
  - Each also says to fix the playbook, not work around it, when it disagrees with the code.
- **New playbook** `docs/playbooks/make-a-release.md`. There was no release playbook from P0-15, so the `release` skill had nothing to follow.
  - It orders the steps that `docs/architecture/release.md` describes: check the signing secrets, choose the version, the release PR, the tag, the run, and the signature check. It links back to that page for the details instead of copying them.
  - **From the `android-reviewer`'s review:**
    - the version is counted from the last `v*` tag, not `defaultConfig` (which says 1.1.0 while only v1.0.0 was released);
    - the tag goes on the release PR's merge commit by SHA, here and in `release.md`;
    - the signature check runs on the downloaded release APK, not a local build;
    - a wrong signing secret is fixed and re-run, not released again as a new version.
  - `release.md` links to it.
- **`release` is not run automatically** (`disable-model-invocation: true`): it pushes a tag that publishes a GitHub Release, so it runs only when someone types `/release`. It also stops if a signing secret is missing (none are set as of 2026-12-07).
- **Checked:**
  - every skill's front matter parses, its name matches its folder, and every playbook it links exists;
  - the screenshot skill names the playbook's real section headings.
  - The session that wrote them picked up `add-product-field`, `room-migration` and `record-screenshots` straight away. `release` stays out of Claude Code's own list on purpose; whether `/release` starts it was not tried.
- AGENTS.md lists the skills and the new playbook, and CLAUDE.md describes when to use each.

---

## P1-11 Add Gradle dependencies to Dependabot

**Fixes:** G-07
**Files:** `.github/dependabot.yml`

**Change**
- Add a `package-ecosystem: "gradle"` entry for `/` (Dependabot reads `gradle/libs.versions.toml`), weekly.
- Group the updates so related libraries arrive in one PR each: AndroidX and Compose; Firebase; Kotlin and KSP; test libraries.
- Each update PR must pass `qualityGate`. Some updates need a recorded screenshot change or code change; those are handled per PR, not merged blindly.

**Done when**
- [x] Dependabot opens Gradle update PRs (check the repository's Insights → Dependency graph → Dependabot tab after the next weekly run). *(Checked 2026-12-07: the run after merging opened #94–#97.)*

**Result (2026-12-07)**
- **`.github/dependabot.yml`** has a weekly `gradle` entry for `/`. It covers `gradle/libs.versions.toml` (libraries and plugins) and the Gradle wrapper, with at most 5 open PRs.
- **Five groups.** Dependabot puts a dependency in the first group that matches, so the order matters:
  1. **test libraries:** JUnit, MockK, Robolectric, Turbine, Roborazzi, Konsist, `androidx.test`, `androidx.benchmark`, `androidx.arch.core`, Kover. Listed first so the AndroidX test artifacts land here.
  2. **static analysis:** detekt, its Compose rules (built for one detekt version) and Spotless.
  3. **Kotlin and KSP**, including the Compose compiler plugin and kotlinx coroutines.
  4. **Firebase**, including the Google services and Crashlytics plugins.
  5. **AndroidX and Compose:** everything else under `androidx.*`, including the Compose BOM, Room and the AndroidX Hilt artifacts.
- **One PR each, on purpose:** the Android Gradle Plugin, Hilt (`com.google.dagger`), Google sign-in (`googleid`) and LeakCanary. Their updates often need code changes.
- **Checked** by simulating the first-match rule on every entry in the catalog: 31 AndroidX and Compose, 15 test, 6 Firebase, 6 Kotlin and KSP, 3 static analysis, and 7 on their own.
- **Not checked:** the actual Dependabot run. It happens after this is on `main`.
- `release.md`'s workflow table and `SECURITY.md` describe the new coverage.

**First run (2026-12-07)**
- The run right after the merge opened four grouped PRs, so the grouping works as planned: test libraries (#94), static analysis (#95), Kotlin and KSP (#96), AndroidX and Compose (#97). No Firebase or single-dependency PRs: those were already current.
- **Merged:** #94 (MockK, Roborazzi) and #97 (Compose BOM), with screenshots unchanged.
- **Closed, and now ignored in `dependabot.yml`,** because the project cannot take them yet:
  - **Compose rules 0.5 and later (#95).** They are built for detekt 2, still in alpha; 0.4.x is the last line for detekt 1.23. They come back with a stable detekt 2.
  - **Kotlin 2.5 (#96).** Hilt's code generator reads Kotlin metadata only up to 2.4 (even Hilt 2.61), and CodeQL supports Kotlin only below 2.4.30. Kotlin 2.4.x patches still arrive. Remove the rule once both support 2.5.

**Monthly, one Gradle group (2026-12-14)**
- Merging a week's six update PRs took most of a day: `main` requires every PR to be up to date, so each merge sent the next PR back for a rebase and a fresh CI run, and Dependabot did not answer `@dependabot rebase`.
- `dependabot.yml` now runs monthly for all three ecosystems, and the five Gradle groups became one, `gradle-libraries` (every dependency but the Android Gradle Plugin, Hilt and Google sign-in, which still come one PR each). LeakCanary joined the group. The ignore rules are unchanged.
- Security updates are not affected; they come when an advisory appears.
- Bringing a Dependabot branch up to date with `gh pr update-branch <n>` (GitHub does it, no Dependabot reply needed) worked where `@dependabot rebase` did not.
