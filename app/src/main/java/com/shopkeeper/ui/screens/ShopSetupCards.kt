package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.screens.components.CurrencySelector
import com.shopkeeper.ui.screens.components.ShopCard
import com.shopkeeper.ui.screens.components.ShopErrorBanner
import com.shopkeeper.ui.screens.components.ShopSectionHeader
import com.shopkeeper.ui.screens.components.ShopTextField
import com.shopkeeper.ui.theme.ShopMotion
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.viewmodel.ShopSetupAction
import com.shopkeeper.ui.viewmodel.ShopSetupUiState

// The steps of shop setup, drawn by ShopSetupScreen.

@Composable
internal fun ChooseShopCard(state: ShopSetupUiState, onAction: (ShopSetupAction) -> Unit, onLogOut: () -> Unit) {
    // The whole card scrolls, so Create and Log out stay reachable on a short screen or with large text
    // (U-24). An account owns or works in a few shops, so the list is a plain Column as tall as it needs.
    ShopCard(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Column(modifier = Modifier.padding(ShopSpacing.ExtraLarge)) {
            ShopSectionHeader(
                title = stringResource(R.string.setup_existing_shops_header),
                icon = Icons.Default.CloudDone,
                subtitle = stringResource(R.string.setup_or_select_existing),
                large = true,
                badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                badgeContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Large))

            Column(
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Medium),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.shops.forEach { shop ->
                    key(shop.shopId) {
                        ShopRow(shop = shop, onClick = { onAction(ShopSetupAction.ShopChosen(shop)) })
                    }
                }
            }

            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            OutlinedButton(
                onClick = { onAction(ShopSetupAction.CreateInsteadClicked) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(ShopSpacing.Small))
                Text(
                    text = stringResource(R.string.setup_create_shop_button),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(ShopSpacing.Small))
            QuietTextButton(text = stringResource(R.string.action_logout), onClick = onLogOut)
        }
    }
}

@Composable
private fun ShopRow(shop: ShopInfo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ShopCard(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ShopSpacing.Large),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shop.shopName,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.fieldText,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (shop.isOwner) {
                        stringResource(R.string.settings_owner_badge)
                    } else {
                        shop.ownerEmail
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
internal fun LoadingCard() {
    ShopCard(modifier = Modifier.fillMaxWidth(0.9f)) {
        Column(
            modifier = Modifier.padding(ShopSpacing.Huge),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp
            )
            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            Text(
                text = stringResource(R.string.action_loading),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.setup_subtitle),
                style = MaterialTheme.typography.bodyCompact,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = ShopSpacing.ExtraSmall)
            )
        }
    }
}

/** The shop lookup failed. Only retrying or logging out: creating a shop now could duplicate one. */
@Composable
internal fun LookupFailedCard(state: ShopSetupUiState, onAction: (ShopSetupAction) -> Unit, onLogOut: () -> Unit) {
    ShopCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.ExtraLarge)) {
            SetupHeader()
            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            state.error?.let { ShopErrorBanner(message = it.asString()) }
            Spacer(modifier = Modifier.height(ShopSpacing.ExtraLarge))
            Button(
                onClick = { onAction(ShopSetupAction.RetryClicked) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.action_retry),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.fieldText
                )
            }
            Spacer(modifier = Modifier.height(ShopSpacing.Small))
            QuietTextButton(text = stringResource(R.string.action_logout), onClick = onLogOut)
        }
    }
}

@Composable
internal fun CreateShopCard(state: ShopSetupUiState, onAction: (ShopSetupAction) -> Unit, onCancel: () -> Unit) {
    ShopCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(ShopSpacing.ExtraLarge)
                .verticalScroll(rememberScrollState())
        ) {
            SetupHeader()

            Spacer(modifier = Modifier.height(ShopSpacing.Large))

            val nameError = state.shopNameError?.asString()
            ShopTextField(
                value = state.shopName,
                onValueChange = { onAction(ShopSetupAction.ShopNameChanged(it)) },
                label = stringResource(R.string.setup_shop_name_label),
                placeholder = stringResource(R.string.setup_shop_name_placeholder),
                isError = nameError != null,
                errorMessage = nameError,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Store,
                        contentDescription = null,
                        tint = if (nameError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Large))

            Text(
                text = stringResource(R.string.setup_currency_label),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(ShopSpacing.Small))

            CurrencySelector(
                selectedCurrency = state.currency,
                onCurrencySelected = { onAction(ShopSetupAction.CurrencyChanged(it)) }
            )

            AnimatedVisibility(
                visible = state.error != null,
                enter = ShopMotion.expandIn(),
                exit = ShopMotion.collapseOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(ShopSpacing.Medium))
                    ShopErrorBanner(message = state.error?.asString().orEmpty())
                }
            }

            Spacer(modifier = Modifier.height(ShopSpacing.ExtraLarge))

            CreateButton(isCreating = state.isCreating, onClick = { onAction(ShopSetupAction.CreateClicked) })

            Spacer(modifier = Modifier.height(ShopSpacing.Small))
            // Not while creating: logging out then could race the shop being saved.
            QuietTextButton(
                text = stringResource(R.string.action_cancel),
                onClick = onCancel,
                enabled = !state.isCreating
            )
        }
    }
}

@Composable
private fun CreateButton(isCreating: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // While it works the button is disabled; these keep its progress text readable.
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        enabled = !isCreating
    ) {
        if (isCreating) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = LocalContentColor.current,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = stringResource(R.string.setup_create_shop_button),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.fieldText
            )
        }
    }
}

/** The store icon, "Setup Your Shop" and its subtitle. */
@Composable
private fun SetupHeader() {
    ShopSectionHeader(
        title = stringResource(R.string.setup_title),
        icon = Icons.Default.Store,
        subtitle = stringResource(R.string.setup_subtitle),
        large = true
    )
}

/** Log out or Cancel, under the main button. */
@Composable
private fun QuietTextButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        // Through the button's colours, not the text's, so a disabled button looks disabled.
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.fieldLabel,
            fontWeight = FontWeight.Medium
        )
    }
}
