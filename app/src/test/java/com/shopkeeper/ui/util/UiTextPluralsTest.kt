package com.shopkeeper.ui.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A count picks the plural form of the sentence, in each language. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class UiTextPluralsTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun renamed(count: Int): String {
        val text = UiText.PluralsResource(R.plurals.category_renamed_success, count, count)
        return text.asString(context)
    }

    @Test
    fun `english picks one or other`() {
        assertEquals("Category renamed (1 product updated).", renamed(1))
        assertEquals("Category renamed (3 products updated).", renamed(3))
    }

    @Test
    @Config(qualifiers = "es")
    fun `spanish picks one or other`() {
        assertEquals("Categoría renombrada (1 producto actualizado).", renamed(1))
        assertEquals("Categoría renombrada (3 productos actualizados).", renamed(3))
    }

    @Test
    @Config(qualifiers = "bn")
    fun `bengali uses one form, with Bengali digits, for every count`() {
        assertEquals("ক্যাটাগরির নাম পরিবর্তন করা হয়েছে (০টি পণ্য আপডেট হয়েছে)।", renamed(0))
        assertEquals("ক্যাটাগরির নাম পরিবর্তন করা হয়েছে (১টি পণ্য আপডেট হয়েছে)।", renamed(1))
        assertEquals("ক্যাটাগরির নাম পরিবর্তন করা হয়েছে (৩টি পণ্য আপডেট হয়েছে)।", renamed(3))
    }

    @Test
    fun `english zero takes the other form`() {
        assertEquals("Category renamed (0 products updated).", renamed(0))
    }

    @Test
    @Config(qualifiers = "bn")
    fun `a translated name inside a sentence is resolved in the same language`() {
        val general = UiText.StringResource(R.string.category_default_general)
        val text = UiText.PluralsResource(R.plurals.category_deleted_reassigned, 2, 2, general)
        assertEquals("ক্যাটাগরি মুছে ফেলা হয়েছে (২টি পণ্য সাধারণ-এ স্থানান্তরিত হয়েছে)।", text.asString(context))
    }
}
