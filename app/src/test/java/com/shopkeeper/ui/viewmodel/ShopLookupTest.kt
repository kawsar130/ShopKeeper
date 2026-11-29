package com.shopkeeper.ui.viewmodel

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A signed-in user with no saved shop is routed by the result of the shop lookup. A failed
 * lookup must be reported, never treated as "no shops" (which offers to create a new shop).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ShopLookupTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var firestore: FirestoreService

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        firestore = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun signedInViewModel(): AuthViewModel {
        val session = mockk<UserSessionRepository>(relaxed = true)
        coEvery { session.getShopId() } returns ""
        val user = mockk<FirebaseUser>()
        every { user.email } returns "owner@example.com"
        every { user.displayName } returns "Owner"
        every { user.uid } returns "UID_1"
        val auth = mockk<FirebaseAuth>()
        every { auth.currentUser } returns user
        return AuthViewModel(session, firestore, mockk(relaxed = true), auth)
    }

    @Test
    fun `failed shop lookup shows an error instead of shop setup`() = runTest(dispatcher) {
        coEvery { firestore.findUserShops(any(), any()) } returns
            Result.failure(IllegalStateException("PERMISSION_DENIED"))

        val state = signedInViewModel().authState.value

        assertTrue("Expected an error, got $state", state is AuthState.Error)
        val message = (state as AuthState.Error).message as UiText.StringResource
        assertEquals(R.string.auth_error_shop_lookup_failed, message.resId)
    }

    @Test
    fun `successful lookup with no shops goes to shop setup`() = runTest(dispatcher) {
        coEvery { firestore.findUserShops(any(), any()) } returns Result.success(emptyList())

        val state = signedInViewModel().authState.value

        assertTrue("Expected shop setup, got $state", state is AuthState.NeedsShopSetup)
    }

    @Test
    fun `several shops are offered for selection`() = runTest(dispatcher) {
        val shops = listOf(
            ShopInfo(shopId = "A", shopName = "A", currencySymbol = "$", ownerEmail = "owner@example.com", isOwner = true),
            ShopInfo(shopId = "B", shopName = "B", currencySymbol = "$", ownerEmail = "boss@example.com", isOwner = false)
        )
        coEvery { firestore.findUserShops(any(), any()) } returns Result.success(shops)

        val state = signedInViewModel().authState.value

        assertTrue("Expected shop selection, got $state", state is AuthState.SelectExistingShop)
    }
}
