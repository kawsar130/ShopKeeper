package com.shopkeeper.ui.screens

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.viewmodel.SetupStep
import com.shopkeeper.ui.viewmodel.ShopSetupUiState
import kotlinx.collections.immutable.persistentListOf

// Previews of ShopSetupScreen (ADR-0007 part 1). The screenshot tests render the same states.

@Preview(name = "Create a shop")
@Composable
private fun ShopSetupCreatePreview() {
    ShopKeeperTheme {
        ShopSetupScreen(
            state = ShopSetupUiState(step = SetupStep.CreateShop, shopName = "Corner Shop"),
            onAction = {},
            onLogOut = {}
        )
    }
}

@Preview(name = "Choose a shop", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ShopSetupChoosePreview() {
    ShopKeeperTheme(darkTheme = true) {
        ShopSetupScreen(
            state = ShopSetupUiState(
                step = SetupStep.ChooseShop,
                shops = persistentListOf(
                    ShopInfo(shopId = "1", shopName = "Corner Shop", ownerEmail = "me@cornershop.test", isOwner = true),
                    ShopInfo(shopId = "2", shopName = "Market Stall", ownerEmail = "ana@market.test", isOwner = false)
                )
            ),
            onAction = {},
            onLogOut = {}
        )
    }
}

@Preview(name = "Lookup failed")
@Composable
private fun ShopSetupLookupFailedPreview() {
    ShopKeeperTheme {
        ShopSetupScreen(
            state = ShopSetupUiState(
                step = SetupStep.LookupFailed,
                error = UiText.StringResource(R.string.auth_error_shop_lookup_failed, "timeout")
            ),
            onAction = {},
            onLogOut = {}
        )
    }
}
