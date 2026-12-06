package com.shopkeeper.ui.viewmodel

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The handshake account deletion uses to ask the screen for the Google account picker. */
class PendingRequestTest {

    @Test
    fun `a request waits for the answer and then clears itself`() = runTest(UnconfinedTestDispatcher()) {
        val request = PendingRequest<String>()

        val result = async(start = CoroutineStart.UNDISPATCHED) { request.request() }
        assertTrue(request.isRequested.value)
        assertFalse(result.isCompleted)

        request.answer("picked")

        assertEquals("picked", result.await())
        assertFalse(request.isRequested.value)
    }

    @Test
    fun `an answer with nothing waiting is ignored and not kept for later`() = runTest(UnconfinedTestDispatcher()) {
        val request = PendingRequest<String>()

        request.answer("stale")
        assertFalse(request.isRequested.value)

        val result = async(start = CoroutineStart.UNDISPATCHED) { request.request() }
        assertFalse("A stale answer must not complete a new request", result.isCompleted)
        request.answer("fresh")
        assertEquals("fresh", result.await())
    }

    @Test
    fun `cancelling the waiting work clears the request`() = runTest(UnconfinedTestDispatcher()) {
        val request = PendingRequest<String>()

        val waiting = async(start = CoroutineStart.UNDISPATCHED) { request.request() }
        waiting.cancel()

        assertFalse(request.isRequested.value)
    }

    @Test
    fun `a newer request replaces an open one`() = runTest(UnconfinedTestDispatcher()) {
        val request = PendingRequest<String>()

        val first = async(start = CoroutineStart.UNDISPATCHED) { request.request() }
        val second = async(start = CoroutineStart.UNDISPATCHED) { request.request() }

        assertTrue("The older caller is cancelled, not left waiting", first.isCancelled)
        assertTrue("The newer request is still open", request.isRequested.value)

        request.answer("picked")

        assertEquals("picked", second.await())
        assertFalse(request.isRequested.value)
    }
}
