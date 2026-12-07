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

    private fun phone(from: Destination?, to: Destination?) = ShopMotion.kind(from, to, sideRailShown = false)
    private fun tablet(from: Destination?, to: Destination?) = ShopMotion.kind(from, to, sideRailShown = true)

    @Test
    fun `on a phone, opening Categories or Settings slides forward and returning slides back`() {
        assertEquals(Kind.Forward, phone(products, categories))
        assertEquals(Kind.Forward, phone(products, settings))
        assertEquals(Kind.Back, phone(categories, products))
        assertEquals(Kind.Back, phone(settings, products))
    }

    @Test
    fun `Staff is one level below Settings on every screen size`() {
        assertEquals(Kind.Forward, phone(settings, staff))
        assertEquals(Kind.Back, phone(staff, settings))
        assertEquals(Kind.Forward, tablet(settings, staff))
        assertEquals(Kind.Back, tablet(staff, settings))
    }

    @Test
    fun `side rail sections are side by side, so switching between them fades`() {
        assertEquals(Kind.Fade, tablet(products, categories))
        assertEquals(Kind.Fade, tablet(categories, settings))
        assertEquals(Kind.Fade, tablet(settings, products))
    }

    @Test
    fun `sign-in, shop setup and logout fade instead of sliding`() {
        assertEquals(Kind.Fade, phone(auth, products))
        assertEquals(Kind.Fade, phone(setup, products))
        assertEquals(Kind.Fade, phone(auth, setup))
        assertEquals(Kind.Fade, phone(settings, auth))
        assertEquals(Kind.Fade, phone(null, products))
    }
}
