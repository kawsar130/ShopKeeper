# Playbook: add a field to products

Use this when a product gets a new piece of data that is stored on the phone, synced through Firestore and shown in the UI. Examples: a barcode, a supplier name, a reorder quantity. Work through the steps in order and tick them in your PR description.

The example below adds `supplierName: String`, empty by default.

**Before you start:**
- Read [data-and-sync.md](../architecture/data-and-sync.md) and [firestore-schema.md](../architecture/firestore-schema.md).
- A new **optional** product field follows this playbook with no ADR.
- Changing or removing an existing field, changing what a field means, or touching stock or money needs an ADR first (AGENTS.md §6).

## 1. Domain model

- [ ] `data/model/Product.kt`: add the field with a default, e.g. `val supplierName: String = ""`. Money fields are `Long` minor units named `…Minor`.

## 2. Room

- [ ] `data/local/ProductEntity.kt`:
  - add the column with a SQL default: `@ColumnInfo(defaultValue = "''") val supplierName: String = ""`;
  - map it in `toDomain()` and in `fromDomain(...)` (`fromRemote` goes through `fromDomain`).
- [ ] Add a migration and bump the version: follow [add-a-room-migration.md](add-a-room-migration.md). For one new column the migration is `ALTER TABLE products ADD COLUMN supplierName TEXT NOT NULL DEFAULT ''`.
- [ ] `data/local/ProductDao.kt`: usually nothing to change, because writes copy the whole entity. Check any query that lists columns by hand.

## 3. Firestore

- [ ] **Write:** `data/remote/FirestoreService.kt` → `Product.toFirestoreMap()` gets `"supplierName" to supplierName.trim()`.
- [ ] **Read, in both places**, with a default for documents that don't have the field yet, e.g. `doc.getString("supplierName") ?: ""`:
  - `getProducts` (full refresh);
  - `observeProducts` (realtime).

  The parsing is duplicated (finding A-18), and missing one makes the field disappear after a refresh or after a live update.
- [ ] `firestore.rules` → `isValidProductData`:
  - add `'supplierName'` to the `hasOnly([...])` list;
  - add an optional check such as `(!('supplierName' in data) || (data.supplierName is string && data.supplierName.size() <= 100))`;
  - update the data-model comment at the top of the file.
- [ ] `firestore-tests/rules.test.mjs`: add cases where the owner and staff can write the field, a wrong type or over-long value is rejected, and a document without the field is still accepted (older app versions).
- [ ] `FirestoreRulesSchemaTest` needs no change when the field is always written; it then fails on its own if the rules don't allow the key. Run it to confirm.
- [ ] **Compatibility.** Older app versions write the whole document without the new field (`tx.set` replaces it), so an edit from an old phone erases the value. Decide whether that is acceptable, and note it in `firestore-schema.md`.

## 4. ViewModel and UI

- [ ] `ui/viewmodel/ProductDraft.kt`: add the field as the user types it (text for numbers), its default, a `KEY_…` in `saveTo`/`restoreFrom`, and the pre-filled value in `of(product)`.
- [ ] `ui/viewmodel/ProductFormValidator.kt`: check it if it has rules (an error per `ProductField`; add a `ProductField` entry if the field can be wrong), and pass it into the `Product(...)` it builds; add the cases to the table in `ProductFormValidatorTest`.
- [ ] `ui/viewmodel/ProductFormViewModel.kt`: a `ProductFormAction` for changing it, handled in `onAction` with `edit(...)`.
- [ ] `ui/screens/ProductFormScreen.kt` → `ProductFields`: add the input, using `ShopTextField` or another shared component, never a raw text field; show its `fieldErrors` entry. Update `ProductFormScreenPreviews.kt`.
- [ ] `ui/screens/components/ProductCard.kt`, only if the card shows the field.
- [ ] `data/export/CsvExporter.kt`, only if the field belongs in the CSV: add the header and value. Keep headers ASCII. Update `CsvExporterTest`.

## 5. Text

- [ ] Add label, hint and error strings to `values/strings.xml`, `values-bn/strings.xml` and `values-es/strings.xml`: [add-a-string.md](add-a-string.md).

## 6. Tests

- [ ] Room migration case in `AppDatabaseMigrationTest` (part of step 2).
- [ ] Mapping: a test that the field survives `fromDomain` → `toDomain`, and `toFirestoreMap()` → parse. For example, extend `StockMergeTest` or add a small test next to it.
- [ ] ViewModel (`ProductFormViewModelTest`): editing the field, saving with it set and with it empty, and a recreated ViewModel keeping it.
- [ ] Screenshots: re-record the product form (`ProductFormScreenScreenshotTest`) and card goldens that changed: [record-screenshots.md](record-screenshots.md).

## 7. Docs

- [ ] `docs/architecture/data-and-sync.md`: the product row table.
- [ ] `docs/architecture/firestore-schema.md`: the product document table, plus the compatibility note.
- [ ] `CHANGELOG.md` under `[Unreleased]`.

## 8. Check

```bash
./gradlew qualityGate
cd firestore-tests && npm ci && npm test
```

Deploy the rules only after the PR is merged: `npx -y firebase-tools@latest deploy --only firestore:rules`. Rules that allow the new key can go out before the app; an app that writes the key before the rules allow it gets every product write rejected.
