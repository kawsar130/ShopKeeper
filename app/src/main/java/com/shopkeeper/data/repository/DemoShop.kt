package com.shopkeeper.data.repository

/**
 * Demo Mode's shops stay on the phone and never sync: their id is empty or starts with "DEMO"
 * (AGENTS.md, pitfalls). The one place that rule is written.
 */
fun isDemoShopId(shopId: String): Boolean = shopId.isEmpty() || shopId.startsWith("DEMO", ignoreCase = true)
