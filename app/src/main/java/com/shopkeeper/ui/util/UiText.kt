package com.shopkeeper.ui.util

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/**
 * A type-safe bridge between presentation logic (ViewModels) and Android UI localization.
 * Allows ViewModels to emit localized string resources without taking a direct reference
 * to the Android Context, strictly honoring Clean Architecture boundaries.
 */
sealed interface UiText {
    data class DynamicString(val value: String) : UiText

    class StringResource(
        @StringRes val resId: Int,
        vararg val args: Any
    ) : UiText {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is StringResource) return false
            if (resId != other.resId) return false
            return args.contentEquals(other.args)
        }

        override fun hashCode(): Int {
            var result = resId
            result = 31 * result + args.contentHashCode()
            return result
        }
    }

    /** A count in a sentence: [count] picks the plural form, [args] fill the placeholders. */
    class PluralsResource(
        @PluralsRes val resId: Int,
        val count: Int,
        vararg val args: Any
    ) : UiText {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PluralsResource) return false
            return resId == other.resId && count == other.count && args.contentEquals(other.args)
        }

        override fun hashCode(): Int {
            var result = resId
            result = 31 * result + count
            result = 31 * result + args.contentHashCode()
            return result
        }
    }

    // The arguments are handed on to Android's own vararg methods; the copy is unavoidable and tiny.
    // An argument that is itself a UiText (a translated name inside a sentence) is resolved first.
    @Suppress("SpreadOperator")
    fun asString(context: Context): String = when (this) {
        is DynamicString -> value
        is StringResource -> context.getString(resId, *resolve(args, context))
        is PluralsResource -> context.resources.getQuantityString(resId, count, *resolve(args, context))
    }

    @Suppress("SpreadOperator")
    @Composable
    fun asString(): String = when (this) {
        is DynamicString -> value
        is StringResource -> stringResource(resId, *resolve(args))
        is PluralsResource -> pluralStringResource(resId, count, *resolve(args))
    }
}

private fun resolve(args: Array<out Any>, context: Context): Array<Any> {
    val resolved = ArrayList<Any>(args.size)
    for (arg in args) resolved.add((arg as? UiText)?.asString(context) ?: arg)
    return resolved.toTypedArray()
}

@Composable
private fun resolve(args: Array<out Any>): Array<Any> {
    val resolved = ArrayList<Any>(args.size)
    for (arg in args) resolved.add((arg as? UiText)?.asString() ?: arg)
    return resolved.toTypedArray()
}
