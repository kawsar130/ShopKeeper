package com.shopkeeper.architecture

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import java.io.File
import org.junit.Assert.fail
import org.junit.Test

/**
 * The rules in AGENTS.md, checked against the parsed Kotlin sources (Konsist). Each test is named
 * after its rule; AGENTS.md names these tests under "Enforced by".
 *
 * Code that broke a rule when the rule was added is listed in that test's `known` set, with the
 * task that fixes it. A new violation fails the test, and so does a listed one that has been fixed,
 * so the lists only shrink: remove the entry in the PR that fixes it.
 */
class ArchitectureRulesTest {

    private val production = Konsist.scopeFromProduction(moduleName = "app")

    private val files: List<KoFileDeclaration> = production.files.toList()

    private fun KoFileDeclaration.isIn(folder: String) = path.contains("/com/shopkeeper/$folder/")

    private val uiFiles = files.filter { it.isIn("ui") }
    private val viewModelFiles = files.filter { it.isIn("ui/viewmodel") }
    private val outsideTheme = uiFiles.filterNot { it.isIn("ui/theme") }

    private val viewModels = production.classes().filter { it.name.endsWith("ViewModel") }

    /** Fails unless the code breaking [rule] is exactly [known]. */
    private fun assertOnlyKnown(rule: String, violations: Collection<String>, known: Set<String>) {
        val found = violations.toSortedSet()
        val new = found - known
        val fixed = known - found
        if (new.isEmpty() && fixed.isEmpty()) return
        fail(
            buildString {
                appendLine("Rule: $rule (see AGENTS.md)")
                if (new.isNotEmpty()) appendLine("New violations, fix them: $new")
                if (fixed.isNotEmpty()) appendLine("Fixed, so remove them from the known list in this test: $fixed")
            }
        )
    }

    @Test
    fun `view models do not use Android Context`() {
        assertOnlyKnown(
            rule = "ViewModels take no Context (rule 3)",
            violations = viewModelFiles.filter { file -> file.imports.any { it.name == "android.content.Context" } }
                .map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `view model functions take no callbacks`() {
        assertOnlyKnown(
            rule = "ViewModels take no callbacks; results come back as state or effects (rule 3)",
            violations = viewModels.flatMap { vm ->
                vm.functions().filterNot { it.hasPrivateModifier }
                    .filter { fn -> fn.parameters.any { it.type.text.contains("->") } }
                    .map { "${vm.name}.${it.name}" }
            },
            known = emptySet()
        )
    }

    @Test
    fun `view models expose no mutable flows`() {
        assertOnlyKnown(
            rule = "ViewModels expose read-only StateFlow/Flow, never MutableStateFlow or MutableSharedFlow",
            violations = viewModels.flatMap { vm ->
                vm.properties().filterNot { it.hasPrivateModifier }
                    .filter { prop -> prop.type?.text?.startsWith("Mutable") == true }
                    .map { "${vm.name}.${it.name}" }
            },
            known = emptySet()
        )
    }

    @Test
    fun `view models send effects through a channel, not a SharedFlow`() {
        assertOnlyKnown(
            rule = "One-time effects go through Channel(BUFFERED).receiveAsFlow(), which keeps an effect until " +
                "the screen collects it; a SharedFlow drops it when nothing collects (ADR-0007 part 4)",
            // The file, not the property type: `val effects: Flow<X> = mutableSharedFlow` is the same loss.
            violations = viewModelFiles.filter { it.text.contains("MutableSharedFlow") }.map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `view model functions take no File`() {
        val file = Regex("""\bFile\b""")
        assertOnlyKnown(
            rule = "ViewModels take no File, in any form (java.io.File, List<File>); the route turns files into " +
                "share intents (rule 3)",
            violations = viewModels.flatMap { vm ->
                vm.functions().filterNot { it.hasPrivateModifier }
                    .filter { fn -> fn.parameters.any { file.containsMatchIn(it.type.text) } }
                    .map { "${vm.name}.${it.name}" }
            },
            known = emptySet()
        )
    }

    @Test
    fun `screens take state, not ViewModels, Context or flows`() {
        val forbidden = Regex("""ViewModel|\bContext\b|\bFlow<|StateFlow<|SharedFlow<""")
        val screens = uiFiles.flatMap { it.functions(includeNested = false) }
            .filter { fn -> fn.name.endsWith("Screen") && fn.annotations.any { it.name == "Composable" } }
        assertOnlyKnown(
            rule = "XScreen is stateless: it takes the UiState and onAction, never a ViewModel (directly or " +
                "through a provider lambda), a Context or a Flow; XRoute owns the ViewModel (ADR-0007 part 1)",
            violations = screens.filter { fn -> fn.parameters.any { forbidden.containsMatchIn(it.type.text) } }
                .map { it.name },
            known = emptySet()
        )
    }

    @Test
    fun `ui states are immutable`() {
        assertOnlyKnown(
            rule = "Classes named *UiState are annotated @Immutable (ADR-0007 part 2)",
            violations = production.classes().filter { it.name.endsWith("UiState") }
                .filterNot { cls -> cls.annotations.any { it.name == "Immutable" } }
                .map { it.name },
            known = emptySet()
        )
    }

    @Test
    fun `view models come from hiltViewModel, not by viewModels`() {
        // Every other way to get a ViewModel: by viewModels() (with or without a type), activityViewModels,
        // ViewModelProvider, or hiltViewModel(...) with an argument such as another screen's store owner.
        val otherWays = Regex(
            listOf(
                """by viewModels\b""",
                """\bviewModels<""",
                "activityViewModels",
                """ViewModelProvider\(""",
                """hiltViewModel(<\w+>)?\(\s*\w"""
            ).joinToString("|")
        )
        val sessionViewModel = Regex("""SessionViewModel by viewModels|viewModels<SessionViewModel>""")
        assertOnlyKnown(
            rule = "Each destination gets its own ViewModel with hiltViewModel() in its route; only SessionViewModel " +
                "is created by the activity (ADR-0007 part 6)",
            violations = uiFiles.flatMap { file ->
                file.text.lines().filter { otherWays.containsMatchIn(it) && !sessionViewModel.containsMatchIn(it) }
                    .map { "${file.nameWithExtension}: ${it.trim()}" }
            },
            known = emptySet()
        )
    }

    @Test
    fun `view models emit only string resources`() {
        assertOnlyKnown(
            rule = "ViewModels emit UiText.StringResource, never UiText.DynamicString (rule 2)",
            violations = viewModelFiles.filter { it.text.contains("UiText.DynamicString(") }
                .map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `composables show no hardcoded text`() {
        // A string literal passed as visible text or as a screen-reader description. Template parts
        // ($name, ${...}) are values, not text; joining translated pieces is finding U-10 (P2-10).
        val textArgument = """(?:Text\(\s*(?:text\s*=\s*)?|contentDescription\s*=\s*)"""
        val literal = Regex("""(?<![A-Za-z])$textArgument"((?:[^"\\]|\\.)*)"""")
        // A "${" left open means the literal was cut at a string nested inside the template.
        val templatePart = Regex("""\$\{[^}]*\}|\$\{.*$|\$[A-Za-z_]\w*""")
        fun hasHardcodedText(code: String) = literal.findAll(code).any { match ->
            match.groupValues[1].replace(templatePart, "").any { it.isLetter() }
        }
        val composables = uiFiles.flatMap { it.functions(includeNested = true) }
            .filter { fn -> fn.annotations.any { it.name == "Composable" } }
            .filterNot { fn -> fn.annotations.any { it.name == "Preview" } }
        assertOnlyKnown(
            rule = "User-facing text comes from strings.xml, never a literal in a composable (rule 2)",
            violations = composables.filter { hasHardcodedText(it.text) }.map { it.name },
            known = emptySet()
        )
    }

    @Test
    fun `only the data layer and DI use Firebase`() {
        assertOnlyKnown(
            rule = "Only the data layer talks to Firebase (rule 6)",
            violations = files.filterNot { it.isIn("data") || it.isIn("di") }
                .filter { file -> file.imports.any { it.name.startsWith("com.google.firebase.") } }
                .map { it.nameWithExtension },
            known = setOf(
                // P3-05 adds an AuthRepository.
                "AuthViewModel.kt",
                "SettingsViewModel.kt",
                // A-17: CrashLogger is unused; P3-03 wires it into the data layer or deletes it.
                "CrashLogger.kt"
            )
        )
    }

    @Test
    fun `ui never talks to FirestoreService`() {
        assertOnlyKnown(
            rule = "The UI reads Room through repositories, never Firestore (rule 6)",
            violations = uiFiles.filter { file ->
                file.imports.any { it.name == "com.shopkeeper.data.remote.FirestoreService" } ||
                    file.text.contains("firestoreService")
            }.map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `ui uses theme colors, not palette constants`() {
        val palette = files.single { it.isIn("ui/theme") && it.nameWithExtension == "Color.kt" }
            .properties().map { "com.shopkeeper.ui.theme.${it.name}" }.toSet()
        assertOnlyKnown(
            rule = "Colors come from MaterialTheme.colorScheme; no palette constants or Color(0x...) " +
                "outside ui/theme (rule 4)",
            violations = outsideTheme.filter { file ->
                file.imports.any { it.name in palette } || file.text.contains("Color(0x")
            }.map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `color schemes set every role`() {
        // Every role ColorScheme has (its getters, `getPrimary-0d7_KjU`), read from the library, so a
        // role a Material update adds shows up here.
        val roles = ColorScheme::class.java.methods
            .filter { it.name.startsWith("get") && it.returnType == java.lang.Long.TYPE }
            .map { it.name.removePrefix("get").substringBefore('-').replaceFirstChar(Char::lowercase) }
            .toSet()
        val theme = files.single { it.isIn("ui/theme") && it.nameWithExtension == "Theme.kt" }.text
        val violations = listOf("lightColorScheme", "darkColorScheme").flatMap { scheme ->
            val body = Regex("""$scheme\((.*?)\n\)""", RegexOption.DOT_MATCHES_ALL).find(theme)?.groupValues?.get(1)
            val set = Regex("""^\s*(\w+) =""", RegexOption.MULTILINE).findAll(body.orEmpty())
                .map { it.groupValues[1] }.toSet()
            (roles - set).map { "$scheme.$it" }
        }
        assertOnlyKnown(
            rule = "Theme.kt sets every ColorScheme role in both schemes, so no component falls back to " +
                "Material's purple baseline (rule 4)",
            violations = violations,
            known = emptySet()
        )
    }

    @Test
    fun `typography sets every role`() {
        // The standard roles (getDisplayLarge…getLabelSmall). The *Emphasized styles belong to Material's
        // Expressive components, which the app does not use.
        val roles = Typography::class.java.methods
            .filter { it.name.startsWith("get") && it.returnType == TextStyle::class.java }
            .map { it.name.removePrefix("get").replaceFirstChar(Char::lowercase) }
            .filterNot { it.endsWith("Emphasized") }
            .toSet()
        val type = files.single { it.isIn("ui/theme") && it.nameWithExtension == "Type.kt" }.text
        val body = Regex("""= Typography\((.*?)\n\)""", RegexOption.DOT_MATCHES_ALL).find(type)?.groupValues?.get(1)
        val set = Regex("""^ {4}(\w+) = TextStyle""", RegexOption.MULTILINE).findAll(body.orEmpty())
            .map { it.groupValues[1] }.toSet()
        assertOnlyKnown(
            rule = "Type.kt sets every Typography role, so no text falls back to Material's defaults (rule 4)",
            violations = roles - set,
            known = emptySet()
        )
    }

    /** "File.kt=3" for every file in [scope] that contains [text], with how many times. */
    private fun uses(scope: List<KoFileDeclaration>, text: String) = scope
        .map { it.nameWithExtension to it.text.split(text).size - 1 }
        .filter { (_, count) -> count > 0 }
        .map { (name, count) -> "$name=$count" }

    @Test
    fun `text sizes come from the typography`() {
        assertOnlyKnown(
            rule = "Text sizes come from MaterialTheme.typography (ui/theme/Type.kt); no fontSize = outside " +
                "ui/theme. A size with no fitting role gets a named style there (rule 4)",
            violations = uses(outsideTheme, "fontSize ="),
            // P2-07: moved to the type scale file by file. Each entry is a file and its count, so a count can
            // only go down: lower it (or remove the entry) in the PR that removes uses.
            known = setOf(
                "AdaptiveNavigationShell.kt=4", "AuthScreen.kt=6", "CategoriesScreen.kt=11", "CategoryDialogs.kt=7",
                "CategoryPickerBottomSheet.kt=8", "CurrencySelector.kt=7", "LowStockAlertRow.kt=3", "ProductCard.kt=9",
                "ProductFormScreen.kt=3", "ProductListScreen.kt=4", "ProfitPreviewBox.kt=4", "QuantityUnitRow.kt=4",
                "SearchBarComponent.kt=2", "SettingsDialogs.kt=2", "SettingsScreen.kt=4", "SettingsSections.kt=12",
                "ShopDialog.kt=6", "ShopEmptyState.kt=3", "ShopSetupCards.kt=13", "ShopSnackbar.kt=1",
                "ShopTextField.kt=4", "ShopTopBar.kt=1", "SpecCodeInputRow.kt=3", "StaffDialogs.kt=2",
                "StaffScreen.kt=8"
            )
        )
    }

    @Test
    fun `shapes come from the theme`() {
        assertOnlyKnown(
            rule = "Corner shapes come from MaterialTheme.shapes (ui/theme/Shape.kt); no RoundedCornerShape( " +
                "outside ui/theme and the shared components in ui/screens/components (rule 4)",
            violations = uses(outsideTheme.filterNot { it.isIn("ui/screens/components") }, "RoundedCornerShape("),
            // P2-07: moved to MaterialTheme.shapes file by file; counts only go down, as above.
            known = setOf(
                "AuthScreen.kt=3", "CategoriesScreen.kt=4", "CategoryDialogs.kt=3", "ProductFormScreen.kt=3",
                "ProfitPreviewBox.kt=2", "SettingsScreen.kt=1", "SettingsSections.kt=11", "ShopSetupCards.kt=6",
                "StaffScreen.kt=4"
            )
        )
    }

    @Test
    fun `dialogs go through ShopDialog`() {
        val raw = setOf("androidx.compose.ui.window.Dialog", "androidx.compose.material3.AlertDialog")
        assertOnlyKnown(
            rule = "Dialogs use ShopDialog or ShopConfirmationDialog (rule 5)",
            violations = uiFiles.filterNot { it.nameWithExtension == "ShopDialog.kt" }
                .filter { file -> file.imports.any { it.name in raw } }
                .map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `text fields go through ShopTextField`() {
        val textField = Regex("""(?<![A-Za-z])(Outlined)?TextField\(""")
        assertOnlyKnown(
            rule = "Text input uses ShopTextField; search uses SearchBarComponent (rule 5)",
            violations = uiFiles
                .filterNot { it.nameWithExtension in setOf("ShopTextField.kt", "SearchBarComponent.kt") }
                .filter { textField.containsMatchIn(it.text) }
                .map { it.nameWithExtension },
            // The delete dialog's read-only target picker, moved out of the old CategoryScreen.kt
            // unchanged when Categories migrated; P2-08 moves it to ShopTextField.
            known = setOf("CategoryDialogs.kt")
        )
    }

    @Test
    fun `lazy list items animate`() {
        val itemsCall = Regex("""(?<![A-Za-z.])items(Indexed)?\(""")
        assertOnlyKnown(
            rule = "Lazy list items use Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null) (rule 11)",
            violations = uiFiles.filter { file ->
                itemsCall.findAll(file.text).count() > Regex("""animateItem\(""").findAll(file.text).count()
            }.map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `navigation uses typed destinations, not route strings`() {
        val patterns = mapOf(
            "reads .route" to Regex("""\.route\b"""),
            "declares a route: String" to Regex("""\broute\s*:\s*String\b"""),
            // Also with a named argument: navigate(route = "x").
            "passes a string route" to Regex("""\b(navigate|composable|popUpTo|navigation)\(\s*(\w+\s*=\s*)?"""")
        )
        assertOnlyKnown(
            rule = "Routes are @Serializable destination types (ui/navigation/Destinations.kt); " +
                "no code in ui/ builds, reads or compares a route string (ADR-0007 part 9)",
            violations = uiFiles.flatMap { file ->
                patterns.filterValues { it.containsMatchIn(file.text) }.keys.map { "${file.nameWithExtension} $it" }
            },
            known = emptySet()
        )
    }

    @Test
    fun `every destination is listed and has a screen`() {
        val destinations = files.single { it.nameWithExtension == "Destinations.kt" }.text
        // Screens are data objects; a screen with arguments (the product form) is a data class.
        val declared = Regex("""data (?:object|class) (\w+)(?:\([^)]*\))? : Destination\b""").findAll(destinations)
            .map { it.groupValues[1] }.toSet()
        val listed = Regex("""val all: List<Destination> = listOf\((.*)\)""").find(destinations)
            ?.groupValues?.get(1)?.split(",")?.map { it.trim().removeSuffix("()") }?.toSet().orEmpty()
        // A dialog destination (the product form) registers with dialog<…> instead of composable<…>.
        val registered = uiFiles.flatMap { file ->
            Regex("""(?:composable|dialog)<Destination\.(\w+)>""").findAll(file.text).map { it.groupValues[1] }.toList()
        }
        val notListed = declared.filterNot { it in listed }.map { "$it is not in Destination.all" }
        val notRegisteredOnce = declared.filter { name -> registered.count { it == name } != 1 }
            .map { name -> "$name has ${registered.count { it == name }} screens" }
        assertOnlyKnown(
            rule = "Every Destination is in Destination.all, so toDestination() finds it, and the app " +
                "registers exactly one screen for it (ADR-0007 part 9)",
            violations = notListed + notRegisteredOnce,
            known = emptySet()
        )
    }

    @Test
    fun `main activity only hosts the app`() {
        val activity = files.single { it.nameWithExtension == "MainActivity.kt" }
        val maxLines = 120
        val lines = activity.text.lines().size
        // A call on a ViewModel (`sessionViewModel.logout(`) or a reference to one (`sessionViewModel::logout`)
        // is business wiring; reading a value is not.
        val viewModelCall = Regex("""\w*[vV]iewModel(?:\.\w+\(|::\w+)""")
        assertOnlyKnown(
            rule = "MainActivity holds only the splash, edge-to-edge, the theme and ShopNavHost: no composables " +
                "of its own, no ViewModel calls, under $maxLines lines. Screens are registered in " +
                "ui/navigation/ShopNavHost.kt (ADR-0007 part 9)",
            violations = buildList {
                activity.functions(includeNested = true)
                    .filter { fn -> fn.annotations.any { it.name == "Composable" } }
                    .forEach { add("composable ${it.name}") }
                viewModelCall.findAll(activity.text).forEach { add("call ${it.value}") }
                if (lines >= maxLines) add("$lines lines")
            },
            known = emptySet()
        )
    }

    @Test
    fun `money is never floating point`() {
        val moneyName = Regex("(price|minor|amount|cost|profit)", RegexOption.IGNORE_CASE)
        val floating = setOf("Double", "Float", "Double?", "Float?")
        val scope = files.filter { it.isIn("data") || it.isIn("ui") }

        // Percentages such as profitMarginPercentage are ratios, not money, and may be Double.
        fun isMoney(name: String) = moneyName.containsMatchIn(name) && !name.contains("percent", ignoreCase = true)
        val properties = scope.flatMap { it.properties(includeNested = true) }
            .filter { isMoney(it.name) && it.type?.text in floating }
            .map { "${it.name}: ${it.type?.text}" }
        val parameters = scope.flatMap { it.functions(includeNested = true) }
            .flatMap { fn -> fn.parameters.map { fn.name to it } }
            .filter { (_, p) -> isMoney(p.name) && p.type.text in floating }
            .map { (fn, p) -> "$fn(${p.name}: ${p.type.text})" }
        assertOnlyKnown(
            rule = "Money is Long minor units, never Double or Float (rule 1)",
            violations = properties + parameters,
            known = emptySet()
        )
    }

    @Test
    fun `room entities have no floating-point columns`() {
        assertOnlyKnown(
            rule = "Room entities store money and quantities without Double or Float (rule 1)",
            violations = production.classes().filter { cls -> cls.annotations.any { it.name == "Entity" } }
                .flatMap { entity ->
                    entity.properties().filter { it.type?.text?.removeSuffix("?") in setOf("Double", "Float") }
                        .map { "${entity.name}.${it.name}" }
                },
            known = emptySet()
        )
    }

    @Test
    fun `ui text says Buying Price and Selling Price`() {
        val strings = listOf(File("src/main/res/values/strings.xml"), File("app/src/main/res/values/strings.xml"))
            .first { it.exists() }
        val retired = Regex("purchase price|sales price", RegexOption.IGNORE_CASE)
        assertOnlyKnown(
            rule = "English UI text says \"Buying Price\" and \"Selling Price\", " +
                "never \"Purchase Price\" or \"Sales Price\" (rule 10)",
            violations = strings.readLines().filter { retired.containsMatchIn(it) }.map { it.trim() },
            known = emptySet()
        )
    }
}
