package com.shopkeeper.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.util.NetworkMonitor
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The currency lives in the shop document. A change only this phone would see is refused, and the
 * local value changes only after the cloud accepted it (every cloud update overwrites it anyway).
 */
class ShopCurrencyTest {

    private lateinit var firestore: FirestoreService
    private lateinit var session: UserSessionRepository
    private var shopId = "SHOP_1"
    private var isOwner = true
    private var online = true

    @Before
    fun setUp() {
        firestore = mockk()
        session = mockk(relaxed = true)
        coEvery { session.getShopId() } answers { shopId }
        every { session.isOwnerFlow } answers { flowOf(isOwner) }
        every { session.shopIdFlow } returns flowOf("")
        coEvery { session.updateCurrencySymbol(any()) } just Runs
    }

    private fun repository(): ProductRepository {
        val network = mockk<NetworkMonitor>()
        every { network.isOnline } returns MutableStateFlow(false)
        every { network.isCurrentlyOnline() } answers { online }
        return ProductRepository(mockk<ProductDao>(relaxed = true), firestore, session, network, null, mockk<FirebaseAuth>(relaxed = true))
    }

    @Test
    fun `owner online saves to the cloud first, then locally`() = runBlocking {
        coEvery { firestore.updateShopCurrency("SHOP_1", "৳") } returns Result.success(Unit)

        assertTrue(repository().updateShopCurrency("৳").isSuccess)

        coVerify(ordering = io.mockk.Ordering.ORDERED) {
            firestore.updateShopCurrency("SHOP_1", "৳")
            session.updateCurrencySymbol("৳")
        }
    }

    @Test
    fun `a cloud failure leaves the local currency unchanged`() = runBlocking {
        coEvery { firestore.updateShopCurrency(any(), any()) } returns Result.failure(IllegalStateException("denied"))

        assertTrue(repository().updateShopCurrency("৳").isFailure)

        coVerify(exactly = 0) { session.updateCurrencySymbol(any()) }
    }

    @Test
    fun `staff cannot change the shop currency`() = runBlocking {
        isOwner = false

        val result = repository().updateShopCurrency("৳")

        assertTrue(result.exceptionOrNull() is NotShopOwnerException)
        coVerify(exactly = 0) { firestore.updateShopCurrency(any(), any()) }
        coVerify(exactly = 0) { session.updateCurrencySymbol(any()) }
    }

    @Test
    fun `owner offline is told to connect instead of a change that would be undone`() = runBlocking {
        online = false

        val result = repository().updateShopCurrency("৳")

        assertTrue(result.exceptionOrNull() is OfflineException)
        coVerify(exactly = 0) { session.updateCurrencySymbol(any()) }
    }

    @Test
    fun `demo mode changes the currency locally`() = runBlocking {
        shopId = "DEMO_SHOP_LOCAL"
        online = false

        assertTrue(repository().updateShopCurrency("€").isSuccess)

        coVerify { session.updateCurrencySymbol("€") }
        coVerify(exactly = 0) { firestore.updateShopCurrency(any(), any()) }
    }
}
