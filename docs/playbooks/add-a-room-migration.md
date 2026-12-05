# Playbook: change the Room schema

Use this for any change to an `@Entity`: a new column, table or index, a changed type, or a renamed column. Room refuses to open a database whose schema changed without a migration, so skipping a step crashes the app on update.

## Steps

1. **Change the entity.** In `data/local/` (today only `ProductEntity`):
   - Give every new column a SQL default with `@ColumnInfo(defaultValue = …)`. It must match the `DEFAULT` in your migration, or Room's validation fails.
   - Never store money as `REAL`: `Long` minor units only (AGENTS.md rule 1).
2. **Bump the version.** `data/local/AppDatabase.kt` → `@Database(version = N + 1)`.
3. **Write the migration** in the `companion object` of `AppDatabase`:
   ```kotlin
   val MIGRATION_6_7 = object : Migration(6, 7) {
       override fun migrate(db: SupportSQLiteDatabase) {
           db.execSQL("ALTER TABLE products ADD COLUMN supplierName TEXT NOT NULL DEFAULT ''")
       }
   }
   ```
   - **Adding a column:** use `ALTER TABLE … ADD COLUMN … DEFAULT …`.
   - **Type changes, renames, dropping columns, or changing a primary key or unique index:** create a new table, copy the rows over, drop the old table, rename the new one, and recreate the indices. `MIGRATION_2_3` is the worked example.
   - **Data that depends on session state** (which lives in DataStore and can't be read from a migration): fix it on start in the repository. `MIGRATION_4_5` plus `ProductDao.claimUnownedProducts` is the example.
   - Write a KDoc on the migration saying why the change was made.
4. **Register the migration.** Add it to `.addMigrations(...)` in `AppDatabase.getInstance`. A migration that isn't registered never runs; Room then crashes on update.
5. **Export the schema.** Build once, e.g. `./gradlew :app:kspProdDebugKotlin` or any compile. KSP writes `app/schemas/com.shopkeeper.data.local.AppDatabase/N+1.json`, set by `room.schemaLocation`. Commit the file and never edit it by hand. Previous versions' JSON files stay.
6. **Test the migration** in `app/src/sharedTest/java/com/shopkeeper/data/local/AppDatabaseMigrationTest.kt`:
   - [ ] Add an `N → N+1` test:
     1. `helper.createDatabase(dbName, N)`;
     2. insert representative rows with raw SQL, including a pending row and a tombstone;
     3. `runMigrationsAndValidate(dbName, N + 1, true, MIGRATION_N_N+1)`;
     4. query and assert the values, including the defaults.
   - [ ] Extend the longest chain test to end at `N + 1`, adding the new migration to its list, so a full upgrade from an old version is still covered.
7. **Update the code that reads the rows** (DAO queries, `toDomain()`, `fromDomain(...)`) and its tests.
8. **Update the docs:** the product row table in `docs/architecture/data-and-sync.md`, and the version mentioned in `docs/architecture/overview.md`.
9. **Check:** `./gradlew qualityGate`. The migration test runs in it under Robolectric. If you can, also run it on a device or emulator: `./gradlew :app:connectedProdDebugAndroidTest --tests '*AppDatabaseMigrationTest*'`.

## Don'ts

- **No destructive fallback:** never add `fallbackToDestructiveMigration()`. It deletes users' unsynced changes.
- **Don't edit a released migration.** Phones that already ran it won't run it again; add a new one instead.
- **No `Double`/`Float` for money**, not even temporarily inside a migration.
