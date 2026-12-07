---
name: room-migration
description: Change ShopKeeper's Room schema (a new or changed column, table or index on an @Entity) with the version bump, migration, exported schema JSON and migration test. Follows docs/playbooks/add-a-room-migration.md step by step.
---

# Change the Room schema

Use this for any change to an `@Entity` in `app/src/main/java/com/shopkeeper/data/local/`. If the change is a new product field that also syncs, use the `add-product-field` skill instead; it includes this one.

1. Read `docs/playbooks/add-a-room-migration.md` in full, including its Don'ts. It is the procedure; this skill adds no steps of its own.
2. Work through its steps in order. Never edit `app/schemas/*.json` by hand; the build writes it (the project settings deny edits there anyway).
3. Keep a checklist of the playbook's steps as you go, and copy it, ticked, into the PR description.
4. After the playbook's step 9 check passes, and before opening the PR, run the `migration-reviewer` agent on the branch and fix anything it reports.

If the playbook and the code disagree, follow the code and fix the playbook in the same PR (AGENTS.md trust order).
