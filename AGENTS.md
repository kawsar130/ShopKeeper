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
| `app/src/main/java/com/shopkeeper/ui/` | `MainActivity` (splash, theme), `navigation/` (`ShopNavHost` registers the screens), `screens/`, `screens/components/` (shared `Shop*` components), `theme/`, `util/`, `viewmodel/` |
| `app/src/main/java/com/shopkeeper/di/` | Hilt modules |
| `app/src/test/` | JVM, Robolectric and Roborazzi tests; screenshot goldens in `app/src/test/snapshots/images/` |
| `app/src/sharedTest/` | Room migration test (runs on the JVM and on a device) |
| `firestore.rules`, `firestore-tests/` | Firestore security rules and their emulator tests |
| `gradle/libs.versions.toml`, `app/build.gradle.kts` | All versions and build settings. Docs never copy version numbers. |
| `docs/architecture/` | [overview](docs/architecture/overview.md), [data and sync](docs/architecture/data-and-sync.md), [Firestore schema](docs/architecture/firestore-schema.md), [testing](docs/architecture/testing.md), [design system](docs/architecture/design-system.md), [languages and formatting](docs/architecture/i18n.md), [CI and releases](docs/architecture/release.md), [glossary](docs/architecture/glossary.md) |
| `docs/playbooks/` | Step-by-step checklists: [add a screen](docs/playbooks/add-a-screen.md), [add a product field](docs/playbooks/add-a-product-field.md), [change the Room schema](docs/playbooks/add-a-room-migration.md), [add a string](docs/playbooks/add-a-string.md), [screenshot tests](docs/playbooks/record-screenshots.md), [make a release](docs/playbooks/make-a-release.md). Follow the matching playbook whenever one exists. |
| `docs/adr/` | Decisions and why they were made ([index](docs/adr/README.md)) |
| `docs/specs/` | Feature specs, written before a feature is built ([how and when](docs/specs/README.md), template `_template.md`) |
| `docs/archive/` | Old sprint plans, V2 specs and reports. Historical only: do not follow their commands, versions or plans. |
| `.claude/` | Claude Code project settings (`settings.json`, `hooks/`), skills (`skills/`: `add-screen`, `add-product-field`, `room-migration`, `record-screenshots`, `release`, each a short entry point to its playbook) and agents (`agents/`): **`android-reviewer`** reviews a change against these rules; **`test-writer`** writes tests the way [testing](docs/architecture/testing.md) describes; **`migration-reviewer`** checks that Room, `firestore.rules` and their tests change together. Other tools can use the agent files as checklists. |
| `.agents/skills/`, `skills-lock.json` | Google's Firebase skills (`firebase-firestore`, `firestore-rules-creation`, `firebase-security-rules-auditor`, `firebase-auth-basics`, `firebase-crashlytics`), installed with `npx skills` and linked into `.claude/skills/`. Vendor guidance only: these rules win where they disagree. |

## 3. Rules

Each rule names its check: tests in `ArchitectureRulesTest` and `DesignSystemRulesTest` (Konsist, parsed sources; the second holds rules 4, 5 and 11) and `ArchitectureInvariantsTest` (reflection, resources), plus lint and detekt. "Review only" means no automated check exists. Known violations are listed so you don't copy them; the rule tests list them too, and fail if one is fixed but still listed.

**1. Money is `Long` minor units.** Buying Price is `purchasePriceMinor`, Selling Price is `salesPriceMinor` (cents, poisha). No `Double`/`Float` for money anywhere. Convert only through `MinorUnits` (exact, `BigDecimal`) or the formatters in `ui/util/FormatUtils.kt`; show a price only with `formatPrice` (symbol first, in the app language's digits). Percentages (markup, margin) may be `Double`.
*Enforced by:* `money is never floating point`, `room entities have no floating-point columns` (ArchitectureRulesTest); `monetary fields in data models must be Long minor units`, `data models have no floating-point money getters`, `format utilities must never accept floating-point types` (ArchitectureInvariantsTest).

**2. No hardcoded user-facing text.** Composables use `stringResource(R.string.…)`. Every string exists in `values/`, `values-bn/` and `values-es/`. ViewModels emit `UiText.StringResource` or `UiText.PluralsResource` only (never `UiText.DynamicString` or a raw `String`), and send snackbar messages as `UserMessage` with a typed `Kind`. Never build sentences by concatenating strings: one format string per sentence (`label_required` for "Name *", `detail_pair` for "a • b").
*Enforced by:* `composables show no hardcoded text`, `view models emit only string resources` (ArchitectureRulesTest); `all supported locales must have 100 percent string translation parity with default strings xml`, `viewmodels must never expose raw String flows for user-facing feedback - must use UiText`, `auth and shop setup errors are typed UiText` (ArchitectureInvariantsTest); `numbers and dates follow the app language` (outside `ui/util`: no `.format(`, `DecimalFormat`, `NumberFormat`, `SimpleDateFormat`, `DateTimeFormatter`, or a currency symbol pasted in by hand), `translated text is never joined in code` (ArchitectureRulesTest: no `stringResource(…)` inside a string template or joined with `+`, no literal with "•" or " *"; a required field uses `ShopTextField(required = true)`); Android Lint (unused and missing translations). Joining plain values (`"$a $b"`) is review only.

**3. ViewModels take no `Context`, no callbacks and no `File`, and expose only read-only flows.**
When a ViewModel needs the Activity (the Google account picker), the screen does that part with `GoogleSignInLauncher` and passes the result in; see `PendingRequest` for a ViewModel that waits for it. This rule is part of the screen contract in [ADR-0007](docs/adr/0007-screen-contract.md) (Route/Screen split, one UiState, Actions, Effects), which screens move to in Phase 2; a new or migrated screen follows all of it.
*Enforced by:* `view models do not use Android Context`, `view model functions take no callbacks`, `view model functions take no File`, `view models expose no mutable flows`; for the screen contract, `screens take state, not ViewModels, Context or flows`, `ui states are immutable`, `view models send effects through a channel, not a SharedFlow` and `view models come from hiltViewModel, not by viewModels` (ArchitectureRulesTest). Known violations: none; every screen is on the contract, the product form as a `dialog<…>` destination with its own ViewModel. Staff is the simplest example.

**4. Colors, shapes, type and spacing come from the theme.** Use `MaterialTheme.colorScheme`, `MaterialTheme.shopColors` (success and warning), `MaterialTheme.shapes`, `MaterialTheme.typography` and `ShopSpacing` for padding and gaps. No `Color(0x…)`, no color-token imports and no `isSystemInDarkTheme()` colour switches outside `ui/theme/`.
*Enforced by:* `ui uses theme colors, not palette constants` (no import of any `Color.kt` constant and no `Color(0x…)` outside `ui/theme`), `color schemes set every role`, `typography sets every role`, `text sizes come from the typography` (no `fontSize =` outside `ui/theme`), `shapes come from the theme` (no `RoundedCornerShape(` outside `ui/theme`), `spacing comes from ShopSpacing` (no raw dp in a padding, `spacedBy` gap, `PaddingValues` or `Spacer` outside `ui/theme`) (DesignSystemRulesTest).

**5. Use the shared components.**
- Dialogs: `ShopDialog` (a dialog with a title and a row of buttons uses its `title`, `confirmButton` and `dismissButton` slots rather than building its own; the delete-account dialog's stacked buttons are a different layout and draw themselves), `ShopFormDialog` (full-width forms and pickers; `ShopFormDialogContent` inside a navigation `dialog<…>` destination) / `ShopConfirmationDialog`.
- Empty states: `ShopEmptyState`.
- Cards on screens: `ShopCard` (the outlined, flat card) and `ShopSectionCard` (a card that starts with an `IconBadge`, a title and an optional subtitle; `ShopSectionHeader` is that header on its own).
- Errors and warnings shown in place: `ShopErrorBanner`.
- Chips: `ShopFilterChip` (one value of a few; `accent` for the units) and `ShopMoreChip` (the "+ More" or "+ Add" action at the end of a row).
- Search: `SearchBarComponent`.
- Text input: `ShopTextField`.
- Quantity and unit: `QuantityUnitRow`.
- Snackbars: `ShopSnackbarHost` with `showUserMessage(...)`.
- Top bars of inner screens: `ShopTopBar`.
- Sync badge: `SyncStatusIndicator`.

All live in `ui/screens/components/`.
*Enforced by:* `dialogs go through ShopDialog`, `text fields go through ShopTextField`, `chips go through ShopFilterChip`, `screens draw cards with ShopCard` (DesignSystemRulesTest); empty states and the rest: review only. Known violations: none.

**6. Room is the only source the UI observes. Only the data layer talks to Firebase.** Writes go to Room first, marked pending, then sync. See [data and sync](docs/architecture/data-and-sync.md).
*Enforced by:* `ui never talks to FirestoreService`, `only the data layer and DI use Firebase` (ArchitectureRulesTest); `inventory viewmodels must observe Room SSOT via Repositories and never reference Firestore directly` (ArchitectureInvariantsTest). Known violations: `AuthViewModel` and `SettingsViewModel` use `FirebaseAuth` [P3-05]; `util/CrashLogger` [P3-03].

**7. The Firestore contract stays in step.** Every key `FirestoreService.toFirestoreMap()` writes must be allowed by `firestore.rules`. Rules changes need passing emulator tests. See [Firestore schema](docs/architecture/firestore-schema.md).
*Enforced by:* `FirestoreRulesSchemaTest`, and `firestore-tests/` in CI.

**8. Resources are referenced through `R`,** never looked up by name (the release resource shrinker removes resources that are only looked up by name).
*Enforced by:* `resources must be referenced through R, never looked up by name`.

**9. Touch targets are at least 48dp** (40dp for icons in dense rows), with at least 4dp between targets. Buttons and fields set a minimum height (`heightIn(min = …)`), not a fixed one, so they grow with the system font size (the stock quantity box is the one exception; see [design system](docs/architecture/design-system.md)).
*Enforced by:* `icon buttons are at least 40dp` (DesignSystemRulesTest; sizes set in an `IconButton`'s arguments); the 200% font goldens of the product form and Settings. Other targets and the 4dp gap: review only.

**10. Terminology: "Buying Price" and "Selling Price"** in UI text, comments and docs. Never "Purchase Price" or "Sales Price" in user-facing text. Code names stay `purchasePriceMinor`/`salesPriceMinor` until P3-09.
*Enforced by:* `ui text says Buying Price and Selling Price` (ArchitectureRulesTest, English `strings.xml`); comments and docs: review only.

**11. One motion system.** Durations, easing and transitions come from `ShopMotion` (`ui/theme/Motion.kt`); no ad-hoc `tween(...)` and no default `fadeIn()`/`expandVertically()`. Collapsible content uses `AnimatedVisibility(enter = ShopMotion.expandIn(), exit = ShopMotion.collapseOut())`. Lazy list items use `Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)`. A new screen gets its level in `ShopMotion.depth`.
*Enforced by:* `lazy list items animate` (DesignSystemRulesTest), `ShopMotionTest` (screen transitions); ad-hoc `tween`/`fadeIn`: review only.

**12. Navigation uses typed destinations, and only the session moves the user between graphs.** Screens are `@Serializable` objects in `Destination` (`ui/navigation/Destinations.kt`), listed in `Destination.all` and registered once in `ShopNavHost` (`ui/navigation/ShopNavHost.kt`), which passes them to `SessionNavHost`. `MainActivity` holds only the splash, the theme and `ShopNavHost`. No code reads, builds or compares a route string; use `NavDestination.toDestination()`. Sign-in and shop setup (`AuthGraph`) and the shop (`MainGraph`) are switched only by the session state (`sessionTargetFor`, `FollowSession`); screens change that state and never navigate between the graphs. See [ADR-0007](docs/adr/0007-screen-contract.md) part 9.
*Enforced by:* `navigation uses typed destinations, not route strings`, `every destination is listed and has a screen`, `main activity only hosts the app` (ArchitectureRulesTest); `SessionNavigationTest`.

**13. No file in `ui/` is over 400 lines.** Split a file that grows past it by what each part draws or does (a card, a top bar, a dialog, the screen's contract), moving whole blocks.
*Enforced by:* `ui files stay under 400 lines` (ArchitectureRulesTest).

## 4. Commands

```bash
./gradlew qualityGate          # everything CI runs on the app: formatting, detekt, unit tests with screenshot verification and coverage floors, lint, R8 release build
./gradlew quickCheck           # formatting, detekt, unit tests with coverage floors, and lint (the pre-push hook)
./gradlew :app:koverHtmlReportProdDebug   # coverage report, at app/build/reports/kover/htmlProdDebug/index.html
./gradlew spotlessApply        # format all Kotlin with ktlint; run it before committing (rules: .editorconfig)
./gradlew lintProdDebug        # Android Lint; any warning not in app/lint-baseline.xml fails
./gradlew detekt               # static analysis + Compose rules (config/detekt/); any finding not in its baseline fails
./gradlew testProdDebugUnitTest --tests '*SomeTest'   # one test class
./gradlew recordRoborazziProdDebug --tests '*SomeScreenshotTest*'  # re-record goldens you changed on purpose; look at each image before committing
./gradlew assembleDevDebug     # installable dev build (com.shopkeeper.dev)
(cd firestore-tests && npm ci && npm test)   # firestore.rules on the emulator (Node 24.12+, Java 21+)
./gradlew :app:generateBaselineProfile        # after changing startup, the product list or search (device or emulator API 33+); sign in to the dev app first (docs/architecture/testing.md); commit app/src/main/generated/baselineProfiles/
```

Avoid the generic `./gradlew test` and `./gradlew build`; they run every variant and are slow.

## 5. Definition of done

- [ ] `./gradlew qualityGate` passes. If `firestore.rules` changed, the rules tests also pass.
- [ ] New logic has tests, and the coverage floors hold (raise a floor when coverage goes up; never lower one). New or changed UI has screenshot goldens, re-recorded only for intended changes.
- [ ] New strings exist in all three locales.
- [ ] Room schema changes have a migration, the exported schema JSON, and a case in `AppDatabaseMigrationTest`.
- [ ] Docs that describe what you changed are updated in the same PR (`docs/architecture/`, this file, `CHANGELOG.md` under `[Unreleased]`).
- [ ] One task per PR, on a short-lived branch. Conventional Commit messages.

**For a feature** (anything with a spec in [`docs/specs/`](docs/specs/README.md)), also:

- [ ] The spec is merged first, and an ADR exists if the feature makes a structural decision (section 6, or a new architectural pattern).
- [ ] The code is where the repository map (section 2) puts it (in its feature module once Phase 4 creates them), and new screens follow the screen contract ([ADR-0007](docs/adr/0007-screen-contract.md)) through the [add-a-screen playbook](docs/playbooks/add-a-screen.md).
- [ ] Every new ViewModel action and repository method has a test, the screenshots are recorded, and the Firestore rules tests cover every new path.
- [ ] The spec's acceptance criteria are ticked in the PR, and its status is set to `Built in #NN`.
- [ ] `ROADMAP.md` is updated if the feature was listed there.

## 6. Change only with an ADR

- the sync and stock-merge model (`ProductRepository` push/apply, `ProductDao` confirm/rebase queries)
- money types or conversions
- the Firestore data model or `firestore.rules`: new collections, or changed or removed fields. (Adding an optional product field follows the [add-a-product-field playbook](docs/playbooks/add-a-product-field.md) instead.)
- signing and release configuration

Write the ADR first ([`docs/adr/`](docs/adr/README.md), template `_template.md`), then the code.

## 7. Pitfalls

- **CSV export:** no UTF-8 BOM, and currency headers must be ASCII (`CsvExporter.getSafeCurrencyHeader`). Spreadsheet apps on phones corrupt anything else.
- **Custom top bars:** full-screen composables need `Modifier.statusBarsPadding()`.
- **Generated files:** never edit `app/schemas/*.json` or `app/src/main/generated/**` by hand. (Claude Code's project settings deny it.)
- **Release builds:** these fall back to the debug key unless `-PrequireReleaseSigning=true` is passed. Never distribute such a build. See [CI and releases](docs/architecture/release.md).
- **Demo Mode:** shops whose id is empty or starts with `DEMO` are local-only and never sync. Keep it that way.
