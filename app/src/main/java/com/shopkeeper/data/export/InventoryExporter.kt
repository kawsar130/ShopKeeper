package com.shopkeeper.data.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.shopkeeper.data.repository.ProductRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** A written inventory export: a `content://` link to the CSV file, and when it was written (epoch millis). */
data class InventoryExport(val uri: Uri, val exportedAt: Long)

/**
 * Writes the shop's inventory as a CSV file in the app's cache and returns a `content://` link
 * to it, through the app's `FileProvider`, ready to share. Callers never see a `File` or a
 * directory, so ViewModels need neither (ADR-0007 part 7).
 *
 * The first step of `InventoryExporter` in Phase 3 (P3-01), which will put it behind an interface.
 */
class InventoryExporter @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repository: ProductRepository
) {
    /**
     * Fails with `NothingToExportException` when the shop has no products, and with the cause
     * when the file cannot be written or shared.
     */
    suspend fun export(): Result<InventoryExport> {
        val written = repository.exportInventoryToCsv(context.cacheDir)
        return written.mapCatching { file ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            InventoryExport(uri, exportedAt = file.lastModified())
        }
    }
}
