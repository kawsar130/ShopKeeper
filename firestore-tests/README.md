# Firestore rules tests

Tests for [`../firestore.rules`](../firestore.rules), run against the local Firestore emulator.
Nothing here touches the real Firebase project: the emulator runs under the `demo-` project ID.

CI runs these on every pull request (the **Firestore Rules (Emulator)** job). Run them yourself
before deploying any change to `firestore.rules`.

## Requirements

- Node.js 24.12 or newer (required by `@firebase/rules-unit-testing` 6 and Firebase JS SDK 13)
- Java 21 or newer (the Firestore emulator refuses older versions)

## Run

```bash
cd firestore-tests
npm ci
npm test
```

To check another rules file, for example an older version, set `RULES_FILE`:

```bash
RULES_FILE=/path/to/old.rules npm test
```

## What the tests cover

- **Finding your shops at sign-in**: the owner query and the staff query
  (`collaborators array-contains <email>`). If the rules deny either one, every fresh sign-in
  lands on "Setup Your Shop".
- **Shop document**: who may read, create, update and delete a shop, and that ownership
  cannot be handed over.
- **Staff leaving a shop**: staff may remove only themselves from `collaborators`, which
  account deletion needs.
- **Products**: the exact document `FirestoreService.toFirestoreMap()` writes is accepted,
  and strangers, unknown fields, missing prices and invalid values are rejected.

When the Android client starts writing a new product field, add it to `productDoc()` in
`rules.test.mjs` as well as to the rules. `FirestoreRulesSchemaTest` on the Kotlin side
catches the rules half of that.
