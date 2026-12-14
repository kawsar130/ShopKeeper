# Security policy

## Supported versions

| Version | Supported |
| :--- | :--- |
| 1.1.x (current, `main`) | Yes |
| 1.0.x | No. Update to the latest release. |

## Reporting a vulnerability

Please report security problems privately. Do not open a public issue.

1. **Preferred:** open a private report from the repository's [Security Advisories](https://github.com/kawsar130/ShopKeeper/security/advisories) tab ("Report a vulnerability").
2. **If you cannot use GitHub advisories:** email the maintainer at `kawsar130@gmail.com`.

Please include:
- the affected component or class;
- what the problem is;
- steps to reproduce;
- the possible impact, for example on shop data, on separation between shops, or on accounts.

The maintainer aims to acknowledge reports within 48 hours and to assess them within 5 business days. Fixes are released as a patch version.

## How the app protects data

- **Shop separation in the cloud.** `firestore.rules` lets only a shop's owner and its listed staff read or write the shop and its products; everything else is denied. Emulator tests in `firestore-tests/` run in CI on every PR. See [docs/architecture/firestore-schema.md](docs/architecture/firestore-schema.md).
- **Shop separation on the phone.** Every product row stores its shop, and every query is scoped to it, so one shop's data is never shown in or uploaded to another.
- **Sign-in.** Google sign-in through Android Credential Manager, exchanged for a Firebase Auth session. Deleting an account requires signing in again first.
- **Secrets.**
  - `keystore.properties` and release keystores are git-ignored.
  - CI signs releases from repository secrets, and the release workflow refuses to publish a build signed with the debug key; see [docs/architecture/release.md](docs/architecture/release.md).
  - `app/google-services.json` and `keystore/debug.keystore` are committed on purpose. Neither is a secret: the Firebase config identifies the project, and access is controlled by the rules.
- **Automated checks.**
  - CodeQL scans every PR and runs weekly.
  - GitHub secret scanning and push protection are on (checked 2026-12-05).
  - Dependabot security updates are on, and Dependabot raises monthly version-update PRs for the app's Gradle libraries and plugins, GitHub Actions and the `firestore-tests` npm packages.
