# Modernization plan

This plan makes ShopKeeper consistent and scalable for development by AI agents and humans. It comes from a full audit on 2026-12-04, at commit `7e9543e`.

**Why:** the app was first built by an older agent model. The code is mostly sound, but:
- the docs describe an app that does not exist;
- most rules that are called "machine-enforced" are not;
- there is no single pattern for screens, data or sync that a new feature can copy.

## Files

| File | What it is |
|---|---|
| [findings.md](findings.md) | Every problem found, with an ID (`D-03`, `A-07`, …), severity, evidence and the task that fixes it |
| [target-architecture.md](target-architecture.md) | The end state: doc layout, AGENTS.md outline, screen contract, data layer, modules, guardrails, agent tooling |
| [phase-0-truth-and-hygiene.md](phase-0-truth-and-hygiene.md) | Correct docs, one gate command, release signing safety, three quick bug fixes |
| [phase-1-guardrails.md](phase-1-guardrails.md) | Lint, ktlint, detekt, Konsist, Kover, Claude Code settings, agents and skills; fix what they find |
| [phase-2-ui-contract.md](phase-2-ui-contract.md) | One screen contract, ViewModels per destination, type-safe navigation, design tokens, i18n, accessibility, adaptive |
| [phase-3-data-layer.md](phase-3-data-layer.md) | Split the repository, one sync engine, typed errors, categories as an entity |
| [phase-4-modularization.md](phase-4-modularization.md) | `:core:*` and `:feature:*` modules with convention plugins and enforced dependencies |
| [phase-5-feature-readiness.md](phase-5-feature-readiness.md) | Spec template, definition of done, V2 ideas into specs, close the plan |

## Progress

Update this table in the same PR that ticks the boxes.

| Phase | Tasks | Done | Status | Notes |
|---|---|---|---|---|
| 0 Truth and hygiene | 15 | 15 | Done | |
| 1 Guardrails | 11 | 11 | Done | Owner checks done 2026-12-16: P1-05 sign-in and deletion on a device, P1-08 no prompt in a new session |
| 2 UI contract | 18 | 18 | Done | Every screen migrated (P2-03, P2-04, P2-05: `MainActivity` is the splash, theme and `ShopNavHost`): Staff, Categories, Settings, Auth/Setup, Product list, Product form (P2-06). P2-17 done (its `CrashLogger` item moved to P3-03). P2-07 done: all text, corner shapes and spacing come from the theme, and rule tests keep it so. P2-08 done: every text field goes through `ShopTextField`, `ShopDialog` has title and button slots, in-place errors use `ShopErrorBanner`, no hand-built empty state is left, chips use `ShopFilterChip`, and screens draw cards with `ShopCard`/`ShopSectionCard`. P2-14 done: TalkBack reads labels, states and names, and every text colour pair reaches 4.5:1 in both themes (`ColorContrastTest`). P2-09 done: no file in `ui/` is over 400 lines, and a rule test keeps it so. P2-11 done: its last item, lazy products in an open category, is won't do by the owner's choice. P2-10 done (four slices): no translated text is joined in code; money, percentages and dates follow the app language; units, "All", "General" and currency names are shown in it; the sign-in error is typed, not matched on its text. P2-12 done: icon buttons are at least 40dp (rule test), buttons and the quantity box grow with the system font size, and 200% font goldens cover the form and Settings. P2-18 done: every screen has a Compose interaction test file (60 new tests, plus 2 in shop setup). P2-15 slice 1 done: window size classes, capped sign-in and setup cards, a scrolling Staff screen and setup list. Slice 2: a bottom bar on phones and the rail on wider windows, both from `NavigationSuiteScaffold`; P2-15 done. P2-16 done: the add-a-screen playbook and skill, tried on a throwaway About screen. P2-13 done: stable lists and models, and a Baseline Profile recorded signed in (startup 497 ms, 509 before). |
| 3 Data layer | 12 | 0 | Not started | needs Phase 2; P3-10 and P3-11 are optional |
| 4 Modularization | 11 | 0 | Not started | needs Phase 3 |
| 5 Feature readiness | 5 | 2 | In progress | Started early: P5-01 and P5-02 done; the rest needs Phase 4 |

## How to work this plan (humans and agents)

1. **Pick the first unticked task** in the lowest unfinished phase. Tasks in later phases rely on earlier ones. The exceptions are noted in each phase file.
2. **Read the task and the findings it fixes.** The **Fixes** line links to the IDs in [findings.md](findings.md). Check the evidence against the current code first. Line numbers drift, so search by symbol.
3. **One task per PR**, unless the phase file groups tasks. Use the branch name `modernize/p<phase>-<nn>-<slug>`, for example `modernize/p0-11-release-signing`.
4. **Moving code and changing behaviour go in separate PRs.** This matters most for sync code (Phase 3).
5. **Tick the boxes in the same PR:** the task line in the phase checklist, every "Done when" box, and the counts in the Progress table above. Put the PR number after the task line, for example `- [x] P0-11 … (#72)`.
6. **Gate:** `./gradlew qualityGate` once P0-14 exists. Until then, run `./gradlew testProdDebugUnitTest verifyRoborazziProdDebug lintProdDebug assembleProdRelease`, and `cd firestore-tests && npm test` when rules change.
7. **If a task turns out wrong or unnecessary,** strike it through and give the reason (`- [ ] ~~P2-17~~ dropped: …`). Do not delete it.
8. **If you find something new,** add it to findings.md with the next free ID in its category, and add a task to the right phase.

### Prompt to start a task with an agent

```
Read docs/modernization/README.md, then do task <ID> from docs/modernization/<phase file>.
Check each finding it fixes against the current code first. Follow AGENTS.md.
Work on a branch modernize/<...>, keep the PR to this task, tick its boxes and update the
progress table, and run the gate before saying it is done.
```

## Severity overview

Counts are from [findings.md](findings.md).

| Category | High | Medium | Low |
|---|---|---|---|
| D Documentation | 9 | 6 | 3 |
| T Agent tooling | 0 | 4 | 1 |
| G Quality gates | 1 | 5 | 2 |
| R Release | 1 | 0 | 0 |
| A Architecture | 6 | 9 | 5 |
| U UI layer | 4 | 12 | 3 |
| X Tests | 0 | 1 | 1 |
