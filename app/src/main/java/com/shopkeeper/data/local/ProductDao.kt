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

    @Query("""
        SELECT DISTINCT category FROM products
        WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0 AND category != ''
        ORDER BY category COLLATE NOCASE ASC
    """)
    fun getAllCategories(shopId: String): Flow<List<String>>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0 AND code = :code COLLATE NOCASE LIMIT 1")
    suspend fun getProductByCode(shopId: String, code: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("SELECT id FROM products WHERE shopId = :shopId AND isPendingSync = 1 AND isDeleted = 0 AND isDeletedLocally = 0")
    suspend fun getPendingSyncIds(shopId: String): List<String>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isPendingSync = 1 AND isDeleted = 0 AND isDeletedLocally = 0")
    suspend fun getPendingSyncProducts(shopId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND (isDeletedLocally = 1 OR isDeleted = 1)")
    suspend fun getPendingDeletedProducts(shopId: String): List<ProductEntity>

    @Query("SELECT id FROM products WHERE shopId = :shopId AND (isDeletedLocally = 1 OR isDeleted = 1)")
    suspend fun getLocallyDeletedIds(shopId: String): List<String>

    /** Unsynced edits plus deletions not yet pushed, for one shop. */
    @Query("""
        SELECT COUNT(*) FROM products
        WHERE shopId = :shopId
        AND ((isPendingSync = 1 AND isDeleted = 0 AND isDeletedLocally = 0) OR isDeleted = 1 OR isDeletedLocally = 1)
    """)
    fun observePendingCount(shopId: String): Flow<Int>

    @Query("UPDATE products SET isDeleted = 1, isDeletedLocally = 1, isPendingSync = 1, deletedAt = :deletedAt, code = '__del__' || id || '__' || code WHERE id = :id AND (isDeletedLocally = 0 OR isDeleted = 0)")
    suspend fun markDeletedLocally(id: String, deletedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deletePermanently(id: String)

    /**
     * Clears the pending flag only if the row is unchanged since it was read for the push.
     * A row edited (new updatedAt) or deleted while the push was in flight stays pending,
     * so the newer local change is never overwritten or lost.
     */
    @Query("""
        UPDATE products SET isPendingSync = 0
        WHERE id = :id AND updatedAt = :pushedUpdatedAt AND isDeleted = 0 AND isDeletedLocally = 0
    """)
    suspend fun markSyncedIfUnchanged(id: String, pushedUpdatedAt: String): Int

    /** Removes a tombstone after its deletion reached the cloud, only if it is still deleted. */
    @Query("DELETE FROM products WHERE id = :id AND (isDeleted = 1 OR isDeletedLocally = 1)")
    suspend fun deleteTombstone(id: String): Int

    /**
     * Removes rows of one shop that already match the cloud. Unsynced edits and pending
     * deletions stay, so nothing the user changed is lost (used on refresh and on logout).
     */
    @Query("""
        DELETE FROM products
        WHERE shopId = :shopId AND isPendingSync = 0 AND isDeleted = 0 AND isDeletedLocally = 0
    """)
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

    @Transaction
    suspend fun syncRemoteProducts(shopId: String, products: List<ProductEntity>) {
        val deletedIds = getLocallyDeletedIds(shopId).toSet()
        val pendingSyncIds = getPendingSyncIds(shopId).toSet()
        val nonConflictingRemote = products
            .filter { it.id !in deletedIds && it.id !in pendingSyncIds }
            .map { it.copy(shopId = shopId) }
        clearSyncedProducts(shopId)
        insertAll(nonConflictingRemote)
    }

    @Query("SELECT COUNT(*) FROM products WHERE shopId = :shopId AND isDeleted = 0 AND isDeletedLocally = 0")
    suspend fun getProductCount(shopId: String): Int

    @Query("""
        UPDATE products
        SET category = :newCategory, isPendingSync = 1, updatedAt = :updatedAt
        WHERE shopId = :shopId AND category = :oldCategory COLLATE NOCASE AND isDeleted = 0 AND isDeletedLocally = 0
    """)
    suspend fun reassignCategory(shopId: String, oldCategory: String, newCategory: String, updatedAt: String): Int

    @Query("""
        SELECT COUNT(*) FROM products
        WHERE shopId = :shopId AND category = :category COLLATE NOCASE AND isDeleted = 0 AND isDeletedLocally = 0
    """)
    suspend fun getProductCountForCategory(shopId: String, category: String): Int
}
