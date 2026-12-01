package com.shopkeeper.data.repository

import com.shopkeeper.data.model.Product
import com.shopkeeper.data.remote.FirestoreService
import com.shopkeeper.data.remote.ProductPush

/**
 * In-memory stand-in for one shop's products in Cloud Firestore. Commits merge stock exactly
 * like [FirestoreService.commitProductChanges] does, using the same [FirestoreService.resolvePushedQuantity].
 */
class FakeCloud {
    val products = linkedMapOf<String, Product>()

    /** Runs inside a commit, before it is applied: simulates work happening during the network call. */
    var duringCommit: suspend () -> Unit = {}

    var commits = 0
        private set

    suspend fun commit(deletions: List<String>, updates: List<ProductPush>): Result<Map<String, Int>> {
        duringCommit()
        commits++
        val confirmed = HashMap<String, Int>()
        for (push in updates) {
            val quantity = FirestoreService.resolvePushedQuantity(products[push.product.id]?.quantity, push)
            products[push.product.id] = push.product.copy(quantity = quantity)
            confirmed[push.product.id] = quantity
        }
        deletions.forEach { products.remove(it) }
        return Result.success(confirmed)
    }

    fun quantityOf(id: String): Int? = products[id]?.quantity

    fun snapshot(): List<Product> = products.values.toList()
}
