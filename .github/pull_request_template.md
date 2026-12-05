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
- [ ] Money stays `Long` minor units; UI text says "Buying Price" and "Selling Price"
- [ ] Docs describing what changed are updated, including `CHANGELOG.md` under `[Unreleased]`
- [ ] No secrets, keystores or `keystore.properties` committed
