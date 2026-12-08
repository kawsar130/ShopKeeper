## What and why

<!-- What changed, and why. Link the issue, spec or task (for example "P0-12 in docs/modernization"). -->

## How it was checked

<!-- Tests added or changed, screenshots re-recorded (and looked at), manual checks on a device. -->

## Checklist

See [AGENTS.md](../AGENTS.md) for the rules and the full definition of done.

- [ ] `./gradlew qualityGate` passes (CI runs the same command)
- [ ] If `firestore.rules` changed: `cd firestore-tests && npm ci && npm test` passes
- [ ] New logic has tests; screenshot goldens are re-recorded only for intended UI changes
- [ ] New user-facing strings are in `values/`, `values-bn/` and `values-es/`
- [ ] Room schema changes have a migration, the exported schema JSON and a case in `AppDatabaseMigrationTest`
- [ ] Money stays `Long` minor units; UI text says "Buying Price" and "Selling Price"
- [ ] Docs describing what changed are updated, including `CHANGELOG.md` under `[Unreleased]`
- [ ] No secrets, keystores or `keystore.properties` committed

<!-- For a feature (it has a spec in docs/specs/), keep this part; otherwise delete it. -->
**Feature**

- [ ] The spec is merged (link it above), and an ADR exists if the feature makes a structural decision
- [ ] New screens follow the screen contract ([ADR-0007](../docs/adr/0007-screen-contract.md)), and the code is where the AGENTS.md repository map puts it
- [ ] Every new ViewModel action and repository method has a test, new screens have screenshot goldens, and rules tests cover every new Firestore path
- [ ] The spec's acceptance criteria are ticked here, and its status says `Built in #NN`
- [ ] `ROADMAP.md` is updated if the feature was listed there
