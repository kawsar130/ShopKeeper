package com.shopkeeper.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.shopkeeper.ui.navigation.ShopNavHost
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.viewmodel.SessionViewModel
import dagger.hilt.android.AndroidEntryPoint

/**
 * The app's one activity: the splash screen, edge-to-edge drawing, the theme and [ShopNavHost].
 * It is an `AppCompatActivity` so the in-app language choice works on every API level.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val sessionViewModel: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // One splash: the system splash stays up until the first real screen is ready, instead
        // of being followed by a second, Compose-drawn splash.
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition {
            !sessionViewModel.isStartupDone.value
        }

        setContent {
            ShopKeeperTheme {
                Surface(
                    // Test tags become resource ids, so UiAutomator (Baseline Profile generator,
                    // Macrobenchmark) finds elements in every language.
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { testTagsAsResourceId = true },
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShopNavHost(sessionViewModel = sessionViewModel)
                }
            }
        }
    }
}
