package com.shopkeeper.data.repository

import com.shopkeeper.data.model.SyncStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Waits for the repository's first connectivity check, which reads the pending count from Room
 * on its own background scope. Tests that close their database must wait for it first:
 * otherwise, on a slow machine, it runs after the close, and the failure is reported in
 * whichever coroutine test runs next. The tests' network starts offline, so the check ends by
 * reporting [SyncStatus.Offline].
 */
internal fun ProductRepository.awaitStartupCheck(): ProductRepository = apply {
    runBlocking { withTimeout(5_000) { syncStatus.first { it is SyncStatus.Offline } } }
}
