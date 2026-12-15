package com.shopkeeper.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import com.shopkeeper.data.export.CsvExporter
import com.shopkeeper.data.local.ProductDao
import com.shopkeeper.data.local.ProductEntity
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.data.remote.ProductPush
import com.shopkeeper.data.sync.SyncScheduler
import com.shopkeeper.util.NetworkMonitor
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

class ProductRepository(
    private val productDao: ProductDao,
    private val firestoreService: FirestoreService,
    private val userSession: UserSessionRepository,
    val networkMonitor: NetworkMonitor,
    private val syncScheduler: SyncScheduler? = null,
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    companion object {
        private const val TAG = "ProductRepository"

        /** Products per Firestore transaction (reads + writes stay well under the 500 limit). */
        internal const val PUSH_CHUNK_SIZE = 200

        /**
         * The product list's filter for every category (`CatalogRules.ALL_CATEGORIES`), never a
         * category of its own. Products saved under it are moved to [DEFAULT_CATEGORY] (ADR-0008).
         */
        private const val RESERVED_CATEGORY = "All"

        /** The category a product gets when it has none. */
        private const val DEFAULT_CATEGORY = "General"
    }

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var realtimeProductsListener: ListenerRegistration? = null
    private var realtimeShopListener: ListenerRegistration? = null

    /**
     * Cloud snapshots, applied one at a time and only the newest, under [syncMutex]. Applying
     * them in order and never during a push keeps an older snapshot from overwriting the stock
     * a push just confirmed.
     */
    private val remoteSnapshots = Channel<Pair<String, List<Product>>>(Channel.CONFLATED)

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    /**
     * True while the open cloud shop has never reached this device: no full download and no
     * realtime snapshot yet (the last sync time is cleared with the session), and the device is
     * not offline and no sync failed. Unlike [syncStatus] it does not depend on which sync ran
     * last: a background push can report success before the shop's first download arrives.
     * Demo shops are local-only and never download.
     */
    val isFirstDownloadPending: Flow<Boolean> by lazy {
        combine(userSession.shopIdFlow, userSession.lastSyncTimeFlow, syncStatus) { shopId, lastSyncTime, status ->
            !isDemoShop(shopId) && lastSyncTime == 0L && status !is SyncStatus.Offline && status !is SyncStatus.Error
        }.distinctUntilChanged()
    }

    /** Repairs of the saved shop's rows, run once on start; see [awaitStartupWork]. */
    private val startupWork: Job

    init {
        startupWork = repositoryScope.launch {
            val shopId = userSession.getShopId()
            if (shopId.isNotEmpty()) {
                // Rows from before schema v5 have no shop; they belong to the signed-in shop.
                val claimed = productDao.claimUnownedProducts(shopId)
                if (claimed > 0) Log.d(TAG, "Assigned $claimed pre-v5 product row(s) to shop $shopId")
                val moved = syncMutex.withLock { repairReservedCategory(shopId) }
                uploadRepair(shopId, moved)
            }
        }
        repositoryScope.launch {
            for ((shopId, remoteProducts) in remoteSnapshots) {
                try {
                    applyRemoteSnapshot(shopId, remoteProducts)
                } catch (e: Exception) {
                    Log.e(TAG, "Applying cloud snapshot failed: ${e.message}", e)
                }
            }
        }
        repositoryScope.launch {
            networkMonitor.isOnline.collect { isOnline ->
                val shopId = userSession.getShopId()
                val pending = getPendingCount()
                if (isOnline) {
                    if (shopId.isNotEmpty()) {
                        // Allow network DHCP IP lease and TLS gRPC socket to stabilize
                        delay(1500)
                        val currentPending = getPendingCount()
                        if (currentPending > 0) {
                            _syncStatus.value = SyncStatus.PendingSync(currentPending)
                            pushPendingChanges(shopId)
                        } else {
                            _syncStatus.value = SyncStatus.Success("Synced with Cloud Database")
                        }
                        startRealtimeSync(shopId)
                    } else {
                        _syncStatus.value = SyncStatus.Idle
                    }
                } else {
                    // Instantly reflect offline status without infinite spinner
                    _syncStatus.value = SyncStatus.Offline(pending)
                }
            }
        }
    }

    private fun isDemoShop(shopId: String): Boolean = shopId.isEmpty() || shopId.startsWith("DEMO", ignoreCase = true)

    /** Waits for the startup repairs of the saved shop's rows, including their upload. For tests. */
    internal suspend fun awaitStartupWork() = startupWork.join()

    /**
     * Moves the shop's active products filed under [RESERVED_CATEGORY] (any letter case, spaces
     * around it) to [DEFAULT_CATEGORY], marked pending, as a category rename does (ADR-0008).
     * Returns how many moved. Call it holding [syncMutex], so it never runs between a push's
     * read and its confirmation, then pass the result to [uploadRepair] after releasing the lock.
     */
    private suspend fun repairReservedCategory(shopId: String): Int {
        val moved = productDao.reassignCategory(
            shopId,
            RESERVED_CATEGORY,
            DEFAULT_CATEGORY,
            System.currentTimeMillis().toString()
        )
        if (moved > 0) Log.d(TAG, "Moved $moved product(s) of shop $shopId to \"$DEFAULT_CATEGORY\"")
        return moved
    }

    /**
     * Uploads products [repairReservedCategory] moved, through the normal push and the
     * [SyncScheduler] fallback. Demo shops are local-only: their rows are repaired but never sent.
     */
    private suspend fun uploadRepair(shopId: String, moved: Int) {
        if (moved == 0 || isDemoShop(shopId)) return
        syncScheduler?.scheduleSync()
        pushPendingChanges(shopId)
    }

    /**
     * Verifies that FirebaseAuth has a valid active session so that Cloud Firestore security rules
     * (request.auth != null) allow mutations.
     */
    private suspend fun ensureFirebaseAuthValid(): Boolean = withContext(Dispatchers.IO) {
        firebaseAuth.currentUser != null
    }

    /**
     * Seeds sample products into the local-only demo shop if it is empty.
     * Real shops are never seeded: their inventory comes from the cloud.
     */
    suspend fun seedDemoProductsIfEmpty() = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        if (shopId.isEmpty() || !isDemoShop(shopId)) return@withContext
        if (productDao.getProductCount(shopId) == 0) {
            val sampleProducts = listOf(
                Product(id = "DEMO_1", code = "101", name = "Miniket Rice 5kg", category = "Groceries", purchasePriceMinor = 36000L, salesPriceMinor = 42000L, quantity = 25),
                Product(id = "DEMO_2", code = "102", name = "Soybean Cooking Oil 1L", category = "Groceries", purchasePriceMinor = 17500L, salesPriceMinor = 19500L, quantity = 40),
                Product(id = "DEMO_3", code = "103", name = "LED Bulb 15W", category = "Electronics", purchasePriceMinor = 12000L, salesPriceMinor = 16000L, quantity = 50),
                Product(id = "DEMO_4", code = "104", name = "Heavy Duty Extension Cord 3M", category = "Electronics", purchasePriceMinor = 28000L, salesPriceMinor = 35000L, quantity = 15),
                Product(id = "DEMO_5", code = "105", name = "Cotton Bath Towel", category = "Clothing", purchasePriceMinor = 25000L, salesPriceMinor = 32000L, quantity = 20)
            )
            productDao.insertAll(sampleProducts.map { ProductEntity.fromDomain(it, shopId, isPendingSync = false) })
        }
    }

    private val currentShopId: Flow<String> = userSession.shopIdFlow.distinctUntilChanged()

    /**
     * Continuous reactive stream of the signed-in shop's active products, ordered by name.
     * Always loads instantly (<10ms) from local SQLite/Room database.
     */
    val allProducts: Flow<List<Product>> = currentShopId
        .flatMapLatest { shopId -> productDao.getAllProducts(shopId) }
        .map { entities -> entities.map { it.toDomain() } }

    /**
     * Distinct categories of the signed-in shop.
     */
    val allCategories: Flow<List<String>> = currentShopId
        .flatMapLatest { shopId -> productDao.getAllCategories(shopId) }

    /**
     * Changes of the signed-in shop not yet uploaded. Always 0 in demo mode, which never syncs.
     */
    val pendingCount: Flow<Int> = currentShopId.flatMapLatest { shopId ->
        if (isDemoShop(shopId)) flowOf(0) else productDao.observePendingCount(shopId)
    }

    /**
     * Check if a product code already exists locally.
     */
    suspend fun isCodeTaken(code: String, excludeId: String? = null): Boolean = withContext(Dispatchers.IO) {
        val existing = productDao.getProductByCode(userSession.getShopId(), code.trim())
        if (existing != null) {
            return@withContext excludeId == null || existing.id != excludeId
        }
        false
    }

    suspend fun getPendingCount(): Int = getPendingCount(userSession.getShopId())

    private suspend fun getPendingCount(shopId: String): Int = withContext(Dispatchers.IO) {
        productDao.getPendingSyncProducts(shopId).size + productDao.getPendingDeletedProducts(shopId).size
    }

    /**
     * Add a new product (Optimistic local-first + Async Cloud Firestore sync).
     * Local Room DB write finishes in <10ms and returns Result.success immediately,
     * ensuring dialogs close with zero latency both online and offline.
     */
    suspend fun addProduct(product: Product): Result<Product> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()

        // 1. Check local code uniqueness
        if (isCodeTaken(product.code)) {
            return@withContext Result.failure(ProductCodeTakenException(product.code))
        }

        val id = if (product.id.isNotEmpty()) product.id else "PROD_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(6)
        val newProduct = product.copy(
            id = id,
            updatedAt = System.currentTimeMillis().toString()
        )

        // 2. Save locally immediately (<10ms)
        val entity = ProductEntity.fromDomain(newProduct, shopId, isPendingSync = true)
        productDao.insertProduct(entity)

        // 3. Asynchronously sync to Cloud Firestore in background without blocking UI
        if (shopId.isNotEmpty()) {
            repositoryScope.launch {
                pushPendingChanges(shopId)
            }
            syncScheduler?.scheduleSync()
        }

        Result.success(newProduct)
    }

    /**
     * Update an existing product.
     * Local Room DB write finishes in <10ms and returns Result.success immediately.
     */
    suspend fun updateProduct(product: Product): Result<Product> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()

        // Check if new code conflicts with another product
        if (isCodeTaken(product.code, excludeId = product.id)) {
            return@withContext Result.failure(ProductCodeTakenException(product.code))
        }

        val updated = product.copy(updatedAt = System.currentTimeMillis().toString())
        val entity = ProductEntity.fromDomain(updated, shopId, isPendingSync = true)
        // Stores a stock change as a delta on the cloud's stock, so it adds up with other devices.
        productDao.saveLocalEdit(entity)

        // Asynchronously sync to Cloud Firestore in background
        if (shopId.isNotEmpty()) {
            repositoryScope.launch {
                pushPendingChanges(shopId)
            }
            syncScheduler?.scheduleSync()
        }

        Result.success(updated)
    }

    /**
     * Delete a product.
     * Soft-deletes locally immediately (<10ms) and returns Result.success immediately.
     */
    suspend fun deleteProduct(product: Product): Result<Unit> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()

        // Soft-delete locally immediately so UI removes it without resurrection risk
        productDao.markDeletedLocally(product.id)

        // Asynchronously sync deletion to Cloud Firestore in background
        if (shopId.isNotEmpty()) {
            repositoryScope.launch {
                pushPendingChanges(shopId)
            }
            syncScheduler?.scheduleSync()
        } else {
            productDao.deletePermanently(product.id)
        }

        Result.success(Unit)
    }

    /**
     * Atomically reassigns all active products from one category to another in Room,
     * marks them as pending sync, and schedules background sync to Cloud Firestore.
     */
    suspend fun reassignCategory(oldCategory: String, newCategory: String): Result<Int> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        val updatedAt = System.currentTimeMillis().toString()
        val affectedCount = productDao.reassignCategory(shopId, oldCategory.trim(), newCategory.trim(), updatedAt)

        if (shopId.isNotEmpty() && affectedCount > 0) {
            repositoryScope.launch {
                pushPendingChanges(shopId)
            }
            syncScheduler?.scheduleSync()
        }

        Result.success(affectedCount)
    }

    suspend fun getProductCountForCategory(category: String): Int = withContext(Dispatchers.IO) {
        productDao.getProductCountForCategory(userSession.getShopId(), category.trim())
    }

    /**
     * Pushes any local additions, modifications, or deletions made while offline to Cloud Firestore.
     * Protected by syncMutex and timeouts, using atomic batch operations to guarantee rapid completion.
     */
    suspend fun pushPendingChanges(shopId: String): Boolean = withContext(Dispatchers.IO) {
        if (shopId.isEmpty()) {
            Log.w(TAG, "pushPendingChanges: shopId is empty")
            return@withContext false
        }
        if (isDemoShop(shopId)) {
            Log.d(TAG, "pushPendingChanges: Demo shop $shopId is local-only, skipping cloud push")
            _syncStatus.value = SyncStatus.Idle
            return@withContext true
        }
        if (!networkMonitor.isCurrentlyOnline()) {
            _syncStatus.value = SyncStatus.Offline(getPendingCount(shopId))
            return@withContext false
        }

        try {
            withTimeout(20000L) {
                syncMutex.withLock {
                    if (!networkMonitor.isCurrentlyOnline()) {
                        _syncStatus.value = SyncStatus.Offline(getPendingCount(shopId))
                        return@withLock false
                    }

                    // Only this shop's changes: rows kept for other shops are never pushed here.
                    val pendingDeletions = productDao.getPendingDeletedProducts(shopId)
                    val pendingUpdates = productDao.getPendingSyncProducts(shopId)
                    if (pendingDeletions.isEmpty() && pendingUpdates.isEmpty()) {
                        _syncStatus.value = SyncStatus.Success("Synced with Cloud Database")
                        return@withLock true
                    }

                    _syncStatus.value = SyncStatus.Syncing

                    // Ensure auth session is valid before writing to Cloud Firestore
                    val authValid = ensureFirebaseAuthValid()
                    if (!authValid) {
                        Log.e(TAG, "pushPendingChanges: Aborted - Firebase Auth session is invalid")
                        val remaining = getPendingCount(shopId)
                        _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) {
                            SyncStatus.PendingSync(remaining)
                        } else {
                            SyncStatus.Offline(remaining)
                        }
                        return@withLock false
                    }

                    // Transactions merge stock changes with the cloud's current stock.
                    Log.d(TAG, "pushPendingChanges: Pushing ${pendingDeletions.size} deletions, ${pendingUpdates.size} updates to shop $shopId")
                    val res = commitInChunks(shopId, pendingDeletions, pendingUpdates)

                    if (res.isSuccess) {
                        userSession.updateLastSyncTime()
                        val remainingAfterPush = getPendingCount(shopId)
                        if (remainingAfterPush == 0) {
                            Log.d(TAG, "pushPendingChanges: Successfully synced all pending changes to Firestore")
                            _syncStatus.value = SyncStatus.Success("Synced with Cloud Database")
                        } else {
                            // Changes made during this push are still queued; the push that saved
                            // them (or the scheduled SyncWorker) uploads them next.
                            Log.d(TAG, "pushPendingChanges: $remainingAfterPush change(s) made during push remain pending")
                            _syncStatus.value = SyncStatus.PendingSync(remainingAfterPush)
                        }
                        true
                    } else {
                        val remaining = getPendingCount(shopId)
                        val errMsg = res.exceptionOrNull()?.message ?: "Sync error"
                        Log.e(TAG, "pushPendingChanges: Batch push failed: $errMsg", res.exceptionOrNull())
                        _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) {
                            SyncStatus.PendingSync(remaining)
                        } else {
                            SyncStatus.Offline(remaining)
                        }
                        false
                    }
                }
            }
        } catch (e: Exception) {
            val remaining = getPendingCount(shopId)
            Log.e(TAG, "pushPendingChanges: Exception during push: ${e.message}", e)
            _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) {
                SyncStatus.PendingSync(remaining)
            } else {
                SyncStatus.Offline(remaining)
            }
            false
        } finally {
            // Safety invariant: Ensure syncStatus never gets stuck on Syncing!
            if (_syncStatus.value is SyncStatus.Syncing) {
                val remaining = getPendingCount(shopId)
                _syncStatus.value = when {
                    !networkMonitor.isCurrentlyOnline() -> SyncStatus.Offline(remaining)
                    remaining > 0 -> SyncStatus.PendingSync(remaining)
                    else -> SyncStatus.Idle
                }
            }
        }
    }

    /**
     * Commits pending changes in transactions of at most [PUSH_CHUNK_SIZE] products and confirms
     * each committed product locally. Stops at the first failed chunk; committed chunks stay
     * confirmed and the rest remain pending.
     */
    private suspend fun commitInChunks(
        shopId: String,
        pendingDeletions: List<ProductEntity>,
        pendingUpdates: List<ProductEntity>
    ): Result<Unit> {
        val operations: List<ProductEntity> = pendingDeletions + pendingUpdates
        for (chunk in operations.chunked(PUSH_CHUNK_SIZE)) {
            val deletions = chunk.filter { it.isDeleted || it.isDeletedLocally }
            val updates = chunk.filterNot { it.isDeleted || it.isDeletedLocally }
            val pushes = updates.map { row ->
                ProductPush(row.toDomain(), quantityDelta = if (row.serverQuantity == null) null else row.quantityDelta)
            }
            val result = firestoreService.commitProductChanges(shopId, deletions.map { it.id }, pushes)
            val confirmed = result.getOrElse { return Result.failure(it) }

            // Conditional write-backs: changes made during the network call stay pending.
            for (del in deletions) {
                productDao.deleteTombstone(del.id)
            }
            for (row in updates) {
                val cloudQuantity = confirmed[row.id] ?: continue
                if (row.serverQuantity == null) {
                    productDao.confirmAbsolutePush(row.id, row.updatedAt, cloudQuantity)
                } else {
                    productDao.confirmDeltaPush(row.id, row.updatedAt, row.quantityDelta, cloudQuantity)
                }
            }
        }
        return Result.success(Unit)
    }

    /**
     * Writes downloaded products to Room and moves any filed under "All" to "General" (ADR-0008),
     * under [syncMutex]. Returns how many products moved, for [uploadRepair], or null, writing
     * nothing, when [onlyIfCurrentShop] is set and the user has left [shopId] meanwhile.
     */
    private suspend fun storeDownload(
        shopId: String,
        remoteProducts: List<Product>,
        onlyIfCurrentShop: Boolean = false
    ): Int? = syncMutex.withLock {
        if (onlyIfCurrentShop && userSession.getShopId() != shopId) return null
        productDao.syncRemoteProducts(shopId, remoteProducts.map { ProductEntity.fromRemote(it, shopId) })
        repairReservedCategory(shopId)
    }

    /** Applies one cloud snapshot of a shop's products to Room, unless the user left that shop. */
    internal suspend fun applyRemoteSnapshot(shopId: String, remoteProducts: List<Product>) {
        val moved = storeDownload(shopId, remoteProducts, onlyIfCurrentShop = true) ?: return
        userSession.updateLastSyncTime()
        uploadRepair(shopId, moved)
        val pending = getPendingCount()
        _syncStatus.value = when {
            pending == 0 -> SyncStatus.Success("Cloud sync active")
            networkMonitor.isCurrentlyOnline() -> SyncStatus.PendingSync(pending)
            else -> SyncStatus.Offline(pending)
        }
    }

    /** Shop whose realtime listeners are attached, or null. Guarded by [listenerLock]. */
    private var listeningShopId: String? = null
    private val listenerLock = Any()

    /**
     * Attaches realtime listeners for [shopId]. Safe to call repeatedly: when the listeners for
     * this shop are already attached it does nothing, so callers (sign-in, the network watcher,
     * manual sync) don't each re-download and rewrite the whole product list.
     */
    fun startRealtimeSync(shopId: String) {
        if (isDemoShop(shopId) || !networkMonitor.isCurrentlyOnline()) return
        synchronized(listenerLock) {
            if (listeningShopId == shopId && realtimeProductsListener != null) return
            attachRealtimeListeners(shopId)
        }
    }

    private fun attachRealtimeListeners(shopId: String) {
        realtimeProductsListener?.remove()
        realtimeShopListener?.remove()
        listeningShopId = shopId

        realtimeProductsListener = firestoreService.observeProducts(
            shopId = shopId,
            onUpdate = { remoteProducts ->
                remoteSnapshots.trySend(shopId to remoteProducts)
            },
            onError = { error ->
                // A failed listener is dead; forget it so the next start attaches a new one.
                synchronized(listenerLock) {
                    if (listeningShopId == shopId) {
                        realtimeProductsListener?.remove()
                        realtimeProductsListener = null
                        listeningShopId = null
                    }
                }
                repositoryScope.launch {
                    Log.e(TAG, "observeProducts: Real-time listener error: ${error.message}", error)
                    val pending = getPendingCount()
                    _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) {
                        SyncStatus.Error(error.message ?: "Cloud sync error")
                    } else {
                        SyncStatus.Offline(pending)
                    }
                }
            }
        )

        realtimeShopListener = firestoreService.observeShop(
            shopId = shopId,
            onUpdate = { shopInfo ->
                repositoryScope.launch {
                    userSession.updateShopMetadata(shopInfo.shopName, shopInfo.currencySymbol)
                }
            }
        )
    }

    fun stopRealtimeSync() {
        synchronized(listenerLock) {
            realtimeProductsListener?.remove()
            realtimeProductsListener = null
            realtimeShopListener?.remove()
            realtimeShopListener = null
            listeningShopId = null
        }
    }

    /**
     * Full refresh/sync from Cloud Firestore with overall timeout and invariant guarantees.
     */
    suspend fun syncFromRemote(): Result<Int> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        if (shopId.isEmpty()) {
            _syncStatus.value = SyncStatus.Error("No Shop Database linked.")
            return@withContext Result.failure(Exception("No Shop ID configured"))
        }

        if (isDemoShop(shopId)) {
            Log.d(TAG, "syncFromRemote: Demo shop $shopId is local-only, skipping cloud sync")
            _syncStatus.value = SyncStatus.Idle
            return@withContext Result.success(0)
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            val pending = getPendingCount()
            _syncStatus.value = SyncStatus.Offline(pending)
            return@withContext Result.failure(Exception("Device is offline. Showing local data."))
        }

        _syncStatus.value = SyncStatus.Syncing

        try {
            // Overall operation timeout: Guarantee completion within 25 seconds
            withTimeout(25000L) {
                // 1. Refresh shop metadata (name, currency) in case updated remotely
                val shopInfoResult = firestoreService.getShopInfo(shopId)
                if (shopInfoResult.isSuccess) {
                    val shopInfo = shopInfoResult.getOrNull()
                    if (shopInfo != null) {
                        userSession.updateShopMetadata(shopInfo.shopName, shopInfo.currencySymbol)
                    }
                }

                // 2. Push pending local mutations first so they reach cloud before fetching
                val pushSuccess = pushPendingChanges(shopId)
                val remainingAfterPush = getPendingCount()
                if (!pushSuccess && remainingAfterPush > 0) {
                    Log.e(TAG, "syncFromRemote: pushPendingChanges failed with $remainingAfterPush items pending. Aborting remote sync.")
                    val status = if (networkMonitor.isCurrentlyOnline()) SyncStatus.PendingSync(remainingAfterPush) else SyncStatus.Offline(remainingAfterPush)
                    _syncStatus.value = status
                    return@withTimeout Result.failure(Exception("Could not upload $remainingAfterPush local change(s) to cloud database."))
                }

                // 3. Fetch remote products
                val result = firestoreService.getProducts(shopId)
                if (result.isSuccess) {
                    val remoteProducts = result.getOrNull() ?: emptyList()
                    val moved = storeDownload(shopId, remoteProducts) ?: 0
                    userSession.updateLastSyncTime()
                    uploadRepair(shopId, moved)
                    val remaining = getPendingCount()
                    if (remaining == 0) {
                        _syncStatus.value = SyncStatus.Success("Successfully synced ${remoteProducts.size} products")
                    } else {
                        _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) SyncStatus.PendingSync(remaining) else SyncStatus.Offline(remaining)
                    }

                    // Ensure real-time listener is attached
                    startRealtimeSync(shopId)

                    Result.success(remoteProducts.size)
                } else {
                    val remaining = getPendingCount()
                    _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) {
                        SyncStatus.Error(result.exceptionOrNull()?.message ?: "Failed to fetch remote products")
                    } else {
                        SyncStatus.Offline(remaining)
                    }
                    val errMsg = result.exceptionOrNull()?.message ?: "Sync error"
                    Result.failure(Exception(errMsg))
                }
            }
        } catch (e: Exception) {
            val remaining = getPendingCount()
            Log.e(TAG, "syncFromRemote: Overall sync exception: ${e.message}", e)
            _syncStatus.value = if (networkMonitor.isCurrentlyOnline()) {
                if (remaining > 0) SyncStatus.PendingSync(remaining) else SyncStatus.Error(e.message ?: "Sync error")
            } else {
                SyncStatus.Offline(remaining)
            }
            Result.failure(e)
        } finally {
            // Safety invariant: Ensure syncStatus never gets stuck on Syncing!
            if (_syncStatus.value is SyncStatus.Syncing) {
                val remaining = getPendingCount()
                _syncStatus.value = when {
                    !networkMonitor.isCurrentlyOnline() -> SyncStatus.Offline(remaining)
                    remaining > 0 -> SyncStatus.PendingSync(remaining)
                    else -> SyncStatus.Idle
                }
            }
        }
    }

    /**
     * Called before signing out, while the user is still signed in. Tries to upload unsynced
     * changes, then removes the shop's rows that already match the cloud. Changes that could
     * not be uploaded are kept on the device, scoped to their shop, and upload the next time
     * anyone signs in to that shop. Demo mode is local-only and is cleared completely.
     *
     * @return the number of unsynced changes kept on the device.
     */
    suspend fun prepareForLogout(pushTimeoutMs: Long = 10_000L): Int = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        stopRealtimeSync()
        if (shopId.isEmpty()) return@withContext 0
        if (isDemoShop(shopId)) {
            productDao.clearProductsForShop(shopId)
            _syncStatus.value = SyncStatus.Idle
            return@withContext 0
        }
        if (getPendingCount(shopId) > 0 && networkMonitor.isCurrentlyOnline()) {
            withTimeoutOrNull(pushTimeoutMs) { pushPendingChanges(shopId) }
        }
        productDao.clearSyncedProducts(shopId)
        _syncStatus.value = SyncStatus.Idle
        getPendingCount(shopId)
    }

    /**
     * Removes every product of every shop from the device. Only for account deletion, where
     * the user's cloud data has already been deleted.
     */
    suspend fun clearLocalData() = withContext(Dispatchers.IO) {
        productDao.clearAllProducts()
        _syncStatus.value = SyncStatus.Idle
    }

    /**
     * Changes the shop's currency symbol. It lives in the shop document, which only the owner may
     * change, and every cloud update of that document overwrites the local copy. So the change
     * is made in the cloud first and kept locally only once the cloud accepted it; a change only
     * this phone would see (staff, or the owner offline) is refused instead of silently undone.
     * Demo Mode is local-only and always succeeds.
     */
    suspend fun updateShopCurrency(currency: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = currency.trim()
        val shopId = userSession.getShopId()
        if (isDemoShop(shopId)) {
            userSession.updateCurrencySymbol(trimmed)
            return@withContext Result.success(Unit)
        }
        if (!userSession.isOwnerFlow.first()) return@withContext Result.failure(NotShopOwnerException())
        if (!networkMonitor.isCurrentlyOnline()) return@withContext Result.failure(OfflineException())
        firestoreService.updateShopCurrency(shopId, trimmed).onSuccess {
            userSession.updateCurrencySymbol(trimmed)
        }
    }

    /** Shops the signed-in user owns or works in (staff). A failure must not be read as "no shops". */
    suspend fun findUserShops(email: String, uid: String): Result<List<ShopInfo>> = firestoreService.findUserShops(email, uid)

    suspend fun createShop(shopName: String, currency: String, ownerEmail: String, ownerUid: String): Result<ShopInfo> = firestoreService.createShop(shopName = shopName, currency = currency, ownerUid = ownerUid, ownerEmail = ownerEmail)

    /** Owner deleting their account: removes the shop and all its products from the cloud. */
    suspend fun deleteShopInCloud(shopId: String): Result<Unit> = firestoreService.deleteShop(shopId)

    /** Staff member deleting their account: removes them from the shop's collaborators. */
    suspend fun leaveShop(shopId: String, email: String): Result<Unit> = firestoreService.removeStaff(shopId, email)

    /**
     * Multi-user staff access management
     */
    suspend fun getStaffList(): Result<List<StaffMember>> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        if (isDemoShop(shopId)) return@withContext Result.success(emptyList())
        firestoreService.getStaffList(shopId)
    }

    suspend fun addStaffMember(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        if (isDemoShop(shopId)) {
            return@withContext Result.failure(DemoModeException())
        }
        firestoreService.addStaff(shopId, email)
    }

    suspend fun removeStaffMember(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        val shopId = userSession.getShopId()
        if (isDemoShop(shopId)) {
            return@withContext Result.failure(DemoModeException())
        }
        firestoreService.removeStaff(shopId, email)
    }

    /**
     * Exports entire product inventory to Excel / CSV file without UI framework references.
     */
    suspend fun exportInventoryToCsv(cacheDir: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            val currentProducts = allProducts.first()
            if (currentProducts.isEmpty()) {
                return@withContext Result.failure(NothingToExportException())
            }
            val shopName = userSession.shopNameFlow.first()
            val currency = userSession.currencySymbolFlow.first()
            CsvExporter.generateCsvFile(cacheDir, shopName, currency, currentProducts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
