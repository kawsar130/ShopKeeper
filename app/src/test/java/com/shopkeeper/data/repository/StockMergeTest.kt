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
import com.shopkeeper.util.NetworkMonitor
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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
 * Stock changes made on different phones must add up instead of overwriting each other.
 * Each [Phone] has its own Room database; all of them share one [FakeCloud].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StockMergeTest {

    private val shopId = "SHOP_1"
    private val cloud = FakeCloud()
    private val phones = mutableListOf<Phone>()

    private inner class Phone {
        val db: AppDatabase = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        var online = false

        /**
         * Background pushes that found the phone offline and finished. Such a push checks the
         * network, then counts the pending changes ([ProductDao.getPendingDeletedProducts] is its
         * last read), so a count that went up means it no longer touches the database.
         */
        private val offlinePushesDone = AtomicInteger()

        /** The phone's real DAO, counting the reads that end an offline push. */
        val dao: ProductDao = object : ProductDao by db.productDao() {
            override suspend fun getPendingDeletedProducts(shopId: String): List<ProductEntity> {
                val rows = db.productDao().getPendingDeletedProducts(shopId)
                if (!online) offlinePushesDone.incrementAndGet()
                return rows
            }
        }
        val repository: ProductRepository

        init {
            val firestore = mockk<FirestoreService>()
            coEvery { firestore.commitProductChanges(shopId, any(), any()) } coAnswers {
                cloud.commit(secondArg(), thirdArg())
            }
            val session = mockk<UserSessionRepository>()
            coEvery { session.getShopId() } returns shopId
            every { session.shopIdFlow } returns flowOf(shopId)
            coEvery { session.updateLastSyncTime(any()) } just Runs
            val network = mockk<NetworkMonitor>()
            every { network.isOnline } returns MutableStateFlow(false)
            every { network.isCurrentlyOnline() } answers { online }
            val auth = mockk<FirebaseAuth>()
            every { auth.currentUser } returns mockk()
            repository = ProductRepository(dao, firestore, session, network, syncScheduler = null, firebaseAuth = auth)
                .awaitStartupCheck()
            phones += this
        }

        /** Receives the cloud's current products, as the realtime listener would deliver them. */
        suspend fun receiveSnapshot() = repository.applyRemoteSnapshot(shopId, cloud.snapshot())

        /** Edits the product while offline, as the product form would. */
        suspend fun setStock(id: String, quantity: Int) {
            val current = dao.getProductById(id)!!.toDomain()
            assertTrue(edit { repository.updateProduct(current.copy(quantity = quantity)) }.isSuccess)
        }

        /**
         * Runs a repository edit and waits for the background push it starts to find the phone
         * offline and finish. Otherwise, on a slow machine, that push can start late, during a
         * later [push], and upload changes the test means to keep pending; or it can still be
         * counting pending changes when the test closes the database, and its exception then
         * fails whichever test runs next (`UncaughtExceptionsBeforeTest`).
         */
        suspend fun <T> edit(block: suspend () -> T): T {
            val donesBefore = offlinePushesDone.get()
            val result = block()
            withTimeout(5_000) { while (offlinePushesDone.get() == donesBefore) delay(5) }
            return result
        }

        suspend fun push(): Boolean {
            online = true
            return repository.pushPendingChanges(shopId).also { online = false }
        }

        suspend fun stock(id: String) = dao.getProductById(id)!!.quantity
    }

    private fun product(quantity: Int, name: String = "Rice") = Product(
        id = "P1",
        code = "101",
        name = name,
        category = "Grocery",
        purchasePriceMinor = 100L,
        salesPriceMinor = 150L,
        quantity = quantity,
        updatedAt = "1000"
    )

    @Before
    fun setUp() {
        cloud.products["P1"] = product(quantity = 10)
    }

    @After
    fun tearDown() {
        phones.forEach { it.db.close() }
    }

    @Test
    fun `sales on two phones at the same time both count`() = runBlocking {
        val a = Phone().apply { receiveSnapshot() }
        val b = Phone().apply { receiveSnapshot() }

        a.setStock("P1", 8) // sold 2
        b.setStock("P1", 7) // sold 3, without seeing phone A's sale
        assertTrue(a.push())
        assertTrue(b.push())

        assertEquals("10 - 2 - 3", 5, cloud.quantityOf("P1"))
        assertEquals(5, b.stock("P1"))
        a.receiveSnapshot()
        assertEquals(5, a.stock("P1"))
    }

    @Test
    fun `editing only the name does not undo another phone's stock change`() = runBlocking {
        val a = Phone().apply { receiveSnapshot() }
        val b = Phone().apply { receiveSnapshot() }

        a.setStock("P1", 8)
        assertTrue(a.push())
        val stale = b.dao.getProductById("P1")!!.toDomain() // still shows 10
        b.edit { b.repository.updateProduct(stale.copy(name = "Rice 5kg")) }
        assertTrue(b.push())

        assertEquals(8, cloud.quantityOf("P1"))
        assertEquals("Rice 5kg", cloud.products["P1"]!!.name)
    }

    @Test
    fun `a stock change made during a push stays pending and is added next`() = runBlocking {
        val a = Phone().apply { receiveSnapshot() }
        a.setStock("P1", 8)
        cloud.duringCommit = {
            cloud.duringCommit = {}
            // The user sells 2 more while the first upload is still on the network.
            val row = a.dao.getProductById("P1")!!
            a.dao.saveLocalEdit(row.copy(quantity = 6, updatedAt = "2000", isPendingSync = true))
        }

        assertTrue(a.push())
        assertEquals(8, cloud.quantityOf("P1"))
        assertEquals("Newer local stock is kept", 6, a.stock("P1"))
        assertTrue(a.dao.getProductById("P1")!!.isPendingSync)

        assertTrue(a.push())
        assertEquals(6, cloud.quantityOf("P1"))
        assertEquals(false, a.dao.getProductById("P1")!!.isPendingSync)
    }

    @Test
    fun `new stock from the cloud is applied under an unsynced change`() = runBlocking {
        val a = Phone().apply { receiveSnapshot() }
        a.setStock("P1", 8) // sold 2, offline

        cloud.products["P1"] = product(quantity = 15) // someone else restocked to 15
        a.receiveSnapshot()

        assertEquals("15 - 2", 13, a.stock("P1"))
        assertTrue(a.push())
        assertEquals(13, cloud.quantityOf("P1"))
    }

    @Test
    fun `a new product uploads its stock, and later edits upload changes`() = runBlocking {
        cloud.products.clear()
        val a = Phone()
        assertTrue(a.edit { a.repository.addProduct(product(quantity = 5).copy(id = "NEW")) }.isSuccess)
        assertTrue(a.push())
        assertEquals(5, cloud.quantityOf("NEW"))

        cloud.products["NEW"] = cloud.products["NEW"]!!.copy(quantity = 9) // restocked elsewhere
        a.setStock("NEW", 4) // sold 1 here
        assertTrue(a.push())

        assertEquals("9 - 1", 8, cloud.quantityOf("NEW"))
    }

    @Test
    fun `an unsynced change from before the upgrade uploads its absolute stock`() = runBlocking {
        val a = Phone()
        // Schema v5 rows have no known cloud stock (serverQuantity is null after MIGRATION_5_6).
        a.dao.insertProduct(
            ProductEntity.fromDomain(product(quantity = 12), shopId, isPendingSync = true)
        )

        assertTrue(a.push())

        assertEquals(12, cloud.quantityOf("P1"))
        val row = a.dao.getProductById("P1")!!
        assertEquals(12, row.serverQuantity)
        assertEquals(0, row.quantityDelta)
    }

    @Test
    fun `two phones selling the last item leave the cloud oversold`() = runBlocking {
        cloud.products["P1"] = product(quantity = 1)
        val a = Phone().apply { receiveSnapshot() }
        val b = Phone().apply { receiveSnapshot() }

        a.setStock("P1", 0)
        b.setStock("P1", 0)
        assertTrue(a.push())
        assertTrue(b.push())

        assertEquals("Both sales are recorded; stock shows as out of stock", -1, cloud.quantityOf("P1"))
    }

    @Test
    fun `resolvePushedQuantity adds changes and writes totals when the base is unknown`() {
        val p = product(quantity = 4)
        assertEquals(7, FirestoreService.resolvePushedQuantity(10, com.shopkeeper.data.remote.ProductPush(p, -3)))
        assertEquals(4, FirestoreService.resolvePushedQuantity(10, com.shopkeeper.data.remote.ProductPush(p, null)))
        assertEquals(4, FirestoreService.resolvePushedQuantity(null, com.shopkeeper.data.remote.ProductPush(p, -3)))
    }
}
