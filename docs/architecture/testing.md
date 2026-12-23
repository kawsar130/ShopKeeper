# Testing

This page covers how the tests are organised, how to run them, and how to write new ones. Run everything CI runs with `./gradlew qualityGate`; [AGENTS.md](../../AGENTS.md) lists the other commands.

## Where tests live

| Folder | Runs in | What goes here |
| :--- | :--- | :--- |
| `app/src/test/java/com/shopkeeper/` | `./gradlew testProdDebugUnitTest` (JVM, with Robolectric where Android is needed) | Unit tests, ViewModel tests, repository tests on an in-memory Room database, Compose UI tests, Roborazzi screenshot tests, architecture tests. Mirrors the main package layout. |
| `app/src/sharedTest/java/com/shopkeeper/` | Both the unit tests (Robolectric) and `connectedAndroidTest` (a device) | Tests that must also pass on real hardware. Today that is `AppDatabaseMigrationTest`. |
| `app/src/test/snapshots/images/` | Read by `verifyRoborazziProdDebug` | Screenshot goldens, one PNG per screenshot test. Named `<package>.<TestClass>.<testName>.png`. |
| `firestore-tests/` | `cd firestore-tests && npm ci && npm test` (Node, Firestore emulator) | Tests for `firestore.rules`. |
| `baselineprofile/` | `./gradlew :app:generateBaselineProfile`, `:baselineprofile:connectedDevBenchmarkReleaseAndroidTest` (device or emulator, API 33+) | Baseline Profile generation and the startup benchmark. Not part of `qualityGate`. |

Unit tests run with `isIncludeAndroidResources = true`, so `R.string` and real resources work under Robolectric. The debug variant also packages `app/schemas/`, which the migration test needs.

## Kinds of tests and how to write them

**Plain logic.** These are pure Kotlin: no Android, no Robolectric. Examples: `ProductCalculationTest`, `ProductFilterLogicTest`, `CategoryCrudLogicTest`, `FormatUtilsTest`. When logic lives in a composable, move it into a plain function or object first (for example `CatalogRules`), then test that. Tests must exercise the real code, never a copy of it.

**ViewModels.**
- Set the main dispatcher in `@Before` (`Dispatchers.setMain(UnconfinedTestDispatcher())`) and reset it in `@After`. If the ViewModel does work off the main thread, inject the dispatcher (`@Dispatcher(ShopDispatchers.Default)`) and pass the test's dispatcher, as `CategoriesViewModelTest` does. `ProductListViewModelTest` does the same.
- Mock repositories with MockK (`mockk(relaxed = true)`) and stub only the flows the test needs.
- Collect one-time messages with `launch(start = CoroutineStart.UNDISPATCHED) { flow.collect { … } }`, or with Turbine.
- Assert on typed values (`UserMessage.Kind`, `UiText.StringResource.resId`), never on English text.

Examples: `ProductListViewModelTest`, `AccountDeletionTest`, `ShopSetupViewModelTest`, `SessionViewModelTest`. Once Phase 3 adds repository fakes, ViewModel tests use those instead of mocks.

For a screen on the [screen contract](../adr/0007-screen-contract.md), `StaffViewModelTest` is the example: one test per `Action`; effects read with Turbine (`vm.effects.test { … }`); the state collected in `backgroundScope` so its `WhileSubscribed` flow runs; an effect sent before anyone collects still arrives; and the form survives a new ViewModel built on the same `SavedStateHandle` (process death). Its screenshots render the stateless `XScreen` with fixed states (`StaffScreenScreenshotTest`), and its validator has its own test (`StaffEmailValidatorTest`). `ObserveEffectsTest` covers the shared effect collector with a `TestLifecycleOwner`.

**Repository and sync.**
- Run with `@RunWith(RobolectricTestRunner::class)` and `@Config(sdk = [33])`.
- Use a real in-memory Room database (`Room.inMemoryDatabaseBuilder`) with the real `ProductDao`.
- Replace `FirestoreService` with a mock backed by `FakeCloud`, an in-memory copy of one shop's products in the cloud. It merges stock with the same `FirestoreService.resolvePushedQuantity` the app uses.
- `FakeCloud.duringCommit` runs code in the middle of an upload, which is how race tests simulate an edit made while a push is in flight.
- Call `awaitStartupCheck()` on a new `ProductRepository`, with `networkMonitor.isOnline` starting `false`. The repository's startup connectivity check reads Room from its own background scope, and if that read comes after the test closes the database, the failure lands in a later test. The helper also waits for the startup repairs (the claim of pre-v5 rows, and the move of products filed under "All" with its upload), but not for the tail of a push an edit started; P3-02 injects the scope so tests can cancel and join it instead.
- A test that builds a `ProductRepository` runs under Robolectric even with a mocked DAO: the repository logs from its background scope, and `android.util.Log` throws on the plain JVM.

Examples: `StockMergeTest` (several phones sharing one `FakeCloud`), `ProductRepositorySyncRaceTest`, `ProductRepositoryShopIsolationTest`.

**Room migrations.** These live in `AppDatabaseMigrationTest` in `src/sharedTest`. Use `MigrationTestHelper`:
1. Create the database at the old version.
2. Insert rows with raw SQL.
3. Call `runMigrationsAndValidate(...)` with the real `AppDatabase.MIGRATION_*` objects.
4. Query the result.

Room checks the migrated schema against the exported JSON in `app/schemas/`. See the [Room migration playbook](../playbooks/add-a-room-migration.md).

**Compose UI interaction.**
- Run under Robolectric with `createComposeRule()`.
- Find nodes by semantics (`hasSetTextAction()`, content descriptions, or text from `R.string` read through `ApplicationProvider`), never by hard-coded English.

- For a whole screen, render its stateless `XScreen` with a fixed `UiState` in `ShopKeeperTheme(darkTheme = false)`, collect the `onAction` calls in a list, and assert the exact list. A dialog that a tap opens appears only when the ViewModel answers, so test the tap and the open dialog separately, or set the answer by hand with `mutableStateOf` (as `CategoriesScreenTest` does). A field keeps its fixed value, so type into one field per test.
- Inside a dialog, match with `hasAnyAncestor(isDialog())` when the same text is also on the screen behind it.
- Pin the screen with `@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)`: Robolectric's default screen is 320dp wide and short, and whether a button is reachable can depend on it.

A new screen gets a ViewModel test, screenshots and an interaction test; the [add-a-screen playbook](../playbooks/add-a-screen.md) lists them in order.

Examples: `SpecCodeInputRowTest` (one component); `ProductListScreenTest`, `CategoriesScreenTest` and the other `*ScreenTest` files in `ui/screens/` (whole screens).

**Screenshots (Roborazzi).**
- Annotate with `@RunWith(RobolectricTestRunner::class)`, `@GraphicsMode(GraphicsMode.Mode.NATIVE)` and `@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)`.
- Render one stateless composable in `ShopKeeperTheme(darkTheme = …)`, then call `composeTestRule.onRoot().captureScreenshot()` (`ScreenshotTestUtils.kt`). That helper applies a small tolerance, so font rendering differences between macOS and Linux CI don't fail the test.
- Cover light and dark. Add `bn` and `es` (`@Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)`) wherever text length matters. Add `DeviceQualifiers.FOLDABLE` or `TABLET` where the layout changes, and `SMALL_PHONE` (360dp) where long amounts or large text could run out of room.

Examples: `CanonicalComponentsScreenshotTest` (shared components), `StaffScreenScreenshotTest` (a whole screen). See the [screenshot playbook](../playbooks/record-screenshots.md).

**Architecture rules.** The rules in AGENTS.md are checked by three test classes. AGENTS.md names the test for each rule.
- **`ArchitectureRulesTest`** and **`DesignSystemRulesTest`** use [Konsist](https://docs.konsist.lemonappdev.com/) to read the parsed Kotlin sources: imports, declarations, and the code inside functions. `DesignSystemRulesTest` holds the theme, shared-component and list-animation rules (AGENTS.md rules 4, 5 and 11), `ArchitectureRulesTest` the rest; both read the sources once through `KonsistSources`, which also has `assertOnlyKnown`.
  - Each rule lists the code that already broke it, with the task that fixes it, in a `known` set.
  - A new violation fails with "New violations, fix them".
  - A listed one that has been fixed fails with "Fixed, so remove them from the known list", so the lists only shrink.
- **`ArchitectureInvariantsTest`** holds checks that need reflection on compiled classes (money types, `UiText` payloads) or resource files (translation parity, resources looked up by name).
- **Adding a rule to AGENTS.md:** add its test to `ArchitectureRulesTest` (or `DesignSystemRulesTest` for a design-system rule) in the same PR, or write "review only" in AGENTS.md.

**Firestore rules.** In `firestore-tests/rules.test.mjs`, using `@firebase/rules-unit-testing`:
- `describe` blocks group cases by area;
- every case asserts with `assertSucceeds` or `assertFails`;
- cover the owner, staff, a stranger and a signed-out user for anything new.

`FirestoreRulesSchemaTest` (Kotlin) separately checks that every key `toFirestoreMap()` writes is in the rules' `hasOnly` list.

## Naming

- **Test classes** are named after the class under test plus `Test` (`FormatUtilsTest`), or after the behaviour for cross-cutting tests (`StockMergeTest`, `AccountDeletionTest`).
- **Test functions** are backtick sentences that state the behaviour: `` `clearing the typed code keeps the field open` ``.
- **Screenshot test functions** use `componentOrScreen_state_variant`, for example `productCard_lowStock_dark` or `shopSnackbar_error_bengali`. The function name becomes the golden's file name.

## When a test fails

- **Unit test:** the report is at `app/build/reports/tests/testProdDebugUnitTest/index.html`. In CI it is uploaded as `unit-test-results`.
- **Screenshot:** Roborazzi writes `*_actual.png` and `*_compare.png` to `app/build/outputs/roborazzi/` (CI artifact `roborazzi-diffs`).
  - If the change was not intended, fix the code.
  - If it was intended, re-record only that test and look at the new image.
- **detekt:** the report is at `build/reports/detekt/detekt.html` (CI artifact `detekt-report`). As with lint, fix new findings; the baseline `config/detekt/baseline.xml` only shrinks.
- **Lint:** the report is at `app/build/reports/lint-results-prodDebug.html`. Any warning fails the build, unless it is listed in `app/lint-baseline.xml` (the issues that existed when this was turned on).
  - Fix new warnings, never add them to the baseline.
  - When you fix a baselined issue, regenerate the file with `./gradlew updateLintBaselineProdDebug` and commit it, so the list only shrinks.
- **Coverage floor:** `koverVerifyDataLayer` or `koverVerifyViewModels` names the rule, today's percentage and the floor. Add tests for the code you changed; never lower a floor. The full report is `./gradlew :app:koverHtmlReportProdDebug`.
- **Flaky test:** fix it or delete it. Never retry it until it passes.
- **`UncaughtExceptionsBeforeTest`:** an earlier test left a coroutine running, and it failed after that test ended. The test that fails is not the cause; the `Suppressed:` stack trace in its report names the code that threw. The usual causes are above: a `viewModelScope` not cancelled, or a repository whose startup check outlived its database.

## Compose compiler report

Shows which composables can skip redrawing and which parameters are stable:

```bash
./gradlew :app:compileProdDebugKotlin --rerun -PcomposeCompilerReports=true
```

Read `app/build/compose_compiler/app-composables.txt`. Every composable is `skippable` (strong skipping is on by default), so look at the parameters: one without `stable` is compared by identity, or checked at run time, and an equal value in a new object can redraw. That matters in lists (`ProductCard`, `CategoryChips`), much less elsewhere. Without `--rerun`, an incremental compile overwrites the report with only the files it recompiled.

## Baseline Profile and startup benchmark

Both need a phone or emulator (API 33+) and uninstall `com.shopkeeper.dev` when they finish. They never touch `com.shopkeeper`.

1. **Sign in first.** Install the dev app (`./gradlew assembleDevDebug`, then `adb install`), sign in to a shop with products, and wait for the list. The recording scrolls and searches; it edits nothing. Without a session it falls back to Demo Mode, which never syncs, so the profile silently loses the Firestore and gRPC code that a real shop runs at startup.
2. **Record:** `./gradlew :app:generateBaselineProfile`.
3. **Check it was signed in:** `grep -c syncRemoteProducts app/src/main/generated/baselineProfiles/baseline-prof.txt` must not be 0.
4. **Measure:** `./gradlew :baselineprofile:connectedDevBenchmarkReleaseAndroidTest`, on `main` and on your branch, one after the other on the same phone. It starts the app in Demo Mode, so it cannot show a profile that lost the syncing code; step 3 can. Runs differ by 10 to 20 ms, so treat a smaller difference as none.

## Coverage (Kover)

Kover measures line coverage of the `prodDebug` unit tests, Robolectric and screenshot tests included. Generated code (Hilt, Dagger, Room `_Impl`, `ComposableSingletons`, `BuildConfig`, `R`), `ui.theme` and `@Preview` functions are not counted.

| Package | Floor | Measured (2026-12-08) |
| :--- | ---: | :--- |
| `com.shopkeeper.data` | 52% | 52.01% |
| `com.shopkeeper.ui.viewmodel` | 98% | 98.74% |

The whole app is at 32.6%; the screens are covered by screenshots and interaction tests rather than by line coverage, so there is no floor for them. The floors live in `app/build.gradle.kts` (`kover { reports { variant(...) { verify { … } } } }`).

- **The floors only go up.** When a PR raises coverage, raise the floor to the new value rounded down in the same PR.
- Both `quickCheck` and `qualityGate` check them.

## Coverage gaps (known)

These have no tests yet:
- `SyncWorker`;
- the work done in each screen's Route: snackbars, the share sheet, the Google account picker, applying a language.

There are no device tests apart from the shared migration test. The gaps are tracked as finding X-01; task P3-12 closes them. (Every screen got its interaction tests in P2-18.)
