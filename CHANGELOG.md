# Changelog

All notable changes to the **ShopKeeper** project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

---

## [1.2.0] - 2026-12-23

### Summary
The first release since 1.0.0. Version 1.1.0 was only a number in the code and was never published.

**What you will notice**
- **Units, low-stock alerts and categories.** A product has a unit (pcs, kg, box or your own) and its own low-stock level, and categories can be added, renamed and deleted.
- **Stock adds up across phones.** Changes made on several phones, offline too, are combined instead of the last phone overwriting the others.
- **Now in Bangla and Spanish.** Screens, prices, digits, dates and units follow the app language. Some technical error details and the CSV headers are still in English.
- **Easier to move around.** Phones have a bottom bar for Products, Categories and Settings; tablets and other wide windows have a side rail.
- **Your work is kept.** A half-filled product form survives rotation, and changes that are not uploaded yet stay on the phone after logout. (Demo Mode is still cleared at logout.)
- **Amounts show in full** on the product and category cards, at large text sizes too.
- **Easier to read and to use with TalkBack,** in the light and the dark theme.

**Before you update from 1.0.0**
- **You may have to uninstall 1.0.0 first.** It was very likely signed with a different key, and Android then refuses to update over it. Uninstalling deletes whatever has not been uploaded, so first:
  - go online, tap Sync Now in Settings and wait for "Sync complete";
  - use Export to CSV and save the file outside the app. It is only a record: the app cannot import it.
- **Demo Mode products are never uploaded,** even though 1.0.0 says "Sync complete" there. Uninstalling deletes them for good.
- **Update every phone of a shop.** Editing a product on a phone still on 1.0.0 can overwrite the others' stock changes, and resets the product's unit and low-stock level.

### Fixed
- **The Categories screen shows its totals in full.** A category's Buying total was cut short ("Buying: $…") from about four digits on, and its Selling total and the prices in an opened category could be too. The two totals now have a row of their own, and the Selling total, until now just a green number, says what it is. Long product names there take up to two lines, and at large font sizes the Add Category button moves below the counts instead of breaking its label.
- **"General" can't be added twice under another name.** The Add and Rename dialogs on the Categories screen knew the built-in names only in English, so a Bangla shop could add a category "সাধারণ" that looked the same as General. Both dialogs and the category sheet now know "All" and "General" in every language of the app, whichever language the phone uses, and renaming a category to "সাধারণ" merges it into General. General itself is built in, so it can no longer be renamed. Renaming it was also a way to move all its products to another category at once; that is now done per product. A shop that already has a second "সাধারণ" can delete it and move its products to General.
- **The product card never cuts a price.** A long price, all the more at a large font size, could end in "…" and lose digits, and so could the profit. The profit now wraps, and Selling and Buying Price stack when they don't fit side by side. The stock and profit badges keep a gap between them, as do the label and the amount of the product form's profit line, or go on two lines. In the category sheet a long name no longer touches its product count.
- **The merge warning on the Categories screen is in Bangla,** and it names the category the products really go to.
- **Layouts follow the window, not the screen, and nothing gets stuck off-screen.** The navigation rail and the product list's shortcuts now switch on the Material window size class (`material3-adaptive`) instead of the screen width. On a tablet the sign-in and shop setup cards stay phone-sized in the middle. Shop setup's list of shops is as tall as its shops and the whole card scrolls, so Create a new shop and Log out stay reachable on a short screen or with large text. The Staff screen scrolls as a whole and keeps clear of the keyboard, so the form and the staff list stay reachable in landscape or while typing; its list eases to its new height when a member is added or removed.
- **TalkBack reads the low-stock switch with its title, and names the staff member on the remove button.** On the product form the switch was a separate stop that TalkBack read as just "Off, switch"; the whole header ("Alert me when low on stock") is now the switch, still at least 48dp tall, and a tap anywhere on it toggles the alert. On the Staff screen each remove button said only "Remove staff"; it now says "Remove Ana Rahman" (or the address when there is no name), as the product and category buttons do. `TalkBackSemanticsTest` and `StaffScreenTest` cover both.
- **Nothing clips at the largest system font size.** At 200% text the product form's stock quantity was cut in half and the profit line squeezed its label away. The quantity box now grows with the font size (it stays 48dp at normal size, in line with its + and − buttons), the profit amount moves under its label when both don't fit (so Bangla and Spanish no longer cut the label short with "…"), and every button that had a fixed height now has a minimum one. New 200% screenshots of the form and Settings, and a rule test that keeps icon buttons at 40dp or more, hold it.
- **When Google refuses the app, the sign-in error mentions Demo Mode again.** The sign-in screen looked for "DEVELOPER_ERROR" in the message it showed, which is translated and never contains it, so the Demo Mode note never appeared. The ViewModel now sets a typed flag from Google's own error (Google refused the app, Android 14+ found no usable account without saying why, or the build has no Google client ID), and the banner adds that Demo Mode works without Google sign-in and keeps data on this phone.
- **Units, "All", "General" and currency names follow the app language.** Bangla shows "পিস", "কেজি", "সব" and "সাধারণ", Spanish "pzas", "caja" and "Todos", on the product card, the product list, the form, the category sheet and the Categories screen. What is stored does not change, and a unit or category the owner typed is shown as typed. The currency picker names each currency and its country in the app language ("বাংলাদেশী টাকা", "Unión Europea"), and its search still finds English names such as "taka".
- **Prices, percentages and dates follow the app language.** Bangla shows Bengali digits with lakh grouping (৳১২,৩৪,৫৬৭), Spanish a decimal comma (€1.500,50, +50,0%), and the "Last synced" date reads in each language's own order. The currency symbol stays before the amount in every language. One `formatPrice` now draws every price, and a rule test keeps `String.format` and `SimpleDateFormat` out of the UI.
- **Bangla and Spanish sentences are no longer glued together from English pieces.** Required labels ("Name *"), the detail lines ("a • b") on the category card, the product delete dialog and Settings, the low-stock threshold and the logout and delete titles are each one translated string, so a language can reorder them (Spanish now asks "¿Cerrar sesión?"). Counts use plural forms: "contains 1 product" instead of "1 product(s)", and the category count and the rename and delete messages pick the right form. A rule test keeps translated text from being joined in code.
- **Demo Mode no longer claims to sync.** Settings' Sync Now said "Sync complete! Data is up to date." and recorded a sync time, and the card said the inventory was backed up in Cloud Firestore, though a demo shop never leaves the phone. For a demo shop the card now says its data stays on this phone and offers only Export to CSV. The demo-shop rule (an empty id or one starting with `DEMO`) is now written once, in `isDemoShopId`. `SettingsViewModelTest` and a new demo Settings golden cover it.
- **TalkBack now says which category the Rename and Delete buttons act on.** On the Categories screen they said only "Rename" and "Delete"; they now say "Rename Groceries" and "Delete Groceries", as the product card's buttons name their product. `TalkBackSemanticsTest` covers it.
- **Products saved under the category "All" are moved to "General".** v1.0.0's free-text category field and, until the previous fix, the category picker could file a product under "All", the product list's filter for every category; such products had no filter chip and no card on the Categories screen. The app now moves them to "General" on its own, without a message: at start, and whenever products arrive from the cloud, including ones saved later by phones still on v1.0.0. The move goes through the normal sync, so the cloud and the shop's other phones get it; demo shops are fixed on the phone only. See ADR-0008; `ReservedCategoryRepairTest` covers it.
- **The category picker offered "Create new: All".** Choosing it filed the product under "All", the product list's filter for every category: the product then had no filter chip of its own and no card on the Categories screen. The picker no longer offers "All" (nor "General", which was already listed). A search for "All" now explains that the name is reserved, as the Categories screen does, and lists every category instead of nothing. The search rule moved to `CatalogRules.pickerSearch`; `CategoryCrudLogicTest` and `CategoryPickerBottomSheetTest` cover it.
- **Signing in offline could offer to create a second shop.** Shop setup's lookup of the user's shops used Firestore's default source, which answers from the local cache when offline; on a new install that cache is empty, so the lookup reported "no shops" as a success. `FirestoreService.findUserShops` now reads from the server only (`Source.SERVER`), so an offline lookup fails and setup shows Retry / Log out instead of the create form. `FindUserShopsTest` covers it.
- **Dev builds could not sign in with Google.** `com.shopkeeper.dev` was never registered in Firebase: its entry in `app/google-services.json` was written by hand, so Google refused its sign-in. It is now registered with the debug key's SHA-1, and the file is the one Firebase generates.
- **Renaming or deleting a category missed products** whose category differed only in letter case or surrounding spaces (" snacks " under "Snacks"); they also did not show in that category's card.
- **Shop setup no longer flashes the sign-in screen.** Creating or picking a shop briefly showed sign-in while it worked, and a failed shop creation showed its error there instead of on setup. Setup now stays on screen through both.
- **Logging out can't be tapped twice.** Log out now goes to the sign-in screen at once and shows it as loading while unsynced changes upload, instead of leaving Settings usable during the upload.
- **A double tap on Delete account started two deletions.** The second one is now ignored while the first is running, and an interrupted deletion is no longer reported as "Account deletion failed: Job was cancelled". `PendingRequest`, which asks the screen for the Google account picker, also replaces an open request cleanly; `PendingRequestTest` and `AccountDeletionTest` cover both.
- **A release could be signed with the public debug key** (#71). If any signing value was missing, release signing fell back to the debug keystore without an error, and `release.yml` expected a `KEYSTORE_FILE` path secret that can never exist on a fresh runner.
  - The release workflow now decodes the keystore from a `KEYSTORE_BASE64` secret and builds with `-PrequireReleaseSigning=true`, which fails when a signing value is missing.
  - A final step refuses to publish an APK or AAB carrying the debug certificate.
  - Releases fail until the four signing secrets are added; see `docs/architecture/release.md`.
- **Errors showed as successes in Bengali and Spanish** (#72). The snackbar guessed error vs success from English words in the translated message. Messages now carry a typed kind (`UserMessage`: Success, Error, Info).
- **The spec code field collapsed when its text was cleared** (#72). Its open state was reset on every keystroke.
- **The chosen language was forgotten on Android 7–12.** After a restart the app went back to the system language. The manifest now lets AppCompat save the choice (`autoStoreLocales`); Android 13+ already saved it.
- **A price typed as `1,500` was saved as 1.50.** Every comma was read as a decimal point. Prices are now read with the app language's decimal separator.
  - Thousands grouping (`1,500`, `1.500` in Spanish) and lakh grouping (`1,50,000`) are understood.
  - Bengali digits work.
  - Ambiguous input such as `1,5,0` is rejected instead of guessed.
- **Dark mode showed light-mode greens and ambers** on product cards (stock and profit badges), the sync icon and success snackbars whenever the app's theme and the system setting disagreed, as in dark screenshot tests. These components now read success and warning colours from the theme (`MaterialTheme.shopColors`), so the dark badges use dark green and amber containers.
- **Google sign-in failed in release builds** with "Google Web Client ID is not configured in google-services.json". The app looked up `default_web_client_id` by name (`getIdentifier`), and the stricter resource shrinker that AGP 9 turns on by default removed it from release builds (debug builds were unaffected). Sign-in and the re-authentication before account deletion now use `R.string.default_web_client_id` directly. An architecture test forbids `getIdentifier()`, and CI checks that the release APK contains the client ID.

### Changed
- **Less redrawing for unchanged data** (P2-13). An equal category list, sync state or shop in a new object no longer causes a redraw: the category chips, the category picker and the product list's top bar take immutable collections, and the Compose compiler treats the domain models as stable (`app/compose_compiler_config.conf`). Products already behaved this way. Settings holds the chosen language as observable state (`rememberAppLanguageState`) instead of reading it while drawing. The compiler report is one flag away (`-PcomposeCompilerReports=true`). The Baseline Profile is recorded again and now covers the bottom bar and rail; startup is unchanged.
- **Phones get a bottom navigation bar.** Products, Categories and Settings are now in a bar at the bottom of the screen on phones, and in the side rail on tablets and unfolded foldables, both drawn by Material's `NavigationSuiteScaffold`. The product list's top bar no longer has the Categories and Settings shortcuts; on phones it keeps the sync badge. The three sections sit side by side on every screen size, so switching between them fades, and Categories and Settings have no back arrow; Staff still opens from Settings.
- **No UI file is over 400 lines** (P2-09). The four that were (`CategoriesScreen`, `ProductListScreen`, `SettingsScreen`, `SettingsViewModel`) were split by moving whole blocks to `CategoryCard.kt`, `ProductTopBar.kt`, `DeleteAccountDialog.kt` and `SettingsContract.kt`. Nothing changes in the app. A rule test keeps every file in `ui/` under 400 lines (AGENTS.md rule 13).
- **Snackbar icons stand out.** The tick and the error icon used colours made for the normal background, so they were faint on the snackbar, which is dark in the light theme and light in the dark one. They now use the other theme's green and red, and a test checks them.
- **Readable colours in both themes** (P2-14, last part). Every text colour now reaches 4.5:1 against what it sits on, and `ColorContrastTest` keeps it so.
  - In the dark theme, filled buttons, the add button and selected chips are a lighter blue with dark text instead of white on mid-blue, and the selected unit chip has dark green text instead of white on light green.
  - In the dark theme, the out-of-stock and loss badges use pale pink text. In the light theme, red text on pale red (error banners, those badges) is a deeper red, and the low-stock badge a deeper amber.
  - While signing in, the button shows "Loading…" in dark text on light grey instead of white on light grey, and "Continue in Demo Mode" greys out while it can't be used. Create shop's spinner and Settings' "Sync now" are readable the same way while they work.
- **TalkBack reads labels, states and names** (P2-14, first part). Nothing changes on screen.
  - Text fields are read with their label ("Stock Quantity, edit box") instead of the label being a separate stop, and a required field's "*" is not read out.
  - The delete-account acknowledgement is one checkbox, announced once.
  - The language, category and currency pickers announce their rows as radio buttons, with the current one selected.
  - A category card's header says whether it is expanded and offers "Expand" or "Collapse".
  - Edit and Delete on a product card name the product ("Edit ABS Motor Capacitor").
  - Dialog icons and the camera icon no longer repeat the text next to them.
  - The sync indicator is announced when it changes, and says "Syncing" while it syncs.
  - `TalkBackSemanticsTest` covers these; they are not yet tried with TalkBack on a phone.
- **One card style** (P2-08). The cards in Settings, Staff, shop setup, sign-in and Categories are now drawn by the shared `ShopCard`, and the ones with an icon header by `ShopSectionCard`: every header starts with the same tinted icon badge, so the Settings sync, currency, language and privacy cards and the Staff list gain one where they had a bare icon, and the badges share two sizes instead of five; in the dark theme their icons are lighter and easier to see. The shop rows on setup are now buttons for TalkBack. The language and privacy descriptions now sit 12dp under their headers, like the others. Card titles are headings for TalkBack. A rule test keeps raw Material cards out of the screens.
- **One chip style** (P2-08). The category, currency and unit chips now share `ShopFilterChip`: the same 13sp label (bold when selected), the same outline, and the units keep their green. The "+ More" and "+ Add" chips share `ShopMoreChip`, so the currency picker's "More…" is now tinted like the category one, and TalkBack announces these chips as buttons instead of unchecked checkboxes. A rule test keeps raw Material chips out of the screens.
- **Empty states use `ShopEmptyState`** (P2-08). The currency picker's "No currency found" state, with its offer to use the typed text as the symbol, now uses the shared empty state (icon, title and button). The category sheet's own empty state could never show ("General" is always listed, and a search that matches nothing offers "Create new"), so it and its "No matching categories found" string are gone.
- **One error banner everywhere** (P2-08). The new `ShopErrorBanner` replaces the hand-built banners in sign-in, shop setup and the product form, and the rename-merge warning. They now look alike (icon, rounded corners, the same text style), sign-in's message no longer starts with a "⚠️" emoji next to the icon, and each banner is marked for TalkBack to read, as one stop, when it appears (checked by tests, not yet on a device).
- **`ShopDialog` lays out the title and buttons** (P2-08). It gains `title`, `confirmButton` and `dismissButton` slots, and the category dialogs and the language picker use them instead of their own title and button rows. The delete-category dialog's title now sits 16dp above its text, and every one of these dialogs has its buttons 20dp below the content. Dialog titles are now headings for TalkBack.
- **Every text field goes through `ShopTextField`** (P2-08). The category delete dialog's picker was the last raw `OutlinedTextField`; it looks and behaves the same, and new tests open it by touch and with TalkBack and pick a category. `ShopTextField` gains a `fieldModifier` for modifiers that belong on the field itself, such as a dropdown's anchor. The rule test for text fields has no exceptions any more.
- **Categories, the product list and the product form snap to the spacing scale** (P2-07, last part). Their paddings and gaps that were off the scale now use it: form fields sit 12dp apart, the form's error banner and profit preview have 12dp padding, category cards sit 12dp apart, and on phones the product list's top bar is 64dp tall. No padding, gap or spacer outside the theme uses a raw dp any more, and a rule test (`spacing comes from ShopSpacing`) keeps it that way.
- **Sign-in, shop setup, Settings and Staff snap to the spacing scale** (P2-07). Their paddings and gaps that were off the scale now use it: section icons sit 12dp from their titles, every shop setup card has 24dp padding, most gaps of 14 and 18dp became 16dp, and the language dialog no longer has double padding. The rest of the screens follow in the next PR.
- **Shared components snap to the spacing scale** (P2-07). Paddings and gaps in the shared components that were off the scale (6, 10, 14, 22 and 3dp) now use it, and the scale gains a 20dp step; labels sit 8dp above the shared fields, dialogs have 24dp padding, and the product card's badges are slightly more compact. The screens follow in the next PRs.
- **Padding and gaps use the spacing scale** (P2-07). Every padding, gap and spacer that was 4, 8, 12, 16, 24 or 32dp reads `ShopSpacing` (152 calls, 163 values). No visible change; the values not on the scale are unchanged for now.
- **Corner shapes come from the theme** (P2-07). Every rounded corner outside the theme reads `MaterialTheme.shapes`, in the screens and the shared components alike. Two in-between radii now match the rest: the Staff rows (10dp) and the low-stock alert card (14dp) use 12dp.
- **Every screen uses the type scale** (P2-07). Sign-in, shop setup, Categories, the product list and form, Settings and Staff take their text sizes from the theme, so no code outside the theme sets a font size. Text sits tighter, as in the shared components; the sign-in title grows from 22sp to 24sp and the shop name on Settings from 17sp to 18sp. A `caption` style covers small regular-weight notes.
- **Shared components use the type scale** (P2-07). The dialogs, fields, chips, product card, snackbar, empty states, pickers and navigation rail take their text sizes from the theme, with three named styles for the sizes Material has no role for. Most text now gets a line height to match its size instead of inheriting 24sp, so labels, chips and badges sit tighter: the product card is about 7% shorter.
- **The theme sets every colour, type and spacing token** (P2-07, first part). Chip borders and the snackbar no longer use Material's default purple-tinted greys; they use the app's slate colours at the same brightness. The type scale has all fifteen roles, `ShopSpacing` adds a 4dp-grid spacing scale, and the theme stops writing the deprecated status and navigation bar colours, so on Android 7–9 the navigation bar gets back its translucent backdrop. Rule tests now fail on a missing colour or type role, a new `fontSize =` or a new inline corner shape outside the theme.
- **`MainActivity` only starts the app** (P2-05). It is now the splash, the theme and `ShopNavHost` (`ui/navigation/ShopNavHost.kt`), which holds the navigation rail and registers every screen. A Konsist rule (`main activity only hosts the app`) keeps it that way. No visible change.
- **The product form keeps what you typed** (ADR-0007, P2-06). It is its own screen now, a dialog over the product list with its own `ProductFormViewModel`, so rotating the phone or the app being closed in the background no longer clears a half-filled form. Every check before saving (`ProductFormValidator`) is in one place and shows next to the field it concerns, and a product code another product already uses is caught before the save.
- **The product list follows the screen contract** (ADR-0007): its own `ProductListViewModel` instead of one created by the activity. The search and the category filter now survive rotation and the app being closed in the background, and so does an open delete dialog. While a shop's first download runs, the list says "Downloading your products…" instead of offering to add the first product. "View in Products List" from Categories now clears an old search, which could hide the category's products.
- **Sign-in and shop setup follow the screen contract** (ADR-0007), and the session is read from what is saved on the device. A new `SessionViewModel` decides between sign-in, shop setup and the shop from the saved user and shop, and owns the splash and logout; sign-in (`AuthViewModel`) and shop setup (`ShopSetupViewModel`) each have their own ViewModel and only save the user or the shop. What you see:
  - Shop setup now looks up your shops itself, with a loading card. If the lookup fails with an error it says so on setup, with Retry and Log out, and does not offer to create a shop (which could duplicate one). Before, the error showed on sign-in and you had to sign in again.
  - Picking or creating a shop opens the product list at once, while the first download runs; before, setup waited for the download.
  - The shop name and currency you typed on setup survive rotation and the app being closed in the background.
- **The currency list and the category picker slide rows into place when you search**, like the product and staff lists.
- **The Settings screen follows the screen contract** (ADR-0007). It has its own `SettingsViewModel` instead of one created by the activity, draws its own top bar, and its logout, language and delete-account dialogs survive rotation and the app being closed in the background. The CSV export goes through a new `InventoryExporter` that hands the screen a shareable link, so the ViewModel no longer touches files. On tablets the content now stops at 760dp and is centred, as it was meant to. Account deletion works exactly as before. A failed export no longer closes the app; it shows the export error.
- **The quantity and custom-currency fields use the shared text field** (`ShopTextField`), so they look like every other input: the quantity number is 15sp SemiBold instead of 16sp Bold, and the custom currency field is as tall as the others, so its hint no longer gets cut off.
- **Dead code removed**: the currency picker's second, unreachable "no results" branch and its two strings, and `@OptIn(ExperimentalFoundationApi::class)` where the API is stable. `appcompat` stays, because it stores the chosen language on Android 7–12.
- **The Categories screen follows the screen contract** (ADR-0007). It has its own `CategoriesViewModel`, split out of `ProductViewModel`, and draws its own top bar. An open add, rename or delete dialog, with its text and chosen target, survives rotation and the app being closed in the background. Messages after a rename or delete are now shown (they were lost before). Choosing "All" as a name says why it is refused instead of doing nothing.
- **The Staff screen follows the screen contract** (ADR-0007), the first screen to do so. It has its own `StaffViewModel`, split out of `SettingsViewModel`: one state, actions and effects, with the e-mail checks in one tested validator. The typed address and an open add or remove dialog now survive rotation and the app being closed in the background, offline too. The staff list loads when Staff opens, not the first time Settings opens. Messages now queue instead of replacing each other. The list header shows its count as part of one translated sentence, so Bengali shows Bengali digits. On tablets the content now stops at 760dp and is centred, as it was meant to. New: `ShopTopBar`, `ObserveEffects`, kotlinx-collections-immutable, and five Konsist rules for the contract.
- **Navigation uses typed destinations and follows the session.** Screens are `@Serializable` types in two graphs, sign-in and setup on one side and the shop on the other. Only the sign-in state moves the user between them, with a fresh back stack, so Back never leads from the shop to a signed-out screen, and the next account starts with fresh screens. `SessionNavigationTest` covers sign-in, setup, the shop picker, Demo Mode and logout.
- **One look for full-width dialogs.** The product form, the currency picker and the delete-account dialog now use the shared dialog components (`ShopFormDialog`, `ShopDialog`) instead of drawing their own, so they share the same width, corners, border and close button.
- **ViewModels no longer hold a `Context` for Google sign-in.** The account picker runs in the UI (`GoogleSignInLauncher`) and the ViewModels receive its result. Account deletion still checks for a connection and for demo shops before it asks for the Google account.
- **Google sign-in reads the email from `GoogleIdTokenCredential.email`** instead of the deprecated `id`, which removes the deprecation warning from every build. Behaviour is unchanged: it is only the fallback when Firebase returns no email.
- **Standard screen transitions**: going back with the swipe gesture no longer shrinks the page to 70% like a screenshot, and the back arrow no longer does a slow 0.7 s cross-fade. Opening Categories, Settings or Staff slides forward 30 dp with a fade (about 300 ms, Material 3 emphasized easing) and going back slides the other way; the back gesture plays the same slide under the finger. Sign-in, shop setup, logout and the tablet side rail use a quick fade. All of it lives in `ShopMotion` (`ui/theme/Motion.kt`), follows right-to-left layouts, and turns off with Android's "Remove animations" setting.
- **One timing for expanding sections**: the search bar, form errors, low-stock alert, product-code rows and the search field's clear button share `ShopMotion` timing instead of mixed defaults.

### Documentation
- **An add-a-screen playbook and skill** (P2-16). `docs/playbooks/add-a-screen.md` walks through a new screen step by step, from its destination to its tests and docs, with Staff as the worked example; the `add-screen` skill points Claude Code to it. A fresh agent following only the skill built an About screen that passed `qualityGate`. What it tripped on is in the playbook now, and three spots that named Staff or read `Destination.all` from one line were made general, so the next screen needs fewer edits.
- **A definition of done for features**: AGENTS.md section 5 and the PR template add what a feature needs beyond any change (its spec, the screen contract, a test per action, acceptance criteria, ROADMAP).
- **A feature spec template** (`docs/specs/_template.md`) and a short guide to when a feature needs a spec, an ADR, or both (`docs/specs/README.md`).
- **ADR-0007: one contract for every screen.** Route and Screen, one `@Immutable` UiState, a sealed Action, effects through a buffered channel, `UserMessage`, one `hiltViewModel()` per destination, `@Serializable` routes and the tests each screen needs. It names the rule tests for each part; screens move to it in Phase 2.
- **Docs match the code.**
  - AGENTS.md was rewritten: each rule names the test that enforces it, or says "review only", and known violations are listed.
  - CLAUDE.md, `.cursorrules` and the Copilot instructions now point to it.
  - New `docs/architecture/` pages (overview, data and sync, Firestore schema, CI and releases) replace `docs/ARCHITECTURE.md` and `docs/CI_CD_WORKFLOW.md`.
  - New ADR-0006 records the transaction-based stock sync and supersedes ADR-0003.
  - README, CONTRIBUTING, SECURITY and the PR template were trimmed to current facts.
  - The plan for the remaining cleanup is in `docs/modernization/`.
  - New reference docs in `docs/architecture/`: testing, languages and formatting (i18n), design system, glossary.
  - New step-by-step playbooks in `docs/playbooks/`: add a product field, change the Room schema, add a string, screenshot tests.
  - The old sprint plans, V2 specs and reports moved to `docs/archive/`, and ROADMAP.md now shows the real status.

### Tests & CI
- **Every screen has interaction tests.** Six new Compose test files (60 tests) tap through the product list, the product form, Categories, Settings, Staff and sign-in, and check the exact actions each screen sends: search, open and delete a product; field errors and save; add, rename and delete a category with reassignment; currency, export and account deletion; adding and removing staff; Google sign-in and Demo Mode. Shop setup's test now also covers picking a shop.
- **Dependabot runs monthly, with one Gradle PR.** Version updates for Gradle, GitHub Actions and the `firestore-tests` packages now come once a month, and the Gradle libraries arrive in one grouped PR instead of five; the Android Gradle Plugin, Hilt and Google sign-in still come one PR each. Security updates are unchanged.
- **Tests no longer fail later tests at random.** `ProductViewModelFlowTest` left the product list's background work running after it reset the main dispatcher, the Room repository tests could close their database before the repository's startup check had read it, and `RealtimeSyncStartTest` let the repository log through `android.util.Log` on the plain JVM after it ended. Each failure was reported in whichever test ran next (`UncaughtExceptionsBeforeTest`). The ViewModel's scope is now cancelled first, the Room tests wait for the check (`awaitStartupCheck()`), and `RealtimeSyncStartTest` runs under Robolectric. P3-02's injected scope closes the remaining windows. A fourth window closed later: `StockMergeTest` stopped waiting for an edit's background push once it had checked the network, but an offline push then still counts the pending changes, so on a slow CI machine the test could close its database under it (seen on #121). The test now waits until that count has finished.
- **Architecture rules read the code** (Konsist).
  - `ArchitectureRulesTest` checks 14 AGENTS.md rules against the parsed sources: no `Context` or callbacks in ViewModels, no Firebase outside the data layer, theme colors only, shared dialogs and text fields, animated list items, no hardcoded text in composables, money never floating point, Buying/Selling Price terminology.
  - Each rule lists today's known violations and fails if one is fixed but still listed.
  - It replaces five text-search checks.
  - Since P1-05 there are no known violations left for `Context` in ViewModels, palette colours or raw dialogs. The detekt baseline is down to 267 entries.
- **Dependabot watches the Gradle dependencies** (`gradle/libs.versions.toml` and the Gradle wrapper), weekly, in five groups: test libraries; static analysis; Kotlin and KSP; Firebase; AndroidX and Compose. The Android Gradle Plugin, Hilt and Google sign-in come one PR each. Two updates are ignored until the project can take them: Compose rules 0.5 and later (they need detekt 2) and Kotlin 2.5 (Hilt and CodeQL don't support it yet).
- **Claude Code project skills** (`.claude/skills/`): `add-product-field`, `room-migration`, `record-screenshots` and `release`, each an entry point to its playbook. A new [make-a-release playbook](docs/playbooks/make-a-release.md) puts the release steps in order.
- **Claude Code project agents** (`.claude/agents/`): `android-reviewer` reviews a change against AGENTS.md, `migration-reviewer` checks that Room, `firestore.rules` and their tests change together, and `test-writer` writes tests the way `docs/architecture/testing.md` describes.
- **Claude Code project settings** (`.claude/settings.json`). Gate commands run without a permission prompt; `git push`, tags, releases and Firestore deploys always ask; generated schema and baseline-profile files cannot be edited. A hook formats each Kotlin file right after Claude Code edits it.
- **Firebase agent skills** from Google's `firebase/agent-skills`: `firebase-firestore`, `firestore-rules-creation`, `firebase-security-rules-auditor`, `firebase-auth-basics` and `firebase-crashlytics`. They live in `.agents/skills/` (read by Codex), are linked into `.claude/skills/`, and are pinned in `skills-lock.json`; `npx skills install` restores them. AGENTS.md still wins over them: a `firestore.rules` change still needs an ADR and passing emulator tests.
- **The Firestore rules tests must pass before merging.** `Firestore Rules (Emulator)` is now a required check on `main`, next to `Test, Lint & Release Compilation`.
- **Unused imports fail detekt** (`UnusedImports`). 57 that had built up in 18 files were removed.
- **Coverage floors** (Kover). Line coverage of the data layer (41%) and the ViewModels (58%) may not drop below today's level; `quickCheck` and `qualityGate` fail if it does. Generated code is not counted. `./gradlew :app:koverHtmlReportProdDebug` shows the full report.
- **detekt with the Compose rules.** Static analysis (complexity, smells, Compose conventions such as not forwarding ViewModels) runs in `quickCheck`, `qualityGate` and CI. The 277 existing findings are listed in `config/detekt/baseline.xml`.
- **Android Lint is strict.** Any new lint warning fails the build. The 54 issues that existed when this was turned on are listed in `app/lint-baseline.xml`, so they can be fixed one by one. Checks that depend on library release dates are switched off.
- **Formatting is checked.**
  - All Kotlin is formatted by ktlint through Spotless; `./gradlew spotlessApply` applies it.
  - `quickCheck`, `qualityGate` and CI fail on unformatted code. The rules are in `.editorconfig`.
  - The one-time reformat commit is listed in `.git-blame-ignore-revs`.
- **One gate command** (#73). `./gradlew qualityGate` runs unit tests with screenshot verification, lint and the R8 release build. CI and the release workflow run it, and the pre-push hook runs the faster `./gradlew quickCheck` (unit tests and lint).
- **Tests run the real code**: the category list, picker chips, rename-clash check and next product code moved into `CatalogRules`, used by the screens and view models; `CategoryCrudLogicTest`, `CategoryResolutionLogicTest` and `ProductFilterLogicTest` call it instead of private copies. Category reassignment is tested against the real `ProductDao` query on in-memory Room, and "General cannot be deleted" against the view model.
- **Room migrations run in every CI build**: the migration test moved to `src/sharedTest`, so it runs under Robolectric in the unit tests (and still on a device). The mock `execSQL` tests that only checked SQL strings are gone. Debug builds carry the exported schemas for this; release builds do not.
- **GitHub Actions pinned to commit hashes** with the version in a comment; Dependabot keeps them current.
- `deleteCategory` and `renameCategory` lost their unused English `onError` callbacks.
- **Screenshots of an open category.** Three goldens (phone light and dark, landscape tablet) capture the Categories screen with a category open, so its product rows and footer are covered.

### Fixed
- **Google sign-in said "no Google account" when Google refused the app**: Credential Manager reports both with `NoCredentialException`. "No Google account is available on this device" now shows only when Google says so; when Google rejects the app (package name or SHA-1 not registered) the message says Google didn't accept this app's sign-in request; and on Android 14+, which does not say which it is, the message names both possibilities. Sign-in and the re-authentication before account deletion share the mapping (`GoogleSignInErrors`). Translated into English, Bengali and Spanish.
- **Money no longer passes through `Double`**: inventory totals (`InventoryStats`) are Long minor units, `Product` lost its five `Double` money accessors and `fromMajorUnits`, the unused `Double` `saveProduct` overload is gone, and the CSV export formats prices from minor units. The legacy major-unit Firestore fields are read and written through `MinorUnits` (`BigDecimal`); reading them is now exact (a legacy 1.005 becomes 101 minor units, not 100). An architecture test now also rejects floating-point money getters.
- **English-only error messages**: "Product code … is already used", the staff add/remove errors, the export and Demo Mode messages, and the product-form validation errors now come from translated resources (English, Bengali, Spanish). The repository returns typed errors (`ShopErrors.kt`) that view models map to `UiText`; an architecture test forbids `UiText.DynamicString` in view models.
- **Currency change reported success when it was not saved**: it is now written to the cloud first and kept locally only if that worked. Staff (who cannot change the shop document) and an offline owner get a clear message instead of a change the next cloud update silently undid.
- **No Google account on the phone**: sign-in and account deletion now say how to add one instead of showing a raw Credential Manager error.
- **Firestore rules rejected every product write**: `isValidProductData` now allows the `unit`, `lowStockThreshold`, `isDeleted` and `deletedAt` fields written since Room schema v4. `FirestoreRulesSchemaTest` fails the build if the client writes a key the rules do not allow.
- **Edits lost during a cloud push**: `pushPendingChanges` no longer writes the pre-push copy back over the row. Edits or deletions made while a push is in flight stay pending and are uploaded next (`ProductRepositorySyncRaceTest`).
- **Google Play target API**: `compileSdk` and `targetSdk` raised from 34 to 36.
- **Product form buttons unreachable on Android 15+**: with targetSdk 35+, Compose 1.6 sized dialogs to a screen height that includes the system bars, so a tall Add/Edit Product form ran past the bottom of the screen. Dialogs are now capped to the real window height (`dialogMaxHeight()`).
- **Wrong text when deleting a product**: the confirmation said "Remove access for …?" (the staff-removal text). It now has its own message in English, Bengali and Spanish.
- **Plural counts**: "1 Products" and "1 items" now read "1 Product" and "1 item". The translation parity test also checks `<plurals>`.
- **Sign-in sent existing users to "Setup Your Shop"**: the rules denied the staff lookup (`collaborators array-contains <email>`), so every fresh sign-in failed to find its shop. `isCollaborator()` is now a single `in` check that Firestore can prove for that query, and a failed lookup shows an error instead of offering to create a duplicate shop.
- **Logout deleted unsynced changes**: logout now uploads pending changes first. Anything it cannot upload stays on the device for that shop and syncs at the next sign-in to it; the logout dialog says how many changes are unsynced.
- **Shops' local data was not separated**: products now carry a `shopId` (Room schema v5, `MIGRATION_4_5`) and every query is scoped to the signed-in shop, so one shop's changes are never shown in or uploaded to another shop. Rows from before v5 are assigned to the signed-in shop.
- **Account deletion reported success when the account was not deleted**: the user now confirms their Google account first, then cloud data and the Firebase account are deleted in that order. Any failure is reported; success is shown only when everything was deleted. Staff members can now remove themselves from a shop (new rule), which account deletion needs.
- **New shops were filled with demo products**: sample products are only added in Demo Mode.
- **Stock changes from different phones overwrote each other**: every upload wrote the whole product with an absolute quantity, so the last phone to sync won and other sales were lost (even a name-only edit reset the stock). Room schema v6 (`MIGRATION_5_6`) stores the cloud's confirmed stock and this phone's unconfirmed change; uploads run in a Firestore transaction that adds the change to the cloud's current stock (`commitProductChanges`). Cloud snapshots are applied in order and never during an upload. The rules now accept oversold (negative) stock, which shows as Out of Stock and can be kept while editing other fields.

### Performance
- **Baseline Profile**: a new `:baselineprofile` module records cold start, the product list, scrolling and search (on the dev app in Demo Mode) into `app/src/main/generated/baselineProfiles/`, used by both flavors and as a Startup Profile. Macrobenchmark on an Android 16 phone, cold start without compilation vs with the profile: first frame 635 → 435 ms, product list on screen 692 → 471 ms (medians of 10). The module has no prod flavor, so it never installs or uninstalls the real `com.shopkeeper` app.
- **One splash screen**: the system splash (`core-splashscreen`) stays up until the first screen is ready, replacing the Compose splash that followed it. The app calls `reportFullyDrawn()` (`ReportDrawnWhen`) when real content is shown.
- **Search and startup do less work on the main thread**: the product list reads Room once and shares it; filtering, totals and categories run on a background thread; search waits 150 ms after the last keystroke; totals and the search index are rebuilt only when the data changes. The app shell reads only whether the list is ready, so it no longer recomposes on every keystroke. Realtime sync attaches once per shop instead of up to three times at launch, and Firestore snapshots are parsed off the main thread. `SettingsViewModel` (and its staff request) is created when Settings opens, not at launch. Compose strong skipping is on. Measured on an Android 16 phone with 505 products: slow main-thread frames while typing in search roughly halved (11–15 to 6–8 per run).

### Changed
- **Layering**: only `ProductRepository` talks to Cloud Firestore (`firestoreService` is private; shop lookup, shop creation and account-deletion calls moved into it, guarded by an architecture test), and the repository no longer starts an Activity for CSV export. Removed the unused `SettingsViewModel.updateShopName`.
- **Toolchain upgrade**: Gradle 8.6 → 9.9.3, AGP 8.3.2 → 9.5.3 (built-in Kotlin), Kotlin 1.9.23 → 2.4.21 with the Kotlin Compose compiler plugin (strong skipping by default), KSP 2.3.14 (KSP2), Compose BOM 2024.04.01 → 2026.11.01 (Compose 1.13, Material 3 1.5), Hilt 2.60.1, Room 2.8.5, Firebase BoM 35.2.0 (main modules replace the removed `-ktx` ones), and current AndroidX, coroutines and test libraries. `compileSdk` is 37.2 (required by Compose 1.13); `targetSdk` stays 36.
- `animateItemPlacement()` is replaced by `animateItem(fadeInSpec = null, fadeOutSpec = null)` (same slide-only animation); AGENTS.md invariant 8 updated.
- Removed the `dialogMaxHeight()` workaround: Compose 1.13 measures dialogs against their window instead of `Configuration.screenHeightDp`.
- Removed the explicit `protobuf-javalite` 3.25.5 pin; Firestore now brings 4.36.1, which includes the CVE-2024-7254 fix.
- The Gradle daemon needs Java 21 from any vendor (Gradle 9 enforces `gradle-daemon-jvm.properties`); CI, release and CodeQL workflows set up JDK 21. Bytecode still targets Java 17.

### Fixed
- **"Last synced" date did not follow the app language**: it read `Locale.getDefault()` inside a composable (caught by the newer `NonObservableLocale` lint check).

### Tests
- `AppDatabaseMigrationTest` (now in `src/sharedTest`, run on the JVM and on a device): runs the real Room 1→6, 2→6, 4→5 and 5→6 migrations on a device's SQLite and validates the schema.
- `ProductRepositoryShopIsolationTest`, `AccountDeletionTest`, `ShopLookupTest`: shop scoping, logout, account-deletion order and shop lookup failures.
- `ProductViewModelFlowTest`, `RealtimeSyncStartTest`: one Room subscription for the list, search vs totals, no extra sync at launch, realtime sync attached once. `ProductFilterLogicTest` now tests the production `ProductFilter` instead of a copy.
- `StockMergeTest`: several phones sharing a fake cloud: concurrent sales add up, name-only edits keep other phones' stock changes, changes during an upload, new products, pre-v6 rows and oversold stock.
- **Firestore rules tests** (`firestore-tests/`): 28 cases run against the local emulator, in CI as the "Firestore Rules (Emulator)" job. They cover shop lookup at sign-in, shop ownership, staff leaving a shop and product writes, and fail on each of the three rules bugs that reached production.

### Added
- **Open-Source Governance & Community Standards**:
  - `SECURITY.md`: Vulnerability disclosure policy, response timeline, and core security invariants.
  - `CODE_OF_CONDUCT.md`: Contributor Covenant v2.1 community guidelines.
  - `.github/dependabot.yml`: Automated weekly dependency & GitHub Actions version updates.
- **CI/CD and branch protection automation**:
  - Server-side GitHub branch protection on `main` requiring automated CI quality gates.
  - GitHub secret scanning and secret scanning push protection enabled.
  - Automated tag release pipeline ([`.github/workflows/release.yml`](.github/workflows/release.yml)) building release APKs, Google Play AABs, and R8 mapping files.
  - Tracked local pre-push hook (`.githooks/pre-push`) guarding local pushes.

---

## [1.0.0] - 2026-11-01

### Summary
Initial production-ready release of **ShopKeeper**, transforming the application from an MVP prototype into an enterprise-ready, robust, and secure offline-first retail management application for Android.

---

### Added

#### Sprint 0: Tooling Baseline & Test Safety Net
- **Gradle 8.6 Wrapper**: Checked in standardized Gradle wrapper distribution (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`) with executable permissions.
- **Testing Infrastructure**: Integrated modern testing dependencies:
  - `io.mockk:mockk:1.13.10` for idiomatic Kotlin mocking.
  - `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0` for coroutine dispatchers and test scopes.
  - `app.cash.turbine:turbine:1.1.0` for reactive `Flow` and `StateFlow` testing.
  - `androidx.arch.core:core-testing:2.2.0` for architecture component rules.
- **Unit Test Baseline**: Established automated unit tests across business logic:
  - `ProductCalculationTest` for profit, margin, and markup calculations across edge cases.
  - `FormatUtilsTest` for currency formatting and input sanitization.
  - `ProductFilterLogicTest` for search queries and category filtering.
- **CI/CD Pipeline**: Configured GitHub Actions workflow (`.github/workflows/build-apk.yml`) to automatically execute unit tests, run Android Lint, build release APKs and App Bundles (AAB), and archive artifacts.

#### Sprint 1: Security & Data Integrity Foundation
- **Room Safe Migrations**:
  - Configured Room schema export via KSP (`app/schemas/com.shopkeeper.data.local.AppDatabase/`).
  - Implemented safe migration `MIGRATION_2_3` and removed destructive fallback migrations.
  - Added automated `RoomMigrationTest` to verify zero data loss across database upgrades.
- **Monetary Precision Engine**:
  - Migrated floating-point prices (`Double`) to 64-bit integer minor units (`Long` cents) in `Product.kt` and `ProductEntity.kt`.
  - Added `centsToCurrency()` and `currencyToCents()` in `FormatUtils.kt` to eliminate IEEE 754 precision errors.
- **Firestore Batch Write Chunking**:
  - Implemented chunking in `FirestoreService.kt` to cap write batches at 400 operations, protecting against Firestore's 500-operation ceiling.
- **Cloud Firestore Security Rules**:
  - Hardened Firestore security rules with granular read/write access control, owner-based multi-tenant isolation, and staff verification.

#### Sprint 2: Architecture & Reliability Modernization
- **Dagger Hilt Dependency Injection**:
  - Integrated Hilt 2.51.1 across the application lifecycle (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`).
  - Created modular DI containers: `DatabaseModule`, `NetworkModule`, `RepositoryModule`, and `SyncModule`.
- **WorkManager Offline-First Sync Engine**:
  - Replaced ad-hoc coroutine syncing with Android Jetpack `WorkManager` (`SyncWorker`, `WorkManagerSyncScheduler`).
  - Enforced network connectivity constraints, exponential backoff retries, and unique work policies.
- **Android Credential Manager API**:
  - Integrated modern `androidx.credentials:credentials:1.3.0` and `com.google.android.libraries.identity.googleid:googleid:1.1.1` for one-tap Google authentication.
  - Maintained fallback support for legacy Google Play Services Auth.
- **Clean Repository Decoupling**:
  - Refactored `ProductRepository` and `UserSessionRepository` to remove Android `Context` dependencies and accept injected singletons.

#### Sprint 3: Release Engineering & Observability
- **Build Flavors**:
  - Added `dev` flavor (`com.shopkeeper.dev`, app title "ShopKeeper Dev", debug tooling enabled).
  - Added `prod` flavor (`com.shopkeeper`, app title "ShopKeeper", production configuration).
- **R8 Optimization & Resource Shrinking**:
  - Configured `isMinifyEnabled = true` and `isShrinkResources = true` for release builds.
  - Authored comprehensive `proguard-rules.pro` keeping Room schemas, Firestore models, and Hilt entry points while stripping debug logs.
- **Release Signing Architecture**:
  - Created `keystore.properties.example` for secure out-of-tree signing credential storage.
  - Implemented safe fallback to debug keystore for unconfigured local developer and CI builds.
- **Observability**:
  - Integrated Firebase Crashlytics SDK for release error tracking.
  - Integrated `Square LeakCanary 2.14` in `debugImplementation` for automated memory leak detection.

#### Sprint 4: UI/UX Quality, System Standards & Localization
- **Android 15 Edge-to-Edge**:
  - Configured window insets handling with `Modifier.statusBarsPadding()` and `Modifier.navigationBarsPadding()`.
  - Configured night-specific window background in `values-night/themes.xml` (`#0F172A`) to prevent white navigation flashes.
- **Material 3 Dynamic Themes**:
  - Implemented full Light and Dark color schemes in `Theme.kt` with dark-adapted badge containers (`GreenContainerDark`, `AmberContainerDark`, `RedContainerDark`).
  - Introduced `GreenSuccessDark` (`#4ADE80`) mapped to `MaterialTheme.colorScheme.secondary` for high-contrast dark card readability.
- **String Localization**:
  - Migrated 100% of user-facing UI strings to `res/values/strings.xml`.
- **Type-Safe Compose Navigation**:
  - Replaced raw string routes with sealed `Screen` class navigation (`Auth`, `Setup`, `ProductList`, `Category`, `Settings`, `StaffManagement`).

---

### Changed
- **Terminology Standardization**:
  - Standardized terminology across the entire application to **"Buying Price"** (cost price) and **"Selling Price"** (retail price), eliminating legacy inconsistencies ("Purchase Price" and "Sales Price").
  - Updated all screens, dialogs, cards, category summaries, and export headers to reflect this standard.
- **CSV Export Architecture**:
  - Mapped currency symbols to clean ASCII/ISO currency headers (e.g., `$` -> `USD`, `৳` -> `BDT`, `€` -> `EUR`) in `CsvExporter.kt`.
  - Removed UTF-8 Byte Order Mark (BOM) bytes (`0xEF, 0xBB, 0xBF`) to ensure clean rendering in mobile spreadsheet applications (Google Sheets, Microsoft Excel).

---

### Fixed
- **Status Bar Overlap**: Fixed top content clipping beneath the system status bar in `ProductListScreen.kt`.
- **Category Auto-Scroll**: Added `rememberLazyListState()` and reactive scroll positioning in `CategoryChips.kt` to ensure selected categories remain visible.
- **Theme Transition Flash**: Eliminated white window surface flicker during Dark Theme screen transitions by wiring Activity window backgrounds and root `Surface` components.
- **CSV Mojibake**: Resolved Latin-1 character corruption (`à§³`) in mobile spreadsheet viewers when opening exported inventory CSVs.
- **Cell A1 Header Corruption**: Resolved `ï»¿Product Code` display issue in Google Sheets Android.

---

### Security
- Hardened Firestore Security Rules with role-based checks for shop owners and authorized staff members.
- Enforced ProGuard/R8 obfuscation on release builds to protect business logic.
- Keystore credentials, secrets, and private keys strictly isolated from source control.
