package com.shopkeeper.data.remote

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import com.shopkeeper.data.model.MinorUnits
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.model.StaffMember
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * One product update for [FirestoreService.commitProductChanges].
 *
 * @property quantityDelta the stock change to add to the cloud's current stock, or null to
 * write [Product.quantity] as an absolute value (the cloud's stock is not known yet).
 */
data class ProductPush(val product: Product, val quantityDelta: Int?)

class FirestoreService(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Realtime snapshots are parsed on this thread instead of the main thread: turning every
     * document of a large shop into a [Product] would otherwise drop frames while scrolling.
     */
    private val listenerExecutor: Executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "firestore-listener").apply { isDaemon = true }
    }

    companion object {
        private const val TAG = "FirestoreService"
        private const val COLLECTION_SHOPS = "shops"
        private const val SUBCOLLECTION_PRODUCTS = "products"
        private const val REMOTE_TIMEOUT_MS = 15000L
        private const val GET_TIMEOUT_MS = 15000L

        /**
         * The stock a product gets in the cloud when [push] is written over [cloudQuantity]
         * (null if the cloud has no such product). A stock change is added to the cloud's
         * current stock; without a known base the pushed absolute quantity is written.
         */
        fun resolvePushedQuantity(cloudQuantity: Int?, push: ProductPush): Int {
            val delta = push.quantityDelta
            return if (delta == null || cloudQuantity == null) push.product.quantity else cloudQuantity + delta
        }

        /**
         * Single source of truth for the product document written to Cloud Firestore.
         * Every key here must be allowed by `isValidProductData` in firestore.rules;
         * FirestoreRulesSchemaTest enforces that.
         */
        internal fun Product.toFirestoreMap(): Map<String, Any?> = hashMapOf(
            "id" to id,
            "code" to code.trim(),
            "name" to name.trim(),
            "category" to category.trim().ifEmpty { "General" },
            "purchasePriceMinor" to purchasePriceMinor,
            "salesPriceMinor" to salesPriceMinor,
            // Legacy major-unit fields, still written so app 1.0.0 installs can read prices.
            "purchasePrice" to MinorUnits.toLegacyMajor(purchasePriceMinor),
            "salesPrice" to MinorUnits.toLegacyMajor(salesPriceMinor),
            "quantity" to quantity,
            "unit" to unit.ifBlank { "pcs" },
            "lowStockThreshold" to lowStockThreshold,
            "isDeleted" to isDeleted,
            "deletedAt" to deletedAt,
            "updatedAt" to updatedAt.ifEmpty { System.currentTimeMillis().toString() }
        )
    }

    /**
     * Finds all shops where the user is either the owner or an invited staff collaborator.
     *
     * Both queries read from the server only ([Source.SERVER]). The default source answers from
     * the local cache when the phone is offline, and on a new install that cache is empty, so
     * "no shops" would come back as a success and shop setup would offer to create a duplicate
     * shop. Offline, the lookup fails, and setup shows Retry instead.
     */
    suspend fun findUserShops(userEmail: String, userUid: String): Result<List<ShopInfo>> = withContext(Dispatchers.IO) {
        try {
            val normalizedEmail = userEmail.trim().lowercase()
            val shopsList = mutableListOf<ShopInfo>()

            // 1. Shops owned by user
            if (userUid.isNotEmpty()) {
                val ownerSnapshot = withTimeout(GET_TIMEOUT_MS) {
                    firestore.collection(COLLECTION_SHOPS)
                        .whereEqualTo("ownerUid", userUid)
                        .get(Source.SERVER)
                        .await()
                }

                for (doc in ownerSnapshot.documents) {
                    val collaborators = (doc.get("collaborators") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                    shopsList.add(
                        ShopInfo(
                            shopId = doc.id,
                            shopName = doc.getString("name") ?: "My Shop",
                            currencySymbol = doc.getString("currency") ?: "$",
                            ownerEmail = doc.getString("ownerEmail") ?: normalizedEmail,
                            ownerUid = doc.getString("ownerUid") ?: userUid,
                            collaborators = collaborators,
                            isOwner = true
                        )
                    )
                }
            }

            // 2. Shops where user is an invited collaborator
            if (normalizedEmail.isNotEmpty()) {
                val collaboratorSnapshot = withTimeout(GET_TIMEOUT_MS) {
                    firestore.collection(COLLECTION_SHOPS)
                        .whereArrayContains("collaborators", normalizedEmail)
                        .get(Source.SERVER)
                        .await()
                }

                for (doc in collaboratorSnapshot.documents) {
                    if (shopsList.none { it.shopId == doc.id }) {
                        val ownerEmail = doc.getString("ownerEmail") ?: ""
                        val collaborators = (doc.get("collaborators") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                        shopsList.add(
                            ShopInfo(
                                shopId = doc.id,
                                shopName = doc.getString("name") ?: "Shared Shop",
                                currencySymbol = doc.getString("currency") ?: "$",
                                ownerEmail = ownerEmail,
                                ownerUid = doc.getString("ownerUid") ?: "",
                                collaborators = collaborators,
                                isOwner = ownerEmail.equals(normalizedEmail, ignoreCase = true)
                            )
                        )
                    }
                }
            }

            Result.success(shopsList)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Creates a new shop in Cloud Firestore.
     */
    suspend fun createShop(
        shopName: String,
        currency: String,
        ownerUid: String,
        ownerEmail: String
    ): Result<ShopInfo> = withContext(Dispatchers.IO) {
        try {
            val normalizedEmail = ownerEmail.trim().lowercase()
            val shopDoc = firestore.collection(COLLECTION_SHOPS).document()
            val shopId = shopDoc.id

            val shopData = hashMapOf(
                "id" to shopId,
                "name" to shopName.trim(),
                "currency" to currency.trim(),
                "ownerUid" to ownerUid,
                "ownerEmail" to normalizedEmail,
                "collaborators" to emptyList<String>(),
                "createdAt" to System.currentTimeMillis(),
                "updatedAt" to System.currentTimeMillis()
            )

            withTimeout(REMOTE_TIMEOUT_MS) {
                shopDoc.set(shopData).await()
            }

            Result.success(
                ShopInfo(
                    shopId = shopId,
                    shopName = shopName.trim(),
                    currencySymbol = currency.trim(),
                    ownerEmail = normalizedEmail,
                    ownerUid = ownerUid,
                    collaborators = emptyList(),
                    isOwner = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches all products from a shop's Firestore subcollection.
     */
    suspend fun getProducts(shopId: String): Result<List<Product>> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.success(emptyList())
        try {
            val snapshot = withTimeout(GET_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .collection(SUBCOLLECTION_PRODUCTS)
                    .get()
                    .await()
            }

            val products = snapshot.documents.mapNotNull { doc ->
                val code = doc.getString("code") ?: return@mapNotNull null
                val name = doc.getString("name") ?: return@mapNotNull null
                val category = doc.getString("category") ?: "General"
                val purchasePriceMinor = when (val raw = doc.get("purchasePriceMinor")) {
                    is Number -> raw.toLong()

                    else -> {
                        MinorUnits.fromLegacyMajor((doc.get("purchasePrice") as? Number)?.toDouble() ?: 0.0)
                    }
                }
                val salesPriceMinor = when (val raw = doc.get("salesPriceMinor")) {
                    is Number -> raw.toLong()

                    else -> {
                        MinorUnits.fromLegacyMajor((doc.get("salesPrice") as? Number)?.toDouble() ?: 0.0)
                    }
                }
                val quantity = (doc.get("quantity") as? Number)?.toInt() ?: 0
                val unit = doc.getString("unit") ?: "pcs"
                val lowStockThreshold = (doc.get("lowStockThreshold") as? Number)?.toInt() ?: 0
                val isDeleted = doc.getBoolean("isDeleted") ?: false
                val deletedAt = (doc.get("deletedAt") as? Number)?.toLong()
                val updatedAt = doc.getString("updatedAt") ?: System.currentTimeMillis().toString()

                Product(
                    id = doc.id,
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
            }

            Result.success(products)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Writes product deletions and updates for one shop in a single Firestore transaction and
     * returns the stock each updated product now has in the cloud.
     *
     * Stock is merged, not overwritten: for a [ProductPush] with a [ProductPush.quantityDelta],
     * the transaction reads the cloud's current stock and writes current + delta, so stock
     * changes made on different devices add up (see [resolvePushedQuantity]). Keep each call
     * under Firestore's 500-write transaction limit.
     */
    suspend fun commitProductChanges(
        shopId: String,
        deletions: List<String>,
        updates: List<ProductPush>
    ): Result<Map<String, Int>> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        if (deletions.isEmpty() && updates.isEmpty()) return@withContext Result.success(emptyMap())
        try {
            val productsColl = firestore.collection(COLLECTION_SHOPS)
                .document(shopId)
                .collection(SUBCOLLECTION_PRODUCTS)
            val confirmed = withTimeout(REMOTE_TIMEOUT_MS) {
                firestore.runTransaction { tx ->
                    // Firestore transactions must do all reads before any write.
                    val refs = updates.map { productsColl.document(it.product.id) }
                    val cloudQuantities = refs.map { ref ->
                        tx.get(ref).takeIf { it.exists() }?.let { (it.get("quantity") as? Number)?.toInt() }
                    }
                    val result = HashMap<String, Int>(updates.size)
                    updates.forEachIndexed { index, push ->
                        val quantity = resolvePushedQuantity(cloudQuantities[index], push)
                        tx.set(refs[index], push.product.copy(quantity = quantity).toFirestoreMap())
                        result[push.product.id] = quantity
                    }
                    deletions.forEach { tx.delete(productsColl.document(it)) }
                    result
                }.await()
            }
            Log.d(TAG, "commitProductChanges: ${deletions.size} deletion(s), ${updates.size} update(s) committed for shop $shopId")
            Result.success(confirmed)
        } catch (e: Exception) {
            Log.e(TAG, "commitProductChanges: failed for shop $shopId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time listener for remote changes. Syncs updates across all staff phones in real time.
     */
    fun observeProducts(
        shopId: String,
        onUpdate: (List<Product>) -> Unit,
        onError: (Exception) -> Unit = {}
    ): ListenerRegistration? {
        if (shopId.isEmpty()) return null
        return firestore.collection(COLLECTION_SHOPS)
            .document(shopId)
            .collection(SUBCOLLECTION_PRODUCTS)
            .addSnapshotListener(listenerExecutor) { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                // A snapshot with unconfirmed local writes is followed by a confirmed one.
                if (snapshot != null && !snapshot.metadata.hasPendingWrites()) {
                    val products = snapshot.documents.mapNotNull { doc ->
                        val code = doc.getString("code") ?: return@mapNotNull null
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val category = doc.getString("category") ?: "General"
                        val purchasePriceMinor = when (val raw = doc.get("purchasePriceMinor")) {
                            is Number -> raw.toLong()

                            else -> {
                                MinorUnits.fromLegacyMajor((doc.get("purchasePrice") as? Number)?.toDouble() ?: 0.0)
                            }
                        }
                        val salesPriceMinor = when (val raw = doc.get("salesPriceMinor")) {
                            is Number -> raw.toLong()

                            else -> {
                                MinorUnits.fromLegacyMajor((doc.get("salesPrice") as? Number)?.toDouble() ?: 0.0)
                            }
                        }
                        val quantity = (doc.get("quantity") as? Number)?.toInt() ?: 0
                        val unit = doc.getString("unit") ?: "pcs"
                        val lowStockThreshold = (doc.get("lowStockThreshold") as? Number)?.toInt() ?: 0
                        val isDeleted = doc.getBoolean("isDeleted") ?: false
                        val deletedAt = (doc.get("deletedAt") as? Number)?.toLong()
                        val updatedAt = doc.getString("updatedAt") ?: System.currentTimeMillis().toString()

                        Product(
                            id = doc.id,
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
                    }
                    onUpdate(products)
                }
            }
    }

    /**
     * Updates the name of the shop in Cloud Firestore.
     */
    suspend fun updateShopName(shopId: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        try {
            withTimeout(REMOTE_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .update("name", name.trim(), "updatedAt", System.currentTimeMillis())
                    .await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Updates the currency symbol of the shop in Cloud Firestore.
     */
    suspend fun updateShopCurrency(shopId: String, currency: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        try {
            withTimeout(REMOTE_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .update("currency", currency.trim(), "updatedAt", System.currentTimeMillis())
                    .await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes a shop and all products in its subcollection.
     * Batches product deletions in chunks of <= 400 operations to satisfy Firestore constraints.
     */
    suspend fun deleteShop(shopId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        try {
            val shopRef = firestore.collection(COLLECTION_SHOPS).document(shopId)

            // 1. Fetch and delete all products in the subcollection
            val productsSnapshot = withTimeout(REMOTE_TIMEOUT_MS) {
                shopRef.collection(SUBCOLLECTION_PRODUCTS).get().await()
            }

            productsSnapshot.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                for (doc in chunk) {
                    batch.delete(doc.reference)
                }
                batch.commit().await()
            }

            // 2. Delete the shop document itself
            withTimeout(REMOTE_TIMEOUT_MS) {
                shopRef.delete().await()
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting shop $shopId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Adds a staff member Gmail to the shop's collaborators array.
     */
    suspend fun addStaff(shopId: String, email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        try {
            val normalized = email.trim().lowercase()
            withTimeout(REMOTE_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .update("collaborators", FieldValue.arrayUnion(normalized))
                    .await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Removes a staff member Gmail from the shop's collaborators array.
     */
    suspend fun removeStaff(shopId: String, email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        try {
            val normalized = email.trim().lowercase()
            withTimeout(REMOTE_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .update("collaborators", FieldValue.arrayRemove(normalized))
                    .await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches current staff list for the shop.
     */
    suspend fun getStaffList(shopId: String): Result<List<StaffMember>> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.success(emptyList())
        try {
            val snapshot = withTimeout(GET_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .get()
                    .await()
            }

            val collaborators = (snapshot.get("collaborators") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val staff = collaborators.map { email ->
                StaffMember(
                    email = email,
                    role = "Staff",
                    displayName = email.substringBefore("@")
                )
            }
            Result.success(staff)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches metadata for a specific shop.
     */
    suspend fun getShopInfo(shopId: String): Result<ShopInfo> = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) return@withContext Result.failure(Exception("Shop ID is empty"))
        try {
            val doc = withTimeout(GET_TIMEOUT_MS) {
                firestore.collection(COLLECTION_SHOPS)
                    .document(shopId)
                    .get()
                    .await()
            }

            if (!doc.exists()) {
                return@withContext Result.failure(Exception("Shop not found"))
            }

            val collaborators = (doc.get("collaborators") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val info = ShopInfo(
                shopId = doc.id,
                shopName = doc.getString("name") ?: "My Shop",
                currencySymbol = doc.getString("currency") ?: "$",
                ownerEmail = doc.getString("ownerEmail") ?: "",
                ownerUid = doc.getString("ownerUid") ?: "",
                collaborators = collaborators,
                isOwner = false
            )
            Result.success(info)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Real-time listener for shop document changes (shop name, currency).
     */
    fun observeShop(
        shopId: String,
        onUpdate: (ShopInfo) -> Unit
    ): ListenerRegistration? {
        if (shopId.isEmpty()) return null
        return firestore.collection(COLLECTION_SHOPS)
            .document(shopId)
            .addSnapshotListener(listenerExecutor) { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                val collaborators = (doc.get("collaborators") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val info = ShopInfo(
                    shopId = doc.id,
                    shopName = doc.getString("name") ?: "My Shop",
                    currencySymbol = doc.getString("currency") ?: "$",
                    ownerEmail = doc.getString("ownerEmail") ?: "",
                    ownerUid = doc.getString("ownerUid") ?: "",
                    collaborators = collaborators,
                    isOwner = false
                )
                onUpdate(info)
            }
    }
}
