package com.shopkeeper.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.viewmodel.SetupStep
import com.shopkeeper.ui.viewmodel.ShopSetupAction
import com.shopkeeper.ui.viewmodel.ShopSetupUiState
import com.shopkeeper.ui.viewmodel.ShopSetupViewModel

/**
 * Shop setup: pick one of the account's shops or create one. Picking or creating saves the shop,
 * and the session opens it (ADR-0007 part 9).
 *
 * @param onLogOut leaves setup for sign-in; the session logs out.
 */
@Composable
fun ShopSetupRoute(
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ShopSetupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ShopSetupScreen(state = state, onAction = viewModel::onAction, onLogOut = onLogOut, modifier = modifier)
}

/** Stateless: everything comes from [state], and every tap goes to [onAction] (or [onLogOut]). */
@Composable
fun ShopSetupScreen(
    state: ShopSetupUiState,
    onAction: (ShopSetupAction) -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(ShopSpacing.LargePlus),
        contentAlignment = Alignment.Center
    ) {
        // The cap first: after fillMaxWidth() it would never apply. Same width as the sign-in card.
        Box(
            modifier = Modifier.widthIn(max = AuthCardMaxWidth).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when (state.step) {
                SetupStep.Loading -> LoadingCard()
                SetupStep.LookupFailed -> LookupFailedCard(state = state, onAction = onAction, onLogOut = onLogOut)
                SetupStep.ChooseShop -> ChooseShopCard(state = state, onAction = onAction, onLogOut = onLogOut)
                SetupStep.CreateShop -> CreateShopCard(state = state, onAction = onAction, onCancel = onLogOut)
            }
        }
    }
}
