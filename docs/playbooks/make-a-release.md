# Playbook: make a release

Use this to publish a new version of the app. The details behind each step (workflows, signing, secrets) are in [CI and releases](../architecture/release.md); this page is the order to do them in. Tick steps 1–3 in the release PR description, and steps 4–6 in a comment on that PR once the release is out.

**Before you start:**
- `main` is green: the last `CI Quality Gate` run on it passed.
- The four signing secrets exist: `gh secret list` shows `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Without them the release workflow fails on purpose, rather than sign with the debug key. Adding them is the repository owner's job ([Signing](../architecture/release.md#signing)).

## Steps

1. **Choose the version.**
   - Start from the last released version: the newest `v*` tag (`git tag -l 'v*' --sort=-v:refname | head -1`, or `gh release list`). Not from `defaultConfig`, which may already hold a version that was never released.
   - Pick the next one with [Semantic Versioning](https://semver.org/), from what `CHANGELOG.md` `[Unreleased]` lists:
     - patch (`x.y.Z+1`) for fixes only;
     - minor (`x.Y+1.0`) for new features that keep existing data and behaviour;
     - major (`X+1.0.0`) when something stops working the old way, such as a data change older versions cannot read.
2. **Open a release PR** on a branch `chore/release-vX.Y.Z`, changing only:
   - `app/build.gradle.kts` → `defaultConfig`:
     - `versionName = "X.Y.Z"` (it may already say so);
     - `versionCode`: higher than the last released build's. Bump it by one unless `defaultConfig` already holds an unreleased bump; Google Play refuses a code it has seen.
   - `CHANGELOG.md`:
     - rename `## [Unreleased]` to `## [X.Y.Z] - YYYY-MM-DD`;
     - add a new, empty `## [Unreleased]` above it;
     - keep the `---` line between version sections.
   - The two docs that name the current version: the Releases table in `ROADMAP.md` and the supported versions in `SECURITY.md`.
3. **Merge it** once `Test, Lint & Release Compilation` and `Firestore Rules (Emulator)` pass.
4. **Tag the release PR's merge commit** by its SHA, so a PR merged right after it cannot end up in the release:
   ```bash
   git switch main && git pull --ff-only
   sha=$(gh pr view <release-pr-number> --json mergeCommit --jq .mergeCommit.oid)
   git tag -a vX.Y.Z "$sha" -m "Release vX.Y.Z"
   git push origin vX.Y.Z
   ```
5. **Watch the run.** The tag starts "Production Release Pipeline" (`release.yml`):
   - it runs `./gradlew qualityGate`;
   - it builds the APK and AAB with `-PrequireReleaseSigning=true`;
   - it refuses to continue if either is signed with the debug key;
   - it publishes the GitHub Release with the APK, AAB and R8 mapping file.

   The release text is GitHub's auto-generated notes (a list of merged PRs), not the `CHANGELOG.md` section.
6. **Check the published APK's signature,** not a local build:
   ```bash
   gh release download vX.Y.Z -p '*.apk' -D "$(mktemp -d)"
   ```
   Then run `apksigner verify --print-certs` on the downloaded file, as shown under [Signing](../architecture/release.md#signing). It must not show the debug certificate.

## If the run fails

- **Missing or wrong signing value** (the keystore step or the debug-certificate check stops the run): fix the secret, then re-run the failed workflow. The tag stays.
- **Anything else:** fix it on `main` with a normal PR, then release the next patch version. Never move or re-push a tag that has been pushed.

## Don'ts

- Never distribute an APK or AAB built without `-PrequireReleaseSigning=true`: it may carry the public debug key.
- Never commit a keystore, `keystore.properties` or a signing password.
- Never put other changes in the release PR; ship them in their own PRs first.
