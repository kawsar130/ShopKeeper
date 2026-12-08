# Phase 5: Feature readiness

**Goal:** a repeatable way to take a feature from idea to merged code with agents, on top of the new structure. After this phase the modernization plan is finished and this folder can be archived.

**Size:** 1–2 days. **Depends on:** Phase 4. Steps P5-01 and P5-02 can be done earlier.

## Checklist

- [x] P5-01 Feature spec template (#104)
- [x] P5-02 Definition of done for any feature (#105)
- [ ] P5-03 Turn the V2 ideas into specs, in priority order
- [ ] P5-04 Run one feature end to end with the new process
- [ ] P5-05 Close the plan

---

## P5-01 Feature spec template

**Files:** `docs/specs/_template.md`

**Sections**
- Problem
- Users and roles: owner, staff, Demo Mode
- Out of scope
- UX: screens, states, empty/error/offline, the strings to add
- Data: entities, Room migration, Firestore paths and rules, sync behaviour and conflicts
- Money and i18n considerations
- Acceptance criteria as a checklist
- Test plan: unit, ViewModel, screenshots, rules, migration
- Rollout: versionCode, compatibility with older app versions writing to the same shop
- Open questions

**Result (2026-12-08)**
- `docs/specs/_template.md` has every section above. Each one points to the rule, playbook or architecture page it depends on: the screen contract (ADR-0007) for UX and tests, the Room and product-field playbooks and AGENTS.md section 6 for data, `MinorUnits` and the i18n page for money and languages.
- It asks about the cases this app gets wrong most easily: staff versus owner, Demo Mode, offline, two phones changing the same thing, and older app versions writing to the same shop.
- `docs/specs/README.md` says when a spec is needed (and when an ADR is needed as well), the Draft → Agreed → Built flow, and keeps the index of specs, empty until P5-03.
- AGENTS.md's repository map lists `docs/specs/`.

---

## P5-02 Definition of done for any feature

Add this list to AGENTS.md and to the PR template:
- [ ] The spec is merged, and an ADR exists if a structural decision was made.
- [ ] The code is in the right feature or core module and follows the screen contract.
- [ ] Strings are in en, bn and es, and the parity test passes.
- [ ] There are tests for every new ViewModel action and repository method, the screenshots are recorded, and the rules tests cover every new Firestore path.
- [ ] Migrations are exported and tested.
- [ ] `./gradlew qualityGate` passes, and the rules job passes.
- [ ] CHANGELOG.md is updated, and ROADMAP.md is updated if the feature was listed there.
- [ ] The relevant `docs/architecture/*` page is updated in the same PR.

**Result (2026-12-08)**
- AGENTS.md section 5 keeps its general list (which already covers `qualityGate` with the rules job, the three locales, migrations, docs and `CHANGELOG.md`) and adds a list for features: the spec merged first and an ADR when section 6 applies; the code where the repository map puts it, and the screen contract; tests for every new action and repository method, screenshots, and rules tests for new paths; the spec's acceptance criteria ticked and its status set; `ROADMAP.md`.
- The PR template gets the same: its general checklist gains the Room migration item it never had, and a **Feature** section, kept only for feature PRs, adds the rest.
- "The right feature or core module" reads "where the repository map puts it" until Phase 4 creates modules; packages are split by layer today.

---

## P5-03 Turn the V2 ideas into specs, in priority order

**Input:** `docs/archive/V2_COMMERCIAL_ROADMAP_SPEC.md` and `docs/archive/V2_EVOLUTION_SPEC.md` (archived in P0-06).

**Change**
- For each idea that still matters (CSV import, barcode scanning, stock movement log, sales/cart, staff PIN/roles, customers/ledger, reports), write a one-paragraph summary in ROADMAP.md, then a full spec when it is next.
- Re-plan the data model against the real schema: v7 after Phase 3, not the archived numbering.
- Do the stock movement log early. Sales, reports and audits all depend on it.

---

## P5-04 Run one feature end to end with the new process

Pick a small one, such as CSV import or the stock movement log. Then:
1. Write the spec and have it reviewed.
2. Plan the work.
3. Implement it in small PRs, using the playbooks and project agents.
4. Note every point where an agent needed guidance that was not in the docs, and fix the docs in the same PR.

**Done when**
- [ ] The feature has shipped.
- [ ] A short retrospective is added to this file, listing the doc and tooling gaps found and fixed.

---

## P5-05 Close the plan

- [ ] Every checklist in `docs/modernization/` is ticked or explicitly dropped with a reason.
- [ ] Move `docs/modernization/` to `docs/archive/modernization-2026/`.
- [ ] Remove the "Current plan" line from AGENTS.md.
