# Roadmap

What has shipped, what is being worked on, and what is planned. Keep one line per item and link to its spec, ADR or task. Update this file in the same PR that changes an item's status.

Last updated: 2026-12-23.

## Releases

| Version | Status |
| :--- | :--- |
| 1.0.0 | Released 2026-11-08 ([GitHub release](https://github.com/kawsar130/ShopKeeper/releases/tag/v1.0.0)). Very likely signed with the debug key; see [release.md](docs/architecture/release.md#signing). |
| 1.1.0 | Never released; its changes are part of 1.2.0. |
| 1.2.0 | Prepared on `main`, not released yet. Blocked until the release signing secrets are added ([release.md](docs/architecture/release.md#signing)). Changes: `CHANGELOG.md` under `[1.2.0]`. |

## Shipped (on `main`)

- Offline-first product list: Room is the source of truth, and changes sync through Cloud Firestore ([data and sync](docs/architecture/data-and-sync.md)).
- Stock changes from different phones add up instead of overwriting each other ([ADR-0006](docs/adr/0006-product-sync-transactions-with-stock-deltas.md)).
- Money stored as `Long` minor units end to end ([ADR-0002](docs/adr/0002-monetary-precision-minor-units-long.md)).
- Google sign-in (Credential Manager + Firebase Auth); shop creation, and selection when a user belongs to several shops.
- Staff access by email. The owner adds and removes staff from Settings.
- Per-shop data on the phone. Unsynced changes survive logout.
- Products with spec code, unit, low-stock threshold, Buying Price and Selling Price, with profit, margin and markup shown.
- Categories: create, rename, and delete with reassignment; stock value per category.
- CSV export that opens cleanly in mobile spreadsheet apps.
- Demo Mode with sample products, local only.
- English, Bengali and Spanish; light and dark themes; phone, foldable and tablet layouts with a navigation rail.
- Account deletion, with re-authentication first.
- Baseline Profile and a startup benchmark.
- Quality gate: unit tests, screenshot tests in three languages, lint, R8 release build, and Firestore rules tests on the emulator, all in CI.

## In progress

- **Codebase modernization.** Phased checklists in [docs/modernization/](docs/modernization/README.md):
  - Phase 0: correct docs and hygiene, almost done.
  - Phase 1: guardrails.
  - Phase 2: one screen contract.
  - Phase 3: data layer.
  - Phase 4: modules.

  New features should wait until at least Phase 2 is done, so they are built on the screen contract instead of the old pattern.

## Next (ideas, each needs a spec)

These come from the archived V2 plans ([commercial roadmap](docs/archive/V2_COMMERCIAL_ROADMAP_SPEC.md), [evolution spec](docs/archive/V2_EVOLUTION_SPEC.md)). None has started. Each needs a spec in `docs/specs/` (template: modernization task P5-01) before work begins, and its data model must be planned against the real schema (Room v6 today), not the archived numbering. The order below is a suggestion.

1. **Stock movement log.** A record of every stock change (who, when, why). Sales, reports and audits all depend on it, so it comes first.
2. **CSV import.** Bulk create and update products from a spreadsheet; the counterpart of the existing export.
3. **Barcode scanning.** CameraX + ML Kit to fill the product code and to search. The form already shows a "coming soon" scan button.
4. **Sale and cart checkout.** Sell several items at once, decreasing stock atomically.
5. **Daily register and revenue reports.**
6. **Staff roles and owner PIN.** Hide Buying Price and profit from cashiers.
7. **Receipts.** Shareable digital receipts, then Bluetooth thermal printing.
8. **Customer credit ledger ("khata")** with payment reminders.
9. **Tablet point-of-sale layout.** Two panes, building on the adaptive layouts that already shipped.
10. **On-device inventory assistant.** Natural-language questions answered from local data.
11. **Launcher shortcuts.** For example "Add product" and "Search".

Data model changes these will need, such as categories as an entity (modernization task P3-08), are planned in the modernization phases.
