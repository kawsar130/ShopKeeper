package com.shopkeeper.architecture

import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.viewmodel.AuthUiState
import com.shopkeeper.ui.viewmodel.AuthViewModel
import com.shopkeeper.ui.viewmodel.CategoriesViewModel
import com.shopkeeper.ui.viewmodel.ProductListViewModel
import com.shopkeeper.ui.viewmodel.SessionViewModel
import com.shopkeeper.ui.viewmodel.SettingsViewModel
import com.shopkeeper.ui.viewmodel.ShopSetupUiState
import com.shopkeeper.ui.viewmodel.ShopSetupViewModel
import com.shopkeeper.ui.viewmodel.StaffViewModel
import java.io.File
import java.lang.reflect.Modifier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Machine-enforced architectural guardrails for agentic and human development.
 * Any pull request or automated commit that attempts to violate core architectural
 * invariants will immediately fail this test suite during pre-push or CI.
 */
class ArchitectureInvariantsTest {

    private val domainModelClasses = listOf(
        Product::class.java,
        ShopInfo::class.java
    )

    @Test
    fun `monetary fields in data models must be Long minor units`() {
        domainModelClasses.forEach { modelClass ->
            for (field in modelClass.declaredFields) {
                if (Modifier.isStatic(field.modifiers)) continue

                val name = field.name.lowercase()
                val isMonetaryField = name.endsWith("minor") || name.endsWith("cents")

                if (isMonetaryField) {
                    val isLong = field.type == java.lang.Long.TYPE || field.type == java.lang.Long::class.java
                    assertTrue(
                        "Architecture Violation: Model '${modelClass.simpleName}' field '${field.name}' " +
                            "must be 64-bit Long minor units (cents), found: ${field.type.simpleName}.",
                        isLong
                    )
                }
            }
        }
    }

    @Test
    fun `inventory viewmodels must observe Room SSOT via Repositories and never reference Firestore directly`() {
        val forbiddenTypes = listOf(
            "com.google.firebase.firestore.FirebaseFirestore",
            "com.shopkeeper.data.remote.FirestoreService"
        )

        val vmClass = ProductListViewModel::class.java

        // Check constructor parameters
        for (constructor in vmClass.constructors) {
            for (paramType in constructor.parameterTypes) {
                assertFalse(
                    "Architecture Violation: Inventory ViewModel '${vmClass.simpleName}' accepts forbidden remote type " +
                        "'${paramType.name}' in constructor. UI must observe Room SSOT via Repository.",
                    forbiddenTypes.contains(paramType.name)
                )
            }
        }

        // Check declared fields
        for (field in vmClass.declaredFields) {
            assertFalse(
                "Architecture Violation: Inventory ViewModel '${vmClass.simpleName}' declares field '${field.name}' " +
                    "of forbidden remote type '${field.type.name}'.",
                forbiddenTypes.contains(field.type.name)
            )
        }
    }

    @Test
    fun `format utilities must never accept floating-point types`() {
        val formatUtilsClass = Class.forName("com.shopkeeper.ui.util.FormatUtilsKt")
        for (method in formatUtilsClass.declaredMethods) {
            for (paramType in method.parameterTypes) {
                val isFloatingPoint = paramType == java.lang.Double.TYPE ||
                    paramType == java.lang.Double::class.java ||
                    paramType == java.lang.Float.TYPE ||
                    paramType == java.lang.Float::class.java
                assertFalse(
                    "Architecture Violation: FormatUtils method '${method.name}' accepts floating-point type '${paramType.simpleName}'. " +
                        "All monetary formatting must strictly operate on 64-bit Long minor units.",
                    isFloatingPoint
                )
            }
        }
    }

    @Test
    fun `viewmodels must never expose raw String flows for user-facing feedback - must use UiText`() {
        val viewModelClasses = listOf(
            ProductListViewModel::class.java,
            SettingsViewModel::class.java,
            AuthViewModel::class.java,
            ShopSetupViewModel::class.java,
            SessionViewModel::class.java,
            StaffViewModel::class.java,
            CategoriesViewModel::class.java
        )

        for (vm in viewModelClasses) {
            for (field in vm.declaredFields) {
                val genericName = field.genericType.typeName
                val isFlow = genericName.contains("StateFlow") || genericName.contains("SharedFlow")
                val isStringFlow = genericName.contains("<java.lang.String>") || genericName.contains("<kotlin.String>")
                val isFeedbackField = field.name.contains("message", ignoreCase = true) ||
                    field.name.contains("toast", ignoreCase = true) ||
                    field.name.contains("error", ignoreCase = true)

                if (isFlow && isFeedbackField) {
                    assertFalse(
                        "Architecture Violation: ViewModel '${vm.simpleName}' exposes raw String flow '${field.name}'. " +
                            "All user-facing feedback must strictly use typed UiText.",
                        isStringFlow
                    )
                }
            }
        }
    }

    @Test
    fun `auth and shop setup errors are typed UiText`() {
        for (stateClass in listOf(AuthUiState::class.java, ShopSetupUiState::class.java)) {
            val errorType = stateClass.getDeclaredField("error").type
            assertTrue(
                "Architecture Violation: ${stateClass.simpleName}.error must be UiText, found: ${errorType.simpleName}",
                errorType.name == "com.shopkeeper.ui.util.UiText"
            )
        }
    }

    @Test
    fun `all supported locales must have 100 percent string translation parity with default strings xml`() {
        val projectDir = File(System.getProperty("user.dir") ?: ".")
        val resDir = if (File(projectDir, "src/main/res").exists()) {
            File(projectDir, "src/main/res")
        } else {
            File(projectDir, "app/src/main/res")
        }

        val defaultStringsFile = File(resDir, "values/strings.xml")
        assertTrue("Default strings.xml must exist", defaultStringsFile.exists())

        fun extractKeys(file: File): Set<String> {
            // Covers both <string> and <plurals>; a plural missing from a locale falls back to English.
            val keyTagRegex = """<(string|plurals)\s+name="([^"]+)"""".toRegex()
            return file.readLines()
                .mapNotNull { line -> keyTagRegex.find(line)?.let { "${it.groupValues[1]}:${it.groupValues[2]}" } }
                .toSet()
        }

        val defaultKeys = extractKeys(defaultStringsFile)
        assertTrue("Default strings.xml must have keys", defaultKeys.isNotEmpty())

        val localeDirs = listOf(
            File(resDir, "values-bn"),
            File(resDir, "values-es")
        )

        for (localeDir in localeDirs) {
            val localeStringsFile = File(localeDir, "strings.xml")
            assertTrue("Locale file '${localeStringsFile.path}' must exist", localeStringsFile.exists())

            val localeKeys = extractKeys(localeStringsFile)
            val missingKeys = defaultKeys - localeKeys

            assertTrue(
                "Localization Invariant Violation: Locale '${localeDir.name}' is missing ${missingKeys.size} " +
                    "string translations present in default values/strings.xml: $missingKeys",
                missingKeys.isEmpty()
            )
        }
    }

    @Test
    fun `product delete confirmation must not reuse the staff removal wording`() {
        val projectDir = File(System.getProperty("user.dir") ?: ".")
        val screen = listOf(
            File(projectDir, "src/main/java/com/shopkeeper/ui/screens/ProductListScreen.kt"),
            File(projectDir, "app/src/main/java/com/shopkeeper/ui/screens/ProductListScreen.kt")
        ).first { it.exists() }
        assertFalse(
            "ProductListScreen must not show 'Remove access for ...' when deleting a product",
            screen.readText().contains("R.string.staff_remove_confirm")
        )
    }

    private fun sourceDir(relative: String): File {
        val projectDir = File(System.getProperty("user.dir") ?: ".")
        return listOf(File(projectDir, "src/main/java/$relative"), File(projectDir, "app/src/main/java/$relative"))
            .first { it.exists() }
    }

    @Test
    fun `data models have no floating-point money getters`() {
        // Computed properties are not fields, so the field check above misses e.g. `val profit: Double get() = ...`.
        val moneyWords = listOf("price", "profit", "value", "cost", "amount", "total")
        domainModelClasses.forEach { modelClass ->
            for (method in modelClass.declaredMethods) {
                val name = method.name.lowercase()
                val returnsFloatingPoint = method.returnType == java.lang.Double.TYPE || method.returnType == java.lang.Float.TYPE
                val isMoney = name.startsWith("get") && moneyWords.any { it in name } && "percentage" !in name
                assertFalse(
                    "Monetary Precision Violation: '${modelClass.simpleName}.${method.name}' returns a floating-point " +
                        "money amount. Use Long minor units (convert only through MinorUnits or the UI formatters).",
                    isMoney && returnsFloatingPoint
                )
            }
        }
    }

    @Test
    fun `resources must be referenced through R, never looked up by name`() {
        sourceDir("com/shopkeeper").walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            assertFalse(
                "Resource Shrinking Violation in '${file.name}': Resources.getIdentifier() finds a resource " +
                    "by name at runtime, so the release resource shrinker cannot see it is used and removes " +
                    "it (this broke Google sign-in in release builds). Use R.string / R.drawable directly.",
                file.readText().contains("getIdentifier(")
            )
        }
    }
}
