# AGENTS.md

Instructions for AI coding agents and human contributors. This is the single source of project rules; `CLAUDE.md`, `.cursorrules` and `.github/copilot-instructions.md` only point here.

**Trust order:** code > tests > this file > other docs. If they disagree, follow the code and fix the doc in the same change.

**Current plan:** the codebase is being modernized in phases. Before structural work, read [`docs/modernization/README.md`](docs/modernization/README.md) and take the next unticked task.

## 1. The app in three lines

ShopKeeper is an offline-first Android inventory app for small shops. The owner and invited staff share one product list (code, Buying Price, Selling Price, stock) synced through Cloud Firestore. All reads come from Room, so everything works offline.

## 2. Repository map

| Where | What |
| :--- | :--- |
| `app/src/main/java/com/shopkeeper/data/` | `model/`, `local/` (Room), `remote/` (Firestore), `repository/`, `sync/` (WorkManager), `auth/`, `export/` (CSV) |
| `app/src/main/java/com/shopkeeper/ui/` | `MainActivity`, `navigation/`, `screens/`, `screens/components/` (shared `Shop*` components), `theme/`, `util/`, `viewmodel/` |
| `app/src/main/java/com/shopkeeper/di/` | Hilt modules |
| `app/src/test/` | JVM, Robolectric and Roborazzi tests; screenshot goldens in `app/src/test/snapshots/images/` |
| `app/src/sharedTest/` | Room migration test (runs on the JVM and on a device) |
| `firestore.rules`, `firestore-tests/` | Firestore security rules and their emulator tests |
| `gradle/libs.versions.toml`, `app/build.gradle.kts` | All versions and build settings. Docs never copy version numbers. |
| `docs/architecture/` | [overview](docs/architecture/overview.md), [data and sync](docs/architecture/data-and-sync.md), [Firestore schema](docs/architecture/firestore-schema.md), [testing](docs/architecture/testing.md), [design system](docs/architecture/design-system.md), [languages and formatting](docs/architecture/i18n.md), [CI and releases](docs/architecture/release.md), [glossary](docs/architecture/glossary.md) |
| `docs/playbooks/` | Step-by-step checklists: [add a product field](docs/playbooks/add-a-product-field.md), [change the Room schema](docs/playbooks/add-a-room-migration.md), [add a string](docs/playbooks/add-a-string.md), [screenshot tests](docs/playbooks/record-screenshots.md). Follow the matching playbook whenever one exists. |
| `docs/adr/` | Decisions and why they were made ([index](docs/adr/README.md)) |
| `docs/archive/` | Old sprint plans, V2 specs and reports. Historical only: do not follow their commands, versions or plans. |

## 3. Rules

Each rule names its check. "Review only" means no automated check exists yet; the task that adds one is in brackets. Known violations are listed so you don't copy them.

**1. Money is `Long` minor units.** Buying Price is `purchasePriceMinor`, Selling Price is `salesPriceMinor` (cents, poisha). No `Double`/`Float` for money anywhere. Convert only through `MinorUnits` (exact, `BigDecimal`) or the formatters in `ui/util/FormatUtils.kt`. Percentages (markup, margin) may be `Double`.
*Enforced by:* `ArchitectureInvariantsTest`: `room entities must never use Double or Float for database persistence`, `monetary fields in data models must be Long minor units`, `data models have no floating-point money getters`, `format utilities must never accept floating-point types`.

**2. No hardcoded user-facing text.** Composables use `stringResource(R.string.…)`. Every string exists in `values/`, `values-bn/` and `values-es/`. ViewModels emit `UiText.StringResource` only (never `UiText.DynamicString` or a raw `String`), and send snackbar messages as `UserMessage` with a typed `Kind`. Never build sentences by concatenating strings.
*Enforced by:* `all supported locales must have 100 percent string translation parity with default strings xml`, `view models must not show untranslated text`, `viewmodels must never expose raw String flows for user-facing feedback - must use UiText`, `auth state error payload must be typed UiText`. Hardcoded strings in composables: review only [P1-04]; Android Lint covers unused and missing translations.

**3. ViewModels take no `Context`, no callbacks and no `File`.**
*Enforced by:* review only [P1-04]. Known violations: `AuthViewModel.signInWithCredentialManager(context)` and `SettingsViewModel.deleteAccountAndData(context, onSuccess)` [P1-05]; callback parameters in `ProductViewModel` and `SettingsViewModel` [P2-04].

**4. Colors, shapes and type come from the theme.** Use `MaterialTheme.colorScheme`, `MaterialTheme.shapes` and `MaterialTheme.typography`. No `Color(0x…)` and no color-token imports outside `ui/theme/`.
*Enforced by:* `presentation layer must never import static alert color tokens directly` (covers the `Red*` tokens only); the rest is review only [P1-04]. Known violations: `Green*` tokens in `MainActivity`, `ProductCard`, `SyncStatusIndicator`, `ShopSnackbar` [P1-05]; hardcoded `fontSize` and `RoundedCornerShape` across screens [P2-07].

**5. Use the shared components.**
- Dialogs: `ShopDialog` / `ShopConfirmationDialog`.
- Empty states: `ShopEmptyState`.
- Search: `SearchBarComponent`.
- Text input: `ShopTextField`.
- Quantity and unit: `QuantityUnitRow`.
- Snackbars: `ShopSnackbarHost` with `showUserMessage(...)`.
- Sync badge: `SyncStatusIndicator`.

All live in `ui/screens/components/`.
*Enforced by:* `presentation layer must never import raw Material AlertDialog directly`; the rest is review only [P1-04]. Known violations: raw `Dialog()` in `AddEditProductDialog`, `CurrencySelector`, `SettingsScreen` [P1-05].

**6. Room is the only source the UI observes. Only the data layer talks to Firebase.** Writes go to Room first, marked pending, then sync. See [data and sync](docs/architecture/data-and-sync.md).
*Enforced by:* `inventory viewmodels must observe Room SSOT via Repositories and never reference Firestore directly`, `only the repository talks to Cloud Firestore`. Known violation: `AuthViewModel` and `SettingsViewModel` inject `FirebaseAuth` [P3-05].

**7. The Firestore contract stays in step.** Every key `FirestoreService.toFirestoreMap()` writes must be allowed by `firestore.rules`. Rules changes need passing emulator tests. See [Firestore schema](docs/architecture/firestore-schema.md).
*Enforced by:* `FirestoreRulesSchemaTest`, and `firestore-tests/` in CI.

**8. Resources are referenced through `R`,** never looked up by name (the release resource shrinker removes resources that are only looked up by name).
*Enforced by:* `resources must be referenced through R, never looked up by name`.

**9. Touch targets are at least 48dp** (40dp for icons in dense rows), with at least 4dp between targets.
*Enforced by:* review only [P2-12].

**10. Terminology: "Buying Price" and "Selling Price"** in UI text, comments and docs. Never "Purchase Price" or "Sales Price" in user-facing text. Code names stay `purchasePriceMinor`/`salesPriceMinor` until P3-09.
*Enforced by:* review only.

**11. One motion system.** Durations, easing and transitions come from `ShopMotion` (`ui/theme/Motion.kt`); no ad-hoc `tween(...)` and no default `fadeIn()`/`expandVertically()`. Collapsible content uses `AnimatedVisibility(enter = ShopMotion.expandIn(), exit = ShopMotion.collapseOut())`. Lazy list items use `Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)`. A new screen gets its level in `ShopMotion.depth`.
*Enforced by:* `ShopMotionTest` (screen transitions); the rest is review only [P1-04].

## 4. Commands

```bash
./gradlew qualityGate          # everything CI runs on the app: formatting, detekt, unit tests with screenshot verification, lint, R8 release build
./gradlew quickCheck           # formatting, detekt, unit tests and lint (the pre-push hook)
./gradlew spotlessApply        # format all Kotlin with ktlint; run it before committing (rules: .editorconfig)
./gradlew lintProdDebug        # Android Lint; any warning not in app/lint-baseline.xml fails
./gradlew detekt               # static analysis + Compose rules (config/detekt/); any finding not in its baseline fails
./gradlew testProdDebugUnitTest --tests '*SomeTest'   # one test class
./gradlew recordRoborazziProdDebug --tests '*SomeScreenshotTest*'  # re-record goldens you changed on purpose; look at each image before committing
./gradlew assembleDevDebug     # installable dev build (com.shopkeeper.dev)
(cd firestore-tests && npm ci && npm test)   # firestore.rules on the emulator (Node 24.12+, Java 21+)
./gradlew :app:generateBaselineProfile        # after changing startup, the product list or search (device or emulator API 33+); commit app/src/main/generated/baselineProfiles/
```

Avoid the generic `./gradlew test` and `./gradlew build`; they run every variant and are slow.

## 5. Definition of done

- [ ] `./gradlew qualityGate` passes. If `firestore.rules` changed, the rules tests also pass.
- [ ] New logic has tests. New or changed UI has screenshot goldens, re-recorded only for intended changes.
- [ ] New strings exist in all three locales.
- [ ] Room schema changes have a migration, the exported schema JSON, and a case in `AppDatabaseMigrationTest`.
- [ ] Docs that describe what you changed are updated in the same PR (`docs/architecture/`, this file, `CHANGELOG.md` under `[Unreleased]`).
- [ ] One task per PR, on a short-lived branch. Conventional Commit messages.

## 6. Change only with an ADR

- the sync and stock-merge model (`ProductRepository` push/apply, `ProductDao` confirm/rebase queries)
- money types or conversions
- the Firestore data model or `firestore.rules`: new collections, or changed or removed fields. (Adding an optional product field follows the [add-a-product-field playbook](docs/playbooks/add-a-product-field.md) instead.)
- signing and release configuration

Write the ADR first ([`docs/adr/`](docs/adr/README.md), template `_template.md`), then the code.

## 7. Pitfalls

- **CSV export:** no UTF-8 BOM, and currency headers must be ASCII (`CsvExporter.getSafeCurrencyHeader`). Spreadsheet apps on phones corrupt anything else.
- **Custom top bars:** full-screen composables need `Modifier.statusBarsPadding()`.
- **Generated files:** never edit `app/schemas/*.json` or `app/src/main/generated/**` by hand.
- **Release builds:** these fall back to the debug key unless `-PrequireReleaseSigning=true` is passed. Never distribute such a build. See [CI and releases](docs/architecture/release.md).
- **Demo Mode:** shops whose id is empty or starts with `DEMO` are local-only and never sync. Keep it that way.
