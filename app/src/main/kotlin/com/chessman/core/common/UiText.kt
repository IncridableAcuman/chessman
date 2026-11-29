package com.chessman.core.common

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/**
 * Resource-backed UI text abstraction so ViewModels and validators never hardcode
 * user-facing strings while remaining testable in JVM unit tests.
 */
@Immutable
sealed interface UiText {

    data class StringResource(
        @param:StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText {
        constructor(@StringRes resId: Int, vararg args: Any) : this(resId, args.toList())
    }

    data class PluralResource(
        @param:PluralsRes val resId: Int,
        val quantity: Int,
        val args: List<Any> = listOf(quantity),
    ) : UiText

    @Composable
    fun asString(): String = when (this) {
        is StringResource -> stringResource(resId, *args.toTypedArray())
        is PluralResource -> pluralStringResource(resId, quantity, *args.toTypedArray())
    }

    fun asString(context: Context): String = when (this) {
        is StringResource -> context.getString(resId, *args.toTypedArray())
        is PluralResource -> context.resources.getQuantityString(resId, quantity, *args.toTypedArray())
    }
}
