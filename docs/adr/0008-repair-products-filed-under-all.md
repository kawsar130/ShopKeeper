# ADR-0008: Move products filed under "All" to "General" through the normal write path

## Status
Accepted (2026-12-15).

## Context
"All" is the product list's filter for every category (`CatalogRules.ALL_CATEGORIES`). It was never meant to be stored, but two paths could store it:

- v1.0.0 had a free-text category field with no check against "All".
- Until #141 the category picker offered "Create new: All".

Products saved that way, in any letter case and possibly with spaces around the name, still show under the "All" filter. They have no filter chip of their own and no card on the Categories screen (`CatalogRules.filterChips` and `managedCategories` hide the name), so the owner cannot find them by category, rename the category or move them. #141 stopped new ones; this ADR is about the ones that already exist, on phones and in Firestore.

Constraints:

- The fix must reach Firestore and every phone of the shop, not only the phone that runs it.
- It must not fight the sync and stock-merge model ([ADR-0006](0006-product-sync-transactions-with-stock-deltas.md)): Room first, marked pending, pushed in transactions, confirmed only if not edited meanwhile.
- Demo shops (empty id, or an id starting with `DEMO`) never sync and must stay that way.
- Staff phones may still run v1.0.0 for a while, and can still file new products under "All".
- A category rename already does exactly this kind of write: `ProductRepository.reassignCategory` → `ProductDao.reassignCategory` moves every active product of a category (matched with `TRIM(...) COLLATE NOCASE`), sets `isPendingSync = 1` and a new `updatedAt`, then pushes.

## Decision
- **One repair, through the rename path.** `ProductRepository` gets a private `repairReservedCategory(shopId)`. It calls the existing `ProductDao.reassignCategory(shopId, "All", "General", now)`: every active product of that shop whose category is "All", ignoring ASCII case and surrounding spaces, moves to "General" and becomes pending. No new DAO query, no schema change, no Firestore model or `firestore.rules` change.
- **When it runs.** It is idempotent (an `UPDATE` that matches nothing once the data is clean), so it runs every time products can arrive, not once behind a flag:
  1. at app start, for the saved shop, next to `claimUnownedProducts`;
  2. right after each cloud download is applied to Room, inside the same `syncMutex` block: `applyRemoteSnapshot` (realtime) and the download step of `syncFromRemote`.
- **How it syncs.** When it moves at least one product in a cloud shop, it calls `SyncScheduler.scheduleSync()` and runs the usual push, as `reassignCategory` does. The push runs after `syncMutex` is released (it takes the lock itself) and after the download has updated the last sync time, in the coroutine that applied the download: the repository's own for app start and realtime snapshots, so the next snapshot waits for it; the caller's for `syncFromRemote`, so a manual refresh waits for it. Stock is untouched: rows from the cloud have a known `serverQuantity`, so they push a change of 0 and keep any unsynced local change.
- **Demo shops.** The repair runs in Room (the user still gets the products back under "General"), but it never starts a push or schedules the worker. An empty shop id does nothing.
- **No message.** The products move silently. The CHANGELOG entry says so.

### Rejected
- **A Room migration that rewrites the column.** It runs once per phone when the database opens, before the app knows the shop, and only sees rows already on that phone. It misses products downloaded later (a new install, a phone that was signed out when it upgraded, products saved by a v1.0.0 phone). If it leaves the rows synced, the next cloud snapshot writes "All" back over them; if it marks them pending, it repeats the repository's write path inside a migration and costs a schema version, an exported schema and a migration test for a data fix.
- **A one-time repair behind a DataStore flag.** Same gap: products that arrive after the flag is set are never moved.
- **Showing "All" as "General" on read only.** The bad value stays in Firestore and every reader (CSV export, the Categories screen, future code) has to know about it.
- **A server-side script over Firestore.** The project has no server code or admin tooling, and the phones would still need the same repair for unsynced rows.

## Consequences
- Every phone on this version repairs what it sees, so the shop's data heals without the owner doing anything, and stays healed when a v1.0.0 phone files another product under "All".
- When several phones are online, each may push the same move once. That is harmless: category is last-write-wins and all of them write "General"; stock goes up as a change of 0.
- A v1.0.0 phone that edits one of these products offline can push "All" back; the next updated phone moves it again. This settles because each round needs a user edit on the old phone.
- An edit made on the same product while the push is in flight stays pending, through the same `updatedAt` check as a rename.
- The repaired products get a new `updatedAt`.
- In `syncFromRemote` the repair's push counts against the refresh's 25-second timeout. On a slow network the refresh can then report a failure although the download was stored; the move stays pending and the next push, or `SyncWorker`, uploads it.
- Each applied snapshot runs one extra `UPDATE` over the shop's rows. `TRIM` prevents the `category` index from being used, so it is a scan; snapshots already rewrite the whole list (finding A-13), so the cost is small next to them.
- Only spaces around the name are matched (SQLite `TRIM`), not tabs or line breaks. A category saved as "All" with a tab around it would stay hidden; we accept that.
- Custom categories in DataStore are not touched; `CatalogRules` already hides one named "All".
- This adds a write triggered by the download path to the merge model. Changing or removing it needs a new ADR.

## Enforced by
`ReservedCategoryRepairTest`, using `FakeCloud`: "All" rows (several cases and spacing) on the phone at start, and arriving in a realtime snapshot or a full download, end as "General" both in Room and in the fake cloud, with stock unchanged (and, for the repair at start, a pending stock change still merged); other categories ("Allergy", "Small") and deleted rows are untouched; an offline phone keeps the move pending; a demo shop is repaired in Room and never pushed. The existing `StockMergeTest` and `ProductRepositorySyncRaceTest` keep the merge model itself.
