# Phase 2: UI contract and design system

**Goal:** every screen follows the same contract (see [target-architecture.md §4](target-architecture.md#4-screen-contract-phase-2)) and draws only from the design system, so a new screen is a copy of a known shape.

**Size:** about 1 week. **Depends on:** Phase 1 (Konsist, detekt, the `ShopDialog` form variant, extended colors). **Ends with:** A-07, A-08, A-09, A-11, U-03 to U-16 and X-01 (UI part) closed.

## Checklist

- [ ] P2-01 Write ADR-0007: the screen contract
- [ ] P2-02 Type-safe navigation with one source of truth
- [ ] P2-03 One ViewModel per destination
- [ ] P2-04 Route/Screen split for every screen
- [ ] P2-05 Slim `MainActivity` to theme, splash and NavHost
- [ ] P2-06 Product form: `ProductDraft`, validator, saved state
- [ ] P2-07 Complete the design tokens
- [ ] P2-08 Add the missing shared components
- [ ] P2-09 Split the oversized files
- [ ] P2-10 Fix localization of text, money, numbers and dates
- [ ] P2-11 Lists: keys and `animateItem` everywhere
- [ ] P2-12 Touch targets and fixed heights
- [ ] P2-13 Compose stability and work out of composition
- [ ] P2-14 Accessibility fixes
- [ ] P2-15 Adaptive navigation and layout
- [ ] P2-16 Write the `add-a-screen` playbook and skill
- [ ] P2-17 Remove dead code and noise
- [ ] P2-18 Compose interaction tests per screen

**Order:**
1. P2-01 and P2-02 go first.
2. Then do P2-03, P2-04 and P2-05 one screen per PR, in this order: Staff (smallest), Categories, Settings, Auth/Setup, Product list, Product form.
3. P2-07 and P2-08 can run alongside, before the big files are split.
4. P2-09 to P2-15 follow, touching each screen as it migrates.
5. P2-16 comes last, written from the finished screens.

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
- [ ] The ADR is merged before the first screen migrates.

---

## P2-02 Type-safe navigation with one source of truth

**Fixes:** U-05
**Files:** `ui/navigation/*`, `MainActivity.kt`, `gradle/libs.versions.toml` (kotlinx-serialization plugin and json)

**Change**
- Replace `sealed class Screen(val route: String)` with `@Serializable` destination objects or classes.
- Build two nested graphs, `AuthGraph` (sign-in, setup, shop picker) and `MainGraph` (products, categories, settings, staff).
- The decision is made once: auth state chooses the graph. Remove the `LaunchedEffect`-driven navigation from the Auth and Setup screens; they report results through effects, and the NavHost reacts.
- `ShopMotion.depth` takes destination types instead of strings.

**Done when**
- [ ] `grep -rn '"products"\|"settings"\|route ==' app/src/main` returns nothing.
- [ ] Signing in, signing out, Demo Mode and the shop picker all still land on the right screen. Cover this with a navigation test using `TestNavHostController`.

---

## P2-03 One ViewModel per destination

**Fixes:** A-07
**Files:** `ui/viewmodel/*` → split; `MainActivity.kt`

**Split**

| Today | Becomes |
|---|---|
| `ProductViewModel` | `ProductListViewModel`, `ProductFormViewModel`, `CategoriesViewModel` |
| `SettingsViewModel` | `SettingsViewModel`, `StaffViewModel` |
| `AuthViewModel` | `AuthViewModel` (sign-in), `ShopSetupViewModel` (create/select shop), plus an app-level `SessionViewModel` for the splash/graph decision and logout |

Each is obtained with `hiltViewModel()` inside its route. Remove the `by viewModels()` fields from `MainActivity`, except `SessionViewModel`.

**Done when**
- [ ] No ViewModel is passed through more than one composable layer.
- [ ] detekt `ViewModelForwarding` passes without baseline entries.

---

## P2-04 Route/Screen split for every screen

**Fixes:** U-04, A-08, A-09, U-03 (dialog inputs)
**Files:** each screen in `ui/screens/`

**Per screen, tick all of these:**
- [ ] `XRoute` collects one `state` and the `effects`, and calls `XScreen(state, onAction)`.
- [ ] `XScreen` has no ViewModel, `Context` or `Flow` parameters, and has `@Preview` functions.
- [ ] `XUiState` is `@Immutable` and holds every value the screen reads.
- [ ] The `XAction` sealed interface covers every user interaction.
- [ ] The ViewModel has no public function parameters of function type, and no `Context`/`File` parameters. Export returns a `ShareFile(uri)` effect, and the route builds the share intent.
- [ ] One-time messages go through `Channel(Channel.BUFFERED).receiveAsFlow()` and carry `UserMessage`.
- [ ] Dialog text inputs use `rememberSaveable`.
- [ ] There is a ViewModel unit test covering every Action.
- [ ] The Roborazzi tests render `XScreen` with fixed states.

Screens: `StaffManagementScreen`, `CategoryScreen`, `SettingsScreen`, `AuthScreen`, `ShopSetupScreen`, `ProductListScreen`.

**Done when**
- [ ] The Konsist test "view model functions take no callbacks" has an empty `knownViolations` list.

---

## P2-05 Slim `MainActivity` to theme, splash and NavHost

**Fixes:** U-04
**Files:** `MainActivity.kt` and new route files

**Change**
- Move the inline Categories, Settings and Staff `Scaffold`/`TopAppBar` blocks into their routes, using a shared `ShopTopBar` (P2-08).
- Move `ShopSnackbarHost` to `ui/screens/components/`.
- Move the NavHost to `ui/navigation/ShopNavHost.kt`.

**Done when**
- [ ] `MainActivity.kt` is under 120 lines and contains no business calls (`viewModel.someAction(`).

---

## P2-06 Product form: `ProductDraft`, validator, saved state

**Fixes:** A-11, U-03
**Files:** `AddEditProductDialog.kt`, `ProductFormViewModel`, new `ProductDraft.kt` and `ProductFormValidator.kt`

**Change**
- `data class ProductDraft(code, name, categoryId, buyingPriceText, sellingPriceText, quantityText, unit, lowStockThresholdText)` lives in the ViewModel's `SavedStateHandle`.
- `ProductFormValidator.validate(draft, existingCodes, currentQuantity): ValidationResult` is pure Kotlin. It holds every rule now split between the dialog's `onClick` and `ProductViewModel.saveProduct`: required name, non-negative prices, limits, the quantity rule for oversold stock, code uniqueness and auto-numbering.
- Field errors are `Map<Field, UiText>` in the UiState.
- The dialog becomes a stateless `ProductFormScreen(state, onAction)`.

**Done when**
- [ ] The validator has a table-driven unit test covering each rule and the boundary values.
- [ ] Rotating with a half-filled form keeps every field.
- [ ] The dialog file has no validation logic.

---

## P2-07 Complete the design tokens

**Fixes:** U-06, U-15 (deprecated window colors)
**Files:** `ui/theme/*`, every screen and component

**Change**
- `Type.kt`: define the full `Typography` scale and replace all 150 `fontSize =` uses with `MaterialTheme.typography.*`. If a size has no fitting role, add a named style; do not use a raw `sp`.
- `Shape.kt`: map `extraSmall…extraLarge` to the existing `ShopShapes` values and replace the inline `RoundedCornerShape(...)` uses.
- `Theme.kt`: set every color role in both schemes, including `outlineVariant`, `inverseSurface`, `inverseOnSurface`, `surfaceContainerLowest…Highest`, `surfaceDim`/`surfaceBright` and `scrim`. Remove the `window.statusBarColor`/`navigationBarColor` writes.
- Spacing: add `ShopSpacing` (4/8/12/16/24/32 dp) and use it for padding.
- Add detekt or Konsist rules:
  - no `fontSize =` outside `ui.theme`
  - no `RoundedCornerShape(` outside `ui.theme` and `components`

**Done when**
- [ ] `grep -rn "fontSize =" app/src/main/java | grep -v ui/theme` returns nothing.
- [ ] `grep -rn "RoundedCornerShape(" app/src/main/java | grep -v "ui/theme\|components/"` returns nothing.
- [ ] The goldens are re-recorded once, reviewed side by side, and any intended visual change is noted in the PR.

---

## P2-08 Add the missing shared components

**Fixes:** U-07, U-08
**Files:** `ui/screens/components/` (moving to `:core:designsystem` in Phase 4)

**Components**
- **`ShopCard` / `ShopSectionCard(title, icon, content)`:** replaces about 15 hand-built cards.
- **`IconBadge(icon, tint)`:** the icon-in-tinted-box header.
- **`ShopErrorBanner(message: UiText)`:** with a live region (see P2-14).
- **`ShopFilterChip`:** one style for the category chips, the category picker, currency chips and unit chips.
- **`ShopTopBar(title, navigationIcon, actions)`:** includes the divider.
- **`ShopDialog`:** gets `title`, `confirmButton` and `dismissButton` slots, so the three category dialogs stop building their own button rows.
- **Text fields:** replace the raw `OutlinedTextField` in `CategoryScreen`, `CurrencySelector` and `QuantityUnitRow` with `ShopTextField`, extending it with a `trailingIcon` and keyboard options if needed.
- **Empty states:** replace the hand-built ones in `CurrencySelector` and `CategoryPickerBottomSheet` with `ShopEmptyState`.

Each new component gets a Roborazzi test in `CanonicalComponentsScreenshotTest` (light, dark, bn), an entry in `docs/architecture/design-system.md`, and an AGENTS.md row.

**Done when**
- [ ] The Konsist "text fields go through ShopTextField" test has no exceptions.

---

## P2-09 Split the oversized files

**Fixes:** U-09

**Splits**

| File | Becomes |
|---|---|
| `SettingsScreen.kt` | `SettingsScreen.kt` (layout), `settings/ShopSection.kt`, `SyncSection.kt`, `DataSection.kt`, `LanguageSection.kt`, `AccountSection.kt`, `LanguagePickerDialog.kt`, `DeleteAccountDialog.kt` |
| `CategoryScreen.kt` | `CategoryScreen.kt`, `CategoryCard.kt`, `AddCategoryDialog.kt`, `RenameCategoryDialog.kt`, `DeleteCategoryDialog.kt`; grouping and totals move to `CategoriesViewModel` or `CatalogRules` |
| `AddEditProductDialog.kt` | `ProductFormScreen.kt`, `ProfitPreview.kt` (validation already moved in P2-06) |
| `CurrencySelector.kt` | `CurrencyChips.kt`, `CurrencyPickerDialog.kt`; the currency table goes to `data/model/Currencies.kt`, or is replaced by `java.util.Currency` plus a curated list of codes |

**Done when**
- [ ] No file in `ui/` is over 400 lines (detekt `LargeClass`/file length).

---

## P2-10 Fix localization of text, money, numbers and dates

**Fixes:** U-10, U-17, U-18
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
- U-17: declare `androidx.appcompat.app.AppLocalesMetadataHolderService` with `autoStoreLocales=true` in the manifest, so the language choice survives a restart on API 24–32. Check it on an API 24–32 emulator: pick Bengali, kill the app, reopen.
- U-18: `parseToMinorUnits` must not treat a thousands separator as the decimal point. Parse with the app locale's separators, or reject ambiguous input with a validation message. Add `FormatUtilsTest` cases for `1,500`, `1.500,50` (es) and `1,500.50`.

**Done when**
- [ ] Screenshots in `bn` and `es` show no English fragments in the product card, the product form, settings or categories.
- [ ] `FormatUtilsTest` covers en, bn and es outputs.

---

## P2-11 Lists: keys and `animateItem` everywhere

**Fixes:** U-11

**Change**
- Add `key = { it.id }` and `Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)` in `CurrencySelector`, `CategoryPickerBottomSheet` and `ShopSetupScreen`.
- Header and spacer items in `CategoryScreen` get `contentType`.
- Draw the products inside an expanded category as lazy items, not with `forEach`.

**Done when**
- [ ] The Konsist "lazy list items animate" test has no exceptions.

---

## P2-12 Touch targets and fixed heights

**Fixes:** U-12

**Change**
- The currency picker close button uses the default `IconButton` size (48dp).
- Replace `.height(48.dp)` on text fields with `.heightIn(min = 48.dp)`.
- Add a Roborazzi test at font scale 2.0 for the product form and the settings screen.

**Done when**
- [ ] No `IconButton` has `Modifier.size(` below 40dp (Konsist text rule).
- [ ] Nothing clips in the font-scale goldens.

---

## P2-13 Compose stability and work out of composition

**Fixes:** U-13

**Change**
- Add `org.jetbrains.kotlinx:kotlinx-collections-immutable`. UiState collections become `ImmutableList`/`ImmutableMap`.
- Add `compose_compiler_config.conf` (stability configuration) marking `com.shopkeeper.data.model.*` as stable.
- The ViewModel computes `categoryCounts`, the suggested code and the category grouping. Screens do not collect `unfilteredProducts`.
- Make the language selection observable (state from the ViewModel, or `AppCompatDelegate` locales held in state).
- Generate Compose compiler reports once (`-P composeCompilerReports`) and fix the unstable classes that remain on hot paths (the product list and the product card).

**Done when**
- [ ] The Compose compiler report shows `ProductCard` and the `ProductListScreen` lambdas as skippable.
- [ ] The Baseline Profile is re-recorded (`./gradlew :app:generateBaselineProfile`) and the startup benchmark is no worse than before. Record both numbers in the PR.

---

## P2-14 Accessibility fixes

**Fixes:** U-14

- [ ] `ShopTextField` and `QuantityUnitRow` pass the label through the field's `label` slot, or link it with `semantics { contentDescription }`, so TalkBack reads the label with the field.
- [ ] The settings checkbox row uses `Modifier.toggleable(role = Role.Checkbox)` with `onCheckedChange = null` on the `Checkbox`.
- [ ] Language rows, category sheet rows and the category header use `selectable`/`clickable(role = …)` with a selected state.
- [ ] The expand arrow's description changes with its state ("Expand"/"Collapse" strings).
- [ ] The `ProductCard` Edit/Delete descriptions include the product name (`edit_product_named`, `delete_product_named`).
- [ ] The `ShopConfirmationDialog` icon has `contentDescription = null`, because the title already describes it.
- [ ] The decorative camera icon in `SpecCodeInputRow` has `contentDescription = null`.
- [ ] `ShopErrorBanner` and the sync indicator use `liveRegion = LiveRegionMode.Polite`.
- [ ] A Compose UI test checks the semantics of `ProductCard` and `ShopTextField`.

---

## P2-15 Adaptive navigation and layout

**Fixes:** U-15

**Change**
- Use `currentWindowAdaptiveInfo().windowSizeClass` from `material3-adaptive`, and remove `material3-window-size-class` if it is unused.
- Replace `AdaptiveNavigationShell` with `NavigationSuiteScaffold`: a bottom bar on compact screens and a rail on medium and expanded ones.
- Constrain the Auth and Setup cards with `widthIn(max = 480.dp)`.
- Make the Staff screen a single `LazyColumn`, and give the Setup shop list a flexible height.
- Remove the three `screenWidthDp >= 600` checks.

**Done when**
- [ ] The goldens cover compact, medium (foldable) and expanded (tablet) for the product list, categories and settings.
- [ ] `grep -rn screenWidthDp app/src/main` returns nothing.

---

## P2-16 Write the `add-a-screen` playbook and skill

**Fixes:** D-15
**Files:** `docs/playbooks/add-a-screen.md`, `.claude/skills/add-screen/SKILL.md`

**Content:** destination type → graph entry → `ShopMotion.depth` → UiState/Action/Effect → ViewModel + test → `XScreen` + previews → Route → strings in 3 locales → Roborazzi tests → Compose interaction test → AGENTS.md entry if the screen adds a component. Use the Staff screen as the worked example.

**Done when**
- [ ] A new session following only the skill can add a trivial "About" screen that passes `qualityGate` without further guidance. Try it, then delete the screen.

---

## P2-17 Remove dead code and noise

**Fixes:** U-16, A-17

- [ ] Remove the unreachable empty-state branch in `CurrencySelector`.
- [ ] Remove unused imports (Spotless/ktlint does most of this).
- [ ] Remove the `@OptIn(ExperimentalFoundationApi::class)` annotations on expressions where the API is now stable.
- [ ] Remove `appcompat` if nothing needs it after the locale work. Check per-app language support first.
- [ ] `util/CrashLogger` (A-17): either call it where errors are caught (repositories, `SyncWorker`) or delete it. Decide in P3-03, where typed errors are introduced.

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
- [ ] Each screen has an interaction test file, and the tests run in `testProdDebugUnitTest`.
