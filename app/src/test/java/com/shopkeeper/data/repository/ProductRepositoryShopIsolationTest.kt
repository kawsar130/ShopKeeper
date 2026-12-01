package com.shopkeeper.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseAuth
import com.shopkeeper.data.local.AppDatabase
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.local.ProductEntity
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.data.remote.ProductPush
import com.shopkeeper.util.NetworkMonitor
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Products of different shops share one table. These tests pin that one shop's rows are never
 * shown in, pushed to, or deleted with another shop, and that logout never loses unsynced work.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProductRepositoryShopIsolationTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: ProductDao
    private lateinit var firestore: FirestoreService
    private lateinit var session: UserSessionRepository
    private lateinit var network: NetworkMonitor
    private val currentShop = MutableStateFlow("SHOP_A")
    private var online = false

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.productDao()
        firestore = mockk()
        session = mockk()
        every { session.shopIdFlow } returns currentShop
        coEvery { session.getShopId() } answers { currentShop.value }
        coEvery { session.updateLastSyncTime(any()) } just Runs
        network = mockk()
        every { network.isOnline } returns MutableStateFlow(false)
        every { network.isCurrentlyOnline() } answers { online }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun repository(): ProductRepository {
        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns mockk()
        return ProductRepository(
            productDao = dao,
            firestoreService = firestore,
            userSession = session,
            networkMonitor = network,
            syncScheduler = null,
            firebaseAuth = auth
        )
    }

    private fun row(id: String, shopId: String, pending: Boolean, code: String = id) = ProductEntity(
        id = id,
        shopId = shopId,
        code = code,
        name = "Item $id",
        category = "General",
        purchasePriceMinor = 100L,
        salesPriceMinor = 150L,
        quantity = 1,
        updatedAt = "1000",
        isPendingSync = pending
    )

    @Test
    fun `only the signed-in shop's products are shown and counted`() = runBlocking {
        dao.insertAll(listOf(row("A1", "SHOP_A", pending = true), row("B1", "SHOP_B", pending = true)))
        val repo = repository()

        assertEquals(listOf("A1"), repo.allProducts.first().map { it.id })
        assertEquals(1, repo.getPendingCount())
        assertEquals(1, repo.pendingCount.first())

        currentShop.value = "SHOP_B"
        assertEquals(listOf("B1"), repo.allProducts.first().map { it.id })
    }

    @Test
    fun `product codes only clash within the same shop`() = runBlocking {
        dao.insertProduct(row("B1", "SHOP_B", pending = false, code = "101"))
        val repo = repository()

        assertEquals(false, repo.isCodeTaken("101"))
    }

    @Test
    fun `push uploads only the shop being pushed`() = runBlocking {
        online = true
        dao.insertAll(listOf(row("A1", "SHOP_A", pending = true), row("B1", "SHOP_B", pending = true)))
        val pushed = slot<List<ProductPush>>()
        coEvery { firestore.commitProductChanges("SHOP_A", any(), capture(pushed)) } answers {
            Result.success(pushed.captured.associate { it.product.id to it.product.quantity })
        }

        assertTrue(repository().pushPendingChanges("SHOP_A"))

        assertEquals(listOf("A1"), pushed.captured.map { it.product.id })
        val shopB = dao.getPendingSyncProducts("SHOP_B").map { it.id }
        assertEquals("Shop B's change must stay pending for shop B", listOf("B1"), shopB)
    }

    @Test
    fun `rows from before schema v5 are assigned to the signed-in shop`() = runBlocking {
        dao.insertProduct(row("OLD", shopId = "", pending = true))

        val repo = repository()
        withTimeout(5_000) {
            while (dao.getPendingSyncProducts("SHOP_A").isEmpty()) delay(20)
        }

        assertEquals(listOf("OLD"), repo.allProducts.first().map { it.id })
    }

    @Test
    fun `logout while offline keeps unsynced changes and removes synced rows`() = runBlocking {
        dao.insertAll(listOf(row("SYNCED", "SHOP_A", pending = false), row("EDITED", "SHOP_A", pending = true)))
        dao.insertProduct(row("GONE", "SHOP_A", pending = false))
        dao.markDeletedLocally("GONE")

        val kept = repository().prepareForLogout()

        assertEquals(2, kept)
        assertEquals(listOf("EDITED"), dao.getPendingSyncProducts("SHOP_A").map { it.id })
        assertEquals(listOf("GONE"), dao.getPendingDeletedProducts("SHOP_A").map { it.id })
        assertEquals("Synced rows are already in the cloud and are removed", 1, dao.getProductCount("SHOP_A"))
    }

    @Test
    fun `logout while online uploads changes first and leaves nothing behind`() = runBlocking {
        online = true
        dao.insertAll(listOf(row("SYNCED", "SHOP_A", pending = false), row("EDITED", "SHOP_A", pending = true)))
        coEvery { firestore.commitProductChanges("SHOP_A", any(), any()) } returns Result.success(mapOf("EDITED" to 1))

        val kept = repository().prepareForLogout()

        assertEquals(0, kept)
        coVerify(exactly = 1) { firestore.commitProductChanges("SHOP_A", any(), any()) }
        assertEquals(0, dao.getProductCount("SHOP_A"))
    }

    @Test
    fun `logout does not touch other shops' rows`() = runBlocking {
        dao.insertAll(listOf(row("A1", "SHOP_A", pending = false), row("B1", "SHOP_B", pending = false)))

        repository().prepareForLogout()

        assertEquals(1, dao.getProductCount("SHOP_B"))
    }

    @Test
    fun `logout from demo mode clears the demo shop completely`() = runBlocking {
        currentShop.value = "DEMO_SHOP_LOCAL"
        dao.insertAll(listOf(row("D1", "DEMO_SHOP_LOCAL", pending = true), row("D2", "DEMO_SHOP_LOCAL", pending = false)))

        val kept = repository().prepareForLogout()

        assertEquals(0, kept)
        assertEquals(0, dao.getProductCount("DEMO_SHOP_LOCAL"))
    }

    @Test
    fun `demo products are only seeded into the demo shop`() = runBlocking {
        val repo = repository()
        repo.seedDemoProductsIfEmpty()
        assertEquals("A real shop is never seeded", 0, dao.getProductCount("SHOP_A"))

        currentShop.value = "DEMO_SHOP_LOCAL"
        repo.seedDemoProductsIfEmpty()
        assertTrue(dao.getProductCount("DEMO_SHOP_LOCAL") > 0)
    }

    @Test
    fun `a cloud snapshot for one shop keeps other shops' rows`() = runBlocking {
        dao.insertAll(listOf(row("A1", "SHOP_A", pending = false), row("B1", "SHOP_B", pending = false)))

        dao.syncRemoteProducts("SHOP_A", listOf(row("A2", "", pending = false)))

        assertEquals(listOf("A2"), dao.getAllProducts("SHOP_A").first().map { it.id })
        assertEquals(listOf("B1"), dao.getAllProducts("SHOP_B").first().map { it.id })
    }
}
