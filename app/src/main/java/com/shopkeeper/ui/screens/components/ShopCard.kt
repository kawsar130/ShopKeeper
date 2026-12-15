package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shopkeeper.ui.theme.ShopSpacing

/**
 * The app's card: flat, on `surface`, with a 1dp `outline` border. Screens draw every card with this
 * (rule test `screens draw cards with ShopCard`). [shape] defaults to the list-card corners; the
 * sign-in card uses `extraLarge` and the shop rows on setup `medium`. With [onClick] the whole card is
 * one button: TalkBack calls it a button, and the ripple follows the rounded corners.
 */
@Composable
fun ShopCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    if (onClick == null) {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            content = content
        )
    } else {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            content = content
        )
    }
}

/**
 * An icon on a tinted rounded square, as at the start of a card's header: 40dp with small corners, or
 * 48dp with medium corners when [large] (a card that heads a screen). Decorative: the title next
 * to it says what it is. [containerColor] and [contentColor] must be a matching pair of colour-scheme
 * roles: a container and its `on…Container` (`primaryContainer`/`onPrimaryContainer` by default,
 * `secondaryContainer`, `errorContainer`), which stay readable in the dark theme.
 */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(
        modifier = modifier
            .size(if (large) 48.dp else 40.dp)
            .clip(if (large) MaterialTheme.shapes.medium else MaterialTheme.shapes.small)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentColor)
    }
}

/**
 * A card's header: an [IconBadge], the title (a TalkBack heading) and an optional subtitle. [large]
 * is for a card that heads a whole screen (shop setup, the Settings profile): `titleLarge` and the
 * 48dp badge. The colours are as for [IconBadge].
 */
@Composable
fun ShopSectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    large: Boolean = false,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
    ) {
        IconBadge(
            icon = icon,
            large = large,
            containerColor = badgeContainerColor,
            contentColor = badgeContentColor
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * A [ShopCard] that starts with a [ShopSectionHeader], then [content] below it, 16dp in from the
 * edges. The Settings sections are built from it.
 */
@Composable
fun ShopSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable ColumnScope.() -> Unit
) {
    ShopCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(ShopSpacing.Large)) {
            ShopSectionHeader(
                title = title,
                icon = icon,
                subtitle = subtitle,
                badgeContainerColor = badgeContainerColor,
                badgeContentColor = badgeContentColor
            )
            Spacer(modifier = Modifier.height(ShopSpacing.Medium))
            content()
        }
    }
}
