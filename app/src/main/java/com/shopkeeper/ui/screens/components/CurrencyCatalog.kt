package com.shopkeeper.ui.screens.components

import com.shopkeeper.ui.util.currencyDisplayName
import com.shopkeeper.ui.util.currencyRegionName
import java.util.Locale

/**
 * A currency the picker lists. [englishName] and [searchTerms] are only matched by the search, so
 * an owner can type "taka" or "Dubai" in any app language; the screen shows the names the
 * platform gives for [code] in the app language ([currencyRows]).
 */
data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val englishName: String,
    val searchTerms: String = ""
)

val POPULAR_CURRENCIES = listOf("$", "৳", "₹", "€", "£", "AED", "SAR")

val ALL_WORLD_CURRENCIES = listOf(
    // Americas
    CurrencyInfo("USD", "$", "US Dollar", "United States"),
    CurrencyInfo("CAD", "C$", "Canadian Dollar", "Canada"),
    CurrencyInfo("MXN", "Mex$", "Mexican Peso", "Mexico"),
    CurrencyInfo("BRL", "R$", "Brazilian Real", "Brazil"),
    CurrencyInfo("ARS", "$", "Argentine Peso", "Argentina"),
    CurrencyInfo("COP", "$", "Colombian Peso", "Colombia"),
    CurrencyInfo("PEN", "S/.", "Peruvian Sol", "Peru"),
    CurrencyInfo("CLP", "$", "Chilean Peso", "Chile"),

    // South Asia
    CurrencyInfo("BDT", "৳", "Bangladeshi Taka", "Bangladesh"),
    CurrencyInfo("INR", "₹", "Indian Rupee", "India"),
    CurrencyInfo("PKR", "₨", "Pakistani Rupee", "Pakistan"),
    CurrencyInfo("LKR", "රු", "Sri Lankan Rupee", "Sri Lanka"),
    CurrencyInfo("NPR", "रू", "Nepalese Rupee", "Nepal"),

    // Middle East
    CurrencyInfo("AED", "AED", "UAE Dirham", "United Arab Emirates Dubai"),
    CurrencyInfo("SAR", "SAR", "Saudi Riyal", "Saudi Arabia"),
    CurrencyInfo("QAR", "QAR", "Qatari Riyal", "Qatar"),
    CurrencyInfo("KWD", "KD", "Kuwaiti Dinar", "Kuwait"),
    CurrencyInfo("OMR", "OMR", "Omani Rial", "Oman"),
    CurrencyInfo("BHD", "BD", "Bahraini Dinar", "Bahrain"),
    CurrencyInfo("JOD", "JD", "Jordanian Dinar", "Jordan"),
    CurrencyInfo("IQD", "IQD", "Iraqi Dinar", "Iraq"),
    CurrencyInfo("ILS", "₪", "Israeli Shekel", "Israel"),

    // Europe
    CurrencyInfo("EUR", "€", "Euro", "European Union Germany France Italy Spain"),
    CurrencyInfo("GBP", "£", "British Pound", "United Kingdom UK London"),
    CurrencyInfo("CHF", "CHF", "Swiss Franc", "Switzerland"),
    CurrencyInfo("PLN", "zł", "Polish Zloty", "Poland"),
    CurrencyInfo("SEK", "kr", "Swedish Krona", "Sweden"),
    CurrencyInfo("NOK", "kr", "Norwegian Krone", "Norway"),
    CurrencyInfo("DKK", "kr", "Danish Krone", "Denmark"),
    CurrencyInfo("TRY", "₺", "Turkish Lira", "Turkey"),
    CurrencyInfo("RUB", "₽", "Russian Ruble", "Russia"),
    CurrencyInfo("HUF", "Ft", "Hungarian Forint", "Hungary"),
    CurrencyInfo("CZK", "Kč", "Czech Koruna", "Czech Republic"),
    CurrencyInfo("RON", "lei", "Romanian Leu", "Romania"),

    // Southeast & East Asia
    CurrencyInfo("SGD", "S$", "Singapore Dollar", "Singapore"),
    CurrencyInfo("MYR", "RM", "Malaysian Ringgit", "Malaysia"),
    CurrencyInfo("IDR", "Rp", "Indonesian Rupiah", "Indonesia"),
    CurrencyInfo("PHP", "₱", "Philippine Peso", "Philippines"),
    CurrencyInfo("THB", "฿", "Thai Baht", "Thailand"),
    CurrencyInfo("VND", "₫", "Vietnamese Dong", "Vietnam"),
    CurrencyInfo("JPY", "¥", "Japanese Yen", "Japan"),
    CurrencyInfo("CNY", "¥", "Chinese Yuan", "China"),
    CurrencyInfo("KRW", "₩", "South Korean Won", "South Korea"),
    CurrencyInfo("HKD", "HK$", "Hong Kong Dollar", "Hong Kong"),
    CurrencyInfo("TWD", "NT$", "New Taiwan Dollar", "Taiwan"),

    // Africa
    CurrencyInfo("NGN", "₦", "Nigerian Naira", "Nigeria"),
    CurrencyInfo("KES", "KSh", "Kenyan Shilling", "Kenya"),
    CurrencyInfo("GHS", "GH₵", "Ghanaian Cedi", "Ghana"),
    CurrencyInfo("ZAR", "R", "South African Rand", "South Africa"),
    CurrencyInfo("EGP", "E£", "Egyptian Pound", "Egypt"),
    CurrencyInfo("MAD", "MAD", "Moroccan Dirham", "Morocco"),
    CurrencyInfo("TZS", "TSh", "Tanzanian Shilling", "Tanzania"),
    CurrencyInfo("UGX", "USh", "Ugandan Shilling", "Uganda"),
    CurrencyInfo("ETB", "Br", "Ethiopian Birr", "Ethiopia"),
    CurrencyInfo("XOF", "CFA", "West African CFA Franc", "Ivory Coast Senegal"),
    CurrencyInfo("XAF", "FCFA", "Central African CFA Franc", "Cameroon"),

    // Oceania
    CurrencyInfo("AUD", "A$", "Australian Dollar", "Australia"),
    CurrencyInfo("NZD", "NZ$", "New Zealand Dollar", "New Zealand")
)

/** One row of the currency picker: the currency and its name and country in the app language. */
data class CurrencyRow(
    val info: CurrencyInfo,
    val name: String,
    val region: String?
)

/** Every listed currency, named in [locale] (the English name when the platform has none). */
fun currencyRows(locale: Locale): List<CurrencyRow> = ALL_WORLD_CURRENCIES.map { info ->
    CurrencyRow(
        info = info,
        name = currencyDisplayName(info.code, locale) ?: info.englishName,
        region = currencyRegionName(info.code, locale)
    )
}

/** The rows whose code, symbol, shown names or English names contain [query], ignoring case. */
fun List<CurrencyRow>.matching(query: String, locale: Locale): List<CurrencyRow> {
    val q = query.trim().lowercase(locale)
    if (q.isEmpty()) return this
    return filter { row ->
        listOfNotNull(row.info.code, row.info.symbol, row.name, row.region, row.info.englishName, row.info.searchTerms)
            .any { it.lowercase(locale).contains(q) }
    }
}
