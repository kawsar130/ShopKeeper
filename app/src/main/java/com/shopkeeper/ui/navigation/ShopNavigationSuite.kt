package com.shopkeeper.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemColors
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.screens.components.SyncStatusIndicator
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.isWideWindow

/**
 * The shop's navigation (P2-15): a bottom bar on phones and a rail on medium and expanded windows
 * ([isWideWindow]), drawn by Material's `NavigationSuiteScaffold`. Sign-in and shop setup show neither.
 * The rail starts with the app's mark and the sync badge; on phones the badge is in the product list's
 * top bar instead.
 */
@Composable
fun ShopNavigationSuite(
    currentDestination: Destination?,
    syncStatus: SyncStatus,
    onNavigate: (Destination) -> Unit,
    onRefreshSync: () -> Unit,
    modifier: Modifier = Modifier,
    wideWindow: Boolean = isWideWindow(),
    content: @Composable () -> Unit
) {
    val current = ShopSection.of(currentDestination)
    val type = when {
        current == null -> NavigationSuiteType.None
        wideWindow -> NavigationSuiteType.NavigationRail
        else -> NavigationSuiteType.NavigationBar
    }
    // The brand blue for the selected section, as the rail had: Material's default is `secondary`, which in
    // this theme is the green that means success and profit.
    val colors = MaterialTheme.colorScheme
    val itemColors = NavigationItemColors(
        selectedIconColor = colors.primary,
        selectedTextColor = colors.primary,
        selectedIndicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
        disabledIconColor = colors.onSurfaceVariant.copy(alpha = DISABLED_ALPHA),
        disabledTextColor = colors.onSurfaceVariant.copy(alpha = DISABLED_ALPHA)
    )
    NavigationSuiteScaffold(
        navigationItems = {
            // The header goes with the items, not in the scaffold's primaryActionContent slot: that slot
            // is composed twice, so TalkBack would find two sync buttons.
            if (type == NavigationSuiteType.NavigationRail) {
                RailHeader(syncStatus = syncStatus, onRefreshSync = onRefreshSync)
            }
            ShopSection.entries.forEach { section ->
                val selected = section == current
                NavigationSuiteItem(
                    selected = selected,
                    onClick = { onNavigate(section.destination) },
                    // The label names the item, so the icon is not read a second time.
                    icon = { Icon(if (selected) section.selectedIcon else section.icon, contentDescription = null) },
                    label = {
                        Text(
                            text = stringResource(section.label),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    navigationSuiteType = type,
                    colors = itemColors
                )
            }
        },
        modifier = modifier,
        navigationSuiteType = type,
        containerColor = MaterialTheme.colorScheme.background,
        content = content
    )
}

/** The rail's top: the app's mark and name, then the sync badge, which refreshes on a tap. */
@Composable
private fun RailHeader(syncStatus: SyncStatus, onRefreshSync: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = ShopSpacing.Large, bottom = ShopSpacing.Medium)
    ) {
        Icon(
            imageVector = Icons.Default.Store,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.height(ShopSpacing.ExtraSmall))
        Text(
            text = stringResource(R.string.app_name),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(ShopSpacing.Small))
        IconButton(onClick = onRefreshSync) {
            SyncStatusIndicator(status = syncStatus)
        }
    }
}

/** Material's opacity for disabled content. */
private const val DISABLED_ALPHA = 0.38f
