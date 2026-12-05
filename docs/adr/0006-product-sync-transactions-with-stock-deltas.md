# ADR-0006: Product sync through transactions, with stock pushed as changes

## Status
Accepted (2026-12-01, implemented in #58). Supersedes [ADR-0003](0003-firestore-batch-chunking-400-ops.md).

## Context
Several phones of one shop edit the same products while offline. Products used to be uploaded as whole documents in write batches (ADR-0003), so the last upload won. If two phones each sold one unit from a stock of 10, the cloud ended at 9, not 8. Edits made while an upload was in flight could also be marked as synced and never uploaded.

## Decision
- **Stock as a change.** Each product row keeps the stock last confirmed by the cloud (`serverQuantity`) and this phone's unconfirmed change (`quantityDelta`). The visible stock is `serverQuantity + quantityDelta`.
- **Transactions.** Pending products are pushed in Firestore **transactions** of at most 200 products (`ProductRepository.PUSH_CHUNK_SIZE`), through `FirestoreService.commitProductChanges`. Each transaction:
  1. reads the cloud stock of every product in the chunk;
  2. writes `cloud stock + quantityDelta` when the row has a known base, or the absolute quantity when it does not (`FirestoreService.resolvePushedQuantity`);
  3. deletes the documents of deleted products.
- **Conditional confirmation.** After a commit, each row is confirmed only if it was not edited meanwhile (`ProductDao.confirmDeltaPush` / `confirmAbsolutePush` compare `updatedAt`). Only the uploaded part of the change is removed.
- **Rebase on download.** Downloaded snapshots move the base of rows with pending edits (`ProductDao.rebaseStock`) instead of overwriting them.
- **Negative stock.** Stock may go below zero (oversold) after merging. `firestore.rules` allows down to −1,000,000.

## Consequences
- Stock changes from different phones add up, and no edit is lost to an upload race.
- Transactions cost one read per product pushed. A chunk is capped at 200 products to stay well under Firestore's 500-write limit per transaction.
- The merge model is spread across `ProductEntity`, `ProductDao`, `ProductRepository` and `FirestoreService`. Changing any part of it needs a new ADR.
- Other fields (name, prices, category) are still last-write-wins.

## Enforced by
`StockMergeTest`, `ProductRepositorySyncRaceTest`, `AppDatabaseMigrationTest` (the 5→6 migration), and the `quantity` range in `firestore-tests/rules.test.mjs`.
