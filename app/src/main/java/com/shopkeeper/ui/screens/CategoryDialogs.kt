package com.shopkeeper.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.shopkeeper.R
import com.shopkeeper.ui.screens.components.ShopDialog
import com.shopkeeper.ui.screens.components.ShopErrorBanner
import com.shopkeeper.ui.screens.components.ShopTextField
import com.shopkeeper.ui.theme.ShopSpacing
import com.shopkeeper.ui.util.categoryLabel
import com.shopkeeper.ui.viewmodel.CatalogRules
import com.shopkeeper.ui.viewmodel.CategoriesAction
import com.shopkeeper.ui.viewmodel.CategoryDialog
import kotlinx.collections.immutable.ImmutableList

/** The add, rename and delete dialogs of the Categories screen, open while the state says so. */
@Composable
internal fun CategoryDialogs(dialog: CategoryDialog?, onAction: (CategoriesAction) -> Unit) {
    when (dialog) {
        is CategoryDialog.Add -> AddCategoryDialog(dialog, onAction)
        is CategoryDialog.Rename -> RenameCategoryDialog(dialog, onAction)
        is CategoryDialog.Delete -> DeleteCategoryDialog(dialog, onAction)
        null -> Unit
    }
}

@Composable
private fun AddCategoryDialog(dialog: CategoryDialog.Add, onAction: (CategoriesAction) -> Unit) {
    ShopDialog(
        onDismissRequest = { onAction(CategoriesAction.DialogDismissed) },
        title = { Text(stringResource(R.string.category_dialog_add_title)) },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.action_add),
                enabled = dialog.input.trim().isNotBlank(),
                onAction = onAction
            )
        },
        dismissButton = { CancelButton(onAction) }
    ) {
        CategoryNameField(
            value = dialog.input,
            error = dialog.error?.asString(),
            label = stringResource(R.string.category_dialog_add_label),
            placeholder = stringResource(R.string.category_dialog_add_placeholder),
            onAction = onAction
        )
    }
}

@Composable
private fun RenameCategoryDialog(dialog: CategoryDialog.Rename, onAction: (CategoriesAction) -> Unit) {
    val trimmed = dialog.input.trim()
    ShopDialog(
        onDismissRequest = { onAction(CategoriesAction.DialogDismissed) },
        title = { Text(stringResource(R.string.category_dialog_rename_title)) },
        confirmButton = {
            ConfirmButton(
                text = if (dialog.mergesInto) {
                    stringResource(R.string.category_action_merge)
                } else {
                    stringResource(R.string.action_save)
                },
                enabled = trimmed.isNotBlank() && trimmed != dialog.oldName,
                onAction = onAction
            )
        },
        dismissButton = { CancelButton(onAction) }
    ) {
        CategoryNameField(
            value = dialog.input,
            error = dialog.error?.asString(),
            label = stringResource(R.string.category_dialog_rename_label),
            placeholder = stringResource(R.string.category_dialog_rename_label),
            onAction = onAction
        )

        // Renaming onto another category merges the two; say so before it happens.
        if (dialog.mergesInto) {
            Spacer(modifier = Modifier.height(ShopSpacing.Medium))
            ShopErrorBanner(
                message = stringResource(
                    R.string.category_dialog_rename_merge_warning,
                    // Where the products really go: "সাধারণ" typed on any phone is General.
                    categoryLabel(CatalogRules.storedName(trimmed))
                ),
                icon = Icons.Default.WarningAmber
            )
        }
    }
}

@Composable
private fun DeleteCategoryDialog(dialog: CategoryDialog.Delete, onAction: (CategoriesAction) -> Unit) {
    ShopDialog(
        onDismissRequest = { onAction(CategoriesAction.DialogDismissed) },
        title = {
            Text(
                text = stringResource(R.string.category_dialog_delete_title),
                color = MaterialTheme.colorScheme.error
            )
        },
        confirmButton = {
            ConfirmButton(
                text = if (dialog.productCount > 0) {
                    stringResource(R.string.category_dialog_reassign_and_delete_confirm)
                } else {
                    stringResource(R.string.category_action_delete)
                },
                enabled = true,
                onAction = onAction,
                destructive = true
            )
        },
        dismissButton = { CancelButton(onAction) }
    ) {
        if (dialog.productCount == 0) {
            Text(
                text = stringResource(R.string.category_dialog_delete_empty_desc, dialog.name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = pluralStringResource(
                    R.plurals.category_dialog_delete_with_products_desc,
                    dialog.productCount,
                    dialog.name,
                    dialog.productCount
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(ShopSpacing.Large))

            DeleteTargetPicker(target = dialog.target, targets = dialog.targets, onAction = onAction)
        }
    }
}

@Composable
private fun CategoryNameField(
    value: String,
    error: String?,
    label: String,
    placeholder: String,
    onAction: (CategoriesAction) -> Unit
) {
    ShopTextField(
        value = value,
        onValueChange = { onAction(CategoriesAction.InputChanged(it)) },
        label = label,
        placeholder = placeholder,
        singleLine = true,
        isError = error != null,
        errorMessage = error,
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Category,
                contentDescription = null,
                tint = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onAction(CategoriesAction.DialogConfirmed) })
    )
}

@Composable
private fun CancelButton(onAction: (CategoriesAction) -> Unit) {
    TextButton(onClick = { onAction(CategoriesAction.DialogDismissed) }) {
        Text(stringResource(R.string.action_cancel))
    }
}

@Composable
private fun ConfirmButton(
    text: String,
    enabled: Boolean,
    onAction: (CategoriesAction) -> Unit,
    destructive: Boolean = false
) {
    Button(
        onClick = { onAction(CategoriesAction.DialogConfirmed) },
        enabled = enabled,
        colors = if (destructive) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        shape = MaterialTheme.shapes.medium
    ) {
        Text(text)
    }
}

/** Where the deleted category's products go: a read-only field that opens the list of categories. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteTargetPicker(target: String, targets: ImmutableList<String>, onAction: (CategoriesAction) -> Unit) {
    // Whether the list is open is a detail of this menu; nothing else needs it.
    var menuOpen by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = menuOpen, onExpandedChange = { menuOpen = it }) {
        ShopTextField(
            value = categoryLabel(target),
            onValueChange = {},
            label = stringResource(R.string.category_dialog_reassign_label),
            readOnly = true,
            // A long category name wraps rather than running off the field.
            singleLine = false,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Category,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
            // On the field, not the column with the label: the anchor's click must sit on the node
            // that carries the text, or TalkBack's double-tap only focuses the field.
            fieldModifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )

        ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            targets.forEach { option ->
                DropdownMenuItem(
                    text = { Text(categoryLabel(option)) },
                    onClick = {
                        onAction(CategoriesAction.DeleteTargetChosen(option))
                        menuOpen = false
                    }
                )
            }
        }
    }
}
