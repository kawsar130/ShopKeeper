package com.shopkeeper.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The checks on a category name the owner types (ADR-0007 part 8). */
class CategoryNameValidatorTest {

    private val existing = listOf("General", "Snacks")

    @Test
    fun `a new name must be set, not All and not taken, ignoring case and spaces`() {
        assertEquals(CategoryNameProblem.Empty, CategoryNameValidator.forNew("   ", existing))
        assertEquals(CategoryNameProblem.Reserved, CategoryNameValidator.forNew(" all ", existing))
        assertEquals(CategoryNameProblem.Exists, CategoryNameValidator.forNew(" SNACKS ", existing))
        assertEquals(CategoryNameProblem.Exists, CategoryNameValidator.forNew("general", existing))
        assertNull(CategoryNameValidator.forNew(" Bakery ", existing))
    }

    @Test
    fun `a rename may land on an existing category, which merges them`() {
        assertEquals(CategoryNameProblem.Empty, CategoryNameValidator.forRename(""))
        assertEquals(CategoryNameProblem.Reserved, CategoryNameValidator.forRename("ALL"))
        assertNull(CategoryNameValidator.forRename("Snacks"))
    }
}
