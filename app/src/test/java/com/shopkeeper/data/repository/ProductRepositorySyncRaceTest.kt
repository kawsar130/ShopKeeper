package com.shopkeeper.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseAuth
import com.shopkeeper.data.local.AppDatabase
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.local.ProductEntity
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.util.NetworkMonitor
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression tests for edits that land in Room while a push to Cloud Firestore is in flight.
 * The push must never overwrite those newer local changes or mark them as synced.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProductRepositorySyncRaceTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: ProductDao
    private lateinit var firestore: FirestoreService
    private lateinit var repository: ProductRepository

    private val shopId = "SHOP_1"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.productDao()
        firestore = mockk()

        val session = mockk<UserSessionRepository>()
        coEvery { session.getShopId() } returns shopId
        every { session.shopIdFlow } returns flowOf(shopId)
        coEvery { session.updateLastSyncTime(any()) } just Runs

        val network = mockk<NetworkMonitor>()
        every { network.isOnline } returns MutableStateFlow(false)
        every { network.isCurrentlyOnline() } returns true

        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns mockk()

        repository = ProductRepository(
            productDao = dao,
            firestoreService = firestore,
            userSession = session,
            networkMonitor = network,
            syncScheduler = null,
            firebaseAuth = auth
        ).awaitStartupCheck()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun pendingEntity(name: String, updatedAt: String) = ProductEntity(
        id = "PROD_1",
        shopId = shopId,
        code = "101",
        name = name,
        category = "General",
        purchasePriceMinor = 100L,
        salesPriceMinor = 150L,
        quantity = 5,
        updatedAt = updatedAt,
        isPendingSync = true
    )

    @Test
    fun `edit made while a push is in flight stays pending and is not overwritten`() = runBlocking {
        dao.insertProduct(pendingEntity(name = "Original", updatedAt = "1000"))

        coEvery { firestore.commitProductChanges(shopId, any(), any()) } coAnswers {
            // The user saves a newer edit while the network call is still running.
            dao.updateProduct(pendingEntity(name = "Edited during push", updatedAt = "2000"))
            Result.success(mapOf("PROD_1" to 5))
        }

        val pushed = repository.pushPendingChanges(shopId)

        assertTrue(pushed)
        val row = dao.getProductByCode(shopId, "101")
        assertNotNull(row)
        assertEquals("Edited during push", row!!.name)
        assertEquals("2000", row.updatedAt)
        assertTrue("Newer edit must remain pending so it is pushed next", row.isPendingSync)
    }

    @Test
    fun `row that was pushed unchanged is marked synced`() = runBlocking {
        dao.insertProduct(pendingEntity(name = "Original", updatedAt = "1000"))
        coEvery { firestore.commitProductChanges(shopId, any(), any()) } returns Result.success(mapOf("PROD_1" to 5))

        assertTrue(repository.pushPendingChanges(shopId))

        val row = dao.getProductByCode(shopId, "101")
        assertNotNull(row)
        assertEquals("Original", row!!.name)
        assertEquals(false, row.isPendingSync)
    }

    @Test
    fun `product deleted while its update is in flight is not resurrected`() = runBlocking {
        dao.insertProduct(pendingEntity(name = "Original", updatedAt = "1000"))

        coEvery { firestore.commitProductChanges(shopId, any(), any()) } coAnswers {
            // The user deletes the product while its update is being pushed.
            dao.markDeletedLocally("PROD_1")
            Result.success(mapOf("PROD_1" to 5))
        }

        assertTrue(repository.pushPendingChanges(shopId))

        assertEquals("Deleted product must stay hidden", 0, dao.getProductCount(shopId))
        val pendingDeletes = dao.getPendingDeletedProducts(shopId).map { it.id }
        assertEquals("Deletion must still be queued for the next push", listOf("PROD_1"), pendingDeletes)
    }
}
