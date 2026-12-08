package com.shopkeeper.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.shopkeeper.data.model.ShopInfo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The saved sign-in the session is derived from, on the real DataStore. The session reads the shop
 * and the user from one snapshot ([UserSessionRepository.savedSignInFlow]), so every write must
 * leave both as the session expects.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UserSessionRepositoryTest {

    private val repository = UserSessionRepository(ApplicationProvider.getApplicationContext<Context>())
    private val shop = ShopInfo(shopId = "SHOP_A", shopName = "Corner Shop", currencySymbol = "৳")
    private val signedOut = SavedSignIn(shopId = "", uid = "")

    @Before
    fun setUp() = runBlocking {
        // The DataStore is one per process, so a test starts from whatever the last one saved.
        repository.clearSession()
    }

    @Test
    fun `saving the user and the shop together is one change with both`() = runTest {
        repository.savedSignInFlow.test {
            assertEquals(signedOut, awaitItem())

            repository.saveUserAndShop(email = "demo@shop.test", name = "Demo", uid = "DEMO_USER", shopInfo = shop)

            assertEquals(SavedSignIn(shopId = "SHOP_A", uid = "DEMO_USER"), awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `saving the user sets only the uid`() = runTest {
        repository.saveUser(email = "Owner@Shop.test", name = "Owner", uid = "UID_1")

        assertEquals(SavedSignIn(shopId = "", uid = "UID_1"), repository.savedSignInFlow.first())
        assertEquals("owner@shop.test", repository.getEmail())
    }

    @Test
    fun `saving a shop keeps the signed-in user`() = runTest {
        repository.saveUser(email = "owner@shop.test", name = "Owner", uid = "UID_1")

        repository.saveShopInfo(shop)

        assertEquals(SavedSignIn(shopId = "SHOP_A", uid = "UID_1"), repository.savedSignInFlow.first())
        assertEquals("SHOP_A", repository.getShopId())
        assertEquals("UID_1", repository.getUid())
    }

    @Test
    fun `clearing the session empties both`() = runTest {
        repository.saveUserAndShop(email = "owner@shop.test", name = "Owner", uid = "UID_1", shopInfo = shop)

        repository.clearSession()

        assertEquals(signedOut, repository.savedSignInFlow.first())
    }
}
