package com.shopkeeper.data.repository

import com.shopkeeper.data.model.SyncStatus
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.fail

/**
 * Waits for the repository's startup connectivity check, which reads the pending count from Room
 * on its own background scope. Tests that close their database must wait for it first:
 * otherwise, on a slow machine, it runs after the close, and the failure is reported in
 * whichever coroutine test runs next.
 *
 * The test's `networkMonitor.isOnline` must start `false`: the check then ends by reporting
 * [SyncStatus.Offline]. It also waits for the startup repairs (the claim of pre-v5 rows and the
 * move of products filed under "All", with its upload), which run alongside. P3-02 replaces this
 * with an injected scope the tests can cancel and join.
 */
internal fun ProductRepository.awaitStartupCheck(): ProductRepository = apply {
    try {
        runBlocking {
            withTimeout(5_000) {
                syncStatus.first { it is SyncStatus.Offline }
                awaitStartupWork()
            }
        }
    } catch (e: TimeoutCancellationException) {
        fail(
            "The startup check never reported Offline or its repairs never ended: isOnline must start false, " +
                "or the check threw (see the uncaught exception). ${e.message}"
        )
    }
}
