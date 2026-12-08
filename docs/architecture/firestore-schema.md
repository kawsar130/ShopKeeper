# Firestore schema and rules

This page describes the Cloud Firestore data the app reads and writes. It matches [`firestore.rules`](../../firestore.rules) and `FirestoreService` on `main`. Any change to a collection, a field or a rule must also update:
- the rules tests (`firestore-tests/rules.test.mjs`)
- `FirestoreRulesSchemaTest` (it fails if `toFirestoreMap()` writes a key the rules don't allow)
- this page

Run the rules tests with `cd firestore-tests && npm ci && npm test` (Node 24.12+, Java 21+). CI runs them on every PR.

## Collections

The rules allow only these two collections. Every other path is denied (`match /{document=**}` → `allow read, write: if false`).

```
shops/{shopId}                      one document per shop
shops/{shopId}/products/{productId} one document per product (productId = ProductEntity.id)
```

Staff are **not** a separate collection. They are the `collaborators` list on the shop document. There is no `users` collection: a user's shops are found by querying `shops` (see "Finding a user's shops" below).

## `shops/{shopId}`

Created by `FirestoreService.createShop` with a Firestore-generated id.

| Field | Type | Written by the app | Rules |
| :--- | :--- | :--- | :--- |
| `id` | string | yes, the document id | optional, 1–100 chars |
| `name` | string | yes | required, 1–100 chars |
| `currency` | string | yes, a symbol such as `$` or `৳` | required, 1–10 chars |
| `ownerUid` | string | yes | required, 1–128 chars, must equal the creator's uid, cannot change |
| `ownerEmail` | string | yes, lowercased | required, 1–100 chars, cannot change |
| `collaborators` | list of strings | yes, staff emails, lowercased | required, at most 50 |
| `createdAt` | number or timestamp | yes, epoch millis | optional, cannot change once set |
| `updatedAt` | number or timestamp | on name and currency updates | optional |

No other keys are allowed (`isValidShopData` uses `hasOnly`).

## `shops/{shopId}/products/{productId}`

Written only by `FirestoreService.commitProductChanges`, through `Product.toFirestoreMap()`.

| Field | Type | Rules |
| :--- | :--- | :--- |
| `id` | string | optional, 1–100 chars, cannot change |
| `code` | string | required, 1–100 chars |
| `name` | string | required, 1–200 chars |
| `category` | string | required, 0–100 chars (the app writes `General` when empty) |
| `purchasePriceMinor` | int | Buying Price in minor units, 0 – 100,000,000,000 |
| `salesPriceMinor` | int | Selling Price in minor units, 0 – 100,000,000,000 |
| `purchasePrice`, `salesPrice` | number | **Legacy** major-unit prices, 0 – 1,000,000,000. Still written next to the minor-unit fields so installs of app 1.0.0 can read prices; never used for arithmetic. |
| `quantity` | int | required, −1,000,000 to 1,000,000. Negative means oversold: stock changes merged from several phones may go below zero. |
| `unit` | string | optional, 1–30 chars |
| `lowStockThreshold` | int | optional, 0 – 1,000,000 (0 = alerts off) |
| `isDeleted` | bool | optional |
| `deletedAt` | int or null | optional |
| `updatedAt` | string | required, 1–50 chars (milliseconds as a string) |

- A product document must have at least one Buying Price field (`purchasePriceMinor` or `purchasePrice`) and at least one Selling Price field.
- Reading: `observeProducts` prefers the minor-unit fields. If a document has only the legacy fields (written by app 1.0.0), it converts them exactly with `MinorUnits.fromLegacyMajor`.
- Deleting a product removes its document; the app does not leave soft-deleted documents in the cloud.

## Who may do what

"Owner" means the signed-in user's uid equals `ownerUid`, or their token email equals `ownerEmail`. "Staff" means their token email is in `collaborators`.

| Operation | Owner | Staff | Anyone else |
| :--- | :---: | :---: | :---: |
| Read the shop document | yes | yes | no |
| Create a shop | any signed-in user, for themselves (`ownerUid == auth.uid`) | | |
| Update shop name, currency, collaborators | yes | no | no |
| Remove themselves from `collaborators` (and change nothing else) | | yes | no |
| Delete the shop | yes | no | no |
| Read, create, update, delete products | yes | yes | no |

- Unauthenticated requests are always denied.
- Changing the currency is owner-only and needs the device to be online. `ProductRepository.updateShopCurrency` writes to the cloud first and keeps the change locally only after the cloud accepts it.

## Finding a user's shops

`FirestoreService.findUserShops(email, uid)` runs two queries:
- `shops where ownerUid == uid`: shops the user owns.
- `shops where collaborators array-contains <lowercased email>`: shops where the user is staff.

Both queries read from the server only (`Source.SERVER`). Firestore's default source answers from the local cache when the phone is offline, and that cache is empty on a new install, so an offline lookup would report "no shops" as a success.

The `isCollaborator` rule must stay the single expression `request.auth.token.email in shopData.collaborators`. Firestore can only prove the `array-contains` query safe against exactly that form, and extra guards make every staff lookup fail with `PERMISSION_DENIED`. If the lookup fails (offline included), the app shows an error rather than treating it as "no shops", which would send an existing user to create a duplicate shop.

## Shop deletion

`FirestoreService.deleteShop` deletes all product documents in batches of 400, then deletes the shop document. These are separate requests, so a failure partway through leaves a partly deleted shop (finding A-16).

## Deploying rules

```bash
cd firestore-tests && npm ci && npm test        # must pass first
npx -y firebase-tools@latest deploy --only firestore:rules
```
