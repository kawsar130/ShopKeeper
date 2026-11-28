package com.shopkeeper.data.remote

import com.shopkeeper.data.model.Product
import com.shopkeeper.data.remote.FirestoreService.Companion.toFirestoreMap
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards against drift between the product document the client writes and the
 * `hasOnly()` allow-list in firestore.rules. A key written by the client but missing
 * from the rules makes every product write fail with PERMISSION_DENIED.
 */
class FirestoreRulesSchemaTest {

    private fun loadRules(): String {
        val candidates = listOf(File("firestore.rules"), File("../firestore.rules"))
        val file = candidates.firstOrNull { it.exists() }
            ?: error("firestore.rules not found from working dir ${File(".").absolutePath}")
        return file.readText()
    }

    private fun allowedKeys(rules: String, functionName: String): Set<String> {
        val body = Regex("""function\s+$functionName\s*\([^)]*\)\s*\{(.*?)\n\s*\}""", RegexOption.DOT_MATCHES_ALL)
            .find(rules)?.groupValues?.get(1)
            ?: error("function $functionName not found in firestore.rules")
        val list = Regex("""hasOnly\(\[(.*?)\]\)""", RegexOption.DOT_MATCHES_ALL)
            .find(body)?.groupValues?.get(1)
            ?: error("hasOnly([...]) not found in $functionName")
        return Regex("""'([^']+)'""").findAll(list).map { it.groupValues[1] }.toSet()
    }

    @Test
    fun `every product key written by the client is allowed by firestore rules`() {
        val allowed = allowedKeys(loadRules(), "isValidProductData")
        val product = Product(
            id = "PROD_1",
            code = "101",
            name = "Rice",
            purchasePriceMinor = 100L,
            salesPriceMinor = 150L,
            quantity = 3,
            unit = "kg",
            lowStockThreshold = 2,
            isDeleted = false,
            deletedAt = null,
            updatedAt = "1700000000000"
        )
        val written = product.toFirestoreMap().keys

        val rejected = written - allowed
        assertTrue(
            "firestore.rules isValidProductData hasOnly() is missing keys the client writes: $rejected",
            rejected.isEmpty()
        )
    }
}
