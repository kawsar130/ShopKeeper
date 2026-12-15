# Data and sync

This page explains how products are stored on the phone, how they reach Cloud Firestore, and how changes from several phones merge. It describes the code on `main`. Read it before changing `ProductRepository`, `ProductDao`, `ProductEntity`, `FirestoreService` or `SyncWorker`. Changing the merge model needs an ADR (see [ADR-0006](../adr/0006-product-sync-transactions-with-stock-deltas.md)).

## Rules that do not change

1. **Room is the source of truth for the UI.** Screens and ViewModels observe Room (through `ProductRepository`) and DataStore (through `UserSessionRepository`). They never read Firestore.
2. **Every write goes to Room first** and is marked pending. Uploading happens afterwards, so the app behaves the same online and offline.
3. **Money is `Long` minor units** everywhere: `purchasePriceMinor` (Buying Price) and `salesPriceMinor` (Selling Price). See [ADR-0002](../adr/0002-monetary-precision-minor-units-long.md).
4. **Every product row belongs to one shop** (`ProductEntity.shopId`). Every read and bulk write in `ProductDao` filters by `shopId`, so one shop's rows never appear in, or get pushed to, another shop.

## The product row (`ProductEntity`, table `products`)

| Column | Meaning |
| :--- | :--- |
| `id` | Globally unique product id (`PROD_<millis>_<6 chars>`), also the Firestore document id. |
| `shopId` | The shop the row belongs to. Rows from before schema v5 had none; on start, `ProductRepository` gives them to the signed-in shop (`claimUnownedProducts`). |
| `code`, `name`, `category`, `unit`, `lowStockThreshold` | Product fields. `category` is free text, `General` by default. |
| `purchasePriceMinor`, `salesPriceMinor` | Buying Price and Selling Price in minor units. |
| `quantity` | The stock the user sees. |
| `serverQuantity` | Stock last confirmed by the cloud, or `null` when unknown (new product, or an unsynced row from before v6). |
| `quantityDelta` | Stock change made on this phone that the cloud has not confirmed. When `serverQuantity` is known, `quantity = serverQuantity + quantityDelta`. |
| `isPendingSync` | The row has changes not yet uploaded. |
| `isDeleted`, `isDeletedLocally`, `deletedAt` | Tombstone: the user deleted the product and the deletion is not uploaded yet. The code is rewritten to `__del__<id>__<code>` so it is free for reuse. |
| `updatedAt` | Milliseconds, as a string. Also used to tell whether a row was edited while an upload was in flight. |

Session data lives in DataStore (`UserSessionRepository`): user email, name and uid; shop id, name and currency symbol; whether the user is the owner; the last sync time; and custom categories. Custom categories are stored only on this phone (finding A-12).

## Writing

| Action | `ProductRepository` | Room effect |
| :--- | :--- | :--- |
| Add | `addProduct` | Insert, pending. Fails with `ProductCodeTakenException` if an active product in the shop has the same code. |
| Edit | `updateProduct` → `ProductDao.saveLocalEdit` | Update, pending. A stock change becomes `quantityDelta`, added to the existing delta, when `serverQuantity` is known. |
| Delete | `deleteProduct` → `markDeletedLocally` | Tombstone, pending. In a local-only shop the row is deleted outright. |
| Rename or delete a category | `reassignCategory` | Every active product of that category (matched ignoring ASCII case and surrounding spaces) is moved, marked pending. |
| Repair "All" (automatic) | `repairReservedCategory` | Products filed under "All", the list's filter for every category, move to "General" the same way. Runs at start for the saved shop and after every download is applied; a demo shop is repaired but never uploaded. See [ADR-0008](../adr/0008-repair-products-filed-under-all.md). |

After each write the repository starts an upload right away on its own coroutine scope, and also calls `SyncScheduler.scheduleSync()`. That enqueues a unique `SyncWorker` (network required, `ExistingWorkPolicy.REPLACE`) as the fallback that survives the app being closed. Two upload paths for one write is finding A-04; P3-04 merges them into one `SyncEngine`.

## Uploading (`pushPendingChanges`)

1. **Skip if there's nothing to do.** If the shop is local-only (`DEMO*` or empty), or the device is offline, it skips the upload and updates `syncStatus`.
2. **One upload at a time.** It takes `syncMutex`, under a 20-second timeout.
3. **Collect.** It reads the shop's pending deletions and pending edits.
4. **Check the sign-in.** It checks that Firebase Auth has a signed-in user; the rules require one.
5. **Send in chunks of 200** (`PUSH_CHUNK_SIZE`). Each chunk is one Firestore **transaction**, `FirestoreService.commitProductChanges`:
   - It reads the cloud's current stock for every product in the chunk.
   - It writes each product. When the row's `serverQuantity` is known, the written stock is `cloud stock + quantityDelta`, so stock changes made on different phones add up instead of overwriting each other. Otherwise the absolute `quantity` is written. `FirestoreService.resolvePushedQuantity` does this calculation.
   - It hard-deletes the documents of tombstoned products.
   - It returns the stock it wrote for each product.
6. **Confirm each product locally, conditionally:**
   - **Deleted products:** `deleteTombstone` removes the row, but only if it is still deleted.
   - **Products sent as a delta:** `confirmDeltaPush` sets the confirmed stock and subtracts only the uploaded part of the delta. The row stops being pending only if `updatedAt` is unchanged; an edit made during the upload stays pending.
   - **Products sent as an absolute quantity:** `confirmAbsolutePush` records the cloud stock, and any edit made meanwhile becomes a delta on top of it.
7. **Stop on failure.** A failed chunk stops the upload. Chunks already committed stay confirmed, and the rest stay pending.

`SyncWorker.doWork()` calls `pushPendingChanges` and returns `Result.retry()` when it fails, so WorkManager retries with backoff.

## Downloading

- **Realtime.** `startRealtimeSync(shopId)` attaches two listeners, one on the shop's products and one on the shop document. It does nothing if the shop is local-only, the device is offline, or listeners for that shop already exist.
  - Product snapshots that still contain unconfirmed local writes are ignored. Other snapshots are parsed on a background thread, then go through a conflated channel, so only the newest waits. Each is applied under `syncMutex` by `applyRemoteSnapshot`.
  - Shop document changes update the shop name and currency in DataStore.
- **Full refresh.** `syncFromRemote()` refreshes the shop name and currency, pushes pending changes first, then downloads every product and applies it the same way. If the push fails and changes remain pending, it stops before downloading.
- **Applying cloud products** (`ProductDao.syncRemoteProducts`, one transaction):
  - Rows with pending edits keep their edits. If their stock base is known, it moves to the cloud's stock (`rebaseStock`).
  - Rows with a pending deletion are not brought back.
  - Every other synced row of the shop is deleted and the cloud's list inserted. This rewrites the whole list on each snapshot (finding A-13).
  - Then, still under `syncMutex`, products filed under "All" move to "General" (`repairReservedCategory`). If any moved, they are pushed once the lock is released ([ADR-0008](../adr/0008-repair-products-filed-under-all.md)).

## When sync happens

- **App start:** `SessionViewModel` calls `startRealtimeSync` for the saved shop. `ProductRepository` also moves the saved shop's products filed under "All" to "General" and, if any moved in a cloud shop, pushes them.
- **A shop just chosen, created or opened in Demo Mode:** `SessionViewModel` seeds the demo products (demo shops only) and runs `syncFromRemote`, which pushes anything left from an earlier session, downloads the products and starts realtime sync.
- **Connectivity change:** `ProductRepository` watches `NetworkMonitor.isOnline`. When the device comes online with a shop selected, it waits 1.5 s, pushes pending changes and starts realtime sync. When it goes offline, it shows the Offline status.
- **After every local write:** the immediate push plus the `SyncWorker` fallback.
- **Manual sync** from Settings (`SettingsAction.SyncClicked`): pushes, then `syncFromRemote`.

## Sync status (`SyncStatus`, app-wide)

| State | Meaning |
| :--- | :--- |
| `Idle` | Nothing to report: no shop, a local-only shop, or after logout. |
| `Syncing` | A push or full refresh is running. Every path makes sure the state never stays on `Syncing`. |
| `Success(message)` | Nothing pending and the last operation worked. |
| `PendingSync(count)` | Online with `count` changes not uploaded yet. |
| `Offline(count)` | Offline, with `count` changes waiting. |
| `Error(message)` | The realtime listener failed while online, or a full refresh failed with nothing pending. |

The `message` strings are English and come from the data layer (finding A-06; P3-03 replaces them with typed states).

## Logout and account deletion

- **Logout** (`prepareForLogout`):
  - It stops the listeners.
  - If changes are pending and the device is online, it tries one upload, with a 10-second timeout.
  - It then deletes the shop's synced rows. Unsynced rows stay on the phone, scoped to their shop, and upload the next time anyone signs in to that shop on this phone.
  - A local-only shop is cleared completely.
- **Account deletion** (`SettingsAction.DeleteAccountConfirmed`) runs in this order:
  1. Re-authentication with Google. The account picker needs the Activity, so the ViewModel asks for it through `reauthentication` (a `PendingRequest`); `SettingsRoute` shows the picker with `GoogleSignInLauncher` and answers with `SettingsAction.AccountPicked`, and `AccountReauthenticator` checks the token with Firebase. Demo shops skip this step.
  2. Cloud data: the owner deletes the shop and its products; a staff member removes themselves from `collaborators`.
  3. Deletion of the Firebase Auth user.
  4. `clearLocalData()` and clearing the session.

  Each step reports its own failure, and the next step only runs once the earlier ones have succeeded.

## Tests that guard this

| Test | Covers |
| :--- | :--- |
| `StockMergeTest` | Stock changes from several phones adding up, delta and absolute pushes. |
| `ProductRepositorySyncRaceTest` | Edits made while an upload is in flight stay pending. |
| `ProductRepositoryShopIsolationTest` | Shop scoping, and rows kept across logout. |
| `ReservedCategoryRepairTest` | Products filed under "All" move to "General" on the phone and in the cloud ([ADR-0008](../adr/0008-repair-products-filed-under-all.md)). |
| `RealtimeSyncStartTest` | Listeners attach once per shop. |
| `ShopCurrencyTest` | Currency changes are cloud-first and owner-only. |
| `AccountDeletionTest` | Order and failure handling of account deletion. |
| `AppDatabaseMigrationTest` (in `src/sharedTest`) | Migrations 1→6 on real SQLite. |
| `FakeCloud` (test helper) | An in-memory stand-in for one shop's Firestore products, using the same `resolvePushedQuantity`. |
