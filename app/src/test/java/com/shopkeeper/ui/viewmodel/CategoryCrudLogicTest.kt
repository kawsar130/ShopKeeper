package com.shopkeeper.ui.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.data.local.AppDatabase
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.local.ProductEntity
import com.shopkeeper.data.model.Product
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Category management: the category list (CatalogRules) and reassigning products when a category
 * is renamed or deleted (the real ProductDao query on an in-memory Room database).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CategoryCrudLogicTest {

    private val shopId = "SHOP_1"
    private lateinit var db: AppDatabase
    private lateinit var dao: ProductDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.productDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun row(id: String, category: String, shop: String = shopId) = ProductEntity(
        id = id, shopId = shop, code = id, name = "Item $id", category = category,
        purchasePriceMinor = 100L, salesPriceMinor = 150L, quantity = 1, updatedAt = "1000"
    )

    @Test
    fun `default General category is always present and placed first`() {
        val result = CatalogRules.managedCategories(
            categories = listOf("Electronics", "All", "groceries"),
            products = listOf(Product(category = "Groceries"), Product(category = "Clothing"))
        )
        assertEquals(listOf("General", "Clothing", "Electronics", "groceries"), result)
    }

    @Test
    fun `with no categories at all the list still holds General, so the category sheet is never empty`() {
        assertEquals(listOf("General"), CatalogRules.managedCategories(categories = emptyList()))
    }

    @Test
    fun `empty custom categories are preserved and visible alongside populated categories`() {
        val result = CatalogRules.managedCategories(
            categories = listOf("Stationery"),
            products = listOf(Product(category = "Groceries"))
        )
        assertEquals(listOf("General", "Groceries", "Stationery"), result)
    }

    @Test
    fun `renaming updates every product of the category and marks them for sync`() = runBlocking {
        dao.insertAll(listOf(row("1", "Groceries"), row("2", "groceries"), row("3", "Electronics")))

        val affected = dao.reassignCategory(shopId, "Groceries", "Food & Pantry", updatedAt = "2000")

        assertEquals(2, affected)
        val byId = listOf("1", "2", "3").associateWith { dao.getProductById(it)!! }
        assertEquals("Food & Pantry", byId.getValue("1").category)
        assertEquals("Food & Pantry", byId.getValue("2").category)
        assertEquals("Electronics", byId.getValue("3").category)
        assertTrue(byId.getValue("1").isPendingSync)
        assertFalse(byId.getValue("3").isPendingSync)
    }

    @Test
    fun `deleting a category moves its products to General`() = runBlocking {
        dao.insertAll(listOf(row("1", "Clothing"), row("2", "Clothing")))

        assertEquals(2, dao.reassignCategory(shopId, "Clothing", "General", updatedAt = "2000"))
        assertEquals(0, dao.getProductCountForCategory(shopId, "Clothing"))
        assertEquals(2, dao.getProductCountForCategory(shopId, "General"))
    }

    @Test
    fun `renaming moves products whose category differs only in case or surrounding spaces`() = runBlocking {
        // The Categories screen counts " snacks " and "SNACKS" in the Snacks card, so they must move with it.
        dao.insertAll(listOf(row("1", "Snacks"), row("2", " snacks "), row("3", "SNACKS"), row("4", "Snack bars")))

        assertEquals(3, dao.reassignCategory(shopId, "Snacks", "Treats", updatedAt = "2000"))
        assertEquals(3, dao.getProductCountForCategory(shopId, " treats "))
        assertEquals("Snack bars", dao.getProductById("4")!!.category)
    }

    @Test
    fun `deleting an empty category changes nothing`() = runBlocking {
        dao.insertProduct(row("1", "Groceries"))

        assertEquals(0, dao.reassignCategory(shopId, "EmptyCategory", "General", updatedAt = "2000"))
        assertEquals("Groceries", dao.getProductById("1")!!.category)
    }

    @Test
    fun `reassigning only touches the signed-in shop`() = runBlocking {
        dao.insertAll(listOf(row("1", "Groceries"), row("2", "Groceries", shop = "OTHER_SHOP")))

        assertEquals(1, dao.reassignCategory(shopId, "Groceries", "Food", updatedAt = "2000"))
        assertEquals("Groceries", dao.getProductById("2")!!.category)
    }

    @Test
    fun `renaming onto another existing category is detected as a merge`() {
        val existing = listOf("General", "Electronics", "Hardware", "Groceries")

        assertTrue(CatalogRules.renameClashes("electronics", oldName = "Hardware", categories = existing))
        assertFalse("Only changing the letter case is not a merge", CatalogRules.renameClashes("HARDWARE", "Hardware", existing))
        assertFalse(CatalogRules.renameClashes("Tools", "Hardware", existing))
        assertFalse(CatalogRules.renameClashes("  ", "Hardware", existing))
    }

    @Test
    fun `a stored category with surrounding spaces is listed once, trimmed`() {
        val result = CatalogRules.managedCategories(
            categories = listOf(" Snacks ", "  "),
            products = listOf(Product(category = "Snacks"))
        )
        assertEquals(listOf("General", "Snacks"), result)
    }

    private val pickerCategories = listOf("General", "Electronics", "Groceries", "Snacks")

    @Test
    fun `a blank picker search lists every category and offers nothing to create`() {
        val search = CatalogRules.pickerSearch(pickerCategories, "   ")

        assertEquals(pickerCategories, search.matches)
        assertNull(search.createName)
        assertFalse(search.isReserved)
    }

    @Test
    fun `the picker offers a new name trimmed, and lists what contains the search`() {
        assertEquals("Toys", CatalogRules.pickerSearch(pickerCategories, "  Toys ").createName)

        val search = CatalogRules.pickerSearch(pickerCategories, "ro")
        assertEquals(listOf("Electronics", "Groceries"), search.matches)
        assertEquals("ro", search.createName)
    }

    @Test
    fun `the picker does not offer a name that already exists in another letter case`() {
        val search = CatalogRules.pickerSearch(pickerCategories, " snacks ")

        assertEquals(listOf("Snacks"), search.matches)
        assertNull(search.createName)
    }

    @Test
    fun `the picker never offers to create All, the filter for every category`() {
        listOf("All", "all", " ALL ").forEach { query ->
            val search = CatalogRules.pickerSearch(pickerCategories, query)
            assertNull("\"$query\" must not be offered", search.createName)
            assertTrue("\"$query\" is explained as reserved", search.isReserved)
            assertEquals("\"$query\" lists every category instead of nothing", pickerCategories, search.matches)
        }
    }

    @Test
    fun `the picker never offers to create General, which is always listed`() {
        val search = CatalogRules.pickerSearch(pickerCategories, "general")

        assertNull(search.createName)
        assertEquals(listOf("General"), search.matches)
        assertFalse("General is listed, so nothing needs explaining", search.isReserved)
    }

    @Test
    fun `the picker matches the reserved names in every language of the app`() {
        val general = CatalogRules.pickerSearch(pickerCategories, " সাধারণ ")
        assertNull("General already exists, under its Bangla name", general.createName)
        assertEquals(listOf("General"), general.matches)

        listOf("সব", "todos").forEach { query ->
            val all = CatalogRules.pickerSearch(pickerCategories, query)
            assertNull(query, all.createName)
            assertTrue(query, all.isReserved)
        }
    }

    @Test
    fun `a category already stored under a translated name keeps its place`() {
        val stored = listOf("সব", "Todos", "সাধারণ")

        assertTrue(CatalogRules.managedCategories(stored).containsAll(stored))
        assertTrue(CatalogRules.filterChips(stored, emptyList()).containsAll(stored))
    }

    @Test
    fun `renaming to General in any language merges into General`() {
        val existing = listOf("General", "Hardware", "সাধারণ")
        assertTrue(CatalogRules.renameClashes(" সাধারণ ", oldName = "Hardware", categories = existing))
        assertFalse("Its own name is not a merge", CatalogRules.renameClashes("সাধারণ", "সাধারণ", existing))
        assertTrue(CatalogRules.renameClashes("General", oldName = "সাধারণ", categories = existing))
    }

    @Test
    fun `a picker search always lists a category or offers to create one`() {
        val categories = CatalogRules.managedCategories(listOf("Small parts", "Snacks"))
        listOf("", " ", "All", "all", "General", "Snacks", "sm", "Toys", "zzz", "  x ").forEach { query ->
            val search = CatalogRules.pickerSearch(categories, query)
            assertTrue("\"$query\" left the sheet empty", search.matches.isNotEmpty() || search.createName != null)
        }
    }
}
