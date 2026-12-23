package com.shopkeeper.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.shopkeeper.R

/** The three sections of an open shop, in the order the bottom bar and the rail show them. */
internal enum class ShopSection(
    val destination: Destination,
    @param:StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    Products(Destination.Products, R.string.nav_products, Icons.Outlined.Inventory2, Icons.Filled.Inventory2),
    Categories(Destination.Categories, R.string.nav_categories, Icons.Outlined.Category, Icons.Filled.Category),
    Settings(Destination.Settings, R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings);

    companion object {
        /**
         * The section [destination] belongs to, or null outside a shop (sign-in, shop setup). The product
         * form is a dialog over the list and Staff opens from Settings, so they keep those selected.
         */
        fun of(destination: Destination?): ShopSection? = when (destination) {
            Destination.Products, is Destination.ProductForm -> Products
            Destination.Categories -> Categories
            Destination.Settings, Destination.Staff -> Settings
            Destination.SignIn, Destination.ShopSetup, null -> null
        }
    }
}

/**
 * Whether [destination] is a shop screen that shows without the product list. The splash waits for the
 * list, so when the app is restored on such a screen (after process death) the screen itself has to end
 * it. The product form is a dialog over the list, which draws under it.
 */
internal fun showsWithoutProductList(destination: Destination?): Boolean = when (destination) {
    Destination.Products, is Destination.ProductForm -> false
    else -> ShopSection.of(destination) != null
}
