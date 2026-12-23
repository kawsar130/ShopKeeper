package com.shopkeeper.architecture

import java.io.File
import org.junit.Test

/**
 * The rules in AGENTS.md, checked against the parsed Kotlin sources (Konsist). The design-system rules
 * (4, 5 and 11) are in [DesignSystemRulesTest]. Each test is named
 * after its rule; AGENTS.md names these tests under "Enforced by".
 *
 * Code that broke a rule when the rule was added is listed in that test's `known` set, with the
 * task that fixes it. A new violation fails the test, and so does a listed one that has been fixed,
 * so the lists only shrink: remove the entry in the PR that fixes it.
 */
class ArchitectureRulesTest {

    private val production = KonsistSources.production
    private val files = KonsistSources.files
    private val uiFiles = KonsistSources.uiFiles
    private val viewModelFiles = KonsistSources.viewModelFiles
    private val viewModels = KonsistSources.viewModels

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
            rule = "ViewModels emit UiText.StringResource or PluralsResource, never UiText.DynamicString (rule 2)",
            violations = viewModelFiles.filter { it.text.contains("UiText.DynamicString(") }
                .map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `composables show no hardcoded text`() {
        // A string literal passed as visible text or as a screen-reader description. Template parts
        // ($name, ${...}) are values, not text; joining translated pieces is `translated text is never joined in code`.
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
    fun `translated text is never joined in code`() {
        // A translated string spliced into a template ("${stringResource(...)} • $x") or joined with +
        // fixes the word order and the separator in English. One format string per sentence instead.
        // A literal with a separator or a required mark ("•", "… *") is the same join by other means,
        // such as a translated string stored in a val first.
        val resource = """(?:pluralStringResource|stringResource)\("""
        val inTemplate = Regex(""""[^"\n]*\$\{$resource""")
        val call = """$resource(?:[^()]|\((?:[^()]|\([^()]*\))*\))*\)"""
        val joined = Regex("""$call\s*\+|\+\s*$resource""")
        val joinLiteral = Regex(""""[^"\n]*(?:•|\s\*)"""")
        val comment = Regex("""//[^\n]*|/\*[\s\S]*?\*/""")
        fun joinsText(code: String) = code.replace(comment, "").let {
            inTemplate.containsMatchIn(it) || joined.containsMatchIn(it) || joinLiteral.containsMatchIn(it)
        }
        assertOnlyKnown(
            rule = "Sentences are one format string, never translated pieces joined in code (rule 2)",
            violations = uiFiles.filter { joinsText(it.text) }.map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `numbers and dates follow the app language`() {
        // Fixed patterns and Locale.US (String.format, "%.1f".format, DecimalFormat, NumberFormat,
        // SimpleDateFormat) and a currency symbol pasted in front by hand. Only ui/util formats; the
        // rest calls formatPrice, formatPercent and formatDateTime (rules 1 and 2, i18n.md).
        val handFormatted = Regex(
            listOf(
                """\.format\(""",
                """DecimalFormat\(""",
                """NumberFormat\.""",
                """SimpleDateFormat\(""",
                """DateTimeFormatter\.""",
                """\$\{?currencySymbol""",
                """currencySymbol\s*\+"""
            ).joinToString("|")
        )
        val comment = Regex("""//[^\n]*|/\*[\s\S]*?\*/""")
        assertOnlyKnown(
            rule = "The UI formats money, numbers and dates with formatPrice/formatPercent/formatDateTime (rules 1, 2)",
            violations = uiFiles.filterNot { it.isIn("ui/util") }
                .filter { handFormatted.containsMatchIn(it.text.replace(comment, "")) }
                .map { it.nameWithExtension },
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
        // The list may wrap onto the next line once it outgrows one; "()" is the only bracket inside it.
        val listed = Regex("""val all: List<Destination> =\s*listOf\(((?:[^()]|\(\))*)\)""").find(destinations)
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

    @Test
    fun `ui files stay under 400 lines`() {
        val maxLines = 400
        assertOnlyKnown(
            rule = "No file in ui/ is over $maxLines lines; split it by what it draws or does (rule 13)",
            violations = uiFiles.map { it.nameWithExtension to it.text.trimEnd('\n').lines().size }
                .filter { (_, lines) -> lines > maxLines }
                .map { (name, lines) -> "$name ($lines lines)" },
            known = emptySet()
        )
    }
}
