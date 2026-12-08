# ShopKeeper

[![CI Quality Gate](https://github.com/kawsar130/ShopKeeper/actions/workflows/ci.yml/badge.svg)](https://github.com/kawsar130/ShopKeeper/actions/workflows/ci.yml)
[![CodeQL](https://github.com/kawsar130/ShopKeeper/actions/workflows/codeql.yml/badge.svg)](https://github.com/kawsar130/ShopKeeper/actions/workflows/codeql.yml)
[![GitHub Release](https://img.shields.io/github/v/release/kawsar130/ShopKeeper?logo=github&color=blue)](https://github.com/kawsar130/ShopKeeper/releases/latest)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

ShopKeeper is an offline-first Android app for small retail shops. The owner and invited staff look up and manage products from one shared list: code, name, category, **Buying Price**, **Selling Price**, stock and low-stock alerts. The list syncs between phones through Cloud Firestore, but every read comes from a local database, so the app works the same with or without internet.

<p>
  <img src="app/src/test/snapshots/images/com.shopkeeper.ui.screenshot.CanonicalComponentsScreenshotTest.productCard_inStock_light.png" alt="A product card showing Selling Price, Buying Price, profit and stock" width="32%">
  <img src="app/src/test/snapshots/images/com.shopkeeper.ui.screenshot.ScreensScreenshotTest.categoryScreen_populated_light.png" alt="The categories screen with stock value per category" width="22%">
  <img src="app/src/test/snapshots/images/com.shopkeeper.ui.screenshot.ScreensScreenshotTest.adaptiveNavigationShell_tablet_light.png" alt="The tablet layout with a navigation rail" width="40%">
</p>

*Screenshots are the Roborazzi goldens from the test suite, so they always match the current UI.*

## What it does

- **Prices and profit.** Each product shows its Selling Price and Buying Price, with profit, margin and markup. Money is stored as whole minor units (cents, poisha), never as floating point.
- **Works offline.** Changes save locally first and upload when the phone is online. Stock changes made on different phones add up instead of overwriting each other.
- **Staff access.** The owner adds staff by Google account email (Settings → Manage Staff Access). Staff sign in on their own phones and see the same inventory.
- **Categories.** Products are grouped by category, with stock value per category.
- **CSV export.** Export the inventory as a CSV file that opens cleanly in Google Sheets and Excel.
- **Demo Mode.** Try the app with sample products without signing in. Demo data stays on the phone.
- **Languages and layouts.** English, Bengali and Spanish. Light and dark themes. Phone, foldable and tablet layouts.

## Build and run

**Prerequisites:**
- **JDK 21.** The Gradle daemon is pinned to it in `gradle/gradle-daemon-jvm.properties`.
- **Android SDK** with the platform set as `compileSdk` in `app/build.gradle.kts`.
- **`app/google-services.json`** for your Firebase project, with Google sign-in and Cloud Firestore enabled. See [CONTRIBUTING.md](CONTRIBUTING.md#firebase).

```bash
./scripts/setup-git-hooks.sh   # once per clone: pre-push runs unit tests and lint
./gradlew assembleDevDebug     # dev build (com.shopkeeper.dev), installs next to the production app
./gradlew qualityGate          # everything CI checks: formatting, detekt, unit tests with screenshot verification and coverage floors, lint, R8 release build
```

Library and tool versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Documentation

| Doc | For |
| :--- | :--- |
| [AGENTS.md](AGENTS.md) | Rules, commands and definition of done for anyone (human or AI agent) changing the code |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Setup, workflow and pull requests |
| [docs/architecture/](docs/architecture/overview.md) | How the app is built: overview, data and sync, Firestore schema, CI and releases |
| [docs/adr/](docs/adr/README.md) | Architecture decisions |
| [docs/specs/](docs/specs/README.md) | Feature specs, written before a feature is built |
| [docs/playbooks/](docs/playbooks/) | Step-by-step checklists for common changes |
| [docs/modernization/](docs/modernization/README.md) | The current plan for cleaning up the codebase, as checklists |
| [ROADMAP.md](ROADMAP.md) | What has shipped and what is planned |
| [CHANGELOG.md](CHANGELOG.md) | Release notes |
| [SECURITY.md](SECURITY.md) | Reporting a vulnerability |

## License

Apache License 2.0. See [LICENSE](LICENSE).
