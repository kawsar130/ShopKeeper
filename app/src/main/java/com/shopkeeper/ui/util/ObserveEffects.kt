package com.shopkeeper.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Collects a ViewModel's one-time effects in its route (ADR-0007 part 4).
 *
 * It collects only while the screen is at least started, so an effect sent while the app is in
 * the background waits in the ViewModel's channel instead of being shown to nobody. It collects on
 * `Dispatchers.Main.immediate`, so an effect is handled in the same frame it is received and is not
 * lost when the screen stops between receiving and handling it.
 *
 * Effects are handled one at a time: a snackbar waits for the one before it to go, instead of
 * replacing it. A snackbar still on screen when the screen stops is dismissed, not shown again.
 * When a later effect must not wait behind a snackbar (a share sheet, a logout), show snackbars in
 * a `rememberCoroutineScope().launch` instead, as Settings does.
 */
@Composable
fun <T> ObserveEffects(effects: Flow<T>, onEffect: suspend (T) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEffect by rememberUpdatedState(onEffect)
    LaunchedEffect(effects, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.Main.immediate) {
                effects.collect { currentOnEffect(it) }
            }
        }
    }
}
