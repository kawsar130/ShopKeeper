package com.shopkeeper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Every read and bulk write is scoped by `shopId`, so rows of one shop are never shown in,
 * counted for, or pushed to another shop. Single-row writes use the globally unique product id.
 */
@Dao
interface ProductDao {

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0 ORDER BY name COLLATE NOCASE ASC")
    fun getAllProducts(shopId: String): Flow<List<ProductEntity>>

    @Query(
        """
        SELECT DISTINCT category FROM products
        WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0 AND category != ''
        ORDER BY category COLLATE NOCASE ASC
    """
    )
    fun getAllCategories(shopId: String): Flow<List<String>>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0 AND code = :code COLLATE NOCASE LIMIT 1")
    suspend fun getProductByCode(shopId: String, code: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    /**
     * Saves a user's edit. The form holds the new total stock; when the cloud's stock is known
     * it is stored as a change (delta) on top of it, so it adds up with other devices' changes.
     * Does nothing if the product no longer exists locally.
     */
    @Transaction
    suspend fun saveLocalEdit(edited: ProductEntity) {
        val existing = getProductById(edited.id) ?: return
        val row = if (existing.serverQuantity != null) {
            edited.copy(
                serverQuantity = existing.serverQuantity,
                quantityDelta = existing.quantityDelta + (edited.quantity - existing.quantity)
            )
        } else {
            edited.copy(serverQuantity = null, quantityDelta = 0)
        }
        updateProduct(row)
    }

    @Query("SELECT id FROM products WHERE shopId = :shopId AND isPendingSync = 1 AND isDeleted = 0 AND isDeletedLocally = 0")
    suspend fun getPendingSyncIds(shopId: String): List<String>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isPendingSync = 1 AND isDeleted = 0 AND isDeletedLocally = 0")
    suspend fun getPendingSyncProducts(shopId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND (isDeletedLocally = 1 OR isDeleted = 1)")
    suspend fun getPendingDeletedProducts(shopId: String): List<ProductEntity>

    @Query("SELECT id FROM products WHERE shopId = :shopId AND (isDeletedLocally = 1 OR isDeleted = 1)")
    suspend fun getLocallyDeletedIds(shopId: String): List<String>

    /** Unsynced edits plus deletions not yet pushed, for one shop. */
    @Query(
        """
        SELECT COUNT(*) FROM products
        WHERE shopId = :shopId
        AND ((isPendingSync = 1 AND isDeleted = 0 AND isDeletedLocally = 0) OR isDeleted = 1 OR isDeletedLocally = 1)
    """
    )
    fun observePendingCount(shopId: String): Flow<Int>

    @Query("UPDATE products SET isDeleted = 1, isDeletedLocally = 1, isPendingSync = 1, deletedAt = :deletedAt, code = '__del__' || id || '__' || code WHERE id = :id AND (isDeletedLocally = 0 OR isDeleted = 0)")
    suspend fun markDeletedLocally(id: String, deletedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deletePermanently(id: String)

    /**
     * Confirms an upload that sent a stock change ([pushedDelta]) and got [serverQuantity] back.
     * Only the uploaded part of the change is removed, so a change made while the upload was in
     * flight stays pending. The row stops being pending only if it was not edited meanwhile.
     */
    @Query(
        """
        UPDATE products SET
            serverQuantity = :serverQuantity,
            quantityDelta = quantityDelta - :pushedDelta,
            quantity = :serverQuantity + quantityDelta - :pushedDelta,
            isPendingSync = CASE WHEN updatedAt = :pushedUpdatedAt THEN 0 ELSE isPendingSync END
        WHERE id = :id AND isDeleted = 0 AND isDeletedLocally = 0
    """
    )
    suspend fun confirmDeltaPush(id: String, pushedUpdatedAt: String, pushedDelta: Int, serverQuantity: Int): Int

    /**
     * Confirms an upload that sent the absolute quantity (the cloud's stock was unknown). The
     * cloud's stock is known from now on; an edit made meanwhile becomes a change on top of it.
     */
    @Query(
        """
        UPDATE products SET
            serverQuantity = :serverQuantity,
            quantityDelta = quantity - :serverQuantity,
            isPendingSync = CASE WHEN updatedAt = :pushedUpdatedAt THEN 0 ELSE isPendingSync END
        WHERE id = :id AND isDeleted = 0 AND isDeletedLocally = 0
    """
    )
    suspend fun confirmAbsolutePush(id: String, pushedUpdatedAt: String, serverQuantity: Int): Int

    /**
     * New cloud stock for a row with unsynced changes: keep the changes, move the base.
     * Rows whose cloud stock is unknown keep their absolute quantity.
     */
    @Query(
        """
        UPDATE products SET serverQuantity = :serverQuantity, quantity = :serverQuantity + quantityDelta
        WHERE id = :id AND serverQuantity IS NOT NULL AND isDeleted = 0 AND isDeletedLocally = 0
    """
    )
    suspend fun rebaseStock(id: String, serverQuantity: Int): Int

    /** Removes a tombstone after its deletion reached the cloud, only if it is still deleted. */
    @Query("DELETE FROM products WHERE id = :id AND (isDeleted = 1 OR isDeletedLocally = 1)")
    suspend fun deleteTombstone(id: String): Int

    /**
     * Removes rows of one shop that already match the cloud. Unsynced edits and pending
     * deletions stay, so nothing the user changed is lost (used on refresh and on logout).
     */
    @Query(
        """
        DELETE FROM products
        WHERE shopId = :shopId AND isPendingSync = 0 AND isDeleted = 0 AND isDeletedLocally = 0
    """
    )
    suspend fun clearSyncedProducts(shopId: String): Int

    @Query("DELETE FROM products WHERE shopId = :shopId")
    suspend fun clearProductsForShop(shopId: String): Int

    @Query("DELETE FROM products")
    suspend fun clearAllProducts()

    /**
     * Rows written before schema v5 have no shop. They always belonged to the signed-in shop
     * (logout used to wipe the table), so they are assigned to it.
     */
    @Query("UPDATE products SET shopId = :shopId WHERE shopId = ''")
    suspend fun claimUnownedProducts(shopId: String): Int

    /**
     * Applies the cloud's products for one shop. Rows with unsynced changes keep them, but take
     * the cloud's newest stock as their base; synced rows are replaced by the cloud's version.
     */
    @Transaction
    suspend fun syncRemoteProducts(shopId: String, products: List<ProductEntity>) {
        val deletedIds = getLocallyDeletedIds(shopId).toSet()
        val pendingSyncIds = getPendingSyncIds(shopId).toSet()
        for (remote in products) {
            if (remote.id in pendingSyncIds) rebaseStock(remote.id, remote.quantity)
        }
        val nonConflictingRemote = products
            .filter { it.id !in deletedIds && it.id !in pendingSyncIds }
            .map { it.copy(shopId = shopId, serverQuantity = it.quantity, quantityDelta = 0, isPendingSync = false) }
        clearSyncedProducts(shopId)
        insertAll(nonConflictingRemote)
    }

    @Query("SELECT COUNT(*) FROM products WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0")
    suspend fun getProductCount(shopId: String): Int

    @Query(
        """
        UPDATE products
        SET category = :newCategory, isPendingSync = 1, updatedAt = :updatedAt
        WHERE shopId = :shopId AND TRIM(category) = TRIM(:oldCategory) COLLATE NOCASE AND isDeleted = 0 AND isDeletedLocally = 0
    """
    )
    suspend fun reassignCategory(shopId: String, oldCategory: String, newCategory: String, updatedAt: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM products
        WHERE shopId = :shopId AND TRIM(category) = TRIM(:category) COLLATE NOCASE AND isDeleted = 0 AND isDeletedLocally = 0
    """
    )
    suspend fun getProductCountForCategory(shopId: String, category: String): Int
}
