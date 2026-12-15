package com.shopkeeper.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseAuth
import com.shopkeeper.data.local.AppDatabase
import com.shopkeeper.data.local.ProductEntity
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.data.sync.SyncScheduler
import com.shopkeeper.util.NetworkMonitor
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Products filed under the reserved filter name "All" move to "General" through the normal write
 * path (ADR-0008): in Room, marked pending, then uploaded, so the cloud and other phones get it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReservedCategoryRepairTest {

    private val cloud = FakeCloud()
    private val db: AppDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        AppDatabase::class.java
    ).allowMainThreadQueries().build()
    private val dao = db.productDao()
    private val firestore = mockk<FirestoreService>()
    private val scheduler = mockk<SyncScheduler>()
    private var online = true

    init {
        coEvery { firestore.commitProductChanges(any(), any(), any()) } coAnswers {
            cloud.commit(secondArg(), thirdArg())
        }
        coEvery { firestore.getShopInfo(any()) } returns Result.failure(Exception("not needed"))
        coEvery { firestore.getProducts(any()) } coAnswers { Result.success(cloud.snapshot()) }
        every { firestore.observeProducts(any(), any(), any()) } returns null
        every { firestore.observeShop(any(), any()) } returns null
        every { scheduler.scheduleSync() } just Runs
    }

    @After
    fun tearDown() = db.close()

    /** Starts the repository for [shopId] and waits for its startup work, the repair included. */
    private fun startRepository(shopId: String = SHOP): ProductRepository {
        val session = mockk<UserSessionRepository>()
        coEvery { session.getShopId() } returns shopId
        every { session.shopIdFlow } returns flowOf(shopId)
        every { session.lastSyncTimeFlow } returns flowOf(0L)
        coEvery { session.updateLastSyncTime(any()) } just Runs
        coEvery { session.updateShopMetadata(any(), any()) } just Runs
        val network = mockk<NetworkMonitor>()
        // The startup network check ends when emit returns; its Room read must finish before
        // the test closes the database. (The repair's own push may report Success first, so
        // awaitStartupCheck, which waits for Offline, does not fit here.)
        val networkCheckDone = CompletableDeferred<Unit>()
        every { network.isOnline } returns object : StateFlow<Boolean> by MutableStateFlow(false) {
            override suspend fun collect(collector: FlowCollector<Boolean>): Nothing {
                collector.emit(false)
                networkCheckDone.complete(Unit)
                awaitCancellation()
            }
        }
        every { network.isCurrentlyOnline() } answers { online }
        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns mockk()
        val repository = ProductRepository(dao, firestore, session, network, scheduler, auth)
        runBlocking {
            withTimeout(5_000) {
                networkCheckDone.await()
                repository.awaitStartupWork()
            }
        }
        return repository
    }

    private fun product(id: String, category: String, quantity: Int = 10) = Product(
        id = id,
        code = id,
        name = "Product $id",
        category = category,
        purchasePriceMinor = 100L,
        salesPriceMinor = 150L,
        quantity = quantity,
        updatedAt = "1000"
    )

    /** A row that matches the cloud, with [category] stored exactly as given (spaces kept). */
    private suspend fun storeSynced(product: Product, shopId: String = SHOP) {
        cloud.products[product.id] = product
        dao.insertProduct(ProductEntity.fromRemote(product, shopId).copy(category = product.category))
    }

    private suspend fun row(id: String) = dao.getProductById(id)

    @Test
    fun `products under All on the phone move to General at start and reach the cloud`() = runBlocking {
        storeSynced(product("A1", "All"))
        storeSynced(product("A2", " all "))
        storeSynced(product("A3", "ALL"))
        storeSynced(product("K1", "Allergy"))
        storeSynced(product("K2", "Small"))

        startRepository()

        for (id in listOf("A1", "A2", "A3")) {
            assertEquals("General", row(id)!!.category)
            assertFalse("$id is uploaded and confirmed", row(id)!!.isPendingSync)
            assertEquals("General", cloud.products[id]!!.category)
            assertEquals(10, cloud.quantityOf(id))
        }
        assertEquals("Allergy", row("K1")!!.category)
        assertEquals("Small", row("K2")!!.category)
        assertEquals("Allergy", cloud.products["K1"]!!.category)
        verify { scheduler.scheduleSync() }
    }

    @Test
    fun `a pending stock change on a repaired product still adds up with the cloud`() = runBlocking {
        storeSynced(product("A1", "All", quantity = 10))
        // Sold 2 on this phone, not uploaded yet; meanwhile another phone sold 3.
        dao.updateProduct(row("A1")!!.copy(quantity = 8, quantityDelta = -2, isPendingSync = true))
        cloud.products["A1"] = cloud.products["A1"]!!.copy(quantity = 7)

        startRepository()

        assertEquals(5, cloud.quantityOf("A1"))
        assertEquals("General", cloud.products["A1"]!!.category)
        assertEquals(5, row("A1")!!.quantity)
        assertEquals(0, row("A1")!!.quantityDelta)
    }

    @Test
    fun `deleted products under All are left as tombstones`() = runBlocking {
        online = false
        storeSynced(product("A1", "All"))
        dao.markDeletedLocally("A1")

        startRepository()

        val tombstone = row("A1")!!
        assertTrue(tombstone.isDeletedLocally)
        assertEquals("All", tombstone.category)
    }

    @Test
    fun `a realtime snapshot carrying All from an old phone is moved and uploaded`() = runBlocking {
        val repository = startRepository()
        cloud.products["A1"] = product("A1", "All", quantity = 4)

        repository.applyRemoteSnapshot(SHOP, cloud.snapshot())

        assertEquals("General", row("A1")!!.category)
        assertFalse(row("A1")!!.isPendingSync)
        assertEquals("General", cloud.products["A1"]!!.category)
        assertEquals(4, cloud.quantityOf("A1"))
    }

    @Test
    fun `a full download carrying All is moved and uploaded`() = runBlocking {
        val repository = startRepository()
        cloud.products["A1"] = product("A1", "all", quantity = 4)

        assertTrue(repository.syncFromRemote().isSuccess)

        assertEquals("General", row("A1")!!.category)
        assertFalse(row("A1")!!.isPendingSync)
        assertEquals("General", cloud.products["A1"]!!.category)
        assertEquals(4, cloud.quantityOf("A1"))
    }

    @Test
    fun `an offline phone keeps the move pending until it can upload`() = runBlocking {
        online = false
        storeSynced(product("A1", "All"))

        val repository = startRepository()

        assertEquals("General", row("A1")!!.category)
        assertTrue(row("A1")!!.isPendingSync)
        assertEquals("All", cloud.products["A1"]!!.category)

        online = true
        assertTrue(repository.pushPendingChanges(SHOP))
        assertEquals("General", cloud.products["A1"]!!.category)
    }

    @Test
    fun `a demo shop is repaired on the phone and never uploaded`() = runBlocking {
        val demo = "DEMO_SHOP"
        dao.insertProduct(ProductEntity.fromDomain(product("A1", "All"), demo, isPendingSync = true))

        startRepository(shopId = demo)

        assertEquals("General", row("A1")!!.category)
        coVerify(exactly = 0) { firestore.commitProductChanges(any(), any(), any()) }
        verify(exactly = 0) { scheduler.scheduleSync() }
    }

    @Test
    fun `a clean shop starts no upload`() = runBlocking {
        storeSynced(product("K1", "Grocery"))

        startRepository()

        assertEquals("Grocery", row("K1")!!.category)
        assertEquals(0, cloud.commits)
        verify(exactly = 0) { scheduler.scheduleSync() }
    }

    private companion object {
        const val SHOP = "SHOP_1"
    }
}
