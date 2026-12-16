package com.shopkeeper.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoShopTest {

    @Test
    fun `an empty id or one starting with DEMO, in any case, is a demo shop`() {
        assertTrue(isDemoShopId(""))
        assertTrue(isDemoShopId("DEMO_SHOP_LOCAL"))
        assertTrue(isDemoShopId("demo-123"))
    }

    @Test
    fun `any other id is a real shop`() {
        assertFalse(isDemoShopId("SHOP_A"))
        assertFalse(isDemoShopId("myDEMO"))
    }
}
