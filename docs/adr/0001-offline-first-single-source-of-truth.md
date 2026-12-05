# ADR-0001: Offline-First Single Source of Truth via Room and WorkManager

## Status
**Accepted** (2026-11-01)

## Context
Retail shops frequently experience intermittent or zero internet connectivity. Shop owners and cashiers must be able to search products, look up Buying and Selling Prices, and update inventory without waiting for the network or seeing offline errors.

## Decision
1. **Local Single Source of Truth (SSOT)**:
   - The local Room SQLite database (`AppDatabase`) is the **only** data source queried or observed by the presentation layer.
   - The UI never calls Cloud Firestore directly.
2. **Immediate Local Persistence**:
   - Any write (add, edit, delete, restock) is committed immediately to Room with `isPendingSync = true`. How pending rows are uploaded and merged is described in [ADR-0006](0006-product-sync-transactions-with-stock-deltas.md) and [data-and-sync.md](../architecture/data-and-sync.md).
3. **Guaranteed Background Synchronization**:
   - Android Jetpack `WorkManager` (`SyncWorker`) handles synchronization when connectivity is available, applying exponential backoff and network constraints.

## Consequences
- **Positive**: The UI never waits for the network; the app works fully offline.
- **Negative**: Requires conflict resolution and tracking `isPendingSync` flags locally.

## Enforced by
`ArchitectureInvariantsTest`: `inventory viewmodels must observe Room SSOT via Repositories and never reference Firestore directly` and `only the repository talks to Cloud Firestore`.
