# Target architecture

This file describes the end state the phase checklists build toward. Each section names the phase that delivers it. Until that phase is done, the code in `main` is the truth. When a phase lands, move the matching section into `docs/architecture/` as current documentation and record the decision in an ADR.

## 1. Principles

1. **Docs state facts the code can back up.** Every rule in AGENTS.md names the check that enforces it. A rule without a check is labelled a convention.
2. **One way to do each thing.** One screen pattern, one sync path, one error type, one gate command. Agents copy what they see, so the code base must show only the right pattern.
3. **Boundaries the compiler enforces.** Module dependencies (Phase 4) block, at build time, the imports that review would otherwise have to catch.
4. **Small vertical slices.** Each feature change touches one feature module plus, when needed, a `core` module. Each change lands as a small PR with its own tests and screenshots.

## 2. Documentation layout (Phase 0)

```
AGENTS.md                  entry point for every agent and human (≤150 lines)
CLAUDE.md                  "@AGENTS.md" import + Claude Code specifics only
.cursorrules               one-line pointer to AGENTS.md
.github/copilot-instructions.md  one-line pointer to AGENTS.md
README.md                  what the app is, screenshots, how to build; links to AGENTS.md
CONTRIBUTING.md            human workflow (branching, PRs, commit style); links to AGENTS.md
ROADMAP.md                 real status only; one line per item, link to spec/ADR
CHANGELOG.md               unchanged (Keep a Changelog)
docs/
  architecture/
    overview.md            layers, modules, data flow (true diagrams only)
    data-and-sync.md       Room SSOT, pending flags, stock deltas, push/pull, logout, demo mode
    firestore-schema.md    collections and fields, matching firestore.rules
    design-system.md       tokens, Shop* components, motion, when to add a component
    testing.md             test types, where they live, fakes, Roborazzi record/verify
    i18n.md                locales, parity test, plurals, formatting money/dates/numbers
    release.md             versioning, signing, tags, release workflow
    glossary.md            minor units, Buying/Selling Price, spec code, Demo Mode, collaborator, shopId scoping
  playbooks/               step-by-step, checklist form, one task each
    add-a-product-field.md
    add-a-string.md
    add-a-screen.md        (Phase 2)
    add-a-room-migration.md
    record-screenshots.md
    make-a-release.md
  adr/                     decisions; superseded ADRs stay, marked superseded
  specs/                   one file per feature before implementation (template in _template.md)
  modernization/           this plan (delete or archive when Phase 5 is done)
  archive/                 historical sprint docs, old specs, old reports (read-only)
```

Writing rules for every doc:
- No emoji, no LaTeX, no performance numbers that no benchmark backs up.
- Name symbols, not line numbers.
- Do not copy version numbers out of `gradle/libs.versions.toml`; link to it.
- Each fact lives in one file, and other files link to it.

## 3. AGENTS.md outline (Phase 0)

```
# ShopKeeper: agent guide
1. What this app is (3 lines) and the trust order: code > tests > this file > other docs
2. Repository map (modules/packages, one line each)
3. Rules. Each rule has: the rule (one sentence), why (one sentence), enforced by (test/lint/detekt name or "review only")
   - Money in Long minor units
   - Strings in resources; ViewModels emit UiText (StringResource only)
   - Colors/shapes/typography from the theme only
   - Shop* components for dialogs, empty states, search, text fields
   - Room is the only source the UI observes; only the data layer talks to Firebase
   - Touch targets ≥48dp (40dp for dense icon rows)
   - Terminology: Buying Price / Selling Price
   - Motion from ShopMotion; lazy items animateItem
4. The screen pattern (link to docs/architecture/overview.md#screen-contract)
5. Commands: ./gradlew qualityGate (everything CI runs), plus targeted commands
6. Playbooks index
7. Definition of done for any change
8. Things not to touch without an ADR (sync merge model, money types, Firestore rules, schema)
```

## 4. Screen contract (Phase 2)

Decided in [ADR-0007](../adr/0007-screen-contract.md), which also lists the rule tests for each part.

Every navigation destination follows this shape:

```kotlin
// feature/inventory/ProductListRoute.kt
@Serializable data object ProductListDestination

@Composable
fun ProductListRoute(
    onOpenProduct: (ProductId) -> Unit,            // navigation goes up as lambdas
    viewModel: ProductListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect -> /* snackbar, share sheet, navigation */ }
    ProductListScreen(state = state, onAction = viewModel::onAction)
}

// Stateless, previewable, screenshot-tested
@Composable
fun ProductListScreen(
    state: ProductListUiState,
    onAction: (ProductListAction) -> Unit,
    modifier: Modifier = Modifier,
)

@Immutable
data class ProductListUiState(
    val isLoading: Boolean = true,
    val products: ImmutableList<ProductRowUi> = persistentListOf(),
    val query: String = "",
    val categories: ImmutableList<CategoryChipUi> = persistentListOf(),
    val syncStatus: SyncStatusUi = SyncStatusUi.Idle,
)

sealed interface ProductListAction {
    data class QueryChanged(val query: String) : ProductListAction
    data class CategorySelected(val id: CategoryId?) : ProductListAction
    data class DeleteConfirmed(val id: ProductId) : ProductListAction
}

sealed interface ProductListEffect {
    data class ShowMessage(val message: UserMessage) : ProductListEffect
}

@HiltViewModel
class ProductListViewModel @Inject constructor(...) : ViewModel() {
    val state: StateFlow<ProductListUiState>
    val effects: Flow<ProductListEffect>          // Channel(Channel.BUFFERED).receiveAsFlow()
    fun onAction(action: ProductListAction)
}
```

Rules:
- One `UiState` per screen, annotated `@Immutable`, with collections typed `ImmutableList`.
- ViewModels receive no `Context`, no callbacks and no `File`. Results come back as effects.
- `UserMessage(text: UiText, kind: Success | Error | Info)` is the only snackbar payload. Severity is typed, never guessed from the text.
- ViewModels are scoped to their destination with `hiltViewModel()`. A ViewModel shared between destinations needs an ADR.
- Form state lives in the ViewModel (with `SavedStateHandle`) or in `rememberSaveable`. Validation lives in a pure-Kotlin validator with unit tests.
- Routes are `@Serializable` types. Auth gating is a nested graph, so only one place decides where the user lands.
- Tests per screen: a ViewModel test with fakes (Turbine), Roborazzi screenshots of `XScreen` (light, dark, bn, es; plus tablet where the layout differs), and Compose interaction tests for the main actions.

## 5. Data layer (Phase 3)

```
                    ┌─────────────────────────────┐
UI / ViewModels ──▶ │ repositories (interfaces)   │ ── Flow<…> from Room only
                    │  ProductRepository          │
                    │  CategoryRepository         │
                    │  ShopRepository             │
                    │  StaffRepository            │
                    │  AuthRepository             │
                    │  SessionRepository          │
                    └──────────┬──────────────────┘
                               │ requestSync()
                    ┌──────────▼──────────────────┐
                    │ SyncEngine                  │ push (transactions, stock deltas),
                    │  status: StateFlow<SyncState>│ pull (snapshot diff), listeners,
                    └──────────┬──────────────────┘ one status reducer
              ┌────────────────┼──────────────────┐
        Room (DAOs)    Firestore data sources    WorkManager (SyncWorker → SyncEngine.sync())
```

- **Repositories** write to Room, mark rows pending and call `syncEngine.requestSync()`. They never call Firestore directly for products.
- **SyncEngine** is the only class that pushes or pulls products:
  - `requestSync()` runs an immediate attempt when online and always enqueues unique `SyncWorker` work as the durable fallback.
  - A single pure function `deriveSyncState(online, pending, lastError, inProgress)` replaces the ten copied status blocks.
- **Scopes and dispatchers are injected:** `@ApplicationScope CoroutineScope`, `@Dispatcher(IO)`, `@Dispatcher(Default)`, plus an injectable `Clock`. No class creates its own scope or calls `getInstance()`.
- **Errors are typed:** `sealed interface AppError` (`Offline`, `NotOwner`, `DemoMode`, `CodeTaken(code)`, `NotFound`, `Remote(cause)` …). `SyncState` carries no text. The UI maps both to `UiText`.
- **Categories:** a `categories` table (Room v7) and a `shops/{shopId}/categories/{categoryId}` collection, protected by rules and covered by rules tests. Products reference categories by id. `All` becomes a UI-only filter value, and `General` a seeded category with a fixed id.
- **Remote apply:** Firestore `documentChanges` are applied as upserts and deletes in one Room transaction, instead of clear-and-reinsert.
- **Naming:** Kotlin uses `buyingPriceMinor`/`sellingPriceMinor`. `@ColumnInfo` and the Firestore field names stay the same, so no data migration is needed.

## 6. Module layout (Phase 4)

```
:app                    Application, MainActivity, top-level NavHost, DI graph root
:core:model             pure Kotlin: Product, Category, Money/minor units, ids, AppError
:core:common            dispatchers, ApplicationScope, Clock, Result helpers
:core:database          Room DB, entities, DAOs, migrations, schemas
:core:datastore         session/preferences
:core:network           Firestore + Auth data sources, DTOs, mappers
:core:data              repositories (interfaces + impl), SyncEngine, SyncWorker
:core:designsystem      theme tokens, ShopMotion, Shop* components
:core:ui                UiText, UserMessage, formatters, shared UI helpers
:core:testing           fakes for every repository, MainDispatcherRule, test data builders
:feature:auth           sign-in, shop setup/selection
:feature:inventory      product list, product form
:feature:categories     category management, category picker
:feature:settings       settings, export, account deletion
:feature:staff          staff management
:baselineprofile        unchanged
build-logic/            convention plugins: shopkeeper.android.application / .library / .feature / .compose / .hilt / .jvm.library / .testing
```

Allowed dependencies:
- `:feature:*` may depend on `:core:data`, `:core:model`, `:core:designsystem`, `:core:ui`, `:core:common`, and on `:core:testing` for tests only.
- `:feature:*` must never depend on another feature, `:core:database`, `:core:network` or `:core:datastore`.
- `:core:data` may depend on database, network, datastore, model and common.
- `:core:model` depends on nothing Android.

Each module gets a short `AGENTS.md`: its purpose, its public API, its local rules, and how to test it.

## 7. Guardrails (Phase 1, tightened in later phases)

| Rule | Check |
|---|---|
| Formatting | ktlint via Spotless (`spotlessCheck`) |
| Kotlin smells, complexity, Compose rules | detekt + `io.nlopez.compose.rules` |
| Android issues, hardcoded text, unused resources | Android Lint, `warningsAsErrors = true`, baseline for legacy issues only |
| Layering, naming, forbidden imports | Konsist tests in `ArchitectureRulesTest` (replaces the grep test) |
| Module boundaries | Gradle module graph (Phase 4) + Konsist assertion of allowed deps |
| Money | Konsist: no `Double`/`Float` property/param named `*price*`, `*minor*`, `*value*`, `*amount*` in model/data |
| Locale parity | existing parity test (kept) |
| Visual regressions | Roborazzi verify |
| Firestore rules | emulator tests |
| Coverage floor | Kover on `:core:data`, `:core:model`, feature ViewModels |
| One command | `./gradlew qualityGate` runs all of the above |

## 8. Agent tooling (Phases 0–2)

```
.claude/
  settings.json      allow: ./gradlew test/lint/qualityGate/record/verify tasks, git read commands
                     hooks: PostToolUse(Edit|Write on *.kt) → fast ktlint format of the edited file
  agents/
    android-reviewer.md      checks a diff against AGENTS.md rules and the screen contract
    test-writer.md           writes ViewModel/repository tests using :core:testing fakes
    migration-reviewer.md    reviews Room migrations, schema JSON, Firestore rules + tests together
  skills/
    add-product-field/       wraps docs/playbooks/add-a-product-field.md
    add-screen/              wraps docs/playbooks/add-a-screen.md
    room-migration/          wraps docs/playbooks/add-a-room-migration.md
    record-screenshots/      wraps docs/playbooks/record-screenshots.md
    release/                 wraps docs/playbooks/make-a-release.md (run only when asked)
```

Skills and agents stay thin. They point at the playbooks so the steps live in one place.
