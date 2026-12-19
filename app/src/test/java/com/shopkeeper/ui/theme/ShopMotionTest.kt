package com.shopkeeper.ui.theme

import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.theme.ShopMotion.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which way the screen moves: one level deeper slides forward, back slides back, the rest fades. */
class ShopMotionTest {

    private val products = Destination.Products
    private val categories = Destination.Categories
    private val settings = Destination.Settings
    private val staff = Destination.Staff
    private val auth = Destination.SignIn
    private val setup = Destination.ShopSetup

    private fun kind(from: Destination?, to: Destination?) = ShopMotion.kind(from, to)

    @Test
    fun `the sections sit side by side in the bottom bar or rail, so switching between them fades`() {
        assertEquals(Kind.Fade, kind(products, categories))
        assertEquals(Kind.Fade, kind(categories, settings))
        assertEquals(Kind.Fade, kind(settings, products))
        assertEquals(Kind.Fade, kind(categories, products))
    }

    @Test
    fun `Staff is one level below Settings`() {
        assertEquals(Kind.Forward, kind(settings, staff))
        assertEquals(Kind.Back, kind(staff, settings))
    }

    @Test
    fun `sign-in, shop setup and logout fade instead of sliding`() {
        assertEquals(Kind.Fade, kind(auth, products))
        assertEquals(Kind.Fade, kind(setup, products))
        assertEquals(Kind.Fade, kind(auth, setup))
        assertEquals(Kind.Fade, kind(settings, auth))
        assertEquals(Kind.Fade, kind(null, products))
    }
}
