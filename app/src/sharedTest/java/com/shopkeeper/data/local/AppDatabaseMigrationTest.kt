package com.shopkeeper.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the real Room migrations against a real SQLite database. It lives in src/sharedTest, so it
 * runs in the unit tests (Robolectric, on every CI build) and on a device or emulator
 * (connectedAndroidTest). Room validates each migrated schema against the exported one in
 * app/schemas, so a missing column, a wrong type or a missing index fails the test.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate2To6_keepsRowsAndConvertsPricesToMinorUnits() {
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                """INSERT INTO products (id, code, name, category, purchasePrice, salesPrice, quantity, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('P1', '101', 'Rice', 'Grocery', 12.34, 19.99, 7, '1700000000000', 0, 0)"""
            )
            // 0.1 + 0.2 style values are where naive Double-to-Long conversion goes wrong.
            execSQL(
                """INSERT INTO products (id, code, name, category, purchasePrice, salesPrice, quantity, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('P2', '102', 'Oil', 'Grocery', 0.29, 1.005, 0, '1700000000001', 1, 0)"""
            )
            execSQL(
                """INSERT INTO products (id, code, name, category, purchasePrice, salesPrice, quantity, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('P3', '__del__P3__103', 'Salt', 'Grocery', 1.0, 2.0, 3, '1700000000002', 1, 1)"""
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            dbName,
            6,
            true,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6
        )

        db.query(
            """SELECT id, purchasePriceMinor, salesPriceMinor, quantity, unit, lowStockThreshold,
                      isDeleted, deletedAt, isPendingSync, isDeletedLocally, code, shopId
               FROM products ORDER BY id"""
        ).use { c ->
            assertEquals(3, c.count)

            c.moveToNext()
            assertEquals("P1", c.getString(0))
            assertEquals(1234L, c.getLong(1))
            assertEquals(1999L, c.getLong(2))
            assertEquals(7, c.getInt(3))
            assertEquals("pcs", c.getString(4))
            assertEquals(0, c.getInt(5))
            assertEquals(0, c.getInt(6))
            assertNull(c.getString(7))
            assertEquals(0, c.getInt(8))
            assertEquals("Pre-v5 rows have no shop until the repository claims them", "", c.getString(11))

            c.moveToNext()
            assertEquals("P2", c.getString(0))
            assertEquals(29L, c.getLong(1))
            assertEquals(1, c.getInt(8))

            c.moveToNext()
            assertEquals("P3", c.getString(0))
            assertEquals(1, c.getInt(9))
            assertEquals("__del__P3__103", c.getString(10))
        }
        db.close()
    }

    @Test
    fun migrate1To6_viaCombinedMigration_validatesSchema() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                """INSERT INTO products (id, code, name, category, purchasePrice, salesPrice, quantity, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('P1', '101', 'Rice', 'Grocery', 5.5, 6.75, 2, '1700000000000', 0, 0)"""
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            dbName,
            6,
            true,
            AppDatabase.MIGRATION_1_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6
        )
        db.query("SELECT purchasePriceMinor, salesPriceMinor FROM products").use { c ->
            c.moveToFirst()
            assertEquals(550L, c.getLong(0))
            assertEquals(675L, c.getLong(1))
        }
        db.close()
    }

    @Test
    fun migrate4To5_addsShopIdAndKeepsPendingChanges() {
        helper.createDatabase(dbName, 4).apply {
            execSQL(
                """INSERT INTO products (id, code, name, category, purchasePriceMinor, salesPriceMinor, quantity, unit, lowStockThreshold, isDeleted, deletedAt, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('P1', '101', 'Rice', 'Grocery', 1234, 1999, 7, 'kg', 2, 0, NULL, '1700000000000', 1, 0)"""
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 5, true, AppDatabase.MIGRATION_4_5)

        db.query("SELECT shopId, unit, lowStockThreshold, isPendingSync, purchasePriceMinor FROM products").use { c ->
            c.moveToFirst()
            assertEquals("", c.getString(0))
            assertEquals("kg", c.getString(1))
            assertEquals(2, c.getInt(2))
            assertEquals("Unsynced change must survive the upgrade", 1, c.getInt(3))
            assertEquals(1234L, c.getLong(4))
        }
        db.close()
    }

    @Test
    fun migrate5To6_confirmsSyncedStockAndKeepsUnsyncedTotals() {
        helper.createDatabase(dbName, 5).apply {
            execSQL(
                """INSERT INTO products (id, shopId, code, name, category, purchasePriceMinor, salesPriceMinor, quantity, unit, lowStockThreshold, isDeleted, deletedAt, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('SYNCED', 'S1', '101', 'Rice', 'Grocery', 100, 150, 7, 'kg', 0, 0, NULL, '1', 0, 0)"""
            )
            execSQL(
                """INSERT INTO products (id, shopId, code, name, category, purchasePriceMinor, salesPriceMinor, quantity, unit, lowStockThreshold, isDeleted, deletedAt, updatedAt, isPendingSync, isDeletedLocally)
                   VALUES ('EDITED', 'S1', '102', 'Oil', 'Grocery', 100, 150, 4, 'pcs', 0, 0, NULL, '2', 1, 0)"""
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 6, true, AppDatabase.MIGRATION_5_6)

        db.query("SELECT id, quantity, serverQuantity, quantityDelta, isPendingSync FROM products ORDER BY id").use { c ->
            c.moveToNext()
            assertEquals("EDITED", c.getString(0))
            assertEquals(4, c.getInt(1))
            assertTrue("Unsynced row keeps an unknown cloud stock, so its total is uploaded", c.isNull(2))
            assertEquals(0, c.getInt(3))
            assertEquals(1, c.getInt(4))

            c.moveToNext()
            assertEquals("SYNCED", c.getString(0))
            assertEquals(7, c.getInt(2))
            assertEquals(0, c.getInt(3))
        }
        db.close()
    }
}
