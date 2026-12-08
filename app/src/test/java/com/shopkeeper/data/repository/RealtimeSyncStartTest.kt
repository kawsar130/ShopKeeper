package com.shopkeeper.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.util.NetworkMonitor
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Sign-in, the network watcher and manual sync all ask for realtime sync. Each attach downloads
 * and rewrites the whole product list, so it must happen once per shop, not once per caller.
 */
// Robolectric, because the repository logs from its own background scope (android.util.Log), which
// throws on the plain JVM after the test has ended and fails a later test.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RealtimeSyncStartTest {

    private lateinit var firestore: FirestoreService
    private lateinit var repository: ProductRepository
    private val onError = slot<(Exception) -> Unit>()

    @Before
    fun setUp() {
        firestore = mockk()
        every { firestore.observeProducts(any(), any(), capture(onError)) } returns mockk<ListenerRegistration>(relaxed = true)
        every { firestore.observeShop(any(), any()) } returns mockk<ListenerRegistration>(relaxed = true)
        val session = mockk<UserSessionRepository>(relaxed = true)
        every { session.shopIdFlow } returns flowOf("")
        val network = mockk<NetworkMonitor>()
        every { network.isOnline } returns MutableStateFlow(false)
        every { network.isCurrentlyOnline() } returns true
        repository = ProductRepository(mockk<ProductDao>(relaxed = true), firestore, session, network, null, mockk<FirebaseAuth>(relaxed = true))
    }

    @Test
    fun `repeated starts for the same shop attach the listener once`() {
        repeat(3) { repository.startRealtimeSync("SHOP_1") }

        verify(exactly = 1) { firestore.observeProducts("SHOP_1", any(), any()) }
    }

    @Test
    fun `switching shop or stopping lets the next start attach again`() {
        repository.startRealtimeSync("SHOP_1")
        repository.startRealtimeSync("SHOP_2")
        repository.stopRealtimeSync()
        repository.startRealtimeSync("SHOP_2")

        verify(exactly = 1) { firestore.observeProducts("SHOP_1", any(), any()) }
        verify(exactly = 2) { firestore.observeProducts("SHOP_2", any(), any()) }
    }

    @Test
    fun `a failed listener is replaced on the next start`() {
        repository.startRealtimeSync("SHOP_1")
        onError.captured(IllegalStateException("listener failed"))
        repository.startRealtimeSync("SHOP_1")

        verify(exactly = 2) { firestore.observeProducts("SHOP_1", any(), any()) }
    }
}
