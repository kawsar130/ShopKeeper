# Phase 4: Modularization

**Goal:** turn the boundaries that Phases 1–3 set up as conventions into compile-time boundaries. Agents get small, self-describing modules, each with its own `AGENTS.md`.

**Size:** about 1 week. **Depends on:** Phase 3. The interfaces and fakes must exist first, otherwise the modules cannot be cut cleanly. **Ends with:** A-01 closed.

Target layout and dependency rules: [target-architecture.md §6](target-architecture.md#6-module-layout-phase-4).

> **Approach:** extract one module per PR, starting from the leaves (`:core:model`). After each PR, `./gradlew qualityGate` must pass and the app must behave the same. Move code; do not change it in the same PR.

## Checklist

- [ ] P4-01 Write ADR for the module structure and dependency rules
- [ ] P4-02 Add `build-logic` convention plugins
- [ ] P4-03 Extract `:core:model`
- [ ] P4-04 Extract `:core:common` and `:core:testing`
- [ ] P4-05 Extract `:core:database`, `:core:datastore` and `:core:network`
- [ ] P4-06 Extract `:core:data`
- [ ] P4-07 Extract `:core:designsystem` and `:core:ui`
- [ ] P4-08 Extract the feature modules one by one
- [ ] P4-09 Enforce the module dependency rules
- [ ] P4-10 Add a short `AGENTS.md` per module and update the root map
- [ ] P4-11 Keep screenshots, the Baseline Profile and CI working across modules

---

## P4-01 Write ADR for the module structure and dependency rules

**Files:** `docs/adr/0010-modules.md`

**Content:** the module list, the allowed-dependency table, naming (`:core:*`, `:feature:*`), namespaces (`com.shopkeeper.core.*`, `com.shopkeeper.feature.*`), and what goes in `:app`.

---

## P4-02 Add `build-logic` convention plugins

**Files:** `build-logic/convention/` (included build), `settings.gradle.kts`, `gradle/libs.versions.toml`

**Plugins**
- `shopkeeper.android.application`
- `shopkeeper.android.library`
- `shopkeeper.android.library.compose`
- `shopkeeper.android.feature`: library + compose + hilt + the core deps every feature needs + the test deps
- `shopkeeper.android.hilt`
- `shopkeeper.jvm.library`
- `shopkeeper.android.room`
- `shopkeeper.quality`: Spotless, detekt, Kover, lint settings

These plugins own the compile and target SDK, the JVM target, opt-ins, lint configuration and test options, so that no module repeats them.

**Done when**
- [ ] `app/build.gradle.kts` uses the application plugin, and only app-specific settings remain (signing, flavors, the Baseline Profile).

---

## P4-03 to P4-08 Extract the modules

For **each** module, tick all of these in its PR:
- [ ] The module is created with a convention plugin and its namespace.
- [ ] The code is moved (`git mv` where possible); public API marked with `public`/`internal` explicitly (Kotlin explicit API mode in `:core:*`).
- [ ] Hilt modules move with the code they provide.
- [ ] Its tests move into the module, and shared fakes come from `:core:testing`.
- [ ] `:app` and the other modules depend on it, and nothing depends on it in the wrong direction.
- [ ] `./gradlew qualityGate` passes.
- [ ] The module's `AGENTS.md` is written (P4-10).

**Order and notes**
1. **`:core:model`** (JVM): `Product`, `Category`, `MinorUnits`, ids, `AppError`, `SyncState`. It has no Android imports.
2. **`:core:common`:** dispatchers, `@ApplicationScope`, `Clock`. **`:core:testing`:** fakes, `MainDispatcherRule`, test data builders.
3. **`:core:database`:** entities, DAOs, migrations, `app/schemas` → `core/database/schemas`, and the migration test (`sharedTest`).
   **`:core:datastore`:** the session.
   **`:core:network`:** `FirestoreService`, the Auth wrapper and the DTO mappers.
   The Firestore rules and `firestore-tests/` stay at the root, but `FirestoreRulesSchemaTest` moves into `:core:network`.
4. **`:core:data`:** repositories, `SyncEngine`, `SyncWorker`, `InventoryExporter`. Its `@HiltWorker` set-up still works with `HiltWorkerFactory` in `:app`.
5. **`:core:designsystem`:** theme, `ShopMotion`, Shop* components and their screenshot tests.
   **`:core:ui`:** `UiText`, `UserMessage`, formatters, `ObserveEffects`.
6. **`:feature:staff`**, then `:feature:categories`, `:feature:settings`, `:feature:auth`, `:feature:inventory`. Each exposes only its destination types and a `NavGraphBuilder.xGraph(...)` extension; everything else is `internal`.

---

## P4-09 Enforce the module dependency rules

**Change**
- Add a Konsist test, or a small Gradle task in `build-logic`, that reads each project's dependencies and fails on any edge outside the allowed table. Examples: a feature depending on a feature, a feature depending on `:core:database`, or `:core:model` depending on Android.
- Turn on Kotlin explicit API mode in the `:core:*` modules.

**Done when**
- [ ] Adding `implementation(project(":core:network"))` to a feature fails `qualityGate` with a clear message.

---

## P4-10 Add a short `AGENTS.md` per module and update the root map

Each module's `AGENTS.md` is 40 lines or fewer and covers:
- its purpose
- its public API (the main types)
- its local rules
- how to test it (the exact Gradle task)
- common changes, with links to playbooks

Update the root AGENTS.md repository map and `docs/architecture/overview.md`.

---

## P4-11 Keep screenshots, the Baseline Profile and CI working across modules

- [ ] Roborazzi is configured per module that has screenshot tests, and the goldens move with their tests. Add `qualityGate` tasks for `verifyRoborazzi*` in every such module.
- [ ] The `:baselineprofile` target is still `:app`. Re-record the profile and compare the startup benchmark with the Phase 2 numbers.
- [ ] CI caches the configuration cache and the build cache. Turn on `org.gradle.configuration-cache=true` if every plugin supports it.
- [ ] Measure the `qualityGate` time before and after, and write it in CONTRIBUTING.md.
