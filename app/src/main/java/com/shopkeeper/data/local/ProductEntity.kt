package com.shopkeeper.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.shopkeeper.data.model.Product
import java.util.UUID

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["code"]),
        Index(value = ["name"]),
        Index(value = ["category"]),
        Index(value = ["shopId"])
    ]
)
data class ProductEntity(
    @PrimaryKey
    val id: String,
    /**
     * Shop this row belongs to. Every query is scoped by it, so one shop's rows (including
     * unsynced changes kept across a logout) are never shown in or pushed to another shop.
     * Empty only for rows created before schema v5; the repository assigns those to the
     * signed-in shop on start.
     */
    @ColumnInfo(defaultValue = "''")
    val shopId: String = "",
    val code: String,
    val name: String,
    val category: String,
    val purchasePriceMinor: Long,
    val salesPriceMinor: Long,
    val quantity: Int,
    @ColumnInfo(defaultValue = "'pcs'")
    val unit: String = "pcs",
    @ColumnInfo(defaultValue = "0")
    val lowStockThreshold: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val isDeleted: Boolean = false,
    @ColumnInfo(defaultValue = "NULL")
    val deletedAt: Long? = null,
    val updatedAt: String,
    val isPendingSync: Boolean = false,
    val isDeletedLocally: Boolean = false,
    /**
     * Stock last confirmed by the cloud. Null when unknown (a product the cloud does not have
     * yet, or an unsynced row from before schema v6); such rows upload their absolute quantity.
     */
    @ColumnInfo(defaultValue = "NULL")
    val serverQuantity: Int? = null,
    /**
     * Stock change made on this device that the cloud has not confirmed yet. Uploaded as a
     * change, not a total, so stock changes made on different devices add up instead of
     * overwriting each other. `quantity` (what the user sees) = serverQuantity + quantityDelta.
     */
    @ColumnInfo(defaultValue = "0")
    val quantityDelta: Int = 0
) {
    fun toDomain(): Product = Product(
        id = id,
        code = code,
        name = name,
        category = category,
        purchasePriceMinor = purchasePriceMinor,
        salesPriceMinor = salesPriceMinor,
        quantity = quantity,
        unit = unit,
        lowStockThreshold = lowStockThreshold,
        isDeleted = isDeleted,
        deletedAt = deletedAt,
        updatedAt = updatedAt
    )

    companion object {
        /** A product as the cloud has it: its quantity is confirmed and nothing is pending. */
        fun fromRemote(product: Product, shopId: String): ProductEntity =
            fromDomain(product, shopId, isPendingSync = false).copy(serverQuantity = product.quantity, quantityDelta = 0)

        fun fromDomain(product: Product, shopId: String, isPendingSync: Boolean = false): ProductEntity {
            val generatedId = "PROD_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(6)
            return ProductEntity(
                id = product.id.ifEmpty { generatedId },
                shopId = shopId,
                code = product.code.trim(),
                name = product.name.trim(),
                category = product.category.trim().ifEmpty { "General" },
                purchasePriceMinor = product.purchasePriceMinor,
                salesPriceMinor = product.salesPriceMinor,
                quantity = product.quantity,
                unit = product.unit.ifBlank { "pcs" },
                lowStockThreshold = product.lowStockThreshold,
                isDeleted = product.isDeleted,
                deletedAt = product.deletedAt,
                updatedAt = product.updatedAt.ifEmpty { System.currentTimeMillis().toString() },
                isPendingSync = isPendingSync,
                isDeletedLocally = false
            )
        }
    }
}
