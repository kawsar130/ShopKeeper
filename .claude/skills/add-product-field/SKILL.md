---
name: add-product-field
description: Add a new optional field to products in ShopKeeper (stored in Room, synced through Firestore, shown in the UI), such as a barcode, supplier or reorder quantity. Follows docs/playbooks/add-a-product-field.md step by step.
---

# Add a product field

Use this when a product gets a new piece of data that is stored on the phone, synced and shown. Not for changing or removing an existing field, or anything about stock or money: those need an ADR first (AGENTS.md section 6), so stop and say so.

1. Read `docs/playbooks/add-a-product-field.md` in full. It is the procedure; this skill adds no steps of its own.
2. Work through its sections in order. Its Room section sends you to `docs/playbooks/add-a-room-migration.md`; follow that too.
3. Keep a checklist of the playbook's steps as you go, and copy it, ticked, into the PR description.
4. After the playbook's section 8 checks pass, and before opening the PR, run the `migration-reviewer` agent on the branch and fix anything it reports. The playbook's deploy step comes after merging.

If the playbook and the code disagree, follow the code and fix the playbook in the same PR (AGENTS.md trust order).
