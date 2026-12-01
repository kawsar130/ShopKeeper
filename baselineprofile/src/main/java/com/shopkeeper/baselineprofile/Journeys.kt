package com.shopkeeper.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

// Test tags set in the app (MainActivity turns them into resource ids). Keep these in sync with
// AuthScreen ("demo_mode_button") and ProductListScreen ("product_list", "search_field").
private const val DEMO_MODE_BUTTON = "demo_mode_button"
private const val PRODUCT_LIST = "product_list"
private const val SEARCH_FIELD = "search_field"

private const val LIST_TIMEOUT_MS = 15_000L

/**
 * Package of the app under test, passed in by build.gradle.kts. Always com.shopkeeper.dev: the
 * module has no prod flavor, so it never installs or uninstalls the real com.shopkeeper app.
 */
fun targetAppId(): String {
    val appId = InstrumentationRegistry.getArguments().getString("targetAppId")
        ?: error("Missing the targetAppId instrumentation argument")
    check(appId.endsWith(".dev")) { "Refusing to run against $appId; only the dev app may be used" }
    return appId
}

/** On first launch the app shows sign-in; Demo Mode needs no account. No-op once a session exists. */
fun MacrobenchmarkScope.enterDemoModeIfNeeded() {
    device.wait(Until.findObject(By.res(DEMO_MODE_BUTTON)), 3_000)?.click()
}

fun MacrobenchmarkScope.waitForProductList() {
    check(device.wait(Until.hasObject(By.res(PRODUCT_LIST)), LIST_TIMEOUT_MS)) {
        "The product list did not appear within $LIST_TIMEOUT_MS ms"
    }
}

fun MacrobenchmarkScope.scrollProductList() {
    val list = device.findObject(By.res(PRODUCT_LIST))
    // Keep flings away from the screen edges, where they would trigger system gestures.
    list.setGestureMargin(device.displayWidth / 5)
    repeat(2) {
        list.fling(Direction.DOWN)
        device.waitForIdle()
    }
    list.fling(Direction.UP)
    device.waitForIdle()
}

/** Types queries that match demo products, then clears the search. */
fun MacrobenchmarkScope.searchProducts() {
    val field = device.findObject(By.res(SEARCH_FIELD))
    field.click()
    for (query in listOf("Rice", "LED Bulb", "")) {
        field.text = query
        device.waitForIdle()
    }
    device.pressBack() // hide the keyboard
    device.waitForIdle()
}
