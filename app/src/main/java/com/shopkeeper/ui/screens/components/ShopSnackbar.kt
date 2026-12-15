package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.shopColors
import com.shopkeeper.ui.util.ShopSnackbarVisuals
import com.shopkeeper.ui.util.UserMessage

/**
 * Snackbar host for every screen. Show messages with
 * [com.shopkeeper.ui.util.showUserMessage], so the snackbar knows their kind; a plain
 * `showSnackbar(String)` is shown as [UserMessage.Kind.Info].
 */
@Composable
fun ShopSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val kind = (data.visuals as? ShopSnackbarVisuals)?.kind ?: UserMessage.Kind.Info
        ShopSnackbar(message = data.visuals.message, kind = kind)
    }
}

/**
 * One snackbar: the icon and its color come from [kind], never from the (translated) text. It sits on
 * `inverseSurface`, so its icons use the inverse success and error colours.
 */
@Composable
fun ShopSnackbar(message: String, kind: UserMessage.Kind, modifier: Modifier = Modifier) {
    val (icon, tint, description) = when (kind) {
        UserMessage.Kind.Success -> Triple(
            Icons.Default.CheckCircle,
            MaterialTheme.shopColors.inverseSuccess,
            R.string.status_success
        )

        UserMessage.Kind.Error -> Triple(
            Icons.Default.ErrorOutline,
            MaterialTheme.shopColors.inverseError,
            R.string.status_error
        )

        UserMessage.Kind.Info -> Triple(Icons.Default.Info, MaterialTheme.colorScheme.inverseOnSurface, R.string.status_info)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Medium),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(description),
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
