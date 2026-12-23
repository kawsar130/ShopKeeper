# Phase 2: UI contract and design system

**Goal:** every screen follows the same contract (see [target-architecture.md §4](target-architecture.md#4-screen-contract-phase-2)) and draws only from the design system, so a new screen is a copy of a known shape.

**Size:** about 1 week. **Depends on:** Phase 1 (Konsist, detekt, the `ShopDialog` form variant, extended colors). **Ends with:** A-07, A-08, A-09, A-11, U-03 to U-16 and X-01 (UI part) closed.

## Checklist

- [x] P2-01 Write ADR-0007: the screen contract (#100)
- [x] P2-02 Type-safe navigation with one source of truth (#101)
- [x] P2-03 One ViewModel per destination
- [x] P2-04 Route/Screen split for every screen
- [x] P2-05 Slim `MainActivity` to theme, splash and NavHost
- [x] P2-06 Product form: `ProductDraft`, validator, saved state
- [x] P2-07 Complete the design tokens
- [x] P2-08 Add the missing shared components
- [x] P2-09 Split the oversized files
- [x] P2-10 Fix localization of text, money, numbers and dates
- [x] P2-11 Lists: keys and `animateItem` everywhere
- [x] P2-12 Touch targets and fixed heights
- [x] P2-13 Compose stability and work out of composition
- [x] P2-14 Accessibility fixes
- [x] P2-15 Adaptive navigation and layout
- [x] P2-16 Write the `add-a-screen` playbook and skill
- [x] P2-17 Remove dead code and noise (#106)
- [x] P2-18 Compose interaction tests per screen

**Order:**
1. P2-01 and P2-02 go first.
2. Then do P2-03, P2-04 and P2-05 one screen per PR, in this order: Staff (smallest), Categories, Settings, Auth/Setup, Product list, Product form.
3. P2-07 and P2-08 can run alongside, before the big files are split.
4. P2-09 to P2-15 follow, touching each screen as it migrates.
5. P2-16 comes last, written from the finished screens.

**Screens through P2-03 to P2-05** (one PR each; those three tasks are ticked when every row is done):

| Screen | P2-03 own ViewModel | P2-04 Route/Screen | P2-05 out of `MainActivity` | PR |
|---|---|---|---|---|
| Staff | `StaffViewModel` | `StaffRoute`/`StaffScreen` | yes | #102 |
| Categories | `CategoriesViewModel` | `CategoriesRoute`/`CategoriesScreen` | yes | #103 |
| Settings | `SettingsViewModel` (own, `hiltViewModel()`) | `SettingsRoute`/`SettingsScreen` | yes | #107 |
| Auth/Setup | `AuthViewModel` (sign-in), `ShopSetupViewModel`, `SessionViewModel` (activity) | `AuthRoute`/`AuthScreen`, `ShopSetupRoute`/`ShopSetupScreen` | yes | #113 |
| Product list | `ProductListViewModel` | `ProductListRoute`/`ProductListScreen` | yes | #115 |
| Product form | `ProductFormViewModel` (a `dialog<Destination.ProductForm>` entry) | `ProductFormRoute`/`ProductFormScreen` | yes | P2-06 |

---

## P2-01 Write ADR-0007: the screen contract

**Files:** `docs/adr/0007-screen-contract.md`, `docs/architecture/overview.md#screen-contract`

**Change.** Record the contract from target-architecture.md §4:
- Route/Screen split
- one `@Immutable` UiState
- a sealed Action type
- Effects through `Channel(BUFFERED)`
- `UserMessage`
- `hiltViewModel()` per destination
- no Context or callbacks in ViewModels
- `@Serializable` routes

Name the Konsist and detekt rules that enforce each part.

**Done when**
- [x] The ADR is merged before the first screen migrates.

**Result (2026-12-07)**
- [ADR-0007](../adr/0007-screen-contract.md) records the ten parts of the contract. A short version is in [overview.md, Screen contract](../architecture/overview.md#screen-contract). ADR-0004's status and the ADR index point to it.
- **Decisions the target sketch left open,** now fixed in the ADR and in the tasks below:
  - the product form becomes its own `dialog<…>` destination with its own ViewModel (P2-03);
  - `SessionViewModel` is the one shared ViewModel and owns a fixed list: session state, splash, graph choice, logout and the shell's sync status (P2-03);
  - only session state chooses the graph; Auth and Setup effects carry messages only (P2-02);
  - kotlinx-collections-immutable comes with the first migrated screen, not in P2-13 (P2-04);
  - `ObserveEffects` collects on `Dispatchers.Main.immediate` inside `repeatOnLifecycle(STARTED)` (P2-04);
  - screenshots follow testing.md: light and dark always, `bn`/`es` where text length matters.
- **Enforced by:** the ADR names the Konsist, reflection and detekt rules that already check parts of the contract, with their baselined counts and the task that empties each baseline (P2-03 `ViewModelForwarding`, P2-05 `ModifierMissing`, P2-13 `UnstableCollections`). The rules that would fail today are assigned to the task that makes them pass, and those tasks now list them: no route strings (P2-02); ViewModels only through `hiltViewModel()` (P2-03); screens take no ViewModel, `Context` or `Flow`, UiStates are `@Immutable`, no `SharedFlow` in ViewModels, and no `File` parameters (P2-04).
- **Found while writing it:** detekt's `ViewModelForwarding` misses `SettingsScreen` and `StaffManagementScreen`, which get their ViewModel through a provider lambda, so five of six screens take a ViewModel, not three. P2-03's check now says so.
- `android-reviewer` reads the ADR for screen changes, and AGENTS.md rule 3 links it.
- **Effects through a channel:** today's messages use a `MutableSharedFlow` with no replay, which drops a message sent while nothing collects. A buffered channel keeps it until the route collects again.

---

## P2-02 Type-safe navigation with one source of truth

**Fixes:** U-05
**Files:** `ui/navigation/*`, `MainActivity.kt`, `gradle/libs.versions.toml` (kotlinx-serialization plugin)

**Change**
- Replace `sealed class Screen(val route: String)` with `@Serializable` destination objects or classes.
- Build two nested graphs, `AuthGraph` (sign-in, setup, shop picker) and `MainGraph` (products, categories, settings, staff).
- The decision is made once: `SessionViewModel`'s state (signed in, shop chosen) chooses the graph and its start screen. Remove the `LaunchedEffect`-driven navigation from the Auth and Setup screens. Signing in or choosing a shop changes the session state and the NavHost follows it; their effects carry messages only (ADR-0007 part 9).
- `ShopMotion.depth` takes destination types instead of strings.
- Add the Konsist rule ADR-0007 assigns here: no route strings in `ui/` (no `route: String` property, no `.route` read on a destination, no string literal passed to `navigate(…)` or `composable(…)`). Use `hasRoute<T>()` where the shell or `ShopMotion` needs the current destination.

**Done when**
- [x] `grep -rnE '"products"|"settings"|[Rr]oute ==|\.route\b' app/src/main/java/com/shopkeeper/ui` returns nothing, and the Konsist rule has no known entries. (Limited to `ui/`: the Room table and the Firestore collection are also named `"products"`.)
- [x] Signing in, signing out, Demo Mode and the shop picker all still land on the right screen. Cover this with a navigation test using `TestNavHostController`.

**Result (2026-12-07)**
- **Destinations** (`ui/navigation/Destinations.kt`): `sealed interface Destination` with one `@Serializable data object` per screen (`SignIn`, `ShopSetup`, `Products`, `Categories`, `Settings`, `Staff`), the graphs `AuthGraph` and `MainGraph`, `SessionTarget`, and `NavDestination?.toDestination()` for code that needs to know where the user is. `Screen.kt` is gone.
- **One decision** (`ui/navigation/SessionNavigation.kt`, `SessionNavHost.kt`):
  - `sessionTargetFor(authState)` maps the session to sign-in, shop setup or the shop. Checking, loading and error states return null, so they never move the user.
  - `FollowSession` is the one place that acts on it, through `NavController.showSession`. That clears the back stack, so Back never crosses between the signed-out screens and the shop, and drops the sections' saved state, so the next account starts fresh.
  - `SessionNavHost` holds the graphs, `FollowSession` and the screen transitions. `MainActivity` passes its screens in, and `SessionNavigationTest` runs the same NavHost with empty screens.
  - The rail's section switching moved to `NavController.openShopSection`, with the same behaviour as before.
  - The Auth and Setup screens lost their `LaunchedEffect` navigation and their navigation callbacks. Logout and account deletion only call `logout()`.
  - `SessionViewModel` does not exist yet (P2-03), so the session state is still `AuthViewModel.authState`. P2-03 changes only where `SessionNavHost` reads it from.
- **Logout:** a new `AuthState.SigningOut` sends the user to sign-in at once, which shows it as loading while `prepareForLogout` uploads pending changes (up to 10 s online). Settings can no longer be used during that time, and a second tap on Log out does nothing.
- **Fixed on the way:** on `main`, a `Loading` or `Error` state during shop setup rebuilt the graph and briefly showed sign-in, so a failed shop creation showed its error on the sign-in screen. Creating, picking and failing to create a shop now all stay on setup.
- **Shell and motion:** `AdaptiveNavigationShell` takes `currentDestination: Destination?`, and `ShopMotion.kind` takes destination types. The `when` in `ShopMotion.depth` is exhaustive, so a new screen does not compile until it has a level.
- **Konsist (AGENTS.md rule 12):**
  - `navigation uses typed destinations, not route strings`: no `.route` read, no `route: String`, and no string passed to `navigate`, `composable`, `popUpTo` or `navigation` in `ui/`, named arguments included. It flags all four files that used routes on `main`.
  - `every destination is listed and has a screen`: each `Destination` is in `Destination.all` and registered exactly once.
- **Tests:** `SessionNavigationTest` (16, Robolectric with `TestNavHostController`) runs the real `SessionNavHost` and covers:
  - sign-in to an existing shop, a new account through setup, the shop picker and Demo Mode;
  - logout from Settings and sign-out from setup;
  - a failed sign-in, and cold starts signed in and on setup;
  - sections keeping their state within a session but not across accounts, and Staff counting as Settings;
  - `showSession` leaving the current screen alone when the target is already showing, as after a rotation.

  Removing `clearSavedScreens()` or the "already showing" guard makes the matching tests fail. `ShopMotionTest` uses destination types.
- **detekt baseline:** 267 → 261. Six entries went with the removed navigation callbacks; eight were renamed because signatures changed (the same findings). Nothing new.
- **Release build:** R8 keeps each destination's `INSTANCE` and `serializer()` by name (checked in `mapping.txt`), which is what navigation looks up.
- **Not checked here (owner checks):**
  - sign-in, sign-out, Demo Mode and the shop picker on a device;
  - re-recording the Baseline Profile (`./gradlew :app:generateBaselineProfile`, API 33+ device). The startup path changed: the profile still lists `Screen` and the old shell signature.

---

## P2-03 One ViewModel per destination

**Fixes:** A-07
**Files:** `ui/viewmodel/*` → split; `MainActivity.kt`

**Split**

| Today | Becomes |
|---|---|
| `ProductViewModel` | `ProductListViewModel`, `ProductFormViewModel` (the form becomes a `dialog<ProductFormDestination>` entry, ADR-0007 part 6), `CategoriesViewModel` |
| `SettingsViewModel` | `SettingsViewModel`, `StaffViewModel` |
| `AuthViewModel` | `AuthViewModel` (sign-in), `ShopSetupViewModel` (create/select shop), plus an app-level `SessionViewModel` that owns exactly what ADR-0007 part 6 lists: signed-in and shop-chosen state, the splash, the graph choice, logout and the shell's sync status |

Each is obtained with `hiltViewModel()` inside its route. Remove the `by viewModels()` fields from `MainActivity`, except `SessionViewModel`. Add the Konsist rule ADR-0007 assigns here: no `by viewModels()` except `SessionViewModel`.

**Done when**
- [x] No ViewModel is passed through more than one composable layer.
- [x] The Konsist test "view models come from hiltViewModel, not by viewModels" has no known entries. (Added with Staff; empty since the product list.)
- [x] detekt `ViewModelForwarding` passes without baseline entries. (Settings, which detekt missed because its ViewModel came through a provider lambda, is migrated; the P2-04 Konsist rule covers that case.)

---

## P2-04 Route/Screen split for every screen

**Fixes:** U-04, A-08, A-09, U-03 (dialog inputs)
**Files:** each screen in `ui/screens/`

**Per screen, tick all of these:**
- [ ] `XRoute` collects one `state` and the `effects`, and calls `XScreen(state, onAction)`.
- [ ] `XScreen(state, onAction, modifier: Modifier = Modifier)` has no ViewModel, `Context` or `Flow` parameters, and has `@Preview` functions.
- [ ] `XUiState` is `@Immutable`, holds every value the screen reads, and types its collections `ImmutableList`/`ImmutableMap`. The first screen (Staff) adds `org.jetbrains.kotlinx:kotlinx-collections-immutable`.
- [ ] The `XAction` sealed interface covers every user interaction.
- [ ] The ViewModel has no public function parameters of function type, and no `Context`/`File` parameters. Export returns a `ShareFile(uri)` effect, and the route builds the share intent.
- [ ] One-time messages go through `Channel(Channel.BUFFERED).receiveAsFlow()` and carry `UserMessage`. The route collects them with `ObserveEffects` (`ui/util/`, added with the first screen), which collects inside `repeatOnLifecycle(STARTED)` on `Dispatchers.Main.immediate`.
- [ ] Dialog text inputs use `rememberSaveable`.
- [ ] There is a ViewModel unit test covering every Action.
- [ ] The Roborazzi tests render `XScreen` with fixed states.

Screens: `StaffScreen` (done), `CategoriesScreen` (done), `SettingsScreen` (done), `AuthScreen` (done), `ShopSetupScreen` (done), `ProductListScreen` (done), `ProductFormScreen` (done).

**Product list (2026-12-08):**
- `ProductViewModel` is gone. `ProductListViewModel` comes from `hiltViewModel()` in `ProductListRoute`, with one `ProductListUiState`, `ProductListAction`s and a `ShowMessage` effect. No ViewModel is created by the activity except `SessionViewModel`, and every known list of the screen-contract rules is empty.
- The search, the category filter and which dialog is open (the form, with the edited product's id; the delete dialog) live in `SavedStateHandle`, so they survive rotation and process death. The form's fields are still the dialog's own `remember` state, so what was typed is lost on rotation, as before; P2-06 makes the form its own destination with a saved draft.
- **Departs from ADR-0007 part 8 until P2-06:** the edited and the to-be-deleted product are saved by id and found again in the loaded list, not saved whole (`Product` is not parcelable yet). A product deleted on another phone meanwhile closes the dialog. P2-06 saves the draft whole.
- Saving: the form sends `SaveClicked(ProductInput)`; the checks are a pure `ProductInputRules`, and a failure comes back as `state.form.error` instead of through a callback (the callback rule's known list is empty). `AddEditProductDialog` takes `isSaving` and `saveError` instead of an `onError` callback.
- Categories → product list: choosing a category or product, and renaming or deleting the filtered category, are navigation results (`ui/navigation/ProductListResult.kt`). They wait in the product list's back stack entry and are applied, in order, when it shows again.
- `SessionViewModel` took over the shell's sync status and refresh, and keeps the splash up until the product list shows its products, or another shop screen is restored on top (`isStartupDone`, which only turns true once). Waiting only for Room's first answer let one loading frame ("0 Products" and a spinner) show after the splash, because the list's own ViewModel reads Room again; the device check caught it. The same check found that "Downloading your products…" never showed on a fresh sign-in: the network watcher reports success as soon as it sees the phone online, before the first download arrives. The list now also shows it while the open shop has never been downloaded to the device (`ProductRepository.isFirstDownloadPending`).
- New: while a shop's first download runs and nothing is on the phone yet, the list says "Downloading your products…" (`products_downloading`, three locales) instead of inviting the user to add products.
- Tests: `ProductViewModelFlowTest` became `ProductListViewModelTest` (19) and `ProductListFormTest` (16), sharing `ProductListViewModelFixture`; new `ProductInputRulesTest` (9, every rule and boundary), `ProductListResultTest` (4, on the real `SessionNavHost`), `SessionStartupTest` (7); 12 goldens in `ProductListScreenScreenshotTest` (light, dark, bn, es, tablet, empty, no results, loading, downloading, delete dialog, form error). ViewModel coverage floor 95 → 98.
- A failed save's message stays in the form until the user edits the name or code (`FormEdited`), as before. The screens compose under the system splash as soon as the session is known, so the list loads while the splash is up.
- Fixed on the way: the search bar's 840dp cap never applied (`widthIn` came after `fillMaxWidth`); "show this category" from Categories now clears an old search, which could hide the category's products.
- Not changed, seen in the new goldens (P2-10): the "All" chip is not translated (`CategoryChips` shows the filter value); Bengali cards mix Bengali stock digits with Latin prices; the delete dialog's title and code line are concatenated; the header says "0 Products" while loading or downloading.
- detekt baseline: removals only (the old screen and ViewModel), plus `MainAppNavHost` and `AddEditProductDialog` renamed (their parameters changed). `ViewModelForwarding` has no entries left.

**Auth/Setup (2026-12-08):**
- `AuthViewModel` was one `AuthState` for sign-in, shop setup and the session. It is now three ViewModels (ADR-0007 part 6):
  - `SessionViewModel` is the one the activity creates.
  - `AuthViewModel` (sign-in) and `ShopSetupViewModel` each come from `hiltViewModel()` in their route.
- **The session is read from what is saved** (the owner's choice; ADR-0007 part 6 records it). `SessionState` comes from `UserSessionRepository.savedSignInFlow`: one snapshot of the shop id and the uid, so Demo Mode's single write (`saveUserAndShop`) is never seen half done.
  - Sign-in only saves the user, and setup only saves the shop. Neither sets the session.
  - At startup, `reconcileWithFirebase` does what the old startup check did. It saves a Firebase user that was never saved here, and clears a saved user with no shop whom Firebase no longer knows.
- **Opening a shop:** the work runs in `SessionViewModel`, because setup's ViewModel ends as soon as the shop opens.
  - At startup it only listens (`startRealtimeSync`).
  - A shop just chosen, created or opened in Demo Mode is seeded (demo shops only), downloaded (`syncFromRemote`) and listened to.
- **Setup looks up the account's shops itself.** One opens at once, several are offered, none leads to the create form.
  - A failed lookup shows on setup, with Retry and Log out, and never Create. Before, the error showed on sign-in.
  - `auth_error_shop_lookup_failed` now says "try again" instead of "sign in again", in all three locales.
  - The shop name and currency are in `SavedStateHandle`.
- **Sign-in:** the route runs the Google account picker on a `LaunchGoogleSignIn` effect and hands the result back as an action (ADR-0007 part 7).
- **Logout** moved to `SessionViewModel`. A failure to clear the session, or a write racing it, no longer leaves sign-in busy for good. Leaving a shop cancels its first download, so logging out during it never writes or listens for the old shop. Cancel on the create form is disabled while the shop is being created.
- **Done in the product-list migration:** the shell's sync status moved to `SessionViewModel`, and a shop just picked shows "Downloading your products…" instead of the empty state while its first download runs.
- **Found, fixed separately (data layer, #114):** `FirestoreService.findUserShops` read with the default source, so offline on a new device it could get an empty cached result as a success, and setup showed the create form instead of the lookup error. It now reads with `Source.SERVER`, so an offline lookup fails and setup shows `LookupFailed` with Retry.
- **Tests:**
  - `GoogleSignInResultTest` and `ShopLookupTest` became `AuthViewModelTest` (20) and `ShopSetupViewModelTest` (19), with every old case kept.
  - New `SessionViewModelTest` covers the state table, the Firebase check, opening shops, and the logout order and states.
  - `SessionNavigationTest` uses `SessionState`.
  - New goldens: 6 for sign-in, 10 for setup (light, dark, bn, es; error, loading, picker, lookup failed).
  - Coverage floors raised: ViewModels 58 → 95, data layer 41 → 46 (`UserSessionRepositoryTest` runs the real DataStore). `ShopSetupScreenTest` checks Cancel is disabled while creating and that a failed lookup offers no Create.
- **Rules:**
  - `AuthScreen`, `ShopSetupScreen` and the activity's `AuthViewModel` left their known lists.
  - `SessionViewModel` reaches Firebase only through a new `data/auth/FirebaseSignIn` (who is signed in, and signing out), so the Firebase rule's list did not grow; P3-05 grows it into an `AuthRepository`.
  - detekt baseline: 217 → 207, removals only, plus `MainAppNavHost` renamed.
- **Not changed, seen in the new goldens:**
  - The disabled sign-in buttons and the create button's spinner keep hard-coded colours, so "Loading…" and the spinner are faint and Demo Mode looks enabled (P2-14; fixed there).
  - The picker's subtitle starts with "Or" (P2-10).
  - The `DEVELOPER_ERROR` check in the error banner never matches (P2-10; fixed in its slice 4).
- **Device check (owner):** sign-in, Demo Mode, picking and creating a shop, logout from setup and from Settings, a failed lookup (see the note on cached results above: airplane mode may show the create form). Regenerate the baseline profile: it names the old `AuthState` classes.

**Categories (2026-12-08):**
- `CategoriesViewModel` takes the category work out of `ProductViewModel` (which keeps `addCategory` for the product form, until that migrates). The grouping and totals the composable computed on every data change are a plain `CategoryGroups.build`, run on the injected Default dispatcher (`di/CoroutinesModule.kt`, ahead of P3-02, so tests run it on a test dispatcher).
- The add, rename and delete dialogs are one `CategoryDialog` in the state, saved in `SavedStateHandle` with their text and the chosen target, so they survive rotation and process death. Until Room answers, `isLoaded` is false: the screen draws nothing (no empty state flashing), a restored dialog waits, and confirming does nothing.
- The name checks are one `CategoryNameValidator`. "All" gets its own message, `category_name_reserved`, in all three locales; before, adding "All" silently did nothing and renaming to it closed the dialog without a visible error. `category_name_invalid` is gone.
- The product list still uses the activity's `ProductViewModel`. Choosing a category or a product, and renaming or deleting the filtered category, come out of `CategoriesRoute` as lambdas that `MainActivity` passes on (`onCategorySelected`, `onCategoryRenamed`, `onCategoryDeleted`). They become a navigation result when the product list migrates. The route shows snackbars in their own coroutine, so those effects never wait behind one (the same now in Staff; `ObserveEffects` says so).
- Messages after a rename or delete are now shown, on Categories' own snackbar host. Before, they went to the product list's message flow, which nothing collected while Categories was open, so they were lost.
- Fixed on the way: a product whose category differed from the card's only in letter case or surrounding spaces was missing from the card, and a rename or delete did not move it (`ProductDao.reassignCategory` and `getProductCountForCategory` now compare `TRIM(category)`; `CategoryCrudLogicTest` covers it). This is a query change, not a schema change.
- Renaming and deleting write Room, then the custom-category list, inside `NonCancellable`, so leaving the screen between the two cannot leave them out of step.
- `ProductViewModel.renameCategory/deleteCategory` and their callbacks are gone (the callback rule's known list lost two entries). The raw text field in the delete dialog moved, unchanged, from `CategoryScreen.kt` to `CategoryDialogs.kt`, so that known entry was renamed.
- Tests: `CategoriesViewModelTest` (13, including process death through a rebuilt `SavedStateHandle`, the not-loaded state and a merge), `CategoryNameValidatorTest`, a filter test in `ProductViewModelFlowTest`, a DAO test. Goldens: the nine Categories screenshots now include the screen's own top bar (no back arrow on tablet and foldable, as in the app) and are otherwise unchanged; new ones for the rename-merge and delete dialogs, the delete dialog also in Bengali.
- detekt baseline: 255 → 227, removals only (the old screen's entries, two `UnstableCollections`).

**Settings (2026-12-08):**
- `SettingsViewModel` is now Settings' own (`hiltViewModel()` in `SettingsRoute`), no longer created by the activity and handed down through a provider lambda. It has one `SettingsUiState`, `SettingsAction`s and `SettingsEffect`s; its logout, language and delete-account dialogs are a `SettingsDialog` in `SavedStateHandle`.
- No callbacks and no `File` left: account deletion ends with an `AccountDeleted` effect (it used to take `onSuccess`), and the export goes through a new `data/export/InventoryExporter` (the first step of the P3-01 class of that name), which returns a `content://` `Uri`; the route opens the share sheet. Logout, choosing a language and opening Staff are effects the route carries out. The current language is part of `SettingsUiState`; the route fills it in from `LanguageManager`, because changing it restarts the activity.
- Account deletion keeps its exact order and checks (re-authentication, cloud data, then the account, then the device), its retry flag and its double-tap guard; the screen answers the Google account picker with `SettingsAction.AccountPicked`. The ViewModel now belongs to the destination, so leaving Settings would cancel a deletion; the deletion dialog blocks Back and outside taps while it runs, as before, and the ViewModel ignores a dismiss until it ends. The dialog and its "I understand" tick survive rotation and process death.
- The 600-line screen is split: `SettingsScreen.kt` (route, screen, content, dialog switch, and the delete-dialog content, unchanged), `SettingsSections.kt` (one function per card) and `SettingsDialogs.kt`. The 760dp width cap now applies (same fix as Staff).
- Tests: `AccountDeletionTest` (10) drives the new actions and effects unchanged in substance; `AccountDeletionTest` also checks the dialog closing on success, staying open on failure and ignoring a dismiss mid-deletion; `SettingsViewModelTest` (13) covers sync and its double-tap guard, export, currency, Staff, logout, language, dismissing and process death; `InventoryExporterTest` checks that export failures come back as results; `SettingsScreenScreenshotTest` adds the screen's first goldens (owner light, dark, bn, es; staff member syncing; the three dialogs; tablet), pinned to UTC for the "last synced" time.
- Rules: the callback list lost `SettingsViewModel.exportInventory/deleteAccountAndData`; the `File` rule's list is empty; `SettingsScreen`, `SettingsViewModel.kt` and the activity's `by viewModels()` left their lists. detekt baseline 255 → 245, removals only plus `MainAppNavHost` renamed (its parameters changed; it got shorter). One removal is not Settings': a stale `CyclomaticComplexMethod` entry for `CurrencyPickerDialog`, simplified in #106. After Categories merged, `MainActivity` lost its last inline top bar, so its unused imports and `@OptIn(ExperimentalMaterial3Api::class)` went too, and the `MainAppNavHost` `LongMethod` entry was renamed for its shorter signature.
- Snackbars are shown in their own coroutine (`scope.launch`), so the share sheet or a logout never waits for one to go; `ObserveEffects` documents this.
- Fixed on the way: a FileProvider failure during export crashed the app; it is now the export error message. The share subject's time is the file's, not when the share sheet opens.

**Staff (2026-12-07):**
- `StaffViewModel` replaces the staff part of `SettingsViewModel`, which no longer loads staff at all.
- The checks on the typed address (empty, not an address, your own, already staff) were split between the composable and the ViewModel; they are one pure `StaffEmailValidator` now.
- The input and the open add/remove dialog live in `SavedStateHandle`, so they survive rotation and process death. The person to remove is saved whole, so that dialog comes back offline too.
- `ObserveEffects` (`ui/util/`, with `ObserveEffectsTest`) and kotlinx-collections-immutable are added.
- Five Konsist rules, each with a known list of the screens still to migrate: no ViewModel, `Context` or `Flow` in an `XScreen`; `@Immutable` UiStates; no `MutableSharedFlow` in ViewModels; no `File` in ViewModel functions; no `by viewModels()`, `ViewModelProvider` or `hiltViewModel(owner)` outside `SessionViewModel`. `StaffViewModel` joins the String-flow invariant.
- Tests: `StaffViewModelTest` (17: every action, the owner, offline and failure paths for add and remove, an effect sent before anyone collects, process death online and offline), `StaffEmailValidatorTest`, and `StaffScreenScreenshotTest` (10 goldens: owner, staff member, error, both dialogs, tablet; light, dark, bn, es). `StaffScreen` has `@Preview`s.
- The screen was one 480-line function; it is split into small composables, with the dialogs in `StaffDialogs.kt`. The goldens recorded before the split verify unchanged after it.
- Fixed on the way: the list header was concatenated (rule 2) and is now one string with its count (`staff_list_header`, all three locales); the 760dp width cap never applied, because `fillMaxWidth()` came before `widthIn(max)`.
- detekt: the baseline only lost entries (261 → 255, the old staff code). `UnusedPrivateMember` now ignores `@Preview` functions, which the Compose rules require to be private; the Compose rules docs recommend this setting.
- **Device check (owner):** fast typing and Bengali input in the e-mail field. The field reads its value back through the ViewModel's state flow, the pattern Now in Android uses for its search field.

**Done when**
- [x] The Konsist test "view model functions take no callbacks" has an empty `knownViolations` list.
- [x] The Konsist rules ADR-0007 assigns here exist, with known lists that shrink as each screen migrates and are empty at the end: `XScreen` takes no ViewModel, `Context` or `Flow`; `*UiState` classes are `@Immutable`; ViewModels expose no `SharedFlow`; ViewModel public functions take no `File`.

---

## P2-05 Slim `MainActivity` to theme, splash and NavHost

**Fixes:** U-04
**Files:** `MainActivity.kt` and new route files

**Change**
- Move the inline Categories, Settings and Staff `Scaffold`/`TopAppBar` blocks into their routes, using a shared `ShopTopBar` (P2-08).
- Move `ShopSnackbarHost` to `ui/screens/components/`.
- Move the NavHost to `ui/navigation/ShopNavHost.kt`.

**Done when**
- [x] `MainActivity.kt` is under 120 lines and contains no business calls (`viewModel.someAction(`).
- [x] detekt `ModifierMissing` passes without baseline entries (`MainAppNavHost` and `ShopSnackbarHost` today).

Staff (2026-12-07): its Scaffold, top bar and snackbar host moved into `StaffScreen`, using `ShopTopBar` (P2-08). `MainActivity` registers it with one line, `StaffRoute(onBack = …)`.

Categories (2026-12-08): the same, with `onBack = null` where the tablet rail is shown.
Settings (2026-12-08): the same, with `onBack = null` where the tablet rail is shown; the activity no longer creates its ViewModel.

Done (2026-12-09):
- `MainActivity.kt` is 54 lines: the splash, `enableEdgeToEdge()`, the theme, the `Surface` that turns test tags into resource ids, and `ShopNavHost`. It makes no ViewModel calls; the splash condition only reads `isStartupDone`.
- `MainAppNavHost` moved to `ui/navigation/ShopNavHost.kt` as `ShopNavHost(sessionViewModel, modifier)`. Its screens are registered by three `NavGraphBuilder` functions: `authScreens` (sign-in, setup), `productScreens` (the list and the form) and `shopSectionScreens` (Categories, Settings, Staff). Each is short enough that the `LongMethod` entry went too.
- `ShopSnackbarHost` was already in `ui/screens/components/` (P0-12); it now takes a `modifier`.
- detekt baseline: 3 removals (`ModifierMissing` for `MainAppNavHost` and `ShopSnackbarHost`, `LongMethod` for `MainAppNavHost`), nothing added. Lint baseline: its `ConfigurationScreenWidthHeight` entry (`screenWidthDp >= 600`) moved from `MainActivity.kt` to `ShopNavHost.kt` with the line; nothing added. Window size classes replace it in P2-15.
- New Konsist rule `main activity only hosts the app` (AGENTS.md rule 12): no composables in `MainActivity.kt`, no ViewModel calls or `viewModel::action` references, under 120 lines. It fails on the old file.
- The baseline profile was regenerated, because its `MainActivityKt` entries named the moved code.
- Everything else in the task was done by the screen migrations: the Categories, Settings and Staff scaffolds and top bars live in their screens with `ShopTopBar`.

---

## P2-06 Product form: `ProductDraft`, validator, saved state

**Fixes:** A-11, U-03
**Files:** `AddEditProductDialog.kt`, `ProductFormViewModel`, new `ProductDraft.kt` and `ProductFormValidator.kt`

**Change**
- `data class ProductDraft(code, name, categoryId, buyingPriceText, sellingPriceText, quantityText, unit, lowStockThresholdText)` lives in the ViewModel's `SavedStateHandle`.
- `ProductFormValidator.validate(draft, existingCodes, currentQuantity): ValidationResult` is pure Kotlin. It holds every rule now split between the dialog's `onClick` and `ProductInputRules`: required name, non-negative prices, limits, the quantity rule for oversold stock, code uniqueness and auto-numbering.
- Field errors are `Map<Field, UiText>` in the UiState.
- The dialog becomes a stateless `ProductFormScreen(state, onAction)`.

**Done when**
- [x] The validator has a table-driven unit test covering each rule and the boundary values.
- [x] Rotating with a half-filled form keeps every field.
- [x] The dialog file has no validation logic.

Product form (2026-12-08):
- The form is `Destination.ProductForm(productId: String?)`, a `dialog<…>` entry over the product list with its own `ProductFormViewModel` (ADR-0007 part 6). `ProductViewModel`'s last share, the form inside the list, is gone: `ProductListViewModel` lost `form`, `ProductInput`, the save and the category and barcode actions, and the list opens the form through `onOpenForm(productId)`.
- `ProductDraft` holds every field as typed; each change is written to `SavedStateHandle` (one key per field), and a recreated ViewModel restores it instead of reloading the product. The ViewModel keeps the draft in a `MutableStateFlow` and writes it through to the handle, instead of reading nine `getStateFlow` keys; ADR-0007 part 8 is amended to allow this for forms with many fields.
- `ProductFormValidator.validate(draft, decimalSeparator, products, editing)` holds every rule the dialog's `onClick` and `ProductInputRules` had, plus code uniqueness (ignoring letter case, as the repository's `COLLATE NOCASE` does; A-20, the `#` prefix, is P3-05's). Errors are `ImmutableMap<ProductField, UiText>` next to each field, with "fix the errors" above them. `ProductInputRules` and five strings only it used are gone.
- **Departs from the task text:** the draft keeps the category's name, not a `categoryId` (categories become an entity in P3-08), and the low-stock threshold as an `Int` (the stepper never produces text).
- The route passes the app language's decimal separator to the ViewModel (`DecimalSeparatorKnown`), which reads the prices and the profit line with it. A save waits for the product list's first read, so the code check and the next number never run on an empty list. The product list and the category data are worked out on the Default dispatcher, as in the list.
- A save comes back to the list as a navigation result (`ProductListResult.ProductSaved`), which shows "Product added!" or "Product updated!" in the list's snackbar. "Barcode scanner coming soon" shows in a snackbar inside the form. Closing pops only the form (`popBackStack<Destination.ProductForm>(inclusive = true)`), so a double tap on Cancel cannot pop the list, and `openProductForm` opens it only while the list is resumed, so a double tap on add or edit cannot stack two forms. If the edited product is deleted (here, on another phone, or while the app was away), the form closes at once and the list says so (`ProductListResult.EditedProductGone`, `product_form_closed_product_deleted` in three locales); the old list closed it the same way, without a message. Cancel is disabled while a save runs. The tablet rail stays, with Products selected, under the form.
- `ShopFormDialogContent` is `ShopFormDialog` without its own window, for a `dialog<…>` destination (which makes the window itself, with `ShopFormDialogProperties`).
- `AddEditProductDialog.kt` (657 lines) became `ProductFormScreen.kt`, `ProfitPreviewBox.kt` and `ProductFormScreenPreviews.kt` (the split P2-09 asked for).
- Tests: `ProductFormValidatorTest` (20, table-driven), `ProductFormViewModelTest` (16) and `ProductFormSaveTest` (13), sharing `ProductFormViewModelFixture` (Robolectric because `toRoute` needs a `Bundle`), 6 goldens in `ProductFormScreenScreenshotTest` (light, dark, refused, code taken, bn, es; on a taller phone so the whole form shows); `ProductListFormTest` became `ProductListActionsTest`; `ProductListResultTest` (now 8, with the form's results and the double-tap guard) and `SessionNavigationTest` register the dialog. The destination rule now reads data-class destinations and `dialog<…>` registrations.
- Not changed, seen in the goldens: in Spanish, "Precio de Compra (Opcional)" wraps to two lines and pushes its field below the Selling Price field (P2-12); the "Estimated Profit & Markup" label is cut short in all three languages (P2-10); the profit line counts an unreadable price as 0, as the old dialog did; the code placeholder shows the next number without the `#` it is saved with (A-20).

---

## P2-07 Complete the design tokens

**Fixes:** U-06 (including the deprecated window colors)
**Files:** `ui/theme/*`, every screen and component

**Change**
- `Type.kt`: define the full `Typography` scale and replace all 150 `fontSize =` uses with `MaterialTheme.typography.*`. If a size has no fitting role, add a named style; do not use a raw `sp`.
- `Shape.kt`: map `extraSmall…extraLarge` to the existing `ShopShapes` values and replace the inline `RoundedCornerShape(...)` uses.
- `Theme.kt`: set every color role in both schemes, including `outlineVariant`, `inverseSurface`, `inverseOnSurface`, `surfaceContainerLowest…Highest`, `surfaceDim`/`surfaceBright` and `scrim`. Remove the `window.statusBarColor`/`navigationBarColor` writes.
- Spacing: add `ShopSpacing` (4/8/12/16/24/32 dp) and use it for padding.
- Add detekt or Konsist rules:
  - no `fontSize =` outside `ui.theme`
  - no `RoundedCornerShape(` outside `ui.theme` (the components exemption was dropped when they moved too)

**Done when**
- [x] `grep -rn "fontSize =" app/src/main/java | grep -v ui/theme` returns nothing.
- [x] `grep -rn "RoundedCornerShape(" app/src/main/java | grep -v "ui/theme\|components/"` returns nothing (and nothing in `components/` either).
- [x] The goldens are re-recorded once, reviewed side by side, and any intended visual change is noted in the PR. **Departs from the task text:** re-recorded per slice (eight PRs), not once; each note below lists the changed goldens and what moved. The last two snapping PRs compared every changed golden pixel by pixel and the larger changes side by side.
- [x] The spacing values not on the scale (about 110, mostly 10, 6, 14 and 20dp) are snapped to it, or kept on purpose with the reason written here.

Theme (2026-12-09), the first of several PRs; the screens move to the tokens file by file after it:
- `Type.kt` sets all fifteen roles. `titleSmall`, `bodySmall` and `labelMedium` keep Material's values, because built-in components use them (field supporting text, rail labels), so no text changed. The 13sp size, the most common hand-set one (34 uses), has no Material role; it gets a named style when the first screen moves.
- `Theme.kt` sets every `ColorScheme` role in both schemes (48, including the `*Fixed` ones). The text roles on the new amber and green roles reach 4.5:1 (`AmberDeep`, `AmberDarkest`, `GreenDeepest`); dark `surfaceContainer` is Slate700, a step above the dialog's `surface`, for the one default-coloured menu (the category dialog's dropdown). `Shape.kt` already mapped all five sizes.
- The theme no longer writes `window.statusBarColor`/`navigationBarColor`. `enableEdgeToEdge()` already makes the status bar transparent; on Android 7–9 the navigation bar now keeps the translucent scrim it sets, which the old writes cleared (on Android 7 that left white buttons on the light background). Not checked on an Android 7–9 device.
- `ShopSpacing.kt`: 4/8/12/16/24/32dp.
- Rules (ArchitectureRulesTest, AGENTS.md rule 4): `color schemes set every role` and `typography sets every role` (the roles are read from the library), `text sizes come from the typography` (25 files known) and `shapes come from the theme` (9 screen files known; the shared components are exempt, as the done-when grep says). Each known entry is a file with its count, so a file can't gain uses while it waits.
- Goldens: 30 changed, every change a colour that used to be Material's baseline. Unselected chip borders (`outlineVariant`) went from purple-grey `#CAC4D0`/`#49454F` to slate `#CBD5E1`/`#475569`, the same brightness. The snackbar (`inverseSurface`) went from `#322F35`/`#E6E0E9` to slate `#1E293B`/`#F1F5F9`. 18 more images were re-encoded with no pixel change and were left as they were.

Shared components (2026-12-09), the second PR: the 13 files in `ui/screens/components/` and `ui/navigation/` that set `fontSize` now use the type scale.
- `Type.kt` adds three named styles for sizes Material has no role for: `fieldLabel` (13sp SemiBold), `bodyCompact` (13sp) and `fieldText` (15sp), as `Typography` extensions. Each size maps to one style (design-system.md lists them); a text keeps its own weight where it set one. `SearchBarComponent` lost its unused `fontSize` parameter.
- Goldens: 76 changed, 21 of them in size. Before, most text inherited `bodyLarge`'s 24sp line height whatever its size (text inside buttons, chips and the rail already had those components' styles); the roles carry their own, so labels, chips and badges sit tighter. The product card is 7% shorter, a form field's label sits closer to it, and the currency picker shows five rows instead of four. No text changed weight; the currency picker's 11sp country line sets Normal, as the 11sp spec-code hint does. In Spanish, the Buying Price label now fits on one line at the default font size, with about 2px to spare, so it will still wrap at larger font sizes (P2-12's font-scale goldens).
- The tighter currency rows showed an old bug in the golden: every currency whose symbol is `$` is ticked. Recorded as U-19.
- `fontSize` known list: 25 files to 12.

Screens (2026-12-09), the third PR: the last 12 files (Auth, shop setup, Categories, the product list and form, Settings, Staff) use the type scale, so no code outside `ui/theme` sets `fontSize` and the rule's known list is empty.
- A fourth named style, `caption` (11sp, regular), covers small regular-weight notes: the Staff instructions, the demo-mode note on sign-in and the add-staff dialog's subtitle (all three raw 11sp before), and, from the components PR, the currency country line and the spec-code hint (which were `labelSmall` with `FontWeight.Normal`).
- `lineHeight` overrides that matched their new style's own line height were removed.
- Two sizes had no style: the sign-in title (22sp) is now `headlineMedium` (24sp), and the shop name on Settings (17sp) `titleLarge` (18sp). The Staff dialog's `subtitleSize` parameter became `subtitleStyle`.
- Goldens: 72 changed, none in size (the screens fill their test windows). Text sits tighter, as in the components PR; checked side by side in Settings, Categories, sign-in in Spanish and shop setup in Bengali. Rows that open something stay at 48dp or more.

Shapes (2026-12-09), the fourth PR: all 59 inline `RoundedCornerShape(...)` outside `ui/theme` are gone, 37 in 9 screen files and 22 in 8 shared components. 58 now read `MaterialTheme.shapes`; the bottom sheet's was dropped (below). The rule `shapes come from the theme` no longer exempts `components/`, and its known list is empty.
- 6, 8, 12, 16 and 24dp map exactly to `extraSmall` … `extraLarge`. The two in-between radii became `medium` (12dp): the Staff row (10dp) and the low-stock alert card (14dp). The category picker's bottom sheet drops its own shape for `ModalBottomSheet`'s default, the same 24dp top corners.
- Goldens: 13 changed, none in size: 6 product-form images (the low-stock card) and 7 Staff images (the rows).

Spacing (2026-12-09), the fifth PR: every padding, `spacedBy` gap and `Spacer` that was 4, 8, 12, 16, 24 or 32dp now uses `ShopSpacing` (152 calls, 163 values in the UI). These are exact swaps: no golden changed.
- About 110 values are not on the spacing scale and stay raw: 10dp (43), 6dp (22), 14dp (18), 20dp (14), and a few 2, 3, 11, 18, 22, 48 and 80dp, in 22 files. Snapping them to the scale would move most screens, so it waits for a decision rather than riding along here.
- Spacing has no rule test (AGENTS.md rule 4: review only); a rule could only ban raw `dp` once the off-grid values are settled.

Snapping, shared components (2026-12-14), the sixth PR: the values not on the scale are snapped to it, as decided in a side chat that day, in three PRs grouped like the type slices; the last adds a rule test and ticks the spacing box.
- `ShopSpacing` gains `LargePlus` (20dp: inside form dialogs and sheets, and above a dialog's or an empty state's buttons) and three named fixed spaces: `Hairline` (2dp), `LoadingInset` (48dp) and `FabClearance` (80dp).
- The 39 off-scale values in `ui/screens/components/` now use the scale, including `ShopDialog`'s two content paddings (the form dialog's 20dp, and 22dp, now 24dp, in every other dialog). 6dp became 8dp between items and 4dp between an icon and its label (and inside the card's small badges); 10dp became 12dp, or 8dp in the card's chips and badges and between an icon and its label; 14dp became 12 or 16dp to match the neighbouring padding; 3dp became 4dp. The category sheet's rows got 16dp (not 12dp) so they stay at least 48dp tall, and its "Create new" card went from 12 to 16dp because it was about 44dp tall. The empty state's button uses Material's `ButtonDefaults.IconSpacing` (8dp) after its icon.
- Goldens: 62 changed, 21 in size (the product card, empty states, snackbar and quantity row); every dialog golden moved by the 24dp padding. Labels now sit 8dp above the shared fields (`ShopTextField`, the quantity row, the category picker); the card's badges are slightly more compact and its edges line up at 16dp; the currency picker's taller rows show four instead of five, so its golden no longer shows the U-19 double tick; every `ShopDialog` has 24dp padding.
- Left: 72 raw values in 13 screen files.

Snapping, sign-in, setup, Settings and Staff (2026-12-14), the seventh PR: the 43 off-scale values in `AuthScreen`, `ShopSetupScreen`, `ShopSetupCards`, `SettingsScreen`, `SettingsSections`, `SettingsDialogs`, `StaffScreen` and `StaffDialogs` now use the scale, by the same rules.
- 20dp stays as `LargePlus` around the sign-in and setup cards and above the buttons of the sign-in card and the delete-account dialog; its KDoc now says so. Inside the setup cards, 20 and 22dp became 24dp, so every setup step has the same padding, and 18dp became 16dp.
- The language dialog lost its own 20dp padding: `ShopDialog` already pads its content by 24dp, so it had 44dp.
- 10dp became 12dp between a card's header icon and its title and between rows and buttons; 8dp between a spinner and its label (inside the sign-in button, `ButtonDefaults.IconSpacing`), and around the delete-account checkbox row, whose checkbox already carries its own inset. design-system.md now spells out the header-icon case. The 6dp after that checkbox became 4dp, and the 6dp in the sign-in error became 8dp.
- 14dp became 16dp next to the 16dp card padding in Settings and Staff and inside the setup shop rows, and 12dp above the setup error banner.
- Goldens: 38 changed, none in size (Settings 9, shop setup 13, sign-in 6, Staff 10); every change is a few pixels of spacing. The two `SyncStatusIndicator` goldens were re-encoded with no pixel change and were left out.
- Left: 29 raw values in 5 screen files (Categories and its dialogs, the product list, the product form and the profit preview).

Snapping, Categories, product list and form (2026-12-14), the eighth and last PR: the 29 off-scale values in `CategoriesScreen`, `CategoryDialogs`, `ProductListScreen`, `ProductFormScreen` and `ProfitPreviewBox` now use the scale, so no padding, gap or spacer outside `ui/theme` has a raw dp.
- The named fixed spaces take their jobs: `FabClearance` below the product list, `Hairline` between a product row's two lines and before the Categories expand arrow, `LoadingInset` around the form's spinner. 20dp stays as `LargePlus` above the buttons of the product form and the category dialogs.
- Form fields were 14dp apart and are now 12dp, like the first two fields already were; the side-by-side price fields and the Cancel and Save buttons are 12dp apart too, like `ShopDialog`'s buttons. The form's error banner and the profit preview have 12dp padding, like the setup error banner, and the banner's icon sits 8dp from its text.
- Categories: cards sit 12dp apart (10dp before), the header's icon tile 12dp from its title, the product rows inside an open card have 12dp above and below, and the icons inside the Add Category and View in Products List buttons use `ButtonDefaults.IconSpacing`. The delete dialog's "Reassign products to" label sits 8dp above its picker.
- On phones, the product list's top bar has 8dp above and below its 48dp icon buttons, so it is 64dp tall like Material's top app bar, and its icon buttons are 8dp apart (6dp before). On wider screens the buttons move to the rail and the bar is as tall as its title.
- Rule test `spacing comes from ShopSpacing` (ArchitectureRulesTest, AGENTS.md rule 4): no raw dp in a `padding(`, `absolutePadding(`, `paddingFromBaseline(`, `spacedBy(`, `PaddingValues(`, `verticalItemSpacing =` or a `Spacer`'s height, width or size outside `ui/theme`, even across lines or inside one level of parentheses. A dp held in a local constant is not caught; there are none today. Its known list is empty; on the code before this PR it reported all five files.
- Goldens: 32 changed, none in size (product form 6, product list 11, Categories 14, the tablet navigation shell 1, which shows the product list). A long category subtitle truncates a little sooner, because the icon tile and the actions each moved 2dp in. The two `SyncStatusIndicator` goldens were re-encoded with no pixel change and were left out.

---

## P2-08 Add the missing shared components

**Fixes:** U-07, U-08
**Files:** `ui/screens/components/` (moving to `:core:designsystem` in Phase 4)

**Components**
- **`ShopCard` / `ShopSectionCard(title, icon, content)`:** replaces about 15 hand-built cards.
- **`IconBadge(icon, tint)`:** the icon-in-tinted-box header.
  *Both done (2026-12-15) in `ShopCard.kt`: `ShopCard(modifier, shape, onClick, content)` is the flat outlined card (surface, 1dp `outline`, `shapes.large` by default; with `onClick` the whole card is a button); `IconBadge(icon, large, containerColor, contentColor)` comes in two sizes (40dp with small corners, or `large` 48dp with medium corners) where there were five (36, 38, 40, 44, 46); `ShopSectionHeader(title, icon, subtitle, large, badge colours)` is the badge, a bold title (a TalkBack heading, up to two lines) and a `bodySmall` subtitle, with `large` (`titleLarge` and the 48dp badge) for a card that heads a screen; `ShopSectionCard` is a `ShopCard` with 16dp padding, the header, 12dp and the content. The badge colours default to `primaryContainer`/`onPrimaryContainer`, not `primary`: identical in the light theme, but the dark theme's `onPrimaryContainer` is pale, where `primary` blue on the dark-blue container was faint (the privacy badge likewise uses `onErrorContainer`). Moved onto them: the six Settings sections (five as `ShopSectionCard`, the profile as `ShopCard` + a `large` `ShopSectionHeader`), the three Staff cards and their private `StaffCard`/`CardIcon`, shop setup's `SetupCard` and `SetupHeader` and the existing-shops header (both `large`; the latter's badge green, its line "Or select an existing store" now its subtitle), the shop rows (`medium` corners, now `onClick` cards, so TalkBack calls them buttons and the ripple follows the corners), the sign-in card (`extraLarge`) and the category cards, whose header uses `IconBadge`. Visible changes: the sync, currency, language and privacy cards and the Staff list now have a badge where they had a bare icon; the language and privacy descriptions sit 12dp under the header (were 4 and 8dp); the profile's shop name may take two lines and its e-mail line wraps instead of ending in "…", in `bodySmall` (12sp, was 13sp); the existing-shops subtitle is also 12sp (was 13sp); the staff-only notice's title is `titleMedium` (was 15sp) and its badge 40dp (was 38dp); the category badge has small corners (was medium). Rule test `screens draw cards with ShopCard` (no raw, outlined or elevated Material card, or its import, outside `ui/screens/components`; components with a look of their own, such as dialogs, the snackbar, the product card, the low-stock row and the category sheet's "Create" row, keep theirs; a bordered `Surface` drawn as a card is review only). Goldens: 46 changed (Settings 9, shop setup 12, Staff 10, Categories 14 and the tablet shell 1, which shows Categories), none in size, plus 3 new `shopSectionCard_*` (light, dark, bn); sign-in is pixel-identical. In the dark theme every badge icon is now the pale `on…Container` colour. Left as it was: the profile line's `"$a • $b"` concatenation, which is U-10 [P2-10].*
- **`ShopErrorBanner(message: UiText)`:** with a live region (see P2-14). *Done (2026-12-15) as `ShopErrorBanner(message: String, icon, details)`: callers resolve their `UiText` with `asString()`, because sign-in checks the resolved text for `DEVELOPER_ERROR` and the rename warning is formatted in composition. It is a polite live region that merges the message and details into one TalkBack stop (`ShopErrorBannerTest`; not yet heard on a device), which covers the banner half of P2-14's live-region box; the sync indicator is still to do. The product form, sign-in, both shop setup errors and the rename-merge warning use it. All now share the form's look: medium corners, an icon, 13sp SemiBold text. Sign-in's message lost its "⚠️" prefix (`auth_error_prefix`, removed from all three locales), since the banner has an icon. Goldens: 8 changed (sign-in error 3, shop setup errors 4, rename merge 1), none in size, and 3 new `shopErrorBanner_*` (light, dark, bn); the product form's are unchanged. Left as they were: sign-in and setup still show an empty banner (now with its icon) for the moment it collapses, because their message is already null; the icon stays centred beside long messages.*
- **`ShopFilterChip`:** one style for the category chips, the category picker, currency chips and unit chips. *Done (2026-12-15): `ShopFilterChip(label, selected, onClick, accent)` and `ShopMoreChip(label, onClick)` in `ShopFilterChip.kt` replace the six hand-built `FilterChip`s (product list categories, form categories and its "+ Add"/"More" chip, currency symbols and their "+ More" chip, units). One label style (`fieldLabel` 13sp, bold when selected, medium otherwise; the product list's were 14sp, the units' 12sp, the currencies' always bold), one unselected border (`outlineVariant`, the theme's chip border; the product list's were the fainter `outline`), and `accent` keeps the units green. `ShopMoreChip` is an assist chip, so TalkBack calls "+ More" a button rather than an unchecked checkbox, as both hand-built ones were; its "+" is 16dp (was 14dp), and the currency one is now tinted primary like the category one. Rule test `chips go through ShopFilterChip` (no raw Material chip, elevated ones included, and no import of one, outside that file). It pushed `ArchitectureRulesTest` over detekt's `LargeClass` limit, so the rule-4, -5 and -11 tests moved to a new `DesignSystemRulesTest`, and both share `KonsistSources` (the parsed sources, read once, and `assertOnlyKnown`). Goldens: 30 changed, none in size, plus 3 new `shopFilterChip_*`. Seen, not changed: in the dark theme the selected unit chip is white on light green (`onSecondary` on `secondary`), too faint; recorded under P2-14.*
- **`ShopTopBar(title, navigationIcon, actions)`:** includes the divider. *Added with the Staff screen (2026-12-07) as `ShopTopBar(title, onBack)`, with a Roborazzi test; `actions` comes when a screen needs one. Categories and Settings move to it as they migrate.*
- **`ShopDialog`:** gets `title`, `confirmButton` and `dismissButton` slots, so the three category dialogs stop building their own button rows. *Done (2026-12-15): the slots are optional, so the other callers are unchanged. The title gets `titleLarge` bold in `onSurface` (the delete dialog sets `error` on its `Text`) and is a TalkBack heading, then 16dp, the content, 20dp, and the buttons at the end, 8dp apart. The slot sets `LocalTextStyle` outright: `ProvideTextStyle` merges into Material's default style, whose untrimmed line height made each title about 3dp taller. The add, rename and delete category dialogs and the language picker use the slots; their hand-built titles and button rows are gone. The delete-account dialog keeps its own stacked full-width buttons, a different layout. Goldens: 3 changed, none in size (the delete dialog's title gap went from 12 to 16dp and its buttons from 24 to 20dp below the content; the language picker's Cancel from 16 to 20dp; the rename dialog is unchanged), plus 3 new `shopDialog_slots_*` goldens (light, dark, bn) showing a deletion's red title.*
- **Text fields:** replace the raw `OutlinedTextField` in `CategoryDialogs` (the delete dialog's target picker), `CurrencySelector` and `QuantityUnitRow` with `ShopTextField`, extending it with a `trailingIcon` and keyboard options if needed. *`CurrencySelector` and `QuantityUnitRow` done (2026-12-08): `ShopTextField` gained `textAlign` for the centred quantity; the quantity now uses its SemiBold 15sp instead of Bold 16sp, and the currency picker got its first goldens. `CategoryDialogs` done (2026-12-14): the delete dialog's read-only picker is a `ShopTextField` with the dialog's "Reassign products to" as its label. `ShopTextField` gained `fieldModifier`, for modifiers that must sit on the field rather than the column with its label: the dropdown's `menuAnchor` gives the field's own node the click that opens the menu, which TalkBack needs (on the column, a double-tap only focused the field). The picker keeps the old field's `singleLine = false`, so a long name wraps. The detekt baseline's `LongParameterList` entry for `ShopTextField` was updated for the new signature (the same finding, not a new one). No golden changed; `CategoryDialogsTest` opens the picker by touch and by an accessibility click, chooses a category and checks that the menu closes.*
- **Empty states:** replace the hand-built ones in `CurrencySelector` and `CategoryPickerBottomSheet` with `ShopEmptyState`. *`CurrencySelector`'s was the unreachable branch P2-17 removed. `CategoryPickerBottomSheet`'s was unreachable too, and was removed (2026-12-15) with its string `category_no_results` in all three locales: `CatalogRules.managedCategories` always lists "General", so a blank search lists it, and a search that matches nothing offers "Create new" instead. A new case in `CategoryCrudLogicTest` pins "General" for an empty input. `CurrencySelector` still had a reachable hand-built "no results" state (a search that matches no currency, with the offer to use the text as the symbol); P2-17 had only removed its unreachable twin. It is now a `ShopEmptyState` (`SearchOff`, the message as its title, the offer as its action), with a new golden (`currencyPickerDialog_noResults_light`) and `CurrencyPickerDialogTest`, which picks the offer. No other golden changed.*

Each new component gets a Roborazzi test in `CanonicalComponentsScreenshotTest` (light, dark, bn), an entry in `docs/architecture/design-system.md`, and an AGENTS.md row.

**Done when**
- [x] The Konsist "text fields go through ShopTextField" test has no exceptions.

---

## P2-09 Split the oversized files

**Fixes:** U-09

**Splits**

| File | Becomes |
|---|---|
| ~~`SettingsScreen.kt`~~ (the sections moved to `SettingsSections.kt` and the dialogs to `SettingsDialogs.kt` during the Settings migration) | `SettingsScreen.kt` (layout and dialogs, 207 lines), `DeleteAccountDialog.kt` (its content and previews); the contract moved from `SettingsViewModel.kt` to `SettingsContract.kt` |
| ~~`CategoryScreen.kt`~~ (done with the Categories migration: `CategoriesScreen.kt` and `CategoryDialogs.kt`, both under 400 lines; grouping and totals moved to `CategoryGroups` in `CategoriesViewModel.kt`) | `CategoryScreen.kt`, `CategoryCard.kt`, `AddCategoryDialog.kt`, `RenameCategoryDialog.kt`, `DeleteCategoryDialog.kt`; grouping and totals move to `CategoriesViewModel` or `CatalogRules` |
| ~~`AddEditProductDialog.kt`~~ | Done in P2-06: `ProductFormScreen.kt`, `ProfitPreviewBox.kt`, `ProductFormScreenPreviews.kt` |
| `CurrencySelector.kt` | Not split: 372 lines after P2-08, under the limit. The currency table moved to `components/CurrencyCatalog.kt` in P2-10 slice 3, with the currency names in the app language (281 lines left). |

**Done when**
- [x] No file in `ui/` is over 400 lines. detekt's `LargeClass` counts classes, not files, so a rule test, `ui files stay under 400 lines` (ArchitectureRulesTest), checks it.

*Done.* The four files still over 400 lines were split by moving whole blocks, with no code changes:
- `CategoriesScreen.kt` (522): the category card, its header and actions, and its product rows moved to `CategoryCard.kt`.
- `ProductListScreen.kt` (480): the top bar and its previews moved to `ProductTopBar.kt`.
- `SettingsScreen.kt` (437): `DeleteAccountDialogContent` and its previews moved to `DeleteAccountDialog.kt`.
- `SettingsViewModel.kt` (441): `SettingsDialog`, `SettingsUiState`, `SettingsAction` and `SettingsEffect` moved to `SettingsContract.kt`.
- `CategoryCard` became `internal`, because `CategoriesScreen` calls it from another file. The detekt baseline's entries for the moved code were renamed to the new files (9 IDs renamed, 4 lines only re-sorted, no new or removed finding), and so was lint's `ConfigurationScreenWidthHeight` entry, now in `ProductTopBar.kt`. The largest file in `ui/` is now `ProductCard.kt`, at 380 lines.

---

## P2-10 Fix localization of text, money, numbers and dates

**Fixes:** U-10 (U-17 and U-18 were fixed separately, ahead of this task)
**Files:** `ui/util/FormatUtils.kt`, `strings.xml` (en, bn, es), the screens listed in U-10, `AuthScreen.kt`, `GoogleSignInErrors.kt`

**Change**
- Replace concatenation with format strings or plurals:
  - required-field labels: `<string name="label_required">%1$s *</string>`
  - counts: `<plurals>`
  - separators: a `list_separator` string
- `formatPrice(minor: Long, currency: ShopCurrency, locale: Locale)`:
  - one function, used everywhere
  - places the symbol according to locale
  - uses `NumberFormat`/`DecimalFormatSymbols` of the app locale for grouping and digits, so Bengali digits work if the product wants them; decide this and write it down in i18n.md
- Percentages: `NumberFormat.getPercentInstance(locale)` with one decimal.
- Dates: `DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)`.
- Unit names: keep stable keys (`pcs`, `kg` …) in data and map them to string resources for display.
- Currency names: from `java.util.Currency.getDisplayName(locale)`.
- `All`/`General`: display through string resources (the data change comes in P3-08).
- `AuthScreen`: drop `contains("DEVELOPER_ERROR")`. `GoogleSignInErrors` maps the exception type and code to a typed error, and the screen shows the matching string.
- Add a Konsist rule: no `String.format(Locale.US` and no `SimpleDateFormat(` in `ui`.
- ~~U-17~~: done ahead of this task (manifest `autoStoreLocales`, `AppLocalesStorageTest`).
- ~~U-18~~: done ahead of this task (`parseToMinorUnits(text, decimalSeparator)`, `FormatUtilsTest`).

**Done when**
- [x] Screenshots in `bn` and `es` show no English fragments in the product card, the product form, settings or categories. (What is left in Latin script is the owner's own data, such as product names, codes and typed categories, plus "CSV", the currency codes AED/SAR, the "AM" Android's Bangla time format prints, the product name "Cloud Firestore", and typed prices, which keep the keyboard's digits by the owner's slice 2 decision.)
- [x] `FormatUtilsTest` covers en, bn and es outputs.

**Slices.** Four PRs: (1) text joined in code, (2) money, numbers, percentages and dates, (3) unit, currency and "All"/"General" names, (4) the typed sign-in error.

*Slice 1 done (2026-12-16, text joined in code).* Every sentence is one format string: `label_required` ("%1$s *") for the form's three required labels (`ShopTextField(required = true)` draws it; TalkBack reads only the name, so no code strips a translated "*" any more), `detail_pair` ("%1$s • %2$s") for the category card's two detail lines, the product delete dialog's "Code • category" line and the Settings profile line, `quantity_with_unit` for the low-stock threshold, and whole-sentence titles `dialog_logout_title` and `product_delete_title` (Spanish gains its "¿": "¿Cerrar sesión?"). Counts are `<plurals>`: `category_count` (was a `_single`/`_plural` pair picked in code), the delete dialog's "contains 1 product / 3 products" (was "product(s)"), and the rename and delete-with-reassign messages, which the Categories ViewModel sends as the new `UiText.PluralsResource`. Four lint-baseline `PluralsCandidate` entries for those strings are gone. Rule test `translated text is never joined in code` (in `ui/`, outside comments: no `stringResource(…)` in a string template or joined with `+`, and no literal holding a "•" or a " *"). Chosen over the `list_separator` string this task suggested: a separator string still joins in code, `detail_pair` lets a language reorder. Goldens: 2 changed (the delete dialog's "1 product … reassign it"; the Bangla form's low-stock threshold now prints a Bengali digit, ৫, since `%1$d` formats with the app language). Left for slice 3: the unit (still "kg") and the category names in those lines.

*Slice 4 done (2026-12-17, the typed sign-in error). P2-10 is done.* The sign-in screen no longer looks for "DEVELOPER_ERROR" or "Code 10" in the translated message, which never matched once the message was translated. Instead of the typed error enum this task suggested, `AuthUiState.suggestDemoMode` is a typed flag set by `AuthViewModel` from Google's own exception text, never from the translated message: a `NoCredential` that is not "no account" (Google refused the app, or Android 14+ did not say which), a picker failure that `GoogleSignInErrors.isAppRejected` recognises (status 10, `DEVELOPER_ERROR`, an unregistered package or SHA-1), and a build with no Google client ID. Firebase's own failures do not set it: their text for an unregistered app carries none of these markers. The banner then adds the new `auth_demo_suggestion` ("Demo Mode works without Google sign-in. It keeps data on this phone only."), which replaces `auth_demo_disclaimer`, a warning about Demo Mode rather than a pointer to it. `AuthViewModelTest` and `GoogleSignInErrorsTest` cover it; a new golden `authScreen_appRejected_light` shows the banner, and the three `shopErrorBanner` goldens, whose sample uses the same note, changed to the new text.

*Slice 3 done (2026-12-17, names stored as keys).* The units, "All", "General" and the currency names follow the app language without changing what is stored: `unitLabel` and `categoryLabel` in the new `ui/util/DisplayNames.kt` map the built-in keys to strings (`unit_pcs` … `unit_ltr`; the unused `products_filter_all` and `category_default_general`, whose lint-baseline entries are gone) and show any other unit or category as typed. They are used on the product card (category tag, stock line), the product list's filter chips and delete dialog, the form's category chips, unit chips and low-stock threshold, the category sheet, and the Categories screen (card title, TalkBack labels, the delete dialog's target list). The currency picker shows `Currency.getDisplayName` and the issuing country (`Locale.getDisplayCountry`, none for "X" codes) through `currency_name_with_code`, and its search matches both those names and the English ones; the list moved to `components/CurrencyCatalog.kt`. `DisplayNamesTest` covers en, bn and es. Goldens: 8 changed, all Bangla or Spanish (units, "সাধারণ", "সব"/"Todos"); in Bangla the form's six unit chips now wrap to a second row. The currency picker's goldens are English and did not change.

*Owner's decisions for slice 2 (2026-12-16):* Bangla screens use Bengali digits and lakh grouping (১২,৩৪,৫৬৭); the currency symbol goes before the amount with no space in every language (৳১,৫০০.৫০, €1.500,50). Typed prices keep the keyboard's digits, and the CSV export stays in `Locale.US`.

*Slice 2 done (2026-12-16, money, percentages and dates).* `formatPrice(minor, symbol, locale, showPlus)` and `formatAmount` (in `FormatUtils`) replace `formatMoney` and the symbol pasted in front by hand (product card, category card, profit preview and its loss line); `formatPercent` and `formatDateTime` live in the new `ui/util/LocalizedNumbers.kt` with `appLocale()` (the app language, or English for a language the app is not translated into), and `NumberStyle` in `ui/util/NumberStyle.kt` (Bengali digits and lakh grouping for Bangla, the platform's separators). The profit strings take a signed price and a signed percentage (`%1$s (%2$s%% markup)`) instead of five pieces. `formatInputNumber` no longer uses `String.format`. Dates use `java.text.DateFormat` (MEDIUM, SHORT) instead of the suggested `DateTimeFormatter`, because minSdk 24 has no `java.time` without desugaring. Rule test `numbers and dates follow the app language` (outside `ui/util`, no `.format(`, `DecimalFormat`, `NumberFormat`, `SimpleDateFormat`, `DateTimeFormatter`, or a currency symbol pasted in a template or with `+`). `FormatUtilsTest` and `LocalizedNumbersTest` cover en, bn and es (the second "Done when" box). Goldens: 16 changed, none in size: Bangla prices and percentages in Bengali digits, Spanish decimals with a comma (`+50,0`), the Settings date in each language's own order (`Dec 6, 2025, 5:46 AM`, `৬ ডিসে, ২০২৫`), and a zero profit no longer shows "+".

---

## P2-11 Lists: keys and `animateItem` everywhere

**Fixes:** U-11

**Change**
- Add `key = { it.id }` and `Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)` in `CurrencySelector`, `CategoryPickerBottomSheet` and `ShopSetupScreen`. *Done (#109): the shop list on setup got its missing key (`shopId`); the currency and category lists already had keys. The Konsist rule's known list is empty.*
- Header and spacer items in `CategoriesScreen` get `contentType`. *Done (#112): the header, category and spacer items have one, and three goldens capture an open category (phone light and dark, tablet).*
- Draw the products inside an expanded category as lazy items, not with `forEach`.
- *Won't do (owner's decision, 2026-12-16): the products inside an open category stay a `forEach` in the category's card, and the Categories layout stays as it is.*
  - A small shop's open category holds tens of products, so drawing them with `forEach` is cheap; lazy items would save almost nothing.
  - On the adaptive tablet grid, lazy products would need an open category to span the whole row. That leaves empty cells beside the cards before it, and replaces the expand animation with item placement.
  - Phones gain nothing: they already show one column.
  - If categories with hundreds of products become real, the better fix is a category screen of its own with its own lazy list. That is a new feature with its own spec (`docs/specs/`), not part of P2-11.

**Done when**
- [x] The Konsist "lazy list items animate" test has no exceptions.
- [x] `CategoriesScreen`: header and spacer items have `contentType`.
- [x] ~~`CategoriesScreen`: the products in an expanded category are lazy items~~ Won't do (see above).

---

## P2-12 Touch targets and fixed heights

**Fixes:** U-12

**Change**
- The currency picker close button uses the default `IconButton` size (48dp).
- Replace `.height(48.dp)` on text fields with `.heightIn(min = 48.dp)`. *The currency picker's custom-symbol field dropped its fixed height with P2-08 (its placeholder clipped in `ShopTextField`'s type); the quantity field keeps 48dp to line up with its steppers.*
- Add a Roborazzi test at font scale 2.0 for the product form and the settings screen.

**Done when**
- [x] No `IconButton` has `Modifier.size(` below 40dp (Konsist text rule). *`icon buttons are at least 40dp` in `DesignSystemRulesTest` reads each `…IconButton(` and `…IconToggleButton(` call's arguments, nested ones included, so the Icon's own size in the trailing lambda doesn't count.*
- [x] Nothing clips in the font-scale goldens. *`productForm_edit_fontScale2` and `settingsScreen_owner_fontScale2`.*

**As built**
- The currency picker's close button was already the default 48dp: it went with the dialog redesign in #83.
- The 200% goldens showed two clips on the form: the stock quantity's number (the field was fixed at 48dp) and the profit line, whose amount squeezed the "Estimated Profit & Markup" label and its icon to nothing.
  - The quantity box is now 48dp plus however much the field's text line (`fieldText`) grows with the font size, set on the box itself. It still lines up with the steppers at normal size, follows Android 14+'s non-linear scaling for that text size, and the number stays centred at 200%. (`48.sp` in dp was tried: non-linear scaling grows large sizes far less than 15sp text, so the number clipped again.) A plain `heightIn(min = 48.dp)` would have let the field's own 56dp minimum take over at normal size.
  - The profit line is a `FlowRow`: when the label and amount don't fit on one line, the amount moves under the label. Neither ends in "…" any more, so a long amount wraps instead of hiding digits. This also shows up at normal size in Bangla, Spanish and the code-taken English state, whose label was cut off with "…" before; those three goldens changed.
- The 18 buttons fixed at 48dp or 50dp (Settings, sign-in, shop setup, Staff, the form's Cancel/Save, the delete-account dialog, `ShopConfirmationDialog` and `ShopEmptyState`) use `heightIn(min = …)`. Nothing clipped at 200% yet, but a two-line label would have; their goldens are unchanged at normal size.
- Not changed: the setup screen's shop list `height(200.dp)` is a list, not a touch target; it belongs to P2-15 (U-15).

---

## P2-13 Compose stability and work out of composition

**Fixes:** U-13

**Change**
- kotlinx-collections-immutable arrives with the first migrated screen (P2-04; added with Staff). Here, the collection parameters left in shared components (`CategoryChips`, `CategoryPickerBottomSheet`, the product form) become `ImmutableList`/`ImmutableMap`.
- Add `compose_compiler_config.conf` (stability configuration) marking `com.shopkeeper.data.model.*` as stable.
- The ViewModel computes `categoryCounts`, the suggested code and the category grouping. Screens do not collect `unfilteredProducts`.
- Make the language selection observable (state from the ViewModel, or `AppCompatDelegate` locales held in state).
- Generate Compose compiler reports once (`-P composeCompilerReports`) and fix the unstable classes that remain on hot paths (the product list and the product card).

**Done when**
- [x] The Compose compiler report shows `ProductCard` and the `ProductListScreen` lambdas as skippable.
- [x] detekt `UnstableCollections` passes without baseline entries.
- [x] The Baseline Profile is re-recorded (`./gradlew :app:generateBaselineProfile`) and the startup benchmark is no worse than before. Record both numbers in the PR.

**As built**
- The compiler report before any change already showed all 144 restartable composables it names as skippable: strong skipping is on by default in this Kotlin version. What it rated uncertain were the parameters: 34 were not proven stable, `ProductCard`'s product and the category lists among them. Now 20 are not, and none is on a scrolling path (ViewModels, navigation controllers, the session, error texts).
- The gain is modest. Products were already stable at run time, so `ProductCard` already skipped equal ones; what is new at run time are the category lists, `ShopInfo` and `SyncStatus`, which were compared by identity.
- `CategoryChips`, `CategoryPickerBottomSheet` and `ProductTopBarContent` take `ImmutableList`/`ImmutableMap`; the four `UnstableCollections` baseline entries are gone. Four older entries for the same functions only follow the new types in their signatures.
- `app/compose_compiler_config.conf` marks `com.shopkeeper.data.model.*` stable.
- The language choice is observable state (`rememberAppLanguageState`); Settings read it while drawing. This is hardening, not a bug fix: a change normally restarts the activity, which reads the choice again. `AppLanguageStateTest` covers the state on its own, without a real restart.
- Already done by the screen migrations: the counts, the suggested code and the category grouping come from ViewModels, and no screen collects `unfilteredProducts`. The picker's and the currency list's own filtering is remembered, so it stays.
- Baseline Profile and startup (2026-12-23, Motorola edge 50 fusion, Android 16; median of 10 cold starts to the product list):

  | | `main` before | This change |
  |---|---|---|
  | With the Baseline Profile | 509 ms | 497 ms |
  | Without it | 622 ms | 628 ms |

  No worse; the differences are within run-to-run noise.
- The first recording was made in Demo Mode and lost the Firestore and gRPC code, because a demo shop never syncs. The benchmark, also in Demo Mode, looked fine. It was discarded and recorded again signed in; [testing](../architecture/testing.md#baseline-profile-and-startup-benchmark) now says so and how to check.
- Seen on the phone on the way: the bottom bar and the rail (landscape), the Staff screen with the keyboard open, Bangla numbers and 200% text are right. One flaw is recorded as U-26.
- The report is available on demand (`-PcomposeCompilerReports=true`, see [testing](../architecture/testing.md#compose-compiler-report)).

---

## P2-14 Accessibility fixes

**Fixes:** U-14

- [x] `ShopTextField` and `QuantityUnitRow` pass the label through the field's `label` slot, or link it with `semantics { contentDescription }`, so TalkBack reads the label with the field.
- [x] The settings checkbox row uses `Modifier.toggleable(role = Role.Checkbox)` with `onCheckedChange = null` on the `Checkbox`.
- [x] Language rows, category sheet rows and the category header use `selectable`/`clickable(role = …)` with a selected state.
- [x] The expand arrow's description changes with its state ("Expand"/"Collapse" strings).
- [x] The `ProductCard` Edit/Delete descriptions include the product name (`edit_product_named`, `delete_product_named`).
- [x] The disabled sign-in buttons and the create button's spinner use the button's disabled colours (no hard-coded `onPrimary`/`onSurface` in `AuthScreen` and `DemoModeButton`), so "Loading…" stays readable and Demo Mode looks disabled while it is.
- [x] Dark theme: `onSecondary` on `secondary` (white on light green, the selected unit chip) and `onPrimary` on `primary` reach 4.5:1, or the chips use darker fills.
- [x] The `ShopConfirmationDialog` icon has `contentDescription = null`, because the title already describes it.
- [x] The decorative camera icon in `SpecCodeInputRow` has `contentDescription = null`.
- [x] `ShopErrorBanner` and the sync indicator use `liveRegion = LiveRegionMode.Polite`.
- [x] A Compose UI test checks the semantics of `ProductCard` and `ShopTextField`.

*TalkBack part done (PR "fix(a11y): TalkBack reads labels, states and names", P2-14 first part).* What it does, where it differs from the boxes above:
- `ShopTextField` sets its label as the field's `contentDescription` and hides the visible label from TalkBack, so the two are one stop. A required field's trailing " *" is left out of the description, so TalkBack does not say "star". `QuantityUnitRow` does the same for "Stock Quantity" through `fieldModifier`.
- The delete-account acknowledgement row is `toggleable(role = Role.Checkbox)`. The `Checkbox` inside has `onCheckedChange = null` and `minimumInteractiveComponentSize()`, because without a click of its own it would drop its 48dp space and the row would shrink.
- Language rows and category sheet rows are `selectable(role = Role.RadioButton)` inside a `selectableGroup()`. The currency picker's rows, which had the same "Selected" icon, use `Surface(selected = …)` with `Role.RadioButton`, in a `selectableGroup()`. The check icons that said "Selected" now say nothing, and `category_selected` is gone.
- The category header, rather than the arrow, carries the state: a `Role.Button` with `stateDescription` "Expanded"/"Collapsed" and the click label "Expand"/"Collapse" (`category_state_*`, `category_expand_action`, `category_collapse_action`). The arrow itself is decorative (`contentDescription = null`), and `category_expand_content_description` is gone.
- Edit and Delete on `ProductCard` read "Edit <name>"/"Delete <name>" (`action_edit_product_named`, `action_delete_product_named`).
- The icons in `ShopConfirmationDialog` and the delete-account dialog, and the camera icon, have `contentDescription = null`; `barcode_scanner_description` is gone.
- `SyncStatusIndicator` is one node with the state as its description (new `sync_status_syncing` for the spinner) and `liveRegion = Polite`; the icons inside say nothing. Both callers put it in an `IconButton`, which merges it, and the test checks that the button carries the description and the live region. `ShopErrorBanner` already had its live region (P2-08).
- `TalkBackSemanticsTest` checks the text fields (with and without a label, and a required one), the quantity field, the product card, the checkbox row (role, state and 48dp height), the language, category sheet and currency rows, the category header, the sync indicator, and that a confirmation dialog's title is read once. The camera and delete-account icons are review only. Nothing changes on screen, and no golden changed.
- Not yet tried with TalkBack on a phone. Worth checking there: that a field with a description still reads its typed value, and that the sync announcements are not too chatty.
- *Phone check (2026-12-16, Motorola edge 50 fusion, Android 16, TalkBack 17, dev build over ADB):* a field reads its label and its value: "Editing. 1. Edit box. Stock Quantity"; an empty price field reads "Edit box. Buying Price (Optional). Dollar sign. 0.00". A dialog's title is announced when it opens ("Delete Category?"). The accessibility tree has the named product edit and delete buttons and checkable, checked chips. TalkBack ignores swipes and keys sent over ADB, so moving item by item could not be tried: the category header's expanded/collapsed wording, the language and currency rows as radio buttons, and how often the sync badge speaks (it needs a signed-in shop; in Demo Mode it never changes) still need a person. Found: the category card's Rename and Delete icons say only "Rename" and "Delete" (finding U-20).

*Colour part done (PR "fix(a11y): readable colours in both themes", P2-14 second part); P2-14 is done.*
- The sign-in, Create shop and Settings "Sync now" buttons set `disabledContainerColor = surfaceVariant` and `disabledContentColor = onSurfaceVariant`, and their contents follow `LocalContentColor`. Sign-in's "Loading…" reads dark on light grey instead of white on light grey; Create shop's spinner is dark grey instead of white; "Sync now" no longer draws full `onPrimary` over a 70% `primary` while it syncs. The Demo Mode button's text and icon follow the button too, so it greys out while sign-in works; its icon, when enabled, is now `onSurface` like its text (was `onSurfaceVariant`).
- `ColorContrastTest` checks that every text pair reaches 4.5:1 in both themes. It found seven failures, and all of them are fixed:
  - **Dark `onPrimary` on `primary`** (3.68): `primary` is now `BlueBright` (#78B3FB) with `onPrimary = Slate900` (8.2:1). That also fixes **dark `primary` as text** on a card (3.98 → 6.7) and on `surfaceVariant`, the "+ More" chips and the low-stock threshold (2.82 → 4.75).
  - **Dark `onSecondary` on `secondary`** (1.74, the selected unit chip): `onSecondary` is now `GreenDeepest`.
  - **Dark `onError` on `error`** (2.77): `onError` is now `Slate900`.
  - **Light `onErrorContainer` on `errorContainer`** (3.95): `onErrorContainer` is now `RedDeep` (#B91C1C).
  - **Light `onWarning` on `warning` and `onWarningContainer` on `warningContainer`** (3.19 and 2.86, the low-stock badge): `warning` is now `AmberDeep`, and `onWarningContainer` is `AmberDarkest`.
- The product card's out-of-stock and loss badges and the form's loss amount drew `error` on `errorContainer`; they use `onErrorContainer` now.
- `BlueSecondary` and `AmberWarning` are no longer used, so they are gone.
- The test also checks `primary` on `background` and `surfaceVariant`, `secondary` on `surfaceVariant` and the snackbar's `inverseOnSurface` on `inverseSurface`.
- Goldens changed: in the dark theme the filled buttons, FABs and selected chips are a light blue with dark text, blue text is lighter, the selected unit chip has dark green text, and the out-of-stock and loss badges and the form's loss amount are pale pink (`onErrorContainer`) instead of coral. In the light theme red text on pale red is a little deeper and the low-stock badge a deeper amber. Sign-in shows a readable "Loading…" and Create shop a visible spinner while they work.
- *Phone check (2026-12-16, dark theme):* sign-in, the product list, Settings, Categories, the product form with its loss warning, and a success snackbar all read clearly. No problem found.
- Follow-up (its own PR): the snackbar's success and error icons used the theme's `success` and `error` on `inverseSurface`, at 1.59 and 2.52:1 in dark and 2.92 and 3.03:1 in light, under the 3:1 icons need. `shopColors` gained `inverseSuccess` and `inverseError` (the other theme's green and red: 4.58/4.41 in dark, 8.40/5.29 in light), `ColorContrastTest` checks them, and dark success and error snackbar goldens were added.

---

## P2-15 Adaptive navigation and layout

**Fixes:** U-15

**Change**
- Use `currentWindowAdaptiveInfo().windowSizeClass` from `material3-adaptive`, and remove `material3-window-size-class` if it is unused.
- Replace `AdaptiveNavigationShell` with `NavigationSuiteScaffold`: a bottom bar on compact screens and a rail on medium and expanded ones.
- Constrain the Auth and Setup cards with `widthIn(max = 480.dp)`.
- Make the Staff screen a single `LazyColumn`, and give the Setup shop list a flexible height.
- Remove the three `screenWidthDp >= 600` checks.
- Put `widthIn(max = …)` before `fillMaxWidth()`. The other way round the cap never applies; `SettingsScreen` and `ProductListScreen` still have it (Staff was fixed in its migration).

**Done when**
- [x] The goldens cover compact, medium (foldable) and expanded (tablet) for the product list, categories and settings. *Slice 1 added `productList_populated_foldable` and `settingsScreen_owner_foldable`; Categories already had both.*
- [x] `grep -rn screenWidthDp app/src/main` returns nothing.

**As built, slice 1 (size classes and layout)**
- `isWideWindow()` (`ui/util/WindowWidth.kt`) reads `currentWindowAdaptiveInfo().windowSizeClass` from `material3-adaptive` (its version comes from the Compose BOM). It replaces the three width checks in `ShopNavHost`, `AdaptiveNavigationShell` and `ProductTopBar`. `material3-window-size-class` was unused and is gone.
- The sign-in card and every shop setup card are at most 480dp wide (`AuthCardMaxWidth`), centred. New goldens: `authScreen_ready_tablet`, `shopSetupScreen_chooseShop_tablet`.
- The setup shop list is as tall as its shops, and the whole card scrolls, so Create and Log out stay reachable (U-24). An account has a few shops, so the list is a plain `Column`.
- Staff scrolls as a whole (`verticalScroll`), so the form and the staff stay reachable in landscape, and it keeps clear of the keyboard (`imePadding`; the app is edge to edge, so the window doesn't shrink for it). Not the planned `LazyColumn`: with two cards it gains nothing, and the email field would lose focus once scrolled out of view. The staff card now ends after its last member instead of stretching to the bottom of the screen; its rows are a plain `Column` that eases to its new height (`ShopMotion.sizeChange()`) in place of `animateItem`.
- Tests: `StaffScreenTest` scrolls to the last of 12 members' remove button on a phone in landscape; `ShopSetupScreenTest` scrolls to Create and Log out with 10 shops at 200% text (U-24).
- `AdaptiveNavigationShell`'s two detekt baseline entries name its full signature, so they were updated for the new default (`isWideWindow()`); slice 2 replaces the shell and removes them. The two lint baseline entries for `screenWidthDp` are gone.
- Already right, no change: Settings and the product list put `widthIn(max = …)` before `fillMaxWidth()`; the note above predates their migrations.

**As built, slice 2 (bottom bar and rail)**
- `ShopNavigationSuite` (`ui/navigation/ShopNavigationSuite.kt`) replaces `AdaptiveNavigationShell`. It is Material's `NavigationSuiteScaffold` (`material3-adaptive-navigation-suite`, from the Compose BOM) with the three sections in `ShopSection`: a bottom bar on phones, a rail on medium and expanded windows (`isWideWindow()`), and nothing on sign-in and shop setup.
- The rail starts with the app's mark and the sync badge (before, the badge sat at the bottom of the rail). They sit in the items slot: the scaffold composes its `primaryActionContent` slot twice, which put two sync buttons in front of TalkBack (`ShopNavigationSuiteTest` caught it).
- Products, Categories and Settings are now sections on every screen size: switching between them fades (`ShopMotion.kind` lost its `sideRailShown` flag), and Categories and Settings have no back arrow on phones either. Staff still opens from Settings with a back arrow and a slide.
- The product list's top bar lost its Categories and Settings shortcuts (and their two strings); on phones it keeps the sync badge, which the bottom bar has no room for.
- Tests: `ShopNavigationSuiteTest` (selected section, taps, none on sign-in, the rail's sync badge); `ShopMotionTest`, `ProductListResultTest` and `SessionNavigationTest` follow the flag's removal. Goldens: `shopNavigation_phone_light` and `shopNavigation_tablet_light` replace `adaptiveNavigationShell_tablet_light`; the product list's phone goldens lose the two shortcuts.
- The shell's three detekt baseline entries are gone with it.
- Insets: `NavigationSuiteScaffold` consumes the bar's bottom inset (and the rail's start inset) for its content, and the screens' own `Scaffold`s skip insets already consumed, so nothing pads twice for the system navigation bar (read from the library, not yet seen on a device).
- On purpose: the selected section is the brand blue (`primary`, `primaryContainer`), as the rail was, not Material's default `secondary`, which in this theme is the success green. The rail lost its divider; per Material's rail spec its own surface separates it from the content.
- Categories and Settings lost their `onBack` parameter, which the app always passed as null now; their phone goldens lose the back arrow, and the two tests for it are gone.

---

## P2-16 Write the `add-a-screen` playbook and skill

**Fixes:** D-15
**Files:** `docs/playbooks/add-a-screen.md`, `.claude/skills/add-screen/SKILL.md`

**Content:** destination type → graph entry → `ShopMotion.depth` → UiState/Action/Effect → ViewModel + test → `XScreen` + previews → Route → strings in 3 locales → Roborazzi tests → Compose interaction test → AGENTS.md entry if the screen adds a component. Use the Staff screen as the worked example.

**Done when**
- [x] A new session following only the skill can add a trivial "About" screen that passes `qualityGate` without further guidance. Try it, then delete the screen. *Done 2026-12-20: a fresh agent in its own worktree, given only the skill, built the About screen (opened from Settings) and passed `qualityGate` on its third run; the worktree was then deleted.*

**As built**
- `docs/playbooks/add-a-screen.md` (twelve steps, with Staff as the worked example) and `.claude/skills/add-screen/SKILL.md`, linked from AGENTS.md, CLAUDE.md, ADR-0007 and `testing.md`.
- The trial found what the first draft missed, and the playbook now covers it: changing the screen the new one opens from (its tests, its screenshots, and its ViewModel sitting at detekt's limits); a screen with no actions; `BuildConfig` being off; the docs that list every screen; dark previews; and an `OutOfMemoryError` under `qualityGate` that is really a set of changed goldens (also in `record-screenshots.md`, which now says each screen has its own screenshot test file).
- It also found three places that would have broken for the next screen, fixed here so a new screen needs fewer edits:
  - `every destination is listed and has a screen` read `Destination.all` only from one line; it now accepts the list wrapped.
  - `openShopSection` and the splash's wait after process death (`ShopNavHost`) named Staff. Both now ask `ShopSection.of`, the splash through `showsWithoutProductList`, so a new screen can't be left waiting for a product list that isn't there. `SessionNavigationTest` covers both; nothing changes for today's screens.

---

## P2-17 Remove dead code and noise

**Fixes:** U-16 (A-17 moved to P3-03)

- [x] Remove the unreachable empty-state branch in `CurrencySelector`. Its two strings (`currency_empty_search`, `currency_empty_search_subtitle`) went with it, in all three locales.
- [x] Remove unused imports. Done early, in the P1-05 follow-up (#90): detekt's `UnusedImports` now fails on them; ktlint in this setup does not (finding G-08).
- [x] Remove the `@OptIn(ExperimentalFoundationApi::class)` annotations on expressions where the API is now stable, in `ProductListScreen`, `CategoryChips` and `CategoryScreen`. The app compiles without them; the opt-in is error-level, so a still-experimental API would fail the build.
- [ ] ~~Remove `appcompat` if nothing needs it after the locale work.~~ Dropped, appcompat stays: `AppCompatDelegate.setApplicationLocales` stores the chosen language on Android 7–12 (the manifest's `autoStoreLocales`), and `MainActivity` must be an `AppCompatActivity` for that.
- [ ] ~~`util/CrashLogger` (A-17): either call it where errors are caught (repositories, `SyncWorker`) or delete it.~~ Moved to P3-03, where typed errors are introduced and the decision belongs.

---

## P2-18 Compose interaction tests per screen

**Fixes:** X-01 (UI)
**Files:** `app/src/test/java/com/shopkeeper/ui/screens/*Test.kt` (Robolectric + `createComposeRule`)

For each `XScreen`, render a fixed state, perform the main actions (type, tap, confirm a dialog) and assert the `onAction` calls received. Cover at least:
- **Product list:** search, open, delete-confirm.
- **Product form:** validation errors shown, save.
- **Categories:** add, rename, delete with reassignment.
- **Settings:** currency change, export, delete account.
- **Staff:** add, remove.
- **Auth/Setup:** sign in, demo, create shop, pick shop.

**Done when**
- [x] Each screen has an interaction test file, and the tests run in `testProdDebugUnitTest`.

**As built**
- Six new files in `app/src/test/java/com/shopkeeper/ui/screens/`, 60 tests in all, all on a pinned Pixel 7 screen, and two more in the existing `ShopSetupScreenTest`:
  - `ProductListScreenTest` (11): search and clear, the edit button opens the form on that product, the add button and the empty state's add button open an empty form, Clear filters, the delete button, the delete dialog's Delete and Cancel, and the Categories and Settings buttons.
  - `ProductFormScreenTest` (18): a refused save shows the banner and each field's error, a taken code, typing into each field, the quantity keeps only digits, the + stepper, a unit, the low-stock switch, Scan barcode, Save and Add; Save and Cancel disabled while saving; Cancel and the close button.
  - `StaffScreenTest` (10): typing and adding an address, a refused address, the add and remove dialogs' Confirm/Delete and Cancel, staff see no add form or remove button, and back.
  - `CategoriesScreenTest` (8): add, rename and delete with reassignment, each as the sequence of actions the screen sends; an empty category deletes without asking; General's Rename asks to rename the stored "General"; Cancel; back; the empty state's button.
  - `SettingsScreenTest` (9): a currency chip, a signed-in shop offers sync, Export, a demo shop exports but offers no sync, Delete Account, Permanently Delete disabled until the box is ticked, Cancel, nothing tappable while deleting, and back.
  - `AuthScreenTest` (4): Sign in with Google, Demo Mode, both disabled while signing in, and both usable again after an error.
  - `ShopSetupScreenTest` (+2): picking a shop from the list, and Create a new shop / Log out from the list.
- Each test renders the stateless Screen with a fixed state and checks the exact `onAction` calls (or callbacks). A tap that opens a dialog and the dialog's buttons are separate tests, because the dialog appears only when the ViewModel answers; the Categories tests that walk add, rename and delete set that answer by hand with `mutableStateOf`.
- Checked that they catch a regression: with Permanently Delete always enabled, `SettingsScreenTest` failed; the app code was then restored.
- Not reachable from a Screen test: snackbars, the share sheet, the Google account picker and applying a language happen in the Routes.
- The coverage floors cover the data layer and the ViewModels only, so they don't move.
- Found while writing them, recorded as findings: the low-stock switch has no label of its own (U-23); the setup screen's shop-list card can't scroll as a whole, so Create and Log out get squeezed away on a short screen or with large text (U-24); and Staff's remove button doesn't name the member (U-25).
