package com.shopkeeper.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import org.junit.Assert.fail

/**
 * The app's parsed production sources, read once and shared by the Konsist rule tests
 * ([ArchitectureRulesTest], [DesignSystemRulesTest]).
 */
internal object KonsistSources {
    val production = Konsist.scopeFromProduction(moduleName = "app")

    val files: List<KoFileDeclaration> = production.files.toList()

    val uiFiles = files.filter { it.isIn("ui") }
    val viewModelFiles = files.filter { it.isIn("ui/viewmodel") }
    val outsideTheme = uiFiles.filterNot { it.isIn("ui/theme") }

    val viewModels = production.classes().filter { it.name.endsWith("ViewModel") }
}

/** Whether this file is under `com/shopkeeper/[folder]/`. */
internal fun KoFileDeclaration.isIn(folder: String) = path.contains("/com/shopkeeper/$folder/")

/**
 * Fails unless the code breaking [rule] is exactly [known]. A new violation fails, and so does a
 * listed one that has been fixed, so the known lists only shrink.
 */
internal fun assertOnlyKnown(rule: String, violations: Collection<String>, known: Set<String>) {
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
