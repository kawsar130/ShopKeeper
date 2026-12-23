# Playbook: add a screen

Every screen follows the screen contract in [ADR-0007](../adr/0007-screen-contract.md): a typed destination, a `Route` that owns the ViewModel, a stateless `Screen`, one `UiState`, one `Action` type and an `Effect` channel. The Staff screen is the worked example throughout: open its files next to this list.

| Part | Staff's file |
| :--- | :--- |
| Destination | `ui/navigation/Destinations.kt` (`Destination.Staff`) |
| Graph entry | `ui/navigation/ShopNavHost.kt` (`composable<Destination.Staff>`) |
| Contract and ViewModel | `ui/viewmodel/StaffViewModel.kt` (`StaffUiState`, `StaffAction`, `StaffEffect`, `StaffViewModel`) |
| Route and Screen | `ui/screens/StaffScreen.kt` (`StaffRoute`, `StaffScreen`), `StaffDialogs.kt` |
| Previews | `ui/screens/StaffScreenPreviews.kt` |
| Tests | `ui/viewmodel/StaffViewModelTest.kt`, `ui/screens/StaffScreenTest.kt`, `ui/screenshot/StaffScreenScreenshotTest.kt` |

Paths are under `app/src/main/java/com/shopkeeper/` and `app/src/test/java/com/shopkeeper/`. In the steps below, `X` is the new screen's name (`About`, `Reports`).

## Before you start

- **Is it a feature?** If the screen does something new for the user, write its spec first ([docs/specs](../specs/README.md)). A screen that only shows what exists (an About screen) needs no spec.
- **Where is it reached from?** A new screen usually opens from an existing one, as Staff opens from Settings. Decide which section it belongs to (Products, Categories or Settings): the bottom bar or rail keeps that section selected while it is open.
- **Does it need a new shared component?** Use the shared `Shop*` components (AGENTS.md rule 5) first. Add a new one only when two screens need it, and list it in rule 5.

## Steps

1. **Destination.** In `ui/navigation/Destinations.kt`, add `@Serializable data object X : Destination` (a `data class` if it takes arguments, each with a default, like `ProductForm(val productId: String? = null)`), with a one-line KDoc. Add it to `Destination.all` as `X` (or `X()` for a data class); once the list outgrows one line, wrap it inside `listOf(…)`.
   - Rule test: `every destination is listed and has a screen` fails until the destination is in `all` and registered once (step 7).
2. **Its place in the app.** Two exhaustive `when`s must name it, so the build fails until they do:
   - `ShopMotion.depth` (`ui/theme/Motion.kt`): its level. A screen opened from any section, Products included, is level 2, as Staff is; levels 0 and 1 are the sections themselves, and moving among those fades. Add a case to `ShopMotionTest` for the slide in and out.
   - `ShopSection.of` (`ui/navigation/ShopSection.kt`): the section it belongs to, or `null` outside a shop. The bottom bar's selection, `openShopSection` and the splash all read it. Add a case to `ShopNavigationSuiteTest` that the right section stays selected.
   - `SessionNavigationTest`: register `composable<Destination.X> {}` in its NavHost (`every destination type maps back from its graph node` fails without it) and add X to the list in `every shop screen but the product list and its form ends the splash itself`. Tapping the section's button while X is open does nothing under Categories or Settings, and returns to the list under Products.
3. **Strings.** Add every word the screen shows, its title first (`x_title`), to `values/`, `values-bn/` and `values-es/strings.xml`, next to the strings of the screen it opens from ([add-a-string](add-a-string.md)). Say "Buying Price" and "Selling Price". A value the screen shows is passed in as a placeholder, never joined in code. The app's name is already there as `app_name`, "ShopKeeper" in every language.
4. **Contract and ViewModel** in `ui/viewmodel/XViewModel.kt`, or `XContract.kt` and `XViewModel.kt` if the file would pass 400 lines (as Settings does):
   - `@Immutable data class XUiState(…)` with every value the screen reads. Lists are `ImmutableList`; text the ViewModel produces is `UiText`.
   - `sealed interface XAction` with every tap and edit, and `fun onAction(action: XAction)` as the only entry point.
   - `sealed interface XEffect` for one-time things (a snackbar is `ShowMessage(val message: UserMessage)`), sent through `Channel<XEffect>(Channel.BUFFERED)` and exposed as `val effects: Flow<XEffect> = channel.receiveAsFlow()`. A screen with nothing one-time can leave effects out.
   - `@HiltViewModel class XViewModel @Inject constructor(…)`: repositories and `SavedStateHandle` only, never a `Context`, a callback or a `File` (rule 3). Expose `val state: StateFlow<XUiState>` built with `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), XUiState())`.
   - **A screen with nothing to do** (an About screen, where the only tap is back) has no `XAction` and no `onAction`: its `XScreen` takes `state`, `onBack` and `modifier`. If its state never changes, `MutableStateFlow(XUiState(…)).asStateFlow()` is enough.
   - App facts such as the version name: `BuildConfig` is not generated in this project (`buildFeatures` has only `compose`). Turn on `buildConfig = true` in `app/build.gradle.kts` in the same PR rather than copying the version into a string, which would drift.
   - Form input lives in `SavedStateHandle` (`savedState.getStateFlow(key, …)`), so it survives rotation and process death (ADR-0007 part 8).
   - Rule tests: `view models do not use Android Context`, `view model functions take no callbacks`, `view models expose no mutable flows`, `view models send effects through a channel, not a SharedFlow`, `ui states are immutable`, `view models emit only string resources`.
5. **ViewModel test** in `ui/viewmodel/XViewModelTest.kt`: one test per `XAction`, with mocked repositories (MockK), an `UnconfinedTestDispatcher` set as `Dispatchers.Main` (reset in `@After`) and Turbine for effects, as `StaffViewModelTest` does ([testing](../architecture/testing.md)). The ViewModel coverage floor in `app/build.gradle.kts` must still hold. A ViewModel with no logic of its own (it only maps a repository flow) still gets a test that the state reaches the screen.
6. **Route and Screen** in `ui/screens/XScreen.kt`:
   - `fun XRoute(<navigation lambdas>, modifier: Modifier = Modifier, viewModel: XViewModel = hiltViewModel())` collects `state` with `collectAsStateWithLifecycle()`, handles `effects` with `ObserveEffects` (a snackbar goes through `scope.launch { snackbarHostState.showUserMessage(…) }`), and calls `XScreen`.
   - `fun XScreen(state: XUiState, onAction: (XAction) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier, snackbarHostState: SnackbarHostState = remember { SnackbarHostState() })` is stateless. It draws a `Scaffold` with `ShopTopBar(title = stringResource(R.string.x_title), onBack = onBack)` and `ShopSnackbarHost(snackbarHostState)`.
   - Content: theme colours, `MaterialTheme.shapes`, `MaterialTheme.typography`, `ShopSpacing` for every padding and gap, and the shared components (rules 4 and 5). Content that can be taller than the window scrolls as a whole; cap its width with `widthIn(max = 760.dp)` *before* `fillMaxWidth()`. A screen with a text field adds `consumeWindowInsets(padding).imePadding()` to its content ([design system](../architecture/design-system.md)).
   - Dialogs go in their own file (`XDialogs.kt`) once the screen file grows; every `ui/` file stays under 400 lines (rule 13).
   - Rule tests: `screens take state, not ViewModels, Context or flows`, `composables show no hardcoded text`, the `DesignSystemRulesTest` rules.
7. **Graph entry.** Register the screen once, in `ui/navigation/ShopNavHost.kt`: in `shopSectionScreens`, next to Staff, or in `productScreens` if it opens from the product list:
   ```kotlin
   composable<Destination.X> {
       XRoute(onBack = { navController.popBackStack() })
   }
   ```
   Then open it from where the user reaches it, through a lambda, as Settings opens Staff: the screen sends an action, its ViewModel sends an effect (`SettingsEffect.OpenStaff`), its Route calls `onOpenX`, and `ShopNavHost` passes `onOpenX = { navController.navigate(Destination.X) }`. Never build or compare a route string (rule 12). A screen reachable straight from a section button can skip the effect and call the lambda from the Route.
   - **This changes the screen it opens from,** with the same care: a case for the new action in that screen's ViewModel test and interaction test, and its screenshots re-recorded (a new row or button shows in them).
   - That ViewModel may have no room left under detekt's limits. `SettingsViewModel` doesn't: one more `when` branch trips `CyclomaticComplexMethod`, and one more function trips `TooManyFunctions`. Make room first (there: one function that sets or clears the dialog instead of `openDialog` and `closeDialog`, and the `if` in `onAction` moved into a function); don't add to the baseline.
8. **Previews** in `ui/screens/XScreenPreviews.kt`: `private` `@Preview` functions of `XScreen` for each main state, each wrapped in `ShopKeeperTheme`. One is dark: `uiMode = Configuration.UI_MODE_NIGHT_YES` on the annotation *and* `ShopKeeperTheme(darkTheme = true)`, as `StaffScreenPreviews.kt` does.
9. **Screenshot tests** in their own file, `ui/screenshot/XScreenScreenshotTest.kt`, as Staff has; the states the previews show ([record-screenshots](record-screenshots.md)):
   - light and dark;
   - Bengali and Spanish (`@Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)`) if the screen has text that can run long;
   - tablet (`DeviceQualifiers.TABLET`) if the layout changes with width.

   Record them with `./gradlew recordRoborazziProdDebug --tests '*XScreenScreenshotTest*'` and look at every image.
10. **Interaction test** in `ui/screens/XScreenTest.kt`: render `XScreen` with fixed states, tap through the main actions and assert the exact `onAction` calls and callbacks (`StaffScreenTest`). Pin the device with `@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)`.
11. **Docs.** Several docs name every screen, so each new screen touches them:
    - `docs/architecture/overview.md`: the ViewModel list, the `Destination` list, the depth levels, and the sentence on which screens open from Settings.
    - `docs/architecture/design-system.md`: the `depth` row of the motion table, `ShopTopBar`'s "Used by", and the screens capped at 760dp.
    - The KDoc that lists screens: `ShopMotion.depth`, `ShopSection.of`, `openShopSection`, `shopSectionScreens`, `SessionNavHost`, `MainGraph` and `ShopTopBar`.
    - AGENTS.md: rule 5 if the screen adds a shared component; rule 3's "Known violations" stays "none".
    - `CHANGELOG.md` under `[Unreleased]`, in an "Added" section for a new screen (start one if there is none).
12. **Check:** `./gradlew spotlessApply`, then `./gradlew qualityGate`. Before the PR, ask the `android-reviewer` agent to review the branch.

## Common failures

| Failure | Cause |
| :--- | :--- |
| `when` must be exhaustive in `Motion.kt` or `ShopSection.kt` | Step 2 is missing. |
| `every destination is listed and has a screen` | The destination is not in `Destination.all`, or it is registered twice or not at all. |
| `every destination type maps back from its graph node` | X is not registered in `SessionNavigationTest`'s NavHost (step 2). |
| The app stays on the splash when Android restores it on X | `showsWithoutProductList` (`ShopSection.kt`) says false for X; only the product list and dialogs over it may. |
| `composables show no hardcoded text` | A literal in a `Text(…)` or `contentDescription`; move it to `strings.xml`. |
| `all supported locales must have 100 percent string translation parity …` | A key is missing from `values-bn` or `values-es`. |
| `spacing comes from ShopSpacing` | A raw `dp` in a padding, `spacedBy`, `PaddingValues` or `Spacer`. |
| detekt `LongParameterList` or `LongMethod` | Split the screen into smaller private composables (a card, a section) instead of adding to the baseline. |
| detekt `CyclomaticComplexMethod` or `TooManyFunctions` on the screen it opens from | That ViewModel was already at the limit; see step 7. |
| detekt `MaxLineLength` in `Destinations.kt` | `Destination.all` outgrew one line; wrap it inside `listOf(…)` (step 1). |
| `java.lang.OutOfMemoryError` in screenshot tests under `qualityGate` | Can be goldens that changed (seen once, with those of the screen it opens from). Run `./gradlew verifyRoborazziProdDebug --tests '*SettingsScreenScreenshotTest*'` alone to see the normal diffs. |
| A screenshot test fails in CI but not locally | The golden was not recorded or not committed; see [record-screenshots](record-screenshots.md). |
