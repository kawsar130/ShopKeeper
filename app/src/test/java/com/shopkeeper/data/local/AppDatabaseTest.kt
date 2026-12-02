package com.shopkeeper.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Entity mapping for AppDatabase. The migrations run against real SQLite in AppDatabaseMigrationTest.
 */
class AppDatabaseTest {

    @Test
    fun `ProductEntity defaults and domain mapping preserve new schema attributes`() {
        val entity = ProductEntity(
            id = "PROD_1",
            code = "CODE_1",
            name = "Test Product",
            category = "General",
            purchasePriceMinor = 1000L,
            salesPriceMinor = 1500L,
            quantity = 10,
            unit = "kg",
            lowStockThreshold = 5,
            isDeleted = false,
            deletedAt = null,
            updatedAt = "123456789"
        )

        val domain = entity.toDomain()
        assertEquals("kg", domain.unit)
        assertEquals(5, domain.lowStockThreshold)
        assertFalse(domain.isDeleted)
        assertNull(domain.deletedAt)

        val mappedEntity = ProductEntity.fromDomain(domain, shopId = "SHOP_1")
        assertEquals("SHOP_1", mappedEntity.shopId)
        assertEquals("kg", mappedEntity.unit)
        assertEquals(5, mappedEntity.lowStockThreshold)
        assertFalse(mappedEntity.isDeleted)
        assertNull(mappedEntity.deletedAt)
    }
}
