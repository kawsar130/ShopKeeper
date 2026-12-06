package com.shopkeeper.ui.viewmodel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Something a ViewModel needs from the screen in the middle of its work, such as the Google account
 * picker, which needs the Activity. The ViewModel suspends in [request]; the screen watches
 * [isRequested], does its part and calls [answer].
 *
 * A state, not an event, so a screen recreated while the request is open still sees it.
 */
class PendingRequest<T> {

    private val requested = MutableStateFlow(false)
    val isRequested: StateFlow<Boolean> = requested.asStateFlow()

    private var pending: CompletableDeferred<T>? = null

    suspend fun request(): T {
        val answer = CompletableDeferred<T>()
        pending = answer
        requested.value = true
        return try {
            answer.await()
        } finally {
            pending = null
            requested.value = false
        }
    }

    /** Ignored when nothing is waiting, for example an answer that arrives after a cancellation. */
    fun answer(value: T) {
        requested.value = false
        pending?.complete(value)
    }
}
