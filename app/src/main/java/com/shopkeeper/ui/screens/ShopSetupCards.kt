package com.shopkeeper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.ui.screens.components.CurrencySelector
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
private fun SetupCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
internal fun ChooseShopCard(state: ShopSetupUiState, onAction: (ShopSetupAction) -> Unit, onLogOut: () -> Unit) {
    SetupCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.ExtraLarge)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = stringResource(R.string.setup_existing_shops_header),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = stringResource(R.string.setup_or_select_existing),
                style = MaterialTheme.typography.bodyCompact,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = ShopSpacing.ExtraSmall, bottom = ShopSpacing.Large)
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Medium),
                modifier = Modifier.fillMaxWidth().height(200.dp)
            ) {
                items(state.shops, key = { it.shopId }) { shop ->
                    ShopRow(
                        shop = shop,
                        onClick = { onAction(ShopSetupAction.ShopChosen(shop)) },
                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                    )
                }
            }

            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            OutlinedButton(
                onClick = { onAction(ShopSetupAction.CreateInsteadClicked) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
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
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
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
    SetupCard(modifier = Modifier.fillMaxWidth(0.9f)) {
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
    SetupCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.ExtraLarge)) {
            SetupHeader()
            Spacer(modifier = Modifier.height(ShopSpacing.Large))
            state.error?.let { ErrorBanner(text = it.asString()) }
            Spacer(modifier = Modifier.height(ShopSpacing.ExtraLarge))
            Button(
                onClick = { onAction(ShopSetupAction.RetryClicked) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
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
    SetupCard(modifier = Modifier.fillMaxWidth()) {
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
                    ErrorBanner(text = state.error?.asString().orEmpty())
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
            .height(50.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        enabled = !isCreating
    ) {
        if (isCreating) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Store,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Column {
            Text(
                text = stringResource(R.string.setup_title),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.setup_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorBanner(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(ShopSpacing.Medium)
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodySmall
        )
    }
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
