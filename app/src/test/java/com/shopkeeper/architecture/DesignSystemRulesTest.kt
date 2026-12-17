package com.shopkeeper.architecture

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The design-system rules in AGENTS.md (rule 4: colours, type, shapes and spacing from the theme;
 * rule 5: the shared components; rule 11: list items animate), checked against the parsed sources.
 * The other rules are in [ArchitectureRulesTest]; both follow its known-list convention.
 */
class DesignSystemRulesTest {

    private val files = KonsistSources.files
    private val uiFiles = KonsistSources.uiFiles
    private val outsideTheme = KonsistSources.outsideTheme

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
            known = emptySet()
        )
    }

    @Test
    fun `shapes come from the theme`() {
        assertOnlyKnown(
            rule = "Corner shapes come from MaterialTheme.shapes (ui/theme/Shape.kt); no RoundedCornerShape( " +
                "outside ui/theme (rule 4)",
            violations = uses(outsideTheme, "RoundedCornerShape("),
            known = emptySet()
        )
    }

    @Test
    fun `spacing comes from ShopSpacing`() {
        // A raw dp as a padding, a gap or a Spacer's size, even when the call spans lines or nests one
        // level of parentheses. Sizes, borders and strokes are not spacing and stay as they are.
        // Not caught: a dp held in a local constant (`val Gap = 10.dp`, then `spacedBy(Gap)`). Review that.
        val args = """(?:[^()]|\([^()]*\))*?"""
        val rawDp = """\d+(?:\.\d+)?\.dp"""
        val rawSpacing = Regex(
            """\b(?:padding|absolutePadding|paddingFromBaseline|spacedBy|PaddingValues)\($args$rawDp""" +
                """|\bverticalItemSpacing\s*=\s*$rawDp""" +
                """|\bSpacer\($args\.(?:height|width|size|requiredHeight|requiredWidth|requiredSize)\(\s*$rawDp"""
        )
        assertOnlyKnown(
            rule = "Padding, spacedBy gaps and Spacers use ShopSpacing (ui/theme/ShopSpacing.kt) or a Material " +
                "default such as ButtonDefaults.IconSpacing; no raw dp outside ui/theme. For no space, leave " +
                "the parameter out or use PaddingValues() (rule 4)",
            violations = outsideTheme
                .map { it.nameWithExtension to rawSpacing.findAll(it.text).count() }
                .filter { (_, count) -> count > 0 }
                .map { (name, count) -> "$name=$count" },
            known = emptySet()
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
            known = emptySet()
        )
    }

    @Test
    fun `chips go through ShopFilterChip`() {
        // Elevated variants too, and an import of any Material chip (which also catches an alias).
        val rawChip = Regex(
            """(?<![A-Za-z])(Elevated)?(Filter|Assist|Input|Suggestion)Chip\(""" +
                """|^import androidx\.compose\.material3\.\w*Chip\b""",
            RegexOption.MULTILINE
        )
        assertOnlyKnown(
            rule = "Chips use ShopFilterChip, or ShopMoreChip for the action at the end of a row (rule 5)",
            violations = uiFiles
                .filterNot { it.nameWithExtension == "ShopFilterChip.kt" }
                .filter { rawChip.containsMatchIn(it.text) }
                .map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `screens draw cards with ShopCard`() {
        // Shared components may build their own card (a dialog, the snackbar, the product card);
        // screens use ShopCard, or ShopSectionCard for a card with an icon header.
        val rawCard = Regex(
            """(?<![A-Za-z])(Elevated|Outlined)?Card\(""" +
                """|^import androidx\.compose\.material3\.(Elevated|Outlined)?Card(Defaults)?\b""",
            RegexOption.MULTILINE
        )
        assertOnlyKnown(
            rule = "Screens draw cards with ShopCard or ShopSectionCard (rule 5)",
            violations = outsideTheme
                .filterNot { it.isIn("ui/screens/components") }
                .filter { rawCard.containsMatchIn(it.text) }
                .map { it.nameWithExtension },
            known = emptySet()
        )
    }

    @Test
    fun `icon buttons are at least 40dp`() {
        assertOnlyKnown(
            rule = "An IconButton is at least 40dp (48dp by default; 40dp only in dense rows); no Modifier.size( " +
                "below that in its arguments (rule 9)",
            violations = uiFiles.flatMap { file ->
                smallIconButtonSizes(file.text).map { "${file.nameWithExtension}: IconButton $it.dp" }
            },
            known = emptySet()
        )
    }

    @Test
    fun `the icon button rule sees sizes in nested arguments`() {
        val sample = """
            IconButton(onClick = { change((qty - 1).toString()) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, null, modifier = Modifier.size(20.dp))
            }
            FilledIconButton(onClick = {}, modifier = Modifier.padding(4.dp).size(40.dp)) {}
            IconToggleButton(checked = true, onCheckedChange = {}, modifier = Modifier.size(36.dp)) {}
        """.trimIndent()
        // The Icon's 20dp sits in the trailing lambda, outside the button's arguments, so it doesn't count.
        assertEquals(listOf("32", "36"), smallIconButtonSizes(sample))
    }

    /**
     * Sizes under 40dp set in the argument list of every `…IconButton(` or `…IconToggleButton(` call in
     * [text]. Not caught, so review them: a size held in a constant or `ShopSpacing`, a named `width =`
     * argument, `sizeIn`/`defaultMinSize`, a modifier built outside the call, and an unbalanced parenthesis
     * inside a string in the arguments (it can end the scan early).
     */
    private fun smallIconButtonSizes(text: String): List<String> {
        val size = Regex(
            """\.(?:size|requiredSize|height|requiredHeight|width|requiredWidth)\(\s*(\d+(?:\.\d+)?)\.dp"""
        )
        return Regex("""Icon(?:Toggle)?Button\(""").findAll(text).flatMap { call ->
            size.findAll(argumentsOf(text, call.range.last)).map { it.groupValues[1] }
        }.filter { it.toDouble() < MIN_ICON_BUTTON_DP }.toList()
    }

    /** The text between the parenthesis at [open] and the one that closes it. */
    private fun argumentsOf(text: String, open: Int): String {
        var depth = 0
        for (i in open until text.length) {
            when (text[i]) {
                '(' -> depth++
                ')' -> if (--depth == 0) return text.substring(open + 1, i)
            }
        }
        return text.substring(open + 1)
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
}

private const val MIN_ICON_BUTTON_DP = 40.0
