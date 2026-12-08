package com.shopkeeper.ui.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import kotlinx.serialization.Serializable

/**
 * Every screen in the app, as a type (ADR-0007 part 9). Navigation code and the code that needs
 * to know where the user is (the navigation shell, [com.shopkeeper.ui.theme.ShopMotion]) use these
 * types, never route strings.
 */
sealed interface Destination {

    /** Google sign-in and Demo Mode. */
    @Serializable
    data object SignIn : Destination

    /** Create a shop, or pick one of the shops this account belongs to. */
    @Serializable
    data object ShopSetup : Destination

    @Serializable
    data object Products : Destination

    /**
     * The product form, a dialog over the product list (ADR-0007 part 6): edits the product with
     * [productId], or adds one when it is null.
     */
    @Serializable
    data class ProductForm(val productId: String? = null) : Destination

    @Serializable
    data object Categories : Destination

    @Serializable
    data object Settings : Destination

    @Serializable
    data object Staff : Destination

    companion object {
        /** Every destination, so a back stack entry can be mapped back to its type. */
        val all: List<Destination> = listOf(SignIn, ShopSetup, Products, ProductForm(), Categories, Settings, Staff)
    }
}

/** The signed-out part of the app: sign-in and shop setup. */
@Serializable
data object AuthGraph

/** The app once a shop is open: products, categories, settings and staff. */
@Serializable
data object MainGraph

/**
 * Where the session puts the user. Only the session state chooses this (ADR-0007 part 9): screens
 * change the state (sign in, create or pick a shop, log out) and the NavHost follows it.
 */
enum class SessionTarget { SignIn, ShopSetup, Main }

/**
 * The [Destination] this navigation destination shows, or null for a graph or an unknown one. It
 * names the screen only: for a screen with arguments it is the entry in [Destination.all]
 * (`ProductForm()`), never the arguments the entry was opened with.
 */
fun NavDestination?.toDestination(): Destination? = this?.let { navDestination ->
    Destination.all.firstOrNull { navDestination.hasRoute(it::class) }
}
