package com.shopkeeper.ui.screens.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shopkeeper.R
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.theme.fieldLabel
import com.shopkeeper.ui.theme.fieldText
import com.shopkeeper.ui.util.BUILT_IN_UNITS
import com.shopkeeper.ui.util.unitLabel

/**
 * Integrated Quantity Stepper and Unit Chip Selector.
 * Supports quick +/- increments for common retail stock counts and flexible unit
 * categorization across hardware, groceries, textiles, and liquids.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuantityUnitRow(
    quantityStr: String,
    onQuantityChange: (String) -> Unit,
    selectedUnit: String,
    onUnitSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null
) {
    val commonUnits = remember(selectedUnit) {
        val base = BUILT_IN_UNITS
        if (selectedUnit.isNotBlank() && !base.contains(selectedUnit.lowercase())) {
            listOf(selectedUnit) + base
        } else {
            base
        }
    }

    val currentQty = quantityStr.toIntOrNull() ?: 0
    val quantityLabel = stringResource(R.string.quantity_label)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Medium),
            verticalAlignment = Alignment.Top
        ) {
            // Quantity with Stepper
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.label_required, quantityLabel),
                    color = if (errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.fieldLabel,
                    modifier = Modifier
                        .padding(bottom = ShopSpacing.Small)
                        .semantics { hideFromAccessibility() }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val newQty = (currentQty - 1).coerceAtLeast(0)
                            onQuantityChange(newQty.toString())
                        },
                        enabled = currentQty > 0,
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = stringResource(R.string.quantity_stepper_decrease),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(ShopSpacing.Small))

                    // The error message is shown under the whole row, so the field only turns red.
                    ShopTextField(
                        value = quantityStr,
                        onValueChange = { input -> onQuantityChange(input.filter { it.isDigit() }) },
                        modifier = Modifier.weight(1f),
                        // The box is 48dp to line up with the steppers, plus however much the field's
                        // text line grows with the system font size, so the number never clips (P2-12).
                        // A plain minimum would let the field's own 56dp take over at normal size.
                        fieldModifier = Modifier
                            .height(QuantityBoxHeight + textLineGrowth(MaterialTheme.typography.fieldText))
                            .semantics { contentDescription = quantityLabel },
                        isError = errorMessage != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.width(ShopSpacing.Small))

                    IconButton(
                        onClick = {
                            val newQty = currentQty + 1
                            onQuantityChange(newQty.toString())
                        },
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.quantity_stepper_increase),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = ShopSpacing.ExtraSmall)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(ShopSpacing.Medium))

        // Unit Selection Chips
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.unit_selector_label),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(bottom = ShopSpacing.ExtraSmall)
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ShopSpacing.Small),
                verticalArrangement = Arrangement.spacedBy(ShopSpacing.ExtraSmall)
            ) {
                commonUnits.forEach { unit ->
                    val isSelected = unit.equals(selectedUnit, ignoreCase = true)
                    ShopFilterChip(
                        label = unitLabel(unit),
                        selected = isSelected,
                        onClick = { onUnitSelected(unit) },
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Preview(name = "Quantity & Unit Stepper (Pieces)", widthDp = 360, showBackground = true)
@Composable
fun QuantityUnitRowPreview() {
    ShopKeeperTheme {
        QuantityUnitRow(
            quantityStr = "12",
            onQuantityChange = {},
            selectedUnit = "pcs",
            onUnitSelected = {}
        )
    }
}

private val QuantityBoxHeight = 48.dp

/** How much taller [style]'s line is at the current font scale than at 100% (zero when not scaled up). */
@Composable
private fun textLineGrowth(style: TextStyle): Dp {
    val line = style.lineHeight
    val scaled = with(LocalDensity.current) { line.toDp() }
    return (scaled - line.value.dp).coerceAtLeast(0.dp)
}
