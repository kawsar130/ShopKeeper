# Audit findings (2026-12-04)

These are the findings from a review of the whole repository at commit `7e9543e`: code, docs, tests, CI and agent tooling. Every finding has an ID, and the phase checklists refer to these IDs. A finding is closed when the task that fixes it is done; the task is listed in the **Fixed by** column.

Line numbers are correct as of `7e9543e` and will drift. Search by symbol name if a line no longer matches.

Severity:
- **High** — wrong behaviour, a release risk, or misleads agents on every task.
- **Medium** — slows or destabilises future work.
- **Low** — cleanup.

## What is already good (keep it)

- **Money:** prices are exact `Long` minor units end to end, converted through `MinorUnits` (BigDecimal), with tests.
- **Stock merging:** the model (`serverQuantity` + `quantityDelta`) makes stock changes from different phones add up instead of overwriting each other. `StockMergeTest` and `ProductRepositorySyncRaceTest` cover it.
- **Shop isolation:** products are scoped per shop in Room (`ProductRepositoryShopIsolationTest`).
- **Migrations:** Room migrations 1→6 are tested on real SQLite (`src/sharedTest/.../AppDatabaseMigrationTest.kt`).
- **Firestore rules:** tested on the emulator (`firestore-tests/`) and run in CI.
- **CI hygiene:** GitHub Actions are pinned to exact commits, and CI checks that the release APK keeps `default_web_client_id`.
- **Startup:** a Baseline Profile and a startup benchmark exist.
- **Screenshots:** Roborazzi screenshot tests run in English, Bengali and Spanish, light and dark.

---

## D: Documentation accuracy

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| D-01 | High | The tech stack versions in the agent docs are years out of date. Real values: AGP 9.5.3, Kotlin 2.4.21, Gradle 9.9.3, Compose BOM 2026.11.01, Nav 2.10.2, Hilt 2.60.1, Room 2.8.5, Work 2.12.0, DataStore 1.3.0, credentials 1.6.0, googleid 1.2.1, compileSdk 37.2, targetSdk 36, daemon JDK 21. | `AGENTS.md` (stack section), `README.md` (badges and stack), `CONTRIBUTING.md` (prerequisites), `docs/ARCHITECTURE.md` §1 and §5 | P0-01, P0-04 |
| D-02 | High | The docs say the database is v3 with `MIGRATION_2_3`. The code is at v6, with migrations 1_2, 2_3, 1_3, 3_4, 4_5 and 5_6. | `AppDatabase.kt` (`version = 6`), `app/schemas/1-6.json`; `README.md`, `docs/ARCHITECTURE.md` §1 and §4 | P0-01, P0-03 |
| D-03 | High | The documented sync model does not exist. There are no per-product `SYNCED/PENDING_SYNC/SYNCING/SYNC_FAILED` states, no `SyncStatus.PENDING_SYNC`, and no `upsertProduct`, `enqueueOneTimeSync`, `markProductsAsSynced` or `commitBatch`. In reality a product has `isPendingSync: Boolean`, and `SyncStatus` is one app-wide sealed class (`Idle/Syncing/Success/Error/Offline/PendingSync`). | `docs/ARCHITECTURE.md` §2; `AGENTS.md` invariant 5; `data/model/SyncStatus.kt`, `data/local/ProductEntity.kt` | P0-03 |
| D-04 | High | The docs claim MVI, a sealed `UiEvent`, `onEvent(...)` and a single immutable `StateFlow<UiState>` per ViewModel. None of these exist. ViewModels expose many separate flows and take callbacks. | `docs/ARCHITECTURE.md` §1, `docs/adr/0004-*`, `CONTRIBUTING.md`; `ProductViewModel.kt`, `SettingsViewModel.kt` | P0-01, P0-05 |
| D-05 | High | The docs say products sync in `firestore.batch()` chunks of 400. The code pushes them in `runTransaction` chunks of `PUSH_CHUNK_SIZE = 200`, merging stock deltas. Only `deleteShop` still uses 400-op batches. | `docs/adr/0003-*`, `docs/ARCHITECTURE.md` §2, `README.md`, `AGENTS.md`; `ProductRepository.PUSH_CHUNK_SIZE`, `FirestoreService.commitProductChanges` | P0-05, P0-03 |
| D-06 | High | The documented Firestore data model (`shops/{id}/info/`, `staff/{email}`, `users/{uid}/profile`) is wrong. The rules allow only `/shops/{shopId}` and `/shops/{shopId}/products/{productId}`. Staff are kept in a `collaborators` array on the shop document. | `docs/ARCHITECTURE.md` §5; `firestore.rules`, `FirestoreService.findUserShops` | P0-03 |
| D-07 | Medium | The DI section is wrong. `NetworkModule` also provides `FirestoreService`. `RepositoryModule` uses `@Provides` and also provides `AccountReauthenticator`. `@ViewModelScoped` is not used anywhere. | `docs/ARCHITECTURE.md` §4; `di/*.kt` | P0-03 |
| D-08 | Medium | The flavor claims are wrong. LeakCanary is `debugImplementation`, so it also ships in `prodDebug`, not "dev only". Crashlytics is applied to all variants, with `mappingFileUploadEnabled = false`. | `app/build.gradle.kts`; flavor tables in `AGENTS.md`, `README.md`, `CONTRIBUTING.md`, `docs/ARCHITECTURE.md` §6 | P0-01, P0-04 |
| D-09 | High | Five documents give five different "quality gate" command sets: AGENTS.md, CONTRIBUTING.md and the PR template, ROADMAP.md, CI_CD_WORKFLOW.md, and `ci.yml`, which is the only real one. | see files | P0-07, P0-14 |
| D-10 | Medium | The same rules are copied into about 9 files and will drift. The money rule appears in AGENTS, CLAUDE, .cursorrules, copilot-instructions, CONTRIBUTING, SECURITY, ADR-0002, ARCHITECTURE and the PR template. Build commands appear in 6 places, and flavor tables in 4. | see files | P0-01, P0-02 |
| D-11 | Medium | The planning docs look current but are not. The `V2_COMMERCIAL_ROADMAP_SPEC.md` dates have passed and none of its sprints shipped; its migration numbers clash with the real v4–v6, and it contains absolute paths to an old repo name. `SPRINT_4_5` has every box unchecked although the work shipped. `ROADMAP.md` says adaptive layouts are 0% done, but they shipped in #49. `docs/reports/*` predate the AGP 9 upgrade. `docs/sprints/PULL_REQUEST_TEMPLATE.md` duplicates `.github/pull_request_template.md` and lists invalid commands. | `docs/V2_*`, `docs/sprints/*`, `docs/reports/*`, `ROADMAP.md` | P0-06 |
| D-12 | High | The docs claim enforcement that does not exist. "All non-negotiable invariants are machine-enforced" (AGENTS.md) and "Enforced at compile-time" (ADR-0002) are false; see G-01. | `AGENTS.md` (guardrails), `docs/adr/0002-*` | P0-01, P0-05, P1-04 |
| D-13 | Medium | The docs contradict the test. AGENTS.md allows `UiText.DynamicString` in ViewModels, but `ArchitectureInvariantsTest` "view models must not show untranslated text" forbids it. | `AGENTS.md` invariant 2; `ArchitectureInvariantsTest.kt` | P0-01 |
| D-14 | Low | The tone hurts agents: emoji headings, LaTeX (`$\le 400$`, `$\ge 40\text{dp}$`), unverifiable claims ("sub-10ms", "<2s tests", "30-60s CI") and marketing language ("Enterprise-Grade", "Top 5%"). | most docs | P0-08 |
| D-15 | High | Several docs that agents need are missing: an accurate sync and conflict guide, a testing guide (Robolectric, Roborazzi, sharedTest, `FakeCloud`, when to re-record), a glossary, an i18n guide, a release and versioning guide, and step-by-step playbooks ("add a product field", "add a screen", "add a string"). | n/a | P0-15, P2-16 |
| D-16 | Medium | Docs reference files and things that do not exist: `.github/workflows/build-apk.yml`, `RoomMigrationTest.kt`, `testDebugUnitTest`/`lintDebug`/`assembleDebug` (invalid with flavors), `firebase-crashlytics-ktx`, `docs/agents.md`, `/ship`, `/review`, `/test`, a "Compose preview sidecar" `curl` command. `android describe`/`android run` need an external CLI that is not listed as a prerequisite. | `docs/sprints/SPRINT_TRACKER.md`, `docs/CI_CD_WORKFLOW.md`, `.agents/agents/*`, `AGENTS.md` | P0-01, P0-06, P0-07, P0-09 |
| D-17 | Low | Test counts in the docs are wrong ("25" and "28"). There are 160 `@Test` methods. | `README.md`, `CONTRIBUTING.md`, `docs/CI_CD_WORKFLOW.md`, `.githooks/pre-push` | P0-04, P0-07, P0-14 |
| D-18 | Low | `SECURITY.md` lists 1.0.x as the supported version; `versionName` is 1.1.0. | `SECURITY.md` | P0-07 |

## T: Agent tooling

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| T-01 | Medium | `.agents/skills/` holds 28 copied Google Android skills (LiteRT, CameraX, Media3 Cast, Glance, Billing, Ink, credentials and more). Most do not apply to this app, they duplicate skills already installed at user level, nothing indexes them, and Claude Code does not read `.agents/`. The folder is untracked (`git status`: `?? .agents/`). | `.agents/skills/` | P0-09 |
| T-02 | Medium | The `.agents/agents/*.md` personas are generic web reviewers (XSS, CORS, cookies, JS `describe/it`) and reference missing files. | `.agents/agents/*.md` | P0-09, P1-09 (**fixed**) |
| T-03 | Medium | There is no project-level Claude Code setup: no `.claude/settings.json` (permissions, hooks), no `.claude/skills/` and no `.claude/agents/`. | `.claude/` contains only `worktrees/` | P1-08, P1-09, P1-10 (**fixed**: settings, hook, agents and skills) |
| T-04 | Low | Two stale git worktrees (801 MB) under `.claude/worktrees/` contain old copies of the docs, which show up in searches. About 16 local branches report "not merged" because they were squash-merged. | `git worktree list`, `git branch --no-merged main` | P0-10 |
| T-05 | Medium | `CLAUDE.md`, `.cursorrules` and `.github/copilot-instructions.md` are partial copies of AGENTS.md rather than pointers to it. | those files | P0-02 |

## G: Quality gates and enforcement

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| G-01 | High | `ArchitectureInvariantsTest` checks rules by grepping source text, and it has gaps (each gap is a live violation or an unchecked rule): **(a)** it bans only `Red*` color tokens, while `Green*` tokens are imported in `MainActivity.kt`, `SettingsScreen.kt`, `ProductCard.kt` and `SyncStatusIndicator.kt`; **(b)** it bans `material3.AlertDialog` but not `androidx.compose.ui.window.Dialog`, which is used raw in `AddEditProductDialog.kt`, `CurrencySelector.kt` and `SettingsScreen.kt`; **(c)** it does not check `Context` in ViewModels, which `AuthViewModel.signInWithCredentialManager(context)` and `SettingsViewModel.deleteAccountAndData(context, …)` both take; **(d)** it does not check inline `Color(0x…)`, `animateItem`, touch targets, terminology or the canonical-component rules. | `app/src/test/.../ArchitectureInvariantsTest.kt` | P1-04 (**checks added**), P1-05 (**a, b, c fixed**) |
| G-02 | Medium | There is no `lint {}` block: no `warningsAsErrors`, no baseline and no explicit checks, so "0 warnings" is not enforced. | `app/build.gradle.kts` | P1-01 (**fixed**) |
| G-03 | Medium | There is no formatter or static analysis: no ktlint/Spotless, no detekt and no Compose lint rules. `.editorconfig` exists but nothing applies it. | build files | P1-02, P1-03 (**fixed**) |
| G-04 | Low | Test coverage is not measured (no Kover or JaCoCo). | build files | P1-06 (**fixed**) |
| G-05 | Medium | The gates differ: pre-push runs only tests and lint (no Roborazzi), and `release.yml` skips Roborazzi and the rules tests. | `.githooks/pre-push`, `.github/workflows/release.yml` | P0-14, P1-07 (**fixed**) |
| G-06 | Medium | There is no single gate command that the pre-push hook, CI and docs all share. | n/a | P0-14 |
| G-07 | Medium | Dependabot does not watch the Gradle dependencies (`gradle/libs.versions.toml`); only GitHub Actions and `firestore-tests` npm packages. Library updates and Gradle-side security fixes are not raised automatically. Found 2026-12-05. | `.github/dependabot.yml` | P1-11 (**fixed**) |
| G-08 | Low | Unused imports are not caught: ktlint in this setup leaves them, and detekt's `UnusedImports` is off by default. 57 had built up in 18 files, 18 of them left behind when P1-05 replaced the raw dialogs. Found 2026-12-06 by the `android-reviewer` smoke test. | `config/detekt/detekt.yml` | P1-05 follow-up (**fixed** in #90: rule on, imports removed) |

## R: Release

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| R-01 | High | When the signing secrets are missing, release signing quietly falls back to the debug keystore. `release.yml` would then publish a debug-signed APK/AAB as a GitHub Release. | `app/build.gradle.kts` `signingConfigs.release` `else` branch; `.github/workflows/release.yml` | P0-11 |

## A: Architecture (data and presentation structure)

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| A-01 | Medium | The app is one `:app` module organised by layer, with no domain layer. Nothing at compile time stops UI code from importing data sources. | `settings.gradle.kts` | P4-* |
| A-02 | High | `ProductRepository` (728 lines) does too much. It holds product CRUD, the sync engine (push, pull, status), the realtime listeners, shop creation and lookup, currency, staff management, account and shop deletion, CSV export and demo seeding. | `data/repository/ProductRepository.kt` | P3-04, P3-05 |
| A-03 | High | `ProductRepository` creates its own `CoroutineScope(SupervisorJob() + Dispatchers.IO)`, which is never cancelled, and starts 3 collectors in `init`. It hardcodes `Dispatchers.IO` throughout and defaults `firebaseAuth = FirebaseAuth.getInstance()`. This makes it hard to test and its lifecycle unclear. | `ProductRepository.kt` (constructor, `init`) | P3-02 |
| A-04 | Medium | There are two sync paths. Every write starts `pushPendingChanges` on the repository's own scope and also schedules `SyncWorker`; a network collector pushes as well. | `ProductRepository.addProduct/updateProduct/deleteProduct/reassignCategory`, `init` | P3-04 |
| A-05 | Medium | The logic that picks the next "Offline / PendingSync / Idle / Error" status is copy-pasted about 10 times. | `ProductRepository.pushPendingChanges`, `syncFromRemote`, `applyRemoteSnapshot`, listener `onError` | P3-04 |
| A-06 | High | The data layer carries English text. `SyncStatus.Success("Synced with Cloud Database")`, `SyncStatus.Error("No Shop Database linked.")`, raw `Exception("Device is offline…")`, and session defaults `"My Shop"`, `"$"`, `"General"`, `"pcs"`. ViewModels show `error.message` inside translated strings. | `ProductRepository.kt`, `UserSessionRepository.kt`, `ProductViewModel.saveProduct/deleteProduct`, `AuthViewModel` | P3-03 |
| A-07 | High | All 3 ViewModels are scoped to the activity (`by viewModels()` in `MainActivity`), live for the whole app and are shared across screens. `ProductViewModel` serves Products, Categories and the product form; `SettingsViewModel` serves Settings and Staff; `AuthViewModel` serves Auth, Setup and logout. `hiltViewModel()` is never used, although `hilt-navigation-compose` is a dependency. | `MainActivity.kt` | P2-03 |
| A-08 | High | Screens pass callbacks and `Context` into ViewModels: `saveProduct(..., onSuccess, onError)`, `renameCategory(..., onSuccess)`, `exportInventory(cacheDir, onFileReady)`, `deleteAccountAndData(context, onSuccess)`, `signInWithCredentialManager(context)`. | `ui/viewmodel/*.kt` | P1-05 (**Context fixed**), P2-04 |
| A-09 | Medium | One-time messages use `MutableSharedFlow<UiText>()` with no buffer, so a message is dropped or suspended when no collector is active (for example during rotation). | `ProductViewModel._toastMessage`, `SettingsViewModel._message` | P2-04 |
| A-10 | Medium | There is no `AuthRepository`. `AuthViewModel` and `SettingsViewModel` inject `FirebaseAuth` directly, and `AuthViewModel` builds `CredentialManager` itself. | `AuthViewModel.kt`, `SettingsViewModel.kt` | P1-05 (**CredentialManager moved to the UI**), P3-05 |
| A-11 | Medium | Product validation is split between `ProductViewModel.saveProduct` and about 80 lines in `AddEditProductDialog`'s save `onClick`, and the form `onSave` lambda takes 10 arguments. | `AddEditProductDialog.kt`, `ProductViewModel.kt` | P2-06 |
| A-12 | High | Categories are not modelled. They exist as free text on each product, plus a `custom_categories` set in DataStore that never leaves the phone. Another staff phone never sees a category that has no products. The magic strings `"All"` and `"General"` are spread through the VM, the UI and `CatalogRules`. | `UserSessionRepository.customCategoriesFlow`, `CatalogRules.kt` | P3-08 |
| A-13 | Medium | Each cloud snapshot clears every synced row of the shop and reinserts the whole list (`ProductDao.syncRemoteProducts`), so the full list re-emits on every remote change. `getPendingCount` loads full rows just to count them. This is fine at hundreds of products and slow at many thousands. | `ProductDao.syncRemoteProducts`, `ProductRepository.getPendingCount` | P3-07 |
| A-14 | Low | `AppDatabase.getInstance` is a hand-written singleton alongside Hilt. ID generation is duplicated (`ProductRepository.addProduct` and `ProductEntity.fromDomain`). `updatedAt` is a `String` of milliseconds used as the optimistic-concurrency token. | `AppDatabase.kt`, `ProductEntity.kt` | P3-06, P3-10 |
| A-15 | Medium | The code names prices `purchasePrice*`/`salesPrice*` (165 occurrences), while the terminology rule requires "Buying Price"/"Selling Price". The rule and the code disagree. | `grep -rn purchasePrice app/src/main` | P3-09 |
| A-16 | Low | `deleteShop` deletes the products and then the shop in several separate client-side steps that are not atomic. A failure halfway leaves a partly deleted shop. | `FirestoreService.deleteShop` | P3-11 |
| A-17 | Low | `util/CrashLogger` (Crashlytics non-fatal logging) is never called, so caught errors are only written to logcat and never reach Crashlytics. Found 2026-12-05. | `grep -rn "CrashLogger\." app/src/main` returns nothing | P3-03 (moved from P2-17) |
| A-18 | Low | `FirestoreService` parses product documents in two copies of the same code: `getProducts` (full refresh) and `observeProducts` (realtime). A new field added to only one of them disappears after the other runs. Found 2026-12-05. | `FirestoreService.getProducts`, `FirestoreService.observeProducts` | P3-07 |

## U: UI layer

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| U-01 | High | **Bug.** `ShopSnackbarHost` decides "error" vs "success" by searching the translated message for English words (`fail`, `error`, `cannot`, `unable`, `already used`, `not found`). In Bengali and Spanish every error shows with a success icon and color. | `MainActivity.kt` `ShopSnackbarHost` | P0-12 |
| U-02 | Medium | **Bug.** `SpecCodeInputRow` keys `rememberSaveable(code)` on the text, so the expanded state resets on every keystroke and clearing the text collapses the field. | `SpecCodeInputRow.kt` | P0-13 |
| U-03 | Medium | Form state is lost on rotation. It uses `remember` (45 uses) where `rememberSaveable` is needed (8 uses): the product form fields, the category dialog inputs, `expandedStates` on the category screen, and the staff email input. | `AddEditProductDialog.kt`, `CategoryScreen.kt`, `StaffManagementScreen.kt` | P2-06, P2-04 |
| U-04 | High | Screens take ViewModels directly (`ProductListScreen`, `SettingsScreen`, `StaffManagementScreen`, `AuthScreen`, `ShopSetupScreen`); only `CategoryScreen` takes plain state and callbacks. `MainActivity.kt` (467 lines) builds the Categories, Settings and Staff scaffolds and top bars inline, and holds category business wiring. | `ui/screens/*`, `MainActivity.kt` | P2-04, P2-05 |
| U-05 | Medium | Navigation uses string routes (`Screen(val route: String)`, commented "Type-safe" but it is not). The start destination is recomputed from `authState` while Auth and Setup also navigate from `LaunchedEffect`, so there are two sources of navigation truth. | `ui/navigation/Screen.kt`, `MainActivity.kt` | P2-02 |
| U-06 | High | The design system is mostly bypassed:<br>• 150 hardcoded `fontSize =` against 1 use of `MaterialTheme.typography`.<br>• About 70 inline `RoundedCornerShape(...)`.<br>• Components use raw `Green*` tokens with `isSystemInDarkTheme()`.<br>• `Theme.kt` never sets `outlineVariant`, `inverseSurface` or `surfaceContainer*`, so Material's default purple tints leak in.<br>• `Theme.kt` sets the deprecated `window.statusBarColor`/`navigationBarColor`. | `grep -rn "fontSize =" app/src/main`, `ui/theme/Theme.kt` | P1-05 (**Green\* tokens fixed**), P2-07 |
| U-07 | Medium | Canonical components are bypassed: raw `Dialog()` in 3 places (G-01b), raw `OutlinedTextField` in `CategoryScreen`, `CurrencySelector` and `QuantityUnitRow`, and hand-built empty states in `CurrencySelector` and `CategoryPickerBottomSheet`. | those files | P1-05 (**Dialog() fixed**), P2-08 (**CurrencySelector and QuantityUnitRow text fields fixed**) |
| U-08 | Medium | UI patterns are duplicated:<br>• A section card (surface, 1dp outline, 16dp radius) appears about 15 times.<br>• Also repeated: the icon-in-tinted-box header, the dialog title plus Cancel/Confirm row, the error banner, filter-chip styling, and the TopAppBar plus divider (3 times in `MainActivity`).<br>• `isExpandedOrMedium` is computed in 3 places. | `SettingsScreen`, `StaffManagementScreen`, `ShopSetupScreen`, `AuthScreen`, `CategoryScreen` | P2-08 |
| U-09 | Medium | Files are too large: `SettingsScreen` 877 lines, `CategoryScreen` 780, `AddEditProductDialog` 693, `CurrencySelector` 545 (which includes a 60-row table of currency names). | those files | P2-09 |
| U-10 | High | Localization is broken in several places:<br>• Strings are built with `+` (`+ " *"`, `+ "?"`, `" • "`, `"(${size})"`, `"$threshold $unit"`).<br>• The currency symbol is prefixed by hand in about 10 places.<br>• `String.format(Locale.US, "%.1f")` is used for percentages, and `SimpleDateFormat("MMM dd, yyyy hh:mm a")` for dates.<br>• `FormatUtils` groups digits with `Locale.US`.<br>• Unit names (`pcs`, `kg`…), currency names, and `"All"`/`"General"` are shown untranslated.<br>• `AuthScreen` checks the error text for `"DEVELOPER_ERROR"`. | `AddEditProductDialog.kt`, `ProductCard.kt`, `SettingsScreen.kt`, `QuantityUnitRow.kt`, `CurrencySelector.kt`, `FormatUtils.kt`, `AuthScreen.kt` | P2-10 |
| U-11 | Low | Lazy list items are missing `animateItem` in `CurrencySelector`, `CategoryPickerBottomSheet` and `ShopSetupScreen` (which also has no `key`). The products inside an expanded category are drawn with a plain `forEach`. | those files | P2-11 (**keys and animateItem fixed; the category products `forEach` is open**) |
| U-12 | Medium | Touch targets: the currency picker close button is `IconButton(Modifier.size(32.dp))`. Text fields fixed at `.height(48.dp)` clip at large font sizes (`QuantityUnitRow`, `CurrencySelector`). | those files | P2-12 (**CurrencySelector field fixed in P2-08**) |
| U-13 | Medium | Compose stability and work in composition:<br>• No `@Immutable`/`@Stable` annotations anywhere, and `List`/`Map` parameters are unstable.<br>• `ProductListScreen` collects `unfilteredProducts` even when no dialog is open.<br>• Category grouping runs an O(n·m) lookup during composition (`CategoryScreen`).<br>• `LanguageManager.getCurrentLanguage()` is read in composition without being observable. | `ProductListScreen.kt`, `CategoryScreen.kt`, `SettingsScreen.kt` | P1-03, P2-13 |
| U-14 | Medium | Accessibility:<br>• The `ShopTextField` and `QuantityUnitRow` labels are separate `Text`s that are not linked to their fields.<br>• A checkbox inside a `clickable` row is announced twice (Settings).<br>• Clickable rows have no `Role` or selected state.<br>• Edit/Delete descriptions do not name the product.<br>• `ShopConfirmationDialog` reads its title twice.<br>• There is no live region for error banners or sync changes. | `ShopTextField.kt`, `SettingsScreen.kt`, `ProductCard.kt`, `ShopDialog.kt`, `CategoryScreen.kt` | P2-14 |
| U-15 | Medium | Adaptive layout:<br>• It uses `screenWidthDp >= 600` instead of window size classes; the `material3-window-size-class` dependency is unused.<br>• There is no bottom navigation on phones.<br>• The Auth and Setup cards have no max width.<br>• The Staff screen gets squeezed in landscape or with the keyboard open.<br>• The Setup shop list has a fixed `height(200.dp)`. | `MainActivity.kt`, `AdaptiveNavigationShell.kt`, `ProductListScreen.kt`, `AuthScreen.kt`, `ShopSetupScreen.kt`, `StaffManagementScreen.kt` | P2-07, P2-15 |
| U-16 | Low | Dead code and noise: an unreachable `else if (filteredCurrencies.isEmpty())` branch in `CurrencySelector`, an unused `GreenSuccess` import in `SettingsScreen` (removed in P1-04), and `@OptIn(ExperimentalFoundationApi)` annotations on expressions. | those files | P2-17 |
| U-17 | Medium | The language picked in Settings is probably lost after a restart on Android 7–12 (API 24–32). `LanguageManager` uses `AppCompatDelegate.setApplicationLocales`, but the manifest does not declare `AppLocalesMetadataHolderService` with `autoStoreLocales`, and nothing else saves the choice. Android 13+ saves it itself. Found 2026-12-05; not yet reproduced on a device. | `AndroidManifest.xml`, `ui/util/LanguageManager.kt` | **Fixed** in #77 (moved out of P2-10) |
| U-18 | Medium | `parseToMinorUnits` turns every `,` into `.`, so a price typed with a thousands separator (`1,500`) is saved as 1.50. Found 2026-12-05. | `ui/util/FormatUtils.kt` | **Fixed** in #77 (moved out of P2-10) |

## X: Tests

| ID | Sev | Finding | Evidence | Fixed by |
|---|---|---|---|---|
| X-01 | Medium | Some things have no tests: `AuthViewModel`, most of `SettingsViewModel` (only account deletion is tested), `SyncWorker`, and Compose interactions (only screenshots exist). There are no instrumented tests apart from the shared migration test. | `app/src/test/**` | P2-18, P3-12 |
| X-02 | Low | Tests build the concrete `ProductRepository` because there are no repository interfaces or shared fakes. Every feature test has to wire the whole data layer. | `app/src/test/.../data/repository/*` | P3-05, P4-04 |
