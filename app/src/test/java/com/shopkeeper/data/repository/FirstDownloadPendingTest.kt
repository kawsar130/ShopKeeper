package com.shopkeeper.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.util.NetworkMonitor
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The product list shows "Downloading your products…" for a shop that has never reached this
 * device. That must not hang on the sync status alone: a background push can report success
 * before the first download of a newly opened shop arrives.
 */
// Robolectric, because the repository logs from its own background scope (android.util.Log).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FirstDownloadPendingTest {

    private val shopId = MutableStateFlow("SHOP_1")
    private val lastSyncTime = MutableStateFlow(0L)
    private val online = MutableStateFlow(true)
    private lateinit var repository: ProductRepository

    @Before
    fun setUp() {
        val session = mockk<UserSessionRepository>(relaxed = true)
        every { session.shopIdFlow } returns shopId
        every { session.lastSyncTimeFlow } returns lastSyncTime
        coEvery { session.getShopId() } answers { shopId.value }
        val network = mockk<NetworkMonitor>()
        every { network.isOnline } returns online
        every { network.isCurrentlyOnline() } answers { online.value }
        repository = ProductRepository(
            mockk<ProductDao>(relaxed = true),
            mockk<FirestoreService>(relaxed = true),
            session,
            network,
            null,
            mockk<FirebaseAuth>(relaxed = true)
        )
    }

    @Test
    fun `a cloud shop never synced here is waiting for its first download`() = runTest {
        assertTrue(repository.isFirstDownloadPending.first())
    }

    @Test
    fun `the network watcher's success without a download does not end the wait`() = runTest {
        // Online with nothing to upload, the watcher reports success (after a short real-time delay).
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { repository.syncStatus.first { it is SyncStatus.Success } }
        }

        assertTrue(repository.isFirstDownloadPending.first())
    }

    @Test
    fun `a shop synced once is not`() = runTest {
        lastSyncTime.value = 1_700_000_000_000L

        assertFalse(repository.isFirstDownloadPending.first())
    }

    @Test
    fun `demo shops never download`() = runTest {
        shopId.value = "DEMO_SHOP_LOCAL"
        assertFalse(repository.isFirstDownloadPending.first())

        shopId.value = ""
        assertFalse(repository.isFirstDownloadPending.first())
    }

    @Test
    fun `offline, nothing is on its way`() = runTest {
        online.value = false

        // An offline full sync reports Offline instead of downloading.
        repository.syncFromRemote()

        assertFalse(repository.isFirstDownloadPending.first())
    }
}
