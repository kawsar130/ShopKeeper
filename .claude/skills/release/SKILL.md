---
name: release
description: Publish a new ShopKeeper version - choose the version, bump versionCode and versionName, move the changelog, tag and check the signed release. Follows docs/playbooks/make-a-release.md. Only when the user asks for a release.
disable-model-invocation: true
---

# Make a release

Use this only when the user asks to release a version. Pushing a tag publishes a GitHub Release, so confirm the version with the user when you choose it (playbook step 1), and again before merging the release PR and before pushing the tag.

1. Read `docs/playbooks/make-a-release.md` in full, and `docs/architecture/release.md` for the details it links to. The playbook is the procedure; this skill adds no steps of its own.
2. Check the playbook's "Before you start" items first. If a signing secret is missing, stop and tell the user: only the repository owner can add it.
3. Work through its steps in order. `git push`, `git tag` and `gh release` always ask for permission in this repository; say what each one will do before running it.
4. Report the published release's URL and the result of the signature check.

If the playbook and the code disagree, follow the code and fix the playbook in the same PR (AGENTS.md trust order).
