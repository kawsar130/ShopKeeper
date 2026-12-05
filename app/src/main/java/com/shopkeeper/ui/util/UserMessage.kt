package com.shopkeeper.ui.util

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals

/**
 * A one-time message for the snackbar. [kind] decides its icon and color: the text is
 * translated, so its wording can never tell an error from a success.
 */
data class UserMessage(val text: UiText, val kind: Kind) {

    enum class Kind { Success, Error, Info }

    companion object {
        fun success(text: UiText) = UserMessage(text, Kind.Success)
        fun error(text: UiText) = UserMessage(text, Kind.Error)
        fun info(text: UiText) = UserMessage(text, Kind.Info)
    }
}

/** Snackbar visuals that carry a [UserMessage.Kind] through [SnackbarHostState] to the snackbar. */
class ShopSnackbarVisuals(
    override val message: String,
    val kind: UserMessage.Kind
) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = SnackbarDuration.Short
}

/** Shows [message] with its kind. Use this instead of `showSnackbar(String)`. */
suspend fun SnackbarHostState.showUserMessage(message: UserMessage, context: Context): SnackbarResult =
    showSnackbar(ShopSnackbarVisuals(message.text.asString(context), message.kind))
