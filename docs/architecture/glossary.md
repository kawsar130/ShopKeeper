# Glossary

Terms used in the code, the docs and the UI. When a term appears in code, its name is given too.

| Term | Meaning | In code |
| :--- | :--- | :--- |
| **Buying Price** | What the shop pays for one unit. Always use this name in UI text and docs, never "Purchase Price". | `purchasePriceMinor` (renamed to `buyingPriceMinor` in task P3-09) |
| **Selling Price** | What the customer pays for one unit. Never "Sales Price". | `salesPriceMinor` (renamed to `sellingPriceMinor` in task P3-09) |
| **Minor units** | Money as a whole number of the currency's smallest unit (cents, poisha): 1/100 of the main unit. `12.50` is stored as `1250`. Always `Long`. | `…Minor` fields, `MinorUnits` |
| **Legacy price fields** | The old major-unit prices (`12.5`), still written to Firestore next to the minor-unit fields so app 1.0.0 can read them. Never used for arithmetic. | `purchasePrice`, `salesPrice` in Firestore; `MinorUnits.toLegacyMajor` / `fromLegacyMajor` |
| **Profit, margin, markup** | Profit = Selling − Buying (minor units). Margin = profit ÷ Selling Price, as a %. Markup = profit ÷ Buying Price, as a %. | `Product.profitMinor`, `profitMarginPercentage`, `markupPercentage` |
| **Shop** | One business. Owns a product list, a currency and a staff list. Stored in Firestore as `shops/{shopId}`. | `ShopInfo`, `shopId` |
| **Owner** | The user who created the shop. The only one who can change shop settings, manage staff or delete the shop. | `ownerUid`, `ownerEmail`, `isOwner` |
| **Staff (collaborator)** | A user the owner added by email. Can read and edit products, and can remove themselves. | `collaborators` (Firestore), `StaffMember` |
| **Shop scoping** | Every product row on the phone stores its shop, and every query filters by it, so shops never mix on a shared phone. | `ProductEntity.shopId` |
| **Demo Mode** | A local-only shop with sample products, for trying the app without signing in. Any shop id that is empty or starts with `DEMO` never syncs. | `DEMO_SHOP_LOCAL`, `isDemoShopId` |
| **Product code** | The shop's own code for a product, unique among the shop's active products. Generated as `#1001`, `#1002`, … when left empty. | `Product.code`, `CatalogRules.nextProductNumber` |
| **Spec code** | The product code field in the form, labelled for model, size or spec codes (e.g. `400MFD`). Hidden until the user opens it. | `SpecCodeInputRow` |
| **Unit** | What stock is counted in: `pcs`, `kg`, … | `Product.unit` |
| **Low-stock threshold** | When stock is between 1 and this number, the product shows a low-stock warning. 0 turns the warning off. | `lowStockThreshold`, `Product.isLowStock` |
| **Oversold** | Negative stock, which can happen when sales from several phones are merged. Allowed down to −1,000,000. | `quantity < 0` |
| **Category** | A free-text label on a product. `General` is the default and can be neither renamed nor deleted. `All` is a filter value on the product list, not a category. Custom categories with no products are stored only on the phone (finding A-12). | `Product.category`, `CatalogRules`, `customCategoriesFlow` |
| **Pending (sync)** | A product row with changes not yet uploaded to the cloud. | `isPendingSync` |
| **Tombstone** | A product the user deleted whose deletion is not uploaded yet. Hidden from the UI; removed after the upload. Its code is rewritten to `__del__<id>__<code>` so the code can be reused. | `isDeleted`, `isDeletedLocally` |
| **Stock delta** | The stock change made on this phone that the cloud has not confirmed. Uploaded as a change, so changes from several phones add up. | `quantityDelta` |
| **Server quantity** | The stock last confirmed by the cloud; `null` when unknown. | `serverQuantity` |
| **Push** | Uploading pending rows to Firestore, in transactions of up to 200 products. | `ProductRepository.pushPendingChanges`, `FirestoreService.commitProductChanges` |
| **Snapshot / realtime sync** | Firestore's live listener on a shop's products and shop document, which brings other phones' changes into Room. | `startRealtimeSync`, `observeProducts`, `applyRemoteSnapshot` |
| **Sync status** | One app-wide state shown in the top bar and Settings: Idle, Syncing, Success, PendingSync, Offline or Error. | `SyncStatus`, `SyncStatusIndicator` |
| **User message** | A one-time snackbar message with a typed kind (Success, Error, Info). | `UserMessage`, `ShopSnackbarHost` |
| **Golden** | The approved screenshot a Roborazzi test compares against. | `app/src/test/snapshots/images/` |
| **Quality gate** | Everything CI checks on the app, as one command. | `./gradlew qualityGate`, `quickCheck` |
