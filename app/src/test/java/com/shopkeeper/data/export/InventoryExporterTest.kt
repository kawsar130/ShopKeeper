package com.shopkeeper.data.export

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.shopkeeper.data.repository.NothingToExportException
import com.shopkeeper.data.repository.ProductRepository
import io.mockk.coEvery
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The export's failures come back as results, never as crashes. The happy path (a `content://`
 * link) is not tested here: Robolectric's data folder sits behind a symlink on macOS, which
 * FileProvider rejects, so it is checked on a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class InventoryExporterTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = mockk<ProductRepository>()

    @Test
    fun `a file outside the shared folder fails instead of crashing`() = runTest {
        val outside = File(context.filesDir, "inventory.csv").apply { writeText("code\n") }
        coEvery { repository.exportInventoryToCsv(context.cacheDir) } returns Result.success(outside)

        val result = InventoryExporter(context, repository).export()

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `an empty shop is passed on as nothing to export`() = runTest {
        coEvery { repository.exportInventoryToCsv(context.cacheDir) } returns Result.failure(NothingToExportException())

        val result = InventoryExporter(context, repository).export()

        assertTrue(result.exceptionOrNull() is NothingToExportException)
    }
}
