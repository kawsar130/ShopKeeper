package com.shopkeeper.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * The chosen app language, held as state so a screen redraws when it changes. AppCompat keeps the
 * choice, but its value cannot be observed. A change normally restarts the activity, which reads it
 * again; this does not depend on that.
 */
@Stable
class AppLanguageState internal constructor() {
    var current by mutableStateOf(LanguageManager.getCurrentLanguage())
        private set

    /** Switches the app to [language]. */
    fun choose(language: AppLanguage) {
        LanguageManager.setLanguage(language)
        refresh()
    }

    internal fun refresh() {
        current = LanguageManager.getCurrentLanguage()
    }
}

/** The app language, read again whenever the screen comes back: Android's own settings can change it too. */
@Composable
fun rememberAppLanguageState(): AppLanguageState {
    val language = remember { AppLanguageState() }
    LifecycleResumeEffect(language) {
        language.refresh()
        onPauseOrDispose {}
    }
    return language
}
