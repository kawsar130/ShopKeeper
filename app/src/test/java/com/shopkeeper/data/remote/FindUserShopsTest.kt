package com.shopkeeper.data.remote

import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Shop setup offers to create a shop only when the lookup succeeds with no shops. Offline,
 * Firestore's default `get()` answers from the local cache, which is empty on a new phone, so
 * the lookup must ask the server and fail when it can't reach it. Otherwise an owner signing in
 * offline would be offered to create a second shop.
 */
class FindUserShopsTest {

    private val firestore = mockk<FirebaseFirestore>()
    private val shops = mockk<CollectionReference>()
    private val ownerQuery = mockk<Query>()
    private val staffQuery = mockk<Query>()

    @Before
    fun setUp() {
        every { firestore.collection("shops") } returns shops
        every { shops.whereEqualTo("ownerUid", UID) } returns ownerQuery
        every { shops.whereArrayContains("collaborators", EMAIL) } returns staffQuery
        // What the default source answers offline: an empty result from the cache, as a success.
        every { ownerQuery.get() } returns Tasks.forResult(snapshot())
        every { staffQuery.get() } returns Tasks.forResult(snapshot())
    }

    @Test
    fun `offline the lookup fails instead of finding no shops`() = runBlocking {
        // Firestore reports this as FirebaseFirestoreException(UNAVAILABLE), whose Code enum needs
        // Android classes; any exception from the server task takes the same path.
        val offline = IllegalStateException("Failed to get documents from server")
        every { ownerQuery.get(Source.SERVER) } returns Tasks.forException(offline)
        every { staffQuery.get(Source.SERVER) } returns Tasks.forException(offline)

        val result = FirestoreService(firestore).findUserShops(EMAIL, UID)

        assertTrue("an unreachable server must not read as 'no shops'", result.isFailure)
        assertEquals(offline.message, result.exceptionOrNull()?.message)
        verify(exactly = 0) { ownerQuery.get() }
        verify(exactly = 0) { staffQuery.get() }
    }

    @Test
    fun `a failed staff query fails the lookup instead of returning only owned shops`() = runBlocking {
        val owned = shopDoc("OWNED", "My Store", ownerEmail = EMAIL)
        every { ownerQuery.get(Source.SERVER) } returns Tasks.forResult(snapshot(owned))
        every { staffQuery.get(Source.SERVER) } returns Tasks.forException(IllegalStateException("Server unreachable"))

        val result = FirestoreService(firestore).findUserShops(EMAIL, UID)

        assertTrue("half a list would hide the shops this user works in", result.isFailure)
    }

    @Test
    fun `online the lookup returns owned and shared shops from the server`() = runBlocking {
        val owned = shopDoc("OWNED", "My Store", ownerEmail = EMAIL)
        val shared = shopDoc("SHARED", "Corner Shop", ownerEmail = "boss@example.com")
        every { ownerQuery.get(Source.SERVER) } returns Tasks.forResult(snapshot(owned))
        every { staffQuery.get(Source.SERVER) } returns Tasks.forResult(snapshot(owned, shared))

        val result = FirestoreService(firestore).findUserShops(" Staff@Example.com ", UID)

        val found = result.getOrThrow()
        assertEquals(listOf("OWNED", "SHARED"), found.map { it.shopId })
        assertEquals(listOf(true, false), found.map { it.isOwner })
    }

    @Test
    fun `online with no shops the lookup succeeds empty`() = runBlocking {
        every { ownerQuery.get(Source.SERVER) } returns Tasks.forResult(snapshot())
        every { staffQuery.get(Source.SERVER) } returns Tasks.forResult(snapshot())

        val result = FirestoreService(firestore).findUserShops(EMAIL, UID)

        assertEquals(emptyList<Any>(), result.getOrThrow())
    }

    private fun snapshot(vararg docs: DocumentSnapshot): QuerySnapshot = mockk {
        every { documents } returns docs.toList()
    }

    private fun shopDoc(id: String, name: String, ownerEmail: String): DocumentSnapshot {
        val doc = mockk<DocumentSnapshot>()
        every { doc.id } returns id
        every { doc.getString("name") } returns name
        every { doc.getString("currency") } returns "$"
        every { doc.getString("ownerEmail") } returns ownerEmail
        every { doc.getString("ownerUid") } returns UID
        every { doc.get("collaborators") } returns listOf(EMAIL)
        return doc
    }

    private companion object {
        const val UID = "uid-1"
        const val EMAIL = "staff@example.com"
    }
}
