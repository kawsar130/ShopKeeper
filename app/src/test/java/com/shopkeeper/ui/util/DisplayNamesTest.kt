package com.shopkeeper.ui.util

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.ALL_WORLD_CURRENCIES
import com.shopkeeper.ui.screens.components.currencyRows
import com.shopkeeper.ui.screens.components.matching
import com.shopkeeper.ui.viewmodel.CatalogRules
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Stored keys (units, "All", "General", currency codes) are shown in the app language. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DisplayNamesTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val bn = Locale.forLanguageTag("bn")
    private val es = Locale.forLanguageTag("es")

    private fun unit(key: String): String = unitLabelRes(key)?.let(context::getString) ?: key
    private fun category(name: String): String = categoryLabelRes(name)?.let(context::getString) ?: name

    @Test
    fun `built-in units and the reserved categories have strings, typed ones do not`() {
        (BUILT_IN_UNITS + "PCS").forEach { assertTrue(it, unitLabelRes(it) != null) }
        assertNull(unitLabelRes("dozen"))
        assertEquals(R.string.products_filter_all, categoryLabelRes("All"))
        assertEquals(R.string.category_default_general, categoryLabelRes("General"))
        assertNull(categoryLabelRes("Groceries"))
    }

    @Test
    fun `a name typed as any language shows All or General is stored as All or General`() {
        // Fails when a language is added, or a translation changes, without CatalogRules following.
        AppLanguage.entries.filter { it != AppLanguage.SYSTEM }.forEach { language ->
            val config = Configuration(context.resources.configuration)
            config.setLocale(Locale.forLanguageTag(language.code))
            val localized = context.createConfigurationContext(config)
            val all = localized.getString(R.string.products_filter_all)
            val general = localized.getString(R.string.category_default_general)

            assertEquals("$language: $all", "All", CatalogRules.storedName(" ${all.uppercase()} "))
            assertEquals("$language: $general", "General", CatalogRules.storedName(general))
        }
        assertEquals("Groceries", CatalogRules.storedName(" Groceries "))
    }

    @Test
    fun `english shows the stored keys`() {
        assertEquals("pcs", unit("pcs"))
        assertEquals("All", category("All"))
        assertEquals("General", category("General"))
    }

    @Test
    @Config(qualifiers = "bn")
    fun `bengali translates units and the reserved categories, and keeps typed names`() {
        assertEquals("পিস", unit("pcs"))
        assertEquals("কেজি", unit("kg"))
        assertEquals("dozen", unit("dozen"))
        assertEquals("সব", category("All"))
        assertEquals("সাধারণ", category("General"))
        assertEquals("Groceries", category("Groceries"))
    }

    @Test
    @Config(qualifiers = "es")
    fun `spanish translates units`() {
        assertEquals("pzas", unit("pcs"))
        assertEquals("caja", unit("box"))
        assertEquals("Todos", category("All"))
    }

    @Test
    fun `currency names and countries follow the language`() {
        assertEquals("Bangladeshi Taka", currencyDisplayName("BDT", Locale.ENGLISH))
        assertEquals("বাংলাদেশী টাকা", currencyDisplayName("BDT", bn))
        assertEquals("Euro", currencyDisplayName("EUR", es))
        assertEquals("Bangladesh", currencyRegionName("BDT", Locale.ENGLISH))
        assertEquals("বাংলাদেশ", currencyRegionName("BDT", bn))
        assertEquals("Unión Europea", currencyRegionName("EUR", es))
        assertNull(currencyRegionName("XOF", Locale.ENGLISH))
        assertNull(currencyDisplayName("ZZZ", Locale.ENGLISH))
    }

    @Test
    fun `every listed currency has a name and every single-country one a country`() {
        currencyRows(Locale.ENGLISH).forEach { row ->
            assertTrue(row.info.code, row.name.isNotBlank())
            assertTrue(row.info.code, row.info.code.startsWith("X") || row.region != null)
        }
        assertEquals(ALL_WORLD_CURRENCIES.size, currencyRows(bn).size)
    }

    @Test
    fun `the currency search matches the shown names and the english ones`() {
        val rows = currencyRows(bn)
        fun codes(query: String) = rows.matching(query, bn).map { it.info.code }
        assertTrue(codes("টাকা").contains("BDT"))
        assertTrue(codes("taka").contains("BDT"))
        assertTrue(codes("Dubai").contains("AED"))
        assertTrue(codes("৳").contains("BDT"))
        assertEquals(rows.size, codes("  ").size)
    }
}
