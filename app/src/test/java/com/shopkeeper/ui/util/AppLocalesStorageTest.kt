package com.shopkeeper.ui.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * U-17: on Android 12 and lower (API 24-32) the system does not save an app's own language;
 * AppCompat does, but only when the manifest opts in with AppLocalesMetadataHolderService and
 * `autoStoreLocales`. Without it, the language picked in Settings was lost on every restart.
 * Robolectric reads the merged manifest, so this checks what ships.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppLocalesStorageTest {

    @Test
    fun `the chosen language is saved by AppCompat on Android 12 and lower`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = ComponentName(context, "androidx.appcompat.app.AppLocalesMetadataHolderService")
        val info = try {
            context.packageManager.getServiceInfo(
                service,
                PackageManager.GET_META_DATA or PackageManager.MATCH_DISABLED_COMPONENTS
            )
        } catch (e: PackageManager.NameNotFoundException) {
            fail("AndroidManifest.xml must declare AppLocalesMetadataHolderService with autoStoreLocales=true")
            return
        }
        assertTrue(
            "AppLocalesMetadataHolderService needs <meta-data android:name=\"autoStoreLocales\" android:value=\"true\" />",
            info.metaData?.getBoolean("autoStoreLocales") == true
        )
    }
}
