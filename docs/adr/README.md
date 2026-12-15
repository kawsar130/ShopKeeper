# Architecture Decision Records

Each ADR records one decision: the context, what was decided, the consequences, and what enforces it. Read the relevant ADRs before changing storage, money, sync, the Firestore model, the UI architecture or the release process.

| ADR | Title | Status |
| :--- | :--- | :--- |
| [0001](0001-offline-first-single-source-of-truth.md) | Offline-first, with Room as the single source of truth | Accepted (2026-11-01) |
| [0002](0002-monetary-precision-minor-units-long.md) | Money as `Long` minor units | Accepted (2026-11-01) |
| [0003](0003-firestore-batch-chunking-400-ops.md) | Firestore batch writes in chunks of at most 400 | Superseded by 0006 (2026-12-01) |
| [0004](0004-jetpack-compose-mvi-stateflow-presentation.md) | Jetpack Compose with `StateFlow` state | Accepted, partially implemented (2026-11-01); completed by 0007 |
| [0005](0005-trunk-based-branching-automated-ci-quality-gate.md) | Trunk-based branching, pre-push hook and CI quality gate | Accepted (2026-11-07) |
| [0006](0006-product-sync-transactions-with-stock-deltas.md) | Product sync through transactions, with stock pushed as changes | Accepted (2026-12-01) |
| [0007](0007-screen-contract.md) | One contract for every screen | Accepted (2026-12-07), screens migrate in Phase 2 |
| [0008](0008-repair-products-filed-under-all.md) | Move products filed under "All" to "General" through the normal write path | Accepted (2026-12-15) |

## Writing a new ADR

1. Copy [`_template.md`](_template.md) to `NNNN-short-title.md`, using the next free number.
2. Fill in every section, including **Enforced by**. Write "review only" if nothing checks it automatically.
3. Add a row to the table above.
4. Merge the ADR before, or together with, the code that implements it.

To reverse a decision, write a new ADR. Then set the old one's status to "Superseded by ADR-NNNN" and leave its text as it was. Code that contradicts an accepted ADR needs a superseding ADR first.
