package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.GreenSuccess
import com.shopkeeper.ui.theme.GreenSuccessDark
import com.shopkeeper.ui.util.ShopSnackbarVisuals
import com.shopkeeper.ui.util.UserMessage

/**
 * Snackbar host for every screen. Show messages with
 * [com.shopkeeper.ui.util.showUserMessage], so the snackbar knows their kind; a plain
 * `showSnackbar(String)` is shown as [UserMessage.Kind.Info].
 */
@Composable
fun ShopSnackbarHost(hostState: SnackbarHostState) {
    SnackbarHost(hostState) { data ->
        val kind = (data.visuals as? ShopSnackbarVisuals)?.kind ?: UserMessage.Kind.Info
        ShopSnackbar(message = data.visuals.message, kind = kind)
    }
}

/** One snackbar: the icon and its color come from [kind], never from the (translated) text. */
@Composable
fun ShopSnackbar(message: String, kind: UserMessage.Kind, modifier: Modifier = Modifier) {
    val isDark = isSystemInDarkTheme()
    // Success green moves to a semantic theme token in task P1-05.
    val (icon, tint, description) = when (kind) {
        UserMessage.Kind.Success -> Triple(
            Icons.Default.CheckCircle,
            if (isDark) GreenSuccessDark else GreenSuccess,
            R.string.status_success
        )

        UserMessage.Kind.Error -> Triple(Icons.Default.ErrorOutline, MaterialTheme.colorScheme.error, R.string.status_error)

        UserMessage.Kind.Info -> Triple(Icons.Default.Info, MaterialTheme.colorScheme.inverseOnSurface, R.string.status_info)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
