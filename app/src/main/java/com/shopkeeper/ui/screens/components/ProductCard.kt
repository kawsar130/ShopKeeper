package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.shopColors
import com.shopkeeper.ui.util.formatMoney
import com.shopkeeper.ui.util.formatProductCode
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductCard(
    product: Product,
    currencySymbol: String,
    onEditClick: (Product) -> Unit,
    onDeleteClick: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Small),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ShopSpacing.Large)
        ) {
            // Header Row: Category Badge + Spec Badge + Edit / Delete Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = ShopSpacing.Small, vertical = ShopSpacing.ExtraSmall)
                    ) {
                        Text(
                            text = product.category,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.fieldLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (product.code.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = ShopSpacing.Small, vertical = ShopSpacing.ExtraSmall)
                        ) {
                            Text(
                                text = formatProductCode(product.code),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ShopSpacing.ExtraSmall)
                ) {
                    IconButton(
                        onClick = { onEditClick(product) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit_product_named, product.name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDeleteClick(product) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.action_delete_product_named, product.name),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            // Product Title (Full Card Width, Independent)
            Text(
                text = product.name,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 23.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            // Price Tag Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Medium),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // SELLING PRICE
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.selling_price_uppercase),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(ShopSpacing.ExtraSmall))
                        Text(
                            text = "$currencySymbol${formatMoney(product.salesPriceMinor)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = ShopSpacing.Medium)
                            .width(1.dp)
                            .height(42.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )

                    // BUYING PRICE
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.buying_price_uppercase),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(ShopSpacing.ExtraSmall))
                        Text(
                            text = "$currencySymbol${formatMoney(product.purchasePriceMinor)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(ShopSpacing.Medium))

            // Stock Status & Profit Badges with Units
            val shopColors = MaterialTheme.shopColors
            val isLow = product.isLowStock
            val isOut = product.quantity <= 0
            val stockBg = when {
                isOut -> MaterialTheme.colorScheme.errorContainer
                isLow -> shopColors.warningContainer
                else -> shopColors.successContainer
            }
            val stockTextColor = when {
                isOut -> MaterialTheme.colorScheme.onErrorContainer
                isLow -> shopColors.onWarningContainer
                else -> shopColors.onSuccessContainer
            }
            val stockText = when {
                isOut -> stringResource(R.string.stock_out_of_stock)
                isLow -> stringResource(R.string.stock_low_warning, product.quantity, product.unit)
                else -> stringResource(R.string.stock_in_stock, product.quantity, product.unit)
            }

            val profitMinor = product.profitMinor
            val markup = product.markupPercentage

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.Small)
            ) {
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(stockBg)
                        .padding(horizontal = ShopSpacing.Small, vertical = ShopSpacing.ExtraSmall)
                ) {
                    Text(
                        text = stockText,
                        color = stockTextColor,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val profitBg = when {
                    profitMinor > 0 -> shopColors.successContainer
                    profitMinor < 0 -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val profitTextColor = when {
                    profitMinor > 0 -> shopColors.onSuccessContainer
                    profitMinor < 0 -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val profitSign = when {
                    profitMinor > 0 -> "+"
                    profitMinor < 0 -> "-"
                    else -> ""
                }
                val profitVal = formatMoney(kotlin.math.abs(profitMinor))
                val markupSign = if (markup > 0) "+" else ""
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(profitBg)
                        .padding(horizontal = ShopSpacing.Small, vertical = ShopSpacing.ExtraSmall)
                ) {
                    Text(
                        text = stringResource(
                            R.string.product_profit_format,
                            profitSign,
                            currencySymbol,
                            profitVal,
                            markupSign,
                            String.format(Locale.US, "%.1f", markup)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = profitTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Preview(name = "Product Card: In Stock with Spec Badge", widthDp = 360, showBackground = true)
@Composable
fun ProductCardInStockPreview() {
    ShopKeeperTheme {
        ProductCard(
            product = Product(
                id = "1",
                code = "400MFD",
                name = "ABS Motor Capacitor",
                category = "Electrical",
                purchasePriceMinor = 12000L,
                salesPriceMinor = 18000L,
                quantity = 45,
                unit = "pcs",
                lowStockThreshold = 10
            ),
            currencySymbol = "$",
            onEditClick = {},
            onDeleteClick = {}
        )
    }
}

@Preview(name = "Product Card: Low Stock Alert", widthDp = 360, showBackground = true)
@Composable
fun ProductCardLowStockPreview() {
    ShopKeeperTheme {
        ProductCard(
            product = Product(
                id = "2",
                code = "15W",
                name = "Philips LED Bulb",
                category = "Electronics",
                purchasePriceMinor = 45000L,
                salesPriceMinor = 60000L,
                quantity = 3,
                unit = "pcs",
                lowStockThreshold = 5
            ),
            currencySymbol = "$",
            onEditClick = {},
            onDeleteClick = {}
        )
    }
}

@Preview(name = "Product Card: Out of Stock", widthDp = 360, showBackground = true)
@Composable
fun ProductCardOutOfStockPreview() {
    ShopKeeperTheme {
        ProductCard(
            product = Product(
                id = "3",
                code = "MINIKET",
                name = "Premium Miniket Rice 25kg",
                category = "Groceries",
                purchasePriceMinor = 220000L,
                salesPriceMinor = 260000L,
                quantity = 0,
                unit = "kg",
                lowStockThreshold = 5
            ),
            currencySymbol = "$",
            onEditClick = {},
            onDeleteClick = {}
        )
    }
}
