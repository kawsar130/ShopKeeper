package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.caption
import com.shopkeeper.ui.theme.fieldLabel

/**
 * Why something failed, or a warning before it happens, in a tinted box: an [icon], the [message] and
 * optional [details] under it. TalkBack reads it when it appears (a polite live region), so the user
 * hears an error that shows up after they tap.
 *
 * Callers resolve their `UiText` with `asString()` and keep their own `AnimatedVisibility` and the
 * space around the banner.
 */
@Composable
fun ShopErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.ErrorOutline,
    details: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.errorContainer)
            // One TalkBack stop for the message and its details, read when it appears.
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(ShopSpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.fieldLabel
            )
            if (!details.isNullOrBlank()) {
                Text(
                    text = details,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.padding(top = ShopSpacing.ExtraSmall)
                )
            }
        }
    }
}
