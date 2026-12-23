package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.appLocale
import com.shopkeeper.ui.util.formatPrice

/** The product card's Selling and Buying Price: side by side, or stacked when either does not fit. */
@Composable
internal fun PriceBox(
    salesPriceMinor: Long,
    purchasePriceMinor: Long,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        PricePair(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShopSpacing.Large, vertical = ShopSpacing.Medium)
        ) {
            Price(
                label = stringResource(R.string.selling_price_uppercase),
                labelColor = MaterialTheme.colorScheme.secondary,
                price = formatPrice(salesPriceMinor, currencySymbol, appLocale()),
                priceColor = MaterialTheme.colorScheme.secondary,
                priceWeight = FontWeight.ExtraBold
            )
            Price(
                label = stringResource(R.string.buying_price_uppercase),
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                price = formatPrice(purchasePriceMinor, currencySymbol, appLocale()),
                priceColor = MaterialTheme.colorScheme.onSurface,
                priceWeight = FontWeight.Bold
            )
            Box(modifier = Modifier.size(width = 1.dp, height = 42.dp).background(MaterialTheme.colorScheme.outline))
        }
    }
}

/** A price under its label. No ellipsis: a price must never lose digits. */
@Composable
private fun Price(label: String, labelColor: Color, price: String, priceColor: Color, priceWeight: FontWeight) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = labelColor
        )
        Spacer(modifier = Modifier.height(ShopSpacing.ExtraSmall))
        Text(
            text = price,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = priceWeight,
            color = priceColor
        )
    }
}

/**
 * Lays out two prices and the line between them ([content], in that order). Each gets half the width if
 * both fit there on one line; otherwise they stack with the full width each, without the line, so a long
 * price or a large font size does not break a number in two. Needs a bounded width.
 */
@Composable
private fun PricePair(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { (first, second, line), constraints ->
        val gap = ShopSpacing.Medium.roundToPx()
        val lineWidth = line.maxIntrinsicWidth(Constraints.Infinity)
        val half = (constraints.maxWidth - lineWidth - 2 * gap) / 2
        val sideBySide = listOf(first, second).all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        val each = Constraints(maxWidth = if (sideBySide) half else constraints.maxWidth)
        val a = first.measure(each)
        val b = second.measure(each)
        if (sideBySide) {
            val l = line.measure(Constraints())
            val height = maxOf(a.height, b.height, l.height)
            layout(constraints.maxWidth, height) {
                val centre = Alignment.CenterVertically
                a.placeRelative(0, centre.align(a.height, height))
                l.placeRelative(half + gap, centre.align(l.height, height))
                b.placeRelative(half + 2 * gap + lineWidth, centre.align(b.height, height))
            }
        } else {
            layout(constraints.maxWidth, a.height + gap + b.height) {
                a.placeRelative(0, 0)
                b.placeRelative(0, a.height + gap)
            }
        }
    }
}
