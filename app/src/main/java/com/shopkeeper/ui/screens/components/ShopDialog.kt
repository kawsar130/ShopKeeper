package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.bodyCompact

/**
 * Standard modal dialog: a [ShopDialogCard] in a dialog window. Put any custom dialog content in
 * here; never call `Dialog()` or `AlertDialog()` directly (AGENTS.md rule 5).
 */
@Composable
fun ShopDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        ShopDialogCard(modifier = modifier, content = content)
    }
}

/**
 * Full-width dialog for forms and pickers: a header with an optional icon badge, the [title], an
 * optional [subtitle] and a close button, then [content]. It moves up with the keyboard.
 *
 * Set [scrollable] to false when [content] scrolls itself (a `LazyColumn`), and bound its height
 * through [modifier], for example `Modifier.heightIn(max = 620.dp)`.
 */
@Composable
fun ShopFormDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = ShopFormDialogProperties
    ) {
        ShopFormDialogContent(
            onClose = onDismissRequest,
            title = title,
            modifier = modifier,
            subtitle = subtitle,
            icon = icon,
            scrollable = scrollable,
            content = content
        )
    }
}

/**
 * The window settings of [ShopFormDialog], for a navigation `dialog<…>` destination that draws
 * [ShopFormDialogContent].
 */
val ShopFormDialogProperties = DialogProperties(usePlatformDefaultWidth = false)

/**
 * What [ShopFormDialog] draws inside its window: the card, the header and [content]. Use it in a
 * navigation `dialog<…>` destination (with [ShopFormDialogProperties]), which makes the window
 * itself; [onClose] is the header's close button.
 */
@Composable
fun ShopFormDialogContent(
    onClose: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    ShopDialogCard(
        modifier = modifier.imePadding(),
        widthFraction = 0.95f,
        contentPadding = ShopSpacing.LargePlus,
        scrollState = if (scrollable) rememberScrollState() else null
    ) {
        ShopDialogHeader(title = title, subtitle = subtitle, icon = icon, onClose = onClose)
        content()
    }
}

/**
 * The card every Shop dialog draws: theme surface, extra-large shape and an outline border. Use it
 * on its own only to preview dialog content outside a dialog window.
 */
@Composable
fun ShopDialogCard(
    modifier: Modifier = Modifier,
    widthFraction: Float = 0.92f,
    contentPadding: Dp = ShopSpacing.ExtraLarge,
    scrollState: ScrollState? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .padding(vertical = ShopSpacing.Large),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding)
                .then(if (scrollState != null) Modifier.verticalScroll(scrollState) else Modifier),
            content = content
        )
    }
}

@Composable
private fun ShopDialogHeader(title: String, subtitle: String?, icon: ImageVector?, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Standard confirmation/alert dialog for deletions, confirmations, and alerts.
 * Enforces canonical 16dp icon box, 28dp icon, bold title, subtitle, and dual action buttons.
 */
@Composable
fun ShopConfirmationDialog(
    onDismissRequest: () -> Unit,
    title: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    confirmButtonText: String = stringResource(R.string.action_delete),
    confirmButtonColor: Color = MaterialTheme.colorScheme.error,
    confirmButtonContentColor: Color = MaterialTheme.colorScheme.onError,
    cancelButtonText: String = stringResource(R.string.action_cancel),
    isConfirmEnabled: Boolean = true,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    ShopDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        properties = properties
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(iconContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(ShopSpacing.Large))
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(ShopSpacing.Small))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyCompact,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (content != null) {
                Spacer(modifier = Modifier.height(ShopSpacing.Large))
                content()
            }

            Spacer(modifier = Modifier.height(ShopSpacing.LargePlus))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium)
            ) {
                OutlinedButton(
                    onClick = onDismissRequest,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = cancelButtonText,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onConfirm,
                    enabled = isConfirmEnabled,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = confirmButtonColor,
                        contentColor = confirmButtonContentColor
                    )
                ) {
                    Text(
                        text = confirmButtonText,
                        color = confirmButtonContentColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
