---
name: add-screen
description: Add a new screen (navigation destination) to ShopKeeper the way every screen is built (the ADR-0007 screen contract), from destination, motion level and section, strings in three languages, UiState/Action/Effect and ViewModel with tests, Route and stateless Screen, graph entry, previews, screenshot and interaction tests. Follows docs/playbooks/add-a-screen.md.
---

# Add a screen

Use this when the app needs a new screen: anything the user navigates to, including a full-screen dialog destination. It is not for a dialog inside an existing screen, or for a new shared component.

1. Read `docs/playbooks/add-a-screen.md` in full, and open the Staff screen's files it lists as the worked example. The playbook is the procedure; this skill adds no steps of its own.
2. If the screen is a feature (it does something new for the user), stop and check that its spec exists in `docs/specs/`; if not, write it first (`docs/specs/README.md`).
3. Follow the playbook's steps in order. Once the destination exists (step 1), the build fails until step 2 names it in `ShopMotion.depth` and `ShopSection.of`; that is expected.
4. Look at every screenshot you record before committing it.
5. Run `./gradlew spotlessApply` and `./gradlew qualityGate`, then ask the `android-reviewer` agent to review the branch before opening the PR.

If the playbook and the code disagree, follow the code and fix the playbook in the same PR (AGENTS.md trust order).
