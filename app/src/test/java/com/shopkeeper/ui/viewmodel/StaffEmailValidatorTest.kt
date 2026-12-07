package com.shopkeeper.ui.viewmodel

import com.shopkeeper.data.model.StaffMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The checks on an address the owner types to add as staff (ADR-0007 part 8). */
class StaffEmailValidatorTest {

    @Test
    fun `the validator reports the first problem, ignoring case and spaces`() {
        val staff = listOf(StaffMember(email = "ana@shop.test"))
        fun check(input: String) = StaffEmailValidator.validate(input, ownEmail = " Owner@Shop.test ", staff = staff)

        assertEquals(StaffEmailProblem.Empty, check(""))
        assertEquals(StaffEmailProblem.Empty, check("   "))
        assertEquals(StaffEmailProblem.Invalid, check("ben"))
        assertEquals(StaffEmailProblem.Invalid, check("ben@shop"))
        assertEquals(StaffEmailProblem.Invalid, check("ben.shop.test"))
        assertEquals(StaffEmailProblem.Self, check("OWNER@shop.test"))
        assertEquals(StaffEmailProblem.AlreadyAdded, check(" Ana@Shop.Test "))
        assertNull(check("ben@shop.test"))
    }
}
