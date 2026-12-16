# Playbook: add or change user-facing text

Every word the user sees comes from `strings.xml`, in English, Bengali and Spanish. [i18n.md](../architecture/i18n.md) explains why.

## Steps

1. **Name the key** after where the text appears and what it is, in snake case: `product_form_supplier_label`, `staff_add_failed`, `price_too_large_error`. Check that no existing key already says the same thing (`grep -n "supplier" app/src/main/res/values/strings.xml`).
2. **Add the English text** to `app/src/main/res/values/strings.xml`.
   - Use positional placeholders for values: `<string name="product_toast_deleted">Deleted %1$s</string>`.
   - For counts, use plurals:
     ```xml
     <plurals name="category_item_count">
         <item quantity="one">%1$d item</item>
         <item quantity="other">%1$d items</item>
     </plurals>
     ```
   - Write the whole sentence in one string. Never join pieces in code: `+ " *"`, `" • "` and `"$count $unit"` all break word order in other languages.
   - Say "Buying Price" and "Selling Price", never "Purchase Price" or "Sales Price".
3. **Add the same key, translated,** to `values-bn/strings.xml` and `values-es/strings.xml`.
   - Keep the placeholders and their numbers exactly.
   - For plurals, give each quantity the language needs: Bengali uses `one` and `other`; Spanish uses `one`, `many` and `other`.
   - If you can't translate it well, add your best translation and ask for review in the PR. Never leave the key out: the parity test fails, and users would see English.
4. **Use it.**
   - In a composable: `stringResource(R.string.key, args…)` or `pluralStringResource(R.plurals.key, count, count)`.
   - In a ViewModel: emit `UiText.StringResource(R.string.key, args…)`, or `UiText.PluralsResource(R.plurals.key, count, args…)` for a count. For a snackbar, wrap it in `UserMessage.success(...)`, `.error(...)` or `.info(...)`. Never emit a `String` or `UiText.DynamicString`.
   - For an icon's `contentDescription`: a string resource. Use `null` if the icon is decorative.
5. **Check long text.** If the string appears on a screen with a screenshot test, look at the Bengali and Spanish screenshots for overflow and re-record any that changed ([record-screenshots.md](record-screenshots.md)). Add a Bengali or Spanish screenshot if the screen has none and the text is long.
6. **Check:** `./gradlew qualityGate`. `all supported locales must have 100 percent string translation parity with default strings xml` fails if any locale is missing the key.

## Changing or removing text

- **Changing wording:** update all three locales in the same PR.
- **Removing a string:** delete it from all three files and remove every usage. Lint does not flag unused strings yet (task P1-01 turns that check on), so search for the key yourself.
- **Changing what a placeholder holds,** or its order: update every locale, since translations may reorder placeholders.
