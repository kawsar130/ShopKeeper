# Playbook: add or update screenshot tests

Screenshot tests (Roborazzi) render composables under Robolectric and compare them pixel by pixel with approved images ("goldens") in `app/src/test/snapshots/images/`. `./gradlew qualityGate` fails when a screen no longer matches its golden. [testing.md](../architecture/testing.md#kinds-of-tests-and-how-to-write-them) covers how the tests are set up.

## When the UI changed on purpose

1. **Run the gate.** `./gradlew qualityGate`, or faster: `./gradlew verifyRoborazziProdDebug`. The tests that fail are the goldens your change affects.
2. **Look at the differences** in `app/build/outputs/roborazzi/`: `<name>_compare.png` shows the old image, the new one and the difference side by side. Confirm that every difference is one you meant to make.
3. **Re-record only those tests:**
   ```bash
   ./gradlew recordRoborazziProdDebug --tests '*CanonicalComponentsScreenshotTest.productCard*'
   ```
4. **Open every new or changed PNG** under `app/src/test/snapshots/images/` and check it by eye, including the dark, Bengali, Spanish, foldable and tablet versions.
5. **Commit the PNGs** with the code change, and name the visual changes in the PR description.
6. **Run `./gradlew qualityGate` again.** It must pass with the new goldens.

**Never** re-record every test (`recordRoborazziProdDebug` with no `--tests`) to make a failure go away. That hides regressions you didn't mean to make.

## When the UI changed and you didn't mean it to

Fix the code, not the golden. A failure can also come from a dependency update (Compose, Material) changing how things render. Check that the new rendering is acceptable before re-recording, and say so in the PR.

## Adding a screenshot test

1. **Pick the file:**
   - shared components go in `app/src/test/java/com/shopkeeper/ui/screenshot/CanonicalComponentsScreenshotTest.kt`;
   - a screen has its own file, `XScreenScreenshotTest.kt` (`StaffScreenScreenshotTest`); `ScreensScreenshotTest.kt` holds the Categories screen and the shop's navigation.
2. **Write the test:**
   ```kotlin
   @Test
   fun shopSnackbar_error_bengali() {          // componentOrScreen_state_variant
       composeTestRule.setContent {
           ShopKeeperTheme(darkTheme = false) {
               ShopSnackbar(message = stringResource(R.string.error_product_code_taken, "101"), kind = UserMessage.Kind.Error)
           }
       }
       composeTestRule.onRoot().captureScreenshot()
   }
   ```
   - Render a **stateless** composable with fixed data. A ViewModel, the network or the clock would make the image change from run to run.
   - Take text from `stringResource`, so locale variants show real translations.
   - For a locale or device variant, add `@Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)` (or `"es-"`). For a larger screen, use `DeviceQualifiers.FOLDABLE` or `DeviceQualifiers.TABLET` from `ScreenshotTestUtils.kt`.
3. **Choose the variants.** Cover light and dark. Add Bengali if the component shows text that could be long, and a foldable or tablet variant if the layout changes with width.
4. **Record only the new tests** with `--tests '*YourTestName*'`, look at the images, and commit them.

## Notes

- **`OutOfMemoryError` under `qualityGate`:** when several goldens changed, the full run can report them as `OutOfMemoryError` instead of diffs. Run `./gradlew verifyRoborazziProdDebug --tests '*ThatScreenshotTest*'` alone to get the normal compare images.
- The comparison tolerates small rendering differences (`ROBORAZZI_CROSS_PLATFORM_OPTIONS`), so goldens recorded on macOS pass on Linux CI. Don't loosen it to make a test pass.
- **Goldens in the README.** The README shows `productCard_inStock_light`, `categoryScreen_populated_light` and `shopNavigation_tablet_light`. When you re-record them, check the README still looks right.
