---
name: record-screenshots
description: Add, update or fix Roborazzi screenshot tests in ShopKeeper, including when qualityGate fails on a screenshot. Re-records only the goldens that changed on purpose. Follows docs/playbooks/record-screenshots.md.
---

# Screenshot tests

Use this when a UI change should change how something looks, when a new composable needs screenshot coverage, or when `qualityGate` or `verifyRoborazziProdDebug` fails on a screenshot.

1. Read `docs/playbooks/record-screenshots.md` in full. It is the procedure; this skill adds no steps of its own.
2. Follow the section that matches the situation: "When the UI changed on purpose", "When the UI changed and you didn't mean it to", or "Adding a screenshot test".
3. Look at every image you record before committing it. Keep only the goldens your change meant to alter, and restore any other one that the recording rewrote.
4. In the PR description, list each changed golden and what changed in it.

If the playbook and the code disagree, follow the code and fix the playbook in the same PR (AGENTS.md trust order).
