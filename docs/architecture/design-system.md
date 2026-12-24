# Design system

What the UI is built from: theme tokens, shared components and motion. Rules 4, 5, 9 and 11 in [AGENTS.md](../../AGENTS.md) say which of these are required. This page describes what exists today, and the gaps tasks P2-07 and P2-08 close.

## Theme (`ui/theme/`)

- **Entry point:** `ShopKeeperTheme(darkTheme = isSystemInDarkTheme())` in `Theme.kt`. Every screen and every screenshot test is wrapped in it. It uses fixed light and dark schemes; there is no Android 12+ dynamic color.
- **Colors (`Color.kt`, `Theme.kt`):**
  - The palette is blue for the brand (`BluePrimary`), green for success and profit (`GreenSuccess`), amber for low-stock warnings (`AmberDeep`), red for errors and deletion (`RedAlert`), and slate neutrals. Each has a dark-surface variant.
  - The light and dark `ColorScheme`s map them onto Material roles (`primary`, `error`, `surface`, …).
  - **Success and warning (`ShopExtendedColors.kt`):** Material 3 has no slot for them, so the theme adds `success`, `onSuccess`, `successContainer`, `onSuccessContainer` and the same four for `warning`. Read them through `MaterialTheme.shopColors.*`. Use the `on…Container` roles for text and icons on the matching container (stock and profit badges). `inverseSuccess` and `inverseError` are for icons on `inverseSurface` (the snackbar): it is dark in the light theme and light in the dark one, so they are the other theme's green and red.
  - **Use the roles.** Read `MaterialTheme.colorScheme.*` and `MaterialTheme.shopColors.*`, never the palette constants, outside `ui/theme/`. Never pick a colour with `isSystemInDarkTheme()`: the theme's `darkTheme` decides, and screenshot tests set it.
  - **Every role is set** in both schemes, including `outlineVariant`, `inverseSurface`, `inversePrimary`, the `surfaceContainer*` levels, `surfaceDim`/`surfaceBright`, `tertiary` (amber), `scrim` and the twelve `*Fixed` roles, so no component falls back to Material's purple baseline. **Text reaches 4.5:1 in both themes** (WCAG AA): each `on…` role on its colour, `onSurfaceVariant` on the surfaces, `primary`, `secondary` and `error` as text on a card, `primary` and `secondary` on `surfaceVariant`, the snackbar's `inverseOnSurface`, and the success and warning pairs. Icons need 3:1; the test checks the snackbar's icons on `inverseSurface`. `ColorContrastTest` checks them. So the dark theme's filled colours (`primary` `BlueBright`, `secondary`, `error`) carry dark text (`Slate900`, `GreenDeepest`), not white. Text on a container uses its `on…Container` role, not the bare colour: `error` on `errorContainer` is only 3.95:1 in light. A button that is disabled while it works (sign-in, Create shop) sets `disabledContainerColor = surfaceVariant` and `disabledContentColor = onSurfaceVariant`, and its text and spinner use `LocalContentColor`, so "Loading…" stays readable. `outlineVariant` is a step darker than `outline` in light, against Material's usual order (`Theme.kt` says why), so choose between them by look. `color schemes set every role` (ArchitectureRulesTest) reads the roles from the library, so a role a Material update adds fails it until it is set.
- **Shapes (`Shape.kt`, `ShopShapes`):**

  | Token | Radius | Used for |
  | :--- | :--- | :--- |
  | `extraSmall` | 6dp | badges, tags |
  | `small` | 8dp | small chips |
  | `medium` | 12dp | text fields, buttons, filter chips, search bar |
  | `large` | 16dp | list cards |
  | `extraLarge` | 24dp | dialogs, bottom sheets |

  Read them through `MaterialTheme.shapes.*`; no code outside `ui/theme` builds a `RoundedCornerShape(...)`, and the rule `shapes come from the theme` keeps it that way. A bottom sheet keeps `ModalBottomSheet`'s default shape, `extraLarge` with top corners only.
- **Typography (`Type.kt`):** all fifteen Material roles, `displayLarge` to `labelSmall`. `titleSmall`, `bodySmall` and `labelMedium` keep Material's values because built-in components use them. Four named styles cover sizes or weights Material has no role for; read them like the roles (`MaterialTheme.typography.fieldLabel`):

  | Style | Size | Used for |
  | :--- | :--- | :--- |
  | `caption` | 11sp | small notes and hints under a field or a row |
  | `fieldLabel` | 13sp SemiBold | the label above a field, small section headings |
  | `bodyCompact` | 13sp | secondary text: dialog and empty-state subtitles, short notes |
  | `fieldText` | 15sp | text typed into a field, the main line of a list row |

  Pick by size, the regular style first and the weighted one second: 11 `caption` or `labelSmall`; 12 `bodySmall` or `labelMedium`; 13 `bodyCompact` or `fieldLabel`; 14 `bodyMedium` or `labelLarge`; 15 `fieldText`; 16 `bodyLarge` or `titleMedium`; 18 `titleLarge`; 20 `headlineSmall`; 24 `headlineMedium`. A text may still set its own weight or color. No code outside `ui/theme` sets `fontSize`; the rule `text sizes come from the typography` keeps it that way. `typography sets every role` checks the scale is complete. New code uses `MaterialTheme.typography.*`; a size with no fitting role gets a named style in `ui/theme`, never a raw `sp`.
- **Spacing (`ShopSpacing.kt`):** `ExtraSmall` 4dp, `Small` 8dp, `Medium` 12dp, `Large` 16dp, `LargePlus` 20dp (inside form dialogs and sheets, around the sign-in and setup cards, and above the buttons of a dialog, an empty state or the sign-in card), `ExtraLarge` 24dp, `Huge` 32dp, for padding, `Arrangement.spacedBy` and `Spacer`s. Three fixed spaces have names of their own: `Hairline` (2dp, between two lines of one item, or to nudge an icon), `LoadingInset` (48dp, around a form's loading spinner) and `FabClearance` (80dp, below a list so the floating button never covers its last item). Every padding, gap and spacer that was one of these values uses the token (152 calls, 163 values). The values that were not on the scale were snapped to it (decided 2026-12-14, done in three PRs), so no padding, gap or spacer outside `ui/theme` has a raw dp. How they snapped, and how to choose for new code: 6dp becomes 8dp between items, or 4dp between an icon and its label and inside small badges; 10dp becomes 12dp, or 8dp in dense rows and chips and between an inline icon (or spinner) and its label; a card's header icon or icon tile sits 12dp from its title; 14dp becomes 12 or 16dp to match the neighbouring cards; 18, 22, 11 and 3dp become 16, 24, 12 and 4dp; 20dp stays, as `LargePlus`. Inside a button, the gap after its icon is Material's `ButtonDefaults.IconSpacing`. A top bar of 48dp icon buttons gets 8dp above and below, so it is 64dp tall like Material's top app bar, and its buttons sit 8dp apart. A row you tap keeps at least 48dp. The rule test `spacing comes from ShopSpacing` fails on a raw dp in a padding, a `spacedBy` gap, a `PaddingValues`, `verticalItemSpacing` or a `Spacer` outside `ui/theme` (a dp kept in a local constant slips past it, so don't); sizes, borders and strokes are not spacing and stay in dp.
- **System bars:** `MainActivity` calls `enableEdgeToEdge()`, which draws the app behind the bars: the status bar is transparent, and so is the navigation bar on Android 10+, where the system adds its own contrast scrim; on Android 7–9 the navigation bar gets a translucent scrim. The theme no longer writes the deprecated `window.statusBarColor`/`navigationBarColor`, which used to clear that scrim. Full-screen composables with their own top bar need `Modifier.statusBarsPadding()`.

## Shared components (`ui/screens/components/`)

Use these instead of writing a new one. If one almost fits, extend it, and add a screenshot test for the new variant.

| Component | Use it for |
| :--- | :--- |
| `ShopDialog` | Any dialog with custom content. Its slots set the layout: `title` at the top in the dialog title style (`titleLarge`, bold, a TalkBack heading; a deletion sets `color = error` on its `Text`), 16dp, the content, 20dp, then `dismissButton` and `confirmButton` at the end, 8dp apart. The category dialogs and the language picker use them. `ShopDialogCard` is its card on its own, for previews. |
| `ShopFormDialog` | Full-width forms and pickers: title, optional subtitle and icon, close button, scrolling content that moves up with the keyboard. Pass `scrollable = false` when the content is a `LazyColumn`. |
| `ShopFormDialogContent` | What `ShopFormDialog` draws, without its window: for a navigation `dialog<…>` destination registered with `ShopFormDialogProperties` (the product form). |
| `ShopConfirmationDialog` | Confirm or cancel prompts, including destructive ones. |
| `ShopCard` | Every card on a screen: flat, `surface`, 1dp `outline` border, `shapes.large` corners (sign-in passes `extraLarge`, the shop rows on setup `medium`). Pass `onClick` when the whole card is one button (the shop rows): TalkBack calls it a button and the ripple follows the corners. Screens never use a raw Material card (rule test); shared components with a look of their own may, such as the dialogs, the snackbar, the product card, the low-stock row and the category sheet's "Create" row. A `Surface` with a border drawn as a card is not caught by the rule: review only. |
| `ShopSectionCard`, `ShopSectionHeader`, `IconBadge` | A card with an icon header: `ShopSectionCard(title, icon, subtitle)` is a `ShopCard` with 16dp padding, the header, 12dp, then the content (the Settings sections; the category cards use `IconBadge` in their own header). `ShopSectionHeader` is the header alone, for cards with other padding or gaps (Staff, shop setup, the Settings profile): an `IconBadge`, the title in bold (`titleMedium`; a TalkBack heading, up to two lines) and an optional `bodySmall` subtitle; `large = true`, for a card that heads a screen (shop setup, the profile), uses `titleLarge` and the 48dp badge. `IconBadge` is the icon on a tinted square: 40dp with small corners, or with `large = true` 48dp with medium corners (setup and the profile); colours as a container and its `on…Container` (`primaryContainer`/`onPrimaryContainer` by default, `secondaryContainer`, `errorContainer`), so the icon stays readable in the dark theme. |
| `ShopEmptyState` | Empty lists, no search results, first-run states. |
| `ShopFilterChip`, `ShopMoreChip` | `ShopFilterChip` picks one of a few values (the product list's and form's categories, the currency symbols, the units): 13sp label, bold when selected, outlined; selected, it fills with `accent` (`primary`, or `secondary` for the units). `ShopMoreChip` ends such a row with a tinted "+ More" or "+ Add" action (an assist chip, so TalkBack reads it as a button). No raw Material chip outside this file (rule test). |
| `ShopErrorBanner` | An error or a warning shown in place (a failed save or sign-in, a rename that will merge two categories): an icon (`ErrorOutline` by default), the message and optional details on `errorContainer`. It is a polite live region, so TalkBack reads it when it appears. Callers keep their own `AnimatedVisibility` and the space around it. |
| `SearchBarComponent` | Every search field. |
| `ShopTextField` | Every text input; it handles the label, the error state and the error message. `textAlign` centres the text where a field sits between controls (the quantity stepper). `fieldModifier` reaches the field itself rather than the column with its label; a read-only dropdown puts its `menuAnchor` there, so TalkBack's double-tap opens the menu (the Categories delete picker). |
| `QuantityUnitRow` | Stock quantity with stepper and unit selector. |
| `SpecCodeInputRow` | The product code field, hidden until the user opens it. |
| `LowStockAlertRow` | The low-stock threshold setting in the product form. |
| `CategoryChips` | Category filter chips on the product list. |
| `CategoryPickerBottomSheet` | Choosing or creating a category in the product form. |
| `CurrencySelector`, `CurrencyPickerDialog` | Choosing the shop currency. |
| `ProductCard` | One product in the list: prices, profit, stock state, edit and delete. |
| `PriceBox` | The product card's Selling and Buying Price: side by side, or stacked when either doesn't fit. |
| `EndOrBelow` | Text with an amount at its end, which moves to its own line when it doesn't fit beside the text. Used by the product rows in an opened category. |
| `ShopTopBar` | The top bar of the shop's inner screens: title, optional back arrow, divider below. Used by Staff, Settings and Categories. |
| `SyncStatusIndicator` | The sync status badge in the top bar and Settings. |
| `ShopSnackbarHost`, `ShopSnackbar` | Snackbars. Show messages with `snackbarHostState.showUserMessage(message, context)`, so the icon and colour follow `UserMessage.Kind`. |

**Gaps:**
- Every text field goes through `ShopTextField` (its rule test has no exceptions), and no hand-built empty state is left (finding U-07).
- About 15 hand-built section cards should become one `ShopCard`. The same goes for the icon badge, error banner, filter chip and top bar (finding U-08, task P2-08).

## Motion (`ui/theme/Motion.kt`, `ShopMotion`)

| API | What it is |
| :--- | :--- |
| `SHORT_MILLIS` (90), `MEDIUM_MILLIS` (300), `FADE_IN_MILLIS` | The only durations. |
| `Emphasized` | Material 3 emphasized easing. |
| `SlideDistance` | 30dp, how far a screen slides. |
| `depth(destination)` | Each screen's level, by `Destination` type: Products 0, Categories and Settings 1, Staff 2. Sign-in and setup have no level. The `when` is exhaustive, so a new screen needs a level to compile. |
| `kind(from, to)` | `Forward`, `Back` or `Fade` for a navigation step; switching sections fades. |
| `screenEnter` / `screenExit` | Screen transitions, set once on the `NavHost`. |
| `expandIn()` / `collapseOut()` | Collapsible sections and error banners, with `AnimatedVisibility`. |
| `iconIn()` / `iconOut()` | Small icons appearing and disappearing. |

- Lazy list items use `Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)`, so items slide on reorder and don't fade.
- A new screen gets a level in `ShopMotion.depth` and a case in `ShopMotionTest`.
- Motion respects Android's "Remove animations" setting.

## Touch targets and accessibility

- Interactive elements are at least 48dp, or 40dp for icons in dense rows, with at least 4dp between targets.
- Icons that carry meaning have a `contentDescription` from `strings.xml`. Decorative icons pass `null`.
- Buttons and fields set a minimum height (`Modifier.heightIn(min = 48.dp)`), never a fixed one, so they grow with the system font size. The one exception is the stock quantity box in `QuantityUnitRow`: it is 48dp to line up with its steppers plus however much its text line grows with the font size, because `OutlinedTextField`'s own 56dp minimum would take over otherwise.
- `icon buttons are at least 40dp` (`DesignSystemRulesTest`) checks the sizes set in each icon button's arguments. The 200% font goldens (`productForm_edit_fontScale2`, `settingsScreen_owner_fontScale2`) show that nothing clips at the largest system font size.
- Text that can grow (labels, amounts) wraps rather than ending in "…" where a cut would hide information, such as a price. An amount must not break in two either: give it enough width of its own (`PriceBox`, `EndOrBelow`, or a full-width `FlowRow` as in the category totals), and check it at 360dp and 200% text (`DeviceQualifiers.SMALL_PHONE`). Where two texts sit at the ends of a `Row` or `FlowRow`, use `SpaceBetweenWithGap` (`ui/theme/`): plain `SpaceBetween` has no minimum gap, so they can touch.

## Adaptive layout

- Medium and expanded widths (600dp and up, read from the window size class by `isWideWindow()` in `ui/util/WindowWidth.kt`, never from the configuration's screen width) show a navigation rail and wider grids; phones show a bottom bar. Both come from `ShopNavigationSuite` (Material's `NavigationSuiteScaffold`). The rail starts with the app's mark and the sync badge; on phones the badge is in the product list's top bar.
- Content is capped so it doesn't stretch across a tablet: the sign-in and shop setup cards at 480dp (`AuthCardMaxWidth`), Settings and Staff at 760dp, the product search at 840dp. Put `widthIn(max = …)` before `fillMaxWidth()`; the other way round the cap never applies.
- A screen whose content can be taller than the window scrolls as a whole (Staff and the setup cards use `verticalScroll`), so nothing gets squeezed in landscape or with large text. The app draws edge to edge, so the window doesn't shrink for the keyboard: a screen with a text field keeps clear of it with `consumeWindowInsets(padding).imePadding()` on its content (Staff does).
- Screenshot tests cover phone, small phone (`DeviceQualifiers.SMALL_PHONE`, for long amounts and large text), foldable (`DeviceQualifiers.FOLDABLE`) and tablet (`DeviceQualifiers.TABLET`).

## When to add a component

Add one when the same piece of UI appears on two or more screens, or when one of the gaps above is being fixed. A new shared component needs four things in the same PR:
- it lives in `ui/screens/components/`;
- it reads only theme tokens;
- it has a screenshot test in `CanonicalComponentsScreenshotTest` (light and dark, plus Bengali if it shows text);
- it has a row in the table above and in AGENTS.md rule 5.
