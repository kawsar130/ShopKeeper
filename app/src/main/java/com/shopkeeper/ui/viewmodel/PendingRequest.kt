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
 * The screen must always answer. `GoogleSignInLauncher.signInAndReport` answers `Cancelled` if the
 * screen goes away while the picker is open (a rotation, for example), so the work stops there and
 * the user starts it again; it never waits forever.
 *
 * Use it from the main thread, as ViewModels and composables do.
 */
class PendingRequest<T> {

    private val requested = MutableStateFlow(false)
    val isRequested: StateFlow<Boolean> = requested.asStateFlow()

    private var pending: CompletableDeferred<T>? = null

    /**
     * Waits for the screen's [answer]. A newer request replaces one still open: the older call
     * throws [kotlinx.coroutines.CancellationException], which callers must let through rather than
     * report as a failure, and only the newest call gets the answer.
     */
    suspend fun request(): T {
        pending?.cancel()
        val answer = CompletableDeferred<T>()
        pending = answer
        requested.value = true
        return try {
            answer.await()
        } finally {
            // A newer request may have replaced this one; leave its state alone.
            if (pending === answer) {
                pending = null
                requested.value = false
            }
        }
    }

    /** Ignored when nothing is waiting, for example an answer that arrives after a cancellation. */
    fun answer(value: T) {
        val waiting = pending ?: return
        pending = null
        requested.value = false
        waiting.complete(value)
    }
}
