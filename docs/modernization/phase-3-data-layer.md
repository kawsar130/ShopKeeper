# Phase 3: Data layer

**Goal:** small, single-purpose repositories behind interfaces; one sync engine; injected scopes and dispatchers; typed errors; and a real category model. New data features (stock log, sales, customers) then have an obvious home.

**Size:** about 1 week. **Depends on:** Phase 2, because ViewModels then talk to repositories through narrow APIs. **Ends with:** A-02 to A-06, A-10, A-12 to A-16, X-01 (data part) and X-02 closed.

> **Risk:** this phase touches sync, which is where data loss can happen. Keep every existing sync test green at each step: `StockMergeTest`, `ProductRepositorySyncRaceTest`, `ProductRepositoryShopIsolationTest`, `RealtimeSyncStartTest`, `AccountDeletionTest`. Move code first, change behaviour second, and never combine the two in one PR.

## Checklist

- [ ] P3-01 Write ADR-0008: the data layer split and the sync engine
- [ ] P3-02 Inject scopes, dispatchers and the clock
- [ ] P3-03 Typed errors and a text-free sync state
- [ ] P3-04 Extract `SyncEngine` as the only sync path
- [ ] P3-05 Split `ProductRepository` behind interfaces, with fakes
- [ ] P3-06 Remove the hand-written DB singleton and the duplicate ID generation
- [ ] P3-07 Apply remote changes as a diff; count pending rows with SQL
- [ ] P3-08 Model categories (Room v7, Firestore, rules)
- [ ] P3-09 Rename prices to Buying/Selling in Kotlin
- [ ] P3-10 (Optional) Store `updatedAt` as a Long
- [ ] P3-11 (Optional) Make shop deletion atomic
- [ ] P3-12 Tests for `SyncEngine`, `AuthRepository` and `SyncWorker`

Order: P3-01 → P3-02 → P3-03 → P3-05 (pure moves) → P3-04 → P3-06 → P3-07 → P3-12 → P3-08 → P3-09 → P3-10 and P3-11 (optional).

---

## P3-01 Write ADR-0008: the data layer split and the sync engine

**Files:** `docs/adr/0008-data-layer-and-sync-engine.md`, update `docs/architecture/data-and-sync.md` when the work is done.

**Decision to record**
- The repository list and the responsibilities of each.
- `SyncEngine` owns push, pull, listeners and status.
- WorkManager is the durable retry path. An immediate attempt is made when online.
- Typed `AppError`.
- Categories become an entity.

**Done when**
- [ ] The ADR is merged before P3-04 starts.

---

## P3-02 Inject scopes, dispatchers and the clock

**Fixes:** A-03
**Files:** new `di/CoroutinesModule.kt` (`@ApplicationScope`, `@Dispatcher(ShopDispatchers.IO/Default)`), `util/Clock.kt`; `ProductRepository`, `FirestoreService`, ViewModels

**Already in place:** `di/CoroutinesModule.kt` with `@Dispatcher(ShopDispatchers.Default/IO)` (added with the Categories screen in Phase 2, which needed a test dispatcher). `CategoriesViewModel` uses it.

**Change**
- Provide an app-wide `CoroutineScope(SupervisorJob() + Dispatchers.Default)` qualified `@ApplicationScope`.
- Replace `CoroutineScope(...)` in `ProductRepository` with the injected scope, and every `Dispatchers.IO`/`Default` reference in data and ViewModel code with injected dispatchers.
- Then the Room repository tests cancel and join the repository's scope before closing the database, which replaces `awaitStartupCheck()` (#110) and also covers the startup claim of pre-v5 rows and the offline tail of a push an edit started; `ProductListViewModelTest` passes its test dispatcher instead of cancelling `viewModelScope`. Until then those two windows stay open (found while fixing #109's CI).
- Remove the default `FirebaseAuth.getInstance()` from the `ProductRepository` constructor.
- Replace `System.currentTimeMillis()` in data code with `clock.now()`.
- Move the three `init` collectors in `ProductRepository` into an explicit `start()` method, called once from `ShopApplication` (or an `AppInitializer`).

**Done when**
- [ ] `grep -rn "Dispatchers\.\|CoroutineScope(\|getInstance()" app/src/main/java/com/shopkeeper/data app/src/main/java/com/shopkeeper/ui/viewmodel` returns only DI modules.
- [ ] Tests use `StandardTestDispatcher` without `Dispatchers.setMain` hacks wherever possible.

---

## P3-03 Typed errors and a text-free sync state

**Fixes:** A-06, A-17 (moved here from P2-17)
**Files:** `data/model/SyncStatus.kt` → `SyncState`, `data/repository/ShopErrors.kt` → `AppError`, `UserSessionRepository` defaults, ViewModels, `SyncStatusIndicator`

**Change**
- `sealed interface AppError` with `Offline`, `NotShopOwner`, `DemoMode`, `ProductCodeTaken(code)`, `NothingToExport`, `NoShopSelected`, `ShopNotFound`, `Remote(cause: Throwable)`, `Unknown(cause)`.
- Repositories return `Result<T>`, or a small `Outcome<T, AppError>`, carrying only these errors.
- `SyncState` has `Idle`, `Syncing`, `UpToDate(at: Instant)`, `Pending(count)`, `Offline(pending)` and `Failed(error: AppError, pending)`. It carries no text.
- A single `AppError.toUiText()` and `SyncState.toUiText()` in `ui/util`.
- Session defaults: empty values in data; the UI shows `R.string.default_shop_name` when the name is blank.
- The ViewModels stop putting `error.message` into user-facing text.

- `util/CrashLogger` (A-17): call it where `AppError.Remote`/`Unknown` are caught (repositories, `SyncWorker`), or delete it.

**Done when**
- [ ] `grep -rn 'Exception("' app/src/main/java/com/shopkeeper/data` returns nothing.
- [ ] `SyncStatus.Success("` no longer exists.
- [ ] The Konsist rule "data layer has no string literals passed to UI types" passes. It checks for string literals passed to `SyncState` or `AppError` constructors.

---

## P3-04 Extract `SyncEngine` as the only sync path

**Fixes:** A-02 (sync part), A-04, A-05
**Files:** new `data/sync/SyncEngine.kt`; `ProductRepository`, `SyncWorker`, `WorkManagerSyncScheduler`

**Change**
- Move `pushPendingChanges`, `commitInChunks`, `applyRemoteSnapshot`, `syncFromRemote`, the realtime listener attach/detach, the snapshot channel, `syncMutex` and the network collector into `SyncEngine`. This is a **pure move** in its own PR.
- **Second PR:**
  - `requestSync()`: when online and not demo, launch one push on the app scope, deduplicated with a `Mutex` and a conflated trigger, and always call `syncScheduler.scheduleSync()`. Repositories call only `requestSync()`.
  - Replace the ten status blocks with `private fun deriveState(online, pending, inProgress, lastError): SyncState`, plus a unit test over the combinations.
  - `SyncWorker.doWork()` calls `syncEngine.sync()` and maps its outcome to `Result.success/retry`.
  - Demo-mode checks live in one place (`SyncEngine.isLocalOnly(shopId)`).

**Done when**
- [ ] `ProductRepository` contains no Firestore calls for products.
- [ ] All existing sync tests pass unchanged, apart from constructor wiring.
- [ ] `deriveState` has an exhaustive test.

---

## P3-05 Split `ProductRepository` behind interfaces, with fakes

**Fixes:** A-02, A-10, A-20, X-02
**Files:** `data/repository/*`, `di/RepositoryModule.kt`, new `app/src/test/.../fakes/` (moves to `:core:testing` in Phase 4)

**Split**

| Interface | Takes from | Notes |
|---|---|---|
| `ProductRepository` | product CRUD, `isCodeTaken`, category reassign, counts, `allProducts`, `pendingCount` | Room only + `syncEngine.requestSync()` |
| `ShopRepository` | `findUserShops`, `createShop`, `updateShopCurrency`, `deleteShopInCloud`, shop metadata | uses `FirestoreService` and `SessionRepository` |
| `StaffRepository` | `getStaffList`, `addStaffMember`, `removeStaffMember`, `leaveShop` | |
| `AuthRepository` | Firebase sign-in with a Google ID token, current user, sign-out, re-authentication, account deletion | removes `FirebaseAuth` from every ViewModel |
| `SessionRepository` | renamed `UserSessionRepository`; session only (custom categories move out in P3-08) | |
| `InventoryExporter` | `exportInventoryToCsv` + `CsvExporter` | returns a `Uri` through a `FileProvider`, not a `File`. *A concrete class exists since the Settings migration (`data/export/InventoryExporter.kt`); P3-01 puts it behind an interface with a fake.* |
| `DemoDataSeeder` | `seedDemoProductsIfEmpty` | |

- Each interface gets an `Offline…`/`Default…` implementation, bound with `@Binds`.
- Each interface gets a `Fake…` in the test sources, with in-memory state and controllable failures.
- ViewModel tests use only fakes.
- Use `@Binds` for every interface. Remove the hand-written `@Provides` constructors in `RepositoryModule`.
- One product-code key (A-20): `ProductRepository` compares codes by a normalized key (trimmed and without a leading `#`; decide whether letter case matters and write it in `docs/architecture/data-and-sync.md`), for local saves and for codes from the cloud. Existing duplicates are reported, not merged.

**Done when**
- [ ] No class in `data/repository` is over 250 lines.
- [ ] No ViewModel imports `FirebaseAuth`, `FirestoreService` or a `*Dao`.
- [ ] Every ViewModel test builds with fakes only.
- [ ] Saving `#103` when `103` exists (and the reverse) fails with the code-taken error; a test covers both.

---

## P3-06 Remove the hand-written DB singleton and the duplicate ID generation

**Fixes:** A-14 (part)
**Files:** `AppDatabase.kt`, `DatabaseModule.kt`, `ProductEntity.kt`, `ProductRepository`

**Change**
- Build Room in `DatabaseModule`. Delete `AppDatabase.getInstance` and `INSTANCE`, but keep the migrations as `val`s in an `AppMigrations` object, because the tests use them.
- Add one `ProductIdGenerator` (injected) and remove the ID generation from `ProductEntity.fromDomain`.

**Done when**
- [ ] `grep -rn "getInstance\|PROD_\"" app/src/main` returns only the generator.

---

## P3-07 Apply remote changes as a diff; count pending rows with SQL

**Fixes:** A-13, A-18
**Files:** `FirestoreService.observeProducts`, `SyncEngine`, `ProductDao`

**Change**
- **Listener:** pass `documentChanges` (added, modified, removed) instead of the full list. On the first snapshot, or after the listener restarts, fall back to the full apply.
- **DAO:** add `applyRemoteChanges(shopId, upserts, removedIds)` in one `@Transaction`. It keeps the existing rules for pending rows (rebase stock, skip local deletes) and deletes only the removed ids that have no local pending change.
- **Pending count:** replace it with a `SELECT COUNT(*)` query (the `observePendingCount` SQL as a suspend function).
- **Parsing:** keep one `DocumentSnapshot.toProduct()` mapper (A-18), used by both the full refresh and the listener, with a unit test.
- Add a test with 5,000 products: one remote change rewrites one row, verified through the DAO's change counts or an `InvalidationTracker` observer.

**Done when**
- [ ] `StockMergeTest` and the race tests pass.
- [ ] The new diff test passes.
- [ ] `getPendingCount` no longer loads entities.

---

## P3-08 Model categories (Room v7, Firestore, rules)

**Fixes:** A-12, A-19
**Needs:** ADR-0009 "Categories as an entity", `docs/specs/categories.md`
**Files:** new `CategoryEntity`, `CategoryDao`, `MIGRATION_6_7`, schema `7.json`, migration test; `FirestoreService` categories data source; `firestore.rules` + `rules.test.mjs` + `FirestoreRulesSchemaTest`; `CategoryRepository`; `CatalogRules`; Categories UI

**Change**
- **Table:** `categories(id TEXT PK, shopId, name, nameKey COLLATE NOCASE, isDefault, isPendingSync, isDeleted, updatedAt)` with a unique index `(shopId, nameKey)`.
- **Migration:**
  - Create the table.
  - Insert the distinct product categories per shop.
  - Insert `General` with the fixed id `general` per shop.
  - Products keep the `category` name column for now and add a nullable `categoryId` column, filled by the migration.
  - DataStore custom categories are imported once on first start after the upgrade, then the key is removed.
- **Firestore:** `shops/{shopId}/categories/{categoryId}`. Owner and collaborators can read and write it, with name length and type checks. Product docs gain `categoryId`, and keep writing `category` (the name) for older app versions.
- **Repository:** rename and delete happen in one Room transaction (reassign products, tombstone the category), then sync.
- **`CatalogRules`:** `All` becomes a UI filter value (`CategoryFilter.All`), never stored. `General` is identified by its id, not its name.
- **One matching rule (A-19):** products, the Categories screen, the product list's filter and reassigning all match categories by `categoryId`. The migration normalizes names (Unicode trim and case folding in Kotlin, not SQL `TRIM`/`NOCASE`) when it fills `nameKey` and `categoryId`.

**Done when**
- [ ] The migration test passes, covering 6→7 with mixed-case duplicate names and DataStore categories.
- [ ] The rules tests cover create, rename and delete for owner, staff and an outsider.
- [ ] Two devices (or two test repositories over `FakeCloud`) see an empty category created on the other.
- [ ] `grep -rn '"General"\|"All"' app/src/main/java` returns only constants in one file.

---

## P3-09 Rename prices to Buying/Selling in Kotlin

**Fixes:** A-15
**Files:** `Product`, `ProductEntity`, DAOs, mappers, ViewModels, UI, tests, `strings.xml` keys (optional)

**Change**
- Rename `purchasePriceMinor` → `buyingPriceMinor` and `salesPriceMinor` → `sellingPriceMinor` with IDE refactoring.
- Keep the Room column names with `@ColumnInfo(name = "purchasePriceMinor")`, so no migration is needed. Keep the Firestore field names in the mapper, so other app versions are unaffected.
- Update the glossary to remove the "code names differ" note.

**Done when**
- [ ] `grep -rni "purchasePrice\|salesPrice" app/src/main/java` matches only `@ColumnInfo` names and Firestore field constants.
- [ ] The schema JSON is unchanged (`git diff app/schemas` is empty).

---

## P3-10 (Optional) Store `updatedAt` as a Long

**Fixes:** A-14 (part)

**Change.** `updatedAt` is compared as a string in `confirmDeltaPush`/`confirmAbsolutePush`. Change it to `Long` only together with a Room migration and a Firestore mapper that reads both types. Skip it if the cost isn't worth it, and record that decision in the ADR.

---

## P3-11 (Optional) Make shop deletion atomic

**Fixes:** A-16

**Options**
- (a) A Cloud Function `deleteShop` that deletes recursively on the server. Most robust; needs Functions deployed.
- (b) Keep it on the client, but write a `deleting: true` flag on the shop first. The rules then block new writes, and the app resumes a half-done deletion on the next start.

Pick one in an ADR. Until then, document the current behaviour in `firestore-schema.md`.

---

## P3-12 Tests for `SyncEngine`, `AuthRepository` and `SyncWorker`

**Fixes:** X-01 (data)

- [ ] `SyncEngineTest`: request while offline queues the work and reports Offline; request while online pushes; concurrent requests collapse into one push; a failed push leaves rows pending and returns Failed; demo shops never push.
- [ ] `AuthRepositoryTest`: with a fake Firebase wrapper, cover sign-in success, sign-in failure mapped to `AppError`, and the re-authentication needed before deletion.
- [ ] `SyncWorkerTest`: uses `TestListenableWorkerBuilder` and maps outcomes to `success`/`retry`.
- [ ] The Kover floor is raised to the new measured value.
