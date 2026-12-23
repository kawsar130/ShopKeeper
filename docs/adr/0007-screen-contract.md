# ADR-0007: One contract for every screen

## Status
Accepted (2026-12-07). Completes the UI-state part of [ADR-0004](0004-jetpack-compose-mvi-stateflow-presentation.md). Screens move to it one per PR in Phase 2 of the [modernization plan](../modernization/phase-2-ui-contract.md) (P2-02 to P2-06). Staff is the first (`ui/screens/StaffScreen.kt`, `ui/viewmodel/StaffViewModel.kt`) and is the example to copy; the rule tests' known lists name the screens still to migrate.

## Context
ADR-0004 chose Compose with `StateFlow` state, but did not say what a screen looks like. Today:
- Three ViewModels (`AuthViewModel`, `ProductViewModel`, `SettingsViewModel`) are created in `MainActivity` with `by viewModels()` and shared by several screens. A screen's state is spread over several `StateFlow`s, so no single value describes what it shows.
- Five of the six screens take a ViewModel as a parameter, so they can't be previewed or screenshot-tested with a fixed state. detekt's `ViewModelForwarding` catches three of them (baselined). It misses `SettingsScreen` and `StaffManagementScreen`, because `MainAppNavHost` receives their ViewModel through a `() -> SettingsViewModel` provider.
- Some ViewModel functions take callbacks (`ProductViewModel.saveProduct`, `renameCategory`, `deleteCategory`; `SettingsViewModel.exportInventory`, `deleteAccountAndData`), and the `ArchitectureRulesTest` known list records them.
- One-time messages go through a `MutableSharedFlow` with no replay, so a message sent while nothing collects (during a rotation, for example) is lost.
- Navigation uses string routes (`ui/navigation/Screen.kt`, compared with `currentRoute == Screen.X.route` in the navigation shell and `ShopMotion`), and the Auth and Setup screens navigate on their own from a `LaunchedEffect`.
- The product form is a dialog drawn inside the product list, and shares `ProductViewModel` with it.

The target shape, with an example, is in [target-architecture.md §4](../modernization/target-architecture.md#4-screen-contract-phase-2). This ADR makes it binding.

## Decision
Every navigation destination `X` has these parts:

1. **Route and Screen.**
   - `XRoute` is the only composable that knows the ViewModel. It gets it with `hiltViewModel()` as a default parameter, collects `state` with `collectAsStateWithLifecycle()`, collects `effects` and calls `XScreen`.
   - `XScreen(state, onAction, modifier: Modifier = Modifier)` is stateless: no ViewModel, `Context` or `Flow` parameters. It has `@Preview` functions and Roborazzi screenshots.
   - `XScreen` draws its own `Scaffold` and top bar (`ShopTopBar`), so it may also take the navigation it shows there (`onBack`) and a `snackbarHostState` that defaults to a remembered one; `XRoute` passes the one it shows effects in.
   - Navigation goes up as lambda parameters of `XRoute`, for example `onOpenProduct: (ProductId) -> Unit`.
2. **One UiState.** `XUiState` is an `@Immutable` data class holding every value `XScreen` reads. Collections are `ImmutableList` or `ImmutableMap` from kotlinx-collections-immutable, which the first migrated screen adds (P2-04). The ViewModel exposes it as one `StateFlow<XUiState>`.
3. **One Action type.** `sealed interface XAction` lists every user interaction, and the ViewModel has one entry point, `fun onAction(action: XAction)`.
4. **Effects.** Things that happen once (a snackbar, a share sheet, a navigation after saving) are a `sealed interface XEffect`.
   - The ViewModel sends them through `Channel(Channel.BUFFERED)` and exposes `effects: Flow<XEffect>` with `receiveAsFlow()`. An effect sent while nothing collects waits in the buffer.
   - Only `XRoute` collects it, through a shared `ObserveEffects` helper in `ui/util/` (added with the first migrated screen in P2-04). The helper collects inside `repeatOnLifecycle(Lifecycle.State.STARTED)` on `Dispatchers.Main.immediate`, so an effect is handled in the same frame it is received and is not dropped when the screen stops.
5. **Messages.** A snackbar effect carries a `UserMessage(text: UiText, kind: Success | Error | Info)` and nothing else. The text is a `UiText.StringResource`, and the kind is set by the ViewModel, never guessed from the text.
6. **One ViewModel per destination**, scoped to it with `hiltViewModel()`.
   - **The product form is its own destination:** a `dialog<ProductFormDestination>` entry in the graph, with its own `ProductFormViewModel`, opened from the product list with the product's id (or none for a new product).
   - **The one shared ViewModel is `SessionViewModel`,** created by the activity. It owns exactly: the signed-in and shop-chosen state, keeping the splash up until that state is known (and, for an open shop, its products are read), the choice of graph, logout, and the sync status shown by the app's navigation shell.
   - **The session state is read from what is saved on the device** (decided with the Auth/Setup migration, 2026-12-08): a saved shop opens the shop, a saved user without a shop gets shop setup, and anyone else sign-in. Sign-in saves the user (Demo Mode saves the user and its shop in one write), and shop setup saves the shop; neither sets the session. Work a newly opened shop needs (its first download, the demo products) runs in `SessionViewModel`, because the setup screen's ViewModel ends as soon as the shop opens. A shared in-memory session holder was rejected: it would be a shared ViewModel in all but name.
   - Sharing any other ViewModel between destinations needs a new ADR.
7. **ViewModels hold no Android pieces.** No `Context`, no callbacks and no `File` in constructors or public functions, and only read-only flows are public. Results come back as state or effects. When the work needs the Activity (the Google account picker), the screen does that part and passes the result in, as `GoogleSignInLauncher` and `PendingRequest` already do.
8. **Forms.** Form input lives in the ViewModel's `SavedStateHandle` or in `rememberSaveable`, so it survives rotation and process death. In the ViewModel, read it with `savedStateHandle.getStateFlow(key, …)` into the UiState and write it synchronously in `onAction`. A form with many fields may instead keep one draft object in a `MutableStateFlow` and write every change through to the handle in the same call, restoring it from the handle when the ViewModel is created (`ProductDraft`: `saveTo`/`restoreFrom`; amended 2026-12-08 with the product form, P2-06). Either way the handle is the source after process death, and a restored draft wins over reloading the data it was made from. A dialog's subject is saved whole, not looked up in loaded data that may not be back yet. Validation is a pure Kotlin validator with its own unit tests (`StaffEmailValidatorTest`; P2-06 does this for the product form).
9. **Navigation.**
   - Routes are `@Serializable` types (P2-02); no screen or shell code reads a route string.
   - There are two nested graphs, `AuthGraph` (sign-in, shop setup and picker) and `MainGraph` (products, categories, settings, staff). **Only `SessionViewModel`'s state chooses the graph and its start screen.** Signing in, creating or choosing a shop, Demo Mode and logout change that state, and the NavHost follows it.
   - Auth and Setup effects carry messages only. They never navigate between graphs.
   - Within a graph, routes navigate through their lambdas, as in part 1.
10. **Tests per screen:**
    - a ViewModel test with fakes and Turbine covering every Action;
    - Roborazzi screenshots of `XScreen` in light and dark, plus Bengali and Spanish where text length matters and tablet width where the layout changes, as [testing.md](../architecture/testing.md) describes;
    - Compose interaction tests for the main actions (P2-18).

## Consequences
- Every screen has the same parts in the same places, so a new screen starts as a copy of a known shape ([add-a-screen playbook](../playbooks/add-a-screen.md)).
- `XScreen` can be previewed and screenshot-tested with any state, including error and empty states, without a ViewModel or fakes.
- More types per screen: a UiState, an Action and an Effect type, and a Route function. Small screens pay this too; we accept it for the sameness.
- Splitting the shared ViewModels moves logic that is tested today (`ProductViewModel`, `SettingsViewModel`). Each split keeps its tests passing and stays inside the coverage floors.
- The product form gets its own back-stack entry, so the system back button and rotation behave like any other screen, and its draft survives process death.
- Each screen is migrated in its own PR, so for a while migrated and unmigrated screens live side by side. The rule tests' known lists show what is left.

## Enforced by
In place now:
- **Konsist (`ArchitectureRulesTest`):** `view models do not use Android Context`; `view model functions take no callbacks` (no known entries since the product list migrated); `view models expose no mutable flows`; `view models emit only string resources`; `ui never talks to FirestoreService`.
- **Reflection tests (`ArchitectureInvariantsTest`):** `viewmodels must never expose raw String flows for user-facing feedback - must use UiText`; `auth and shop setup errors are typed UiText`.
- **Added by P2-02 (AGENTS.md rule 12):** Konsist `navigation uses typed destinations, not route strings` (no `route: String` property, no `.route` read, and no string literal passed to `navigate(…)`, `composable(…)`, `popUpTo(…)` or `navigation(…)` in `ui/`) and `every destination is listed and has a screen`; P2-05 added `main activity only hosts the app` (no composables or ViewModel calls in `MainActivity.kt`, under 120 lines); `SessionNavigationTest` for the graph choice, which runs the app's own `SessionNavHost`.
- **detekt Compose rules (`config/detekt/detekt.yml`):**
  - `ViewModelForwarding` (none baselined since the product list migrated). An empty baseline does not prove every screen is done, because it misses ViewModels passed through provider lambdas; the P2-04 Konsist rule below covers those.
  - `UnstableCollections` (6 baselined after Categories migrated, removed by P2-13).
  - `ModifierMissing` (none baselined since P2-05 moved `MainAppNavHost` to `ShopNavHost` and gave `ShopSnackbarHost` a modifier).
  - `ViewModelInjection`, `MutableParams` and `ComposableParamOrder`, with nothing baselined.

Added with the first migrated screen (Staff), each with a known list of the screens still to migrate, which only shrinks (Konsist, `ArchitectureRulesTest`):
- **P2-03:** `view models come from hiltViewModel, not by viewModels` (no `by viewModels()` except `SessionViewModel`).
- **P2-04:**
  - `screens take state, not ViewModels, Context or flows` (directly or through a provider lambda);
  - `ui states are immutable` (classes ending in `UiState` are `@Immutable`);
  - `view models send effects through a channel, not a SharedFlow`;
  - `view model functions take no File`.

Review only: the Action and Effect shapes, form state in `SavedStateHandle` or `rememberSaveable`, the pure validator, and the tests per screen. The P2-04 checklist covers them for each migrated screen, and the `android-reviewer` agent reads this ADR for screen changes.
