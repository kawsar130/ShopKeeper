package com.shopkeeper.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.data.auth.FirebaseSignIn
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Where the user is in the app, read from what is saved on the device (ADR-0007 part 6): a saved
 * shop opens the shop, a signed-in user without a shop gets shop setup, and anyone else sign-in.
 * Screens never set this; they save the user or the shop, and the session follows.
 */
sealed interface SessionState {
    /** Not read from the device yet; the splash stays up. */
    data object Checking : SessionState

    data object SignedOut : SessionState

    /** Logging out: sign-in shows at once, as busy, while pending changes upload. */
    data object SigningOut : SessionState

    /** Signed in, but no shop chosen yet. */
    data object NeedsShop : SessionState

    data class InShop(val shopId: String) : SessionState
}

/**
 * The app's one shared ViewModel (ADR-0007 part 6), created by the activity. It owns the session
 * state that chooses the graph, keeps the splash up until that state is known, logs out, and does
 * the work a newly opened shop needs.
 */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val productRepository: ProductRepository,
    private val firebaseSignIn: FirebaseSignIn
) : ViewModel() {

    private val signingOut = MutableStateFlow(false)

    /** The open shop's first screen shows its content; see [isStartupDone]. */
    private val shopScreenShown = MutableStateFlow(false)

    val state: StateFlow<SessionState> = flow {
        reconcileWithFirebase()
        emitAll(
            // One snapshot of both, so Demo Mode's single write never shows a user without a shop.
            combine(userSession.savedSignInFlow, signingOut) { saved, isSigningOut ->
                when {
                    // Checked first, so logging out ends here as soon as the session is cleared.
                    saved.shopId.isEmpty() && saved.uid.isEmpty() -> SessionState.SignedOut

                    isSigningOut -> SessionState.SigningOut

                    saved.shopId.isNotEmpty() -> SessionState.InShop(saved.shopId)

                    else -> SessionState.NeedsShop
                }
            }
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.Checking)

    /**
     * False until the first real screen can show: sign-in or setup, or an open shop whose first
     * screen has its content ([onShopScreenShown]). The splash stays up until then. It only turns
     * true once, so later sign-ins never hide the app again.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val isStartupDone: StateFlow<Boolean> = state
        .flatMapLatest { session ->
            when (session) {
                SessionState.Checking -> flowOf(false)
                is SessionState.InShop -> shopScreenShown
                else -> flowOf(true)
            }
        }
        // Ends at the first true, so it stops reading the product list once startup is done.
        .transformWhile { ready ->
            emit(ready)
            !ready
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * The shop's first screen has its content: the product list has its products (its own read, not
     * just Room's first answer, so the splash never gives way to a loading frame), or another shop
     * screen was restored on top.
     */
    fun onShopScreenShown() {
        shopScreenShown.value = true
    }

    /** The sync status the app's navigation shell shows. */
    val syncStatus: StateFlow<SyncStatus> = productRepository.syncStatus

    init {
        openShopsAsTheyAreChosen()
    }

    /**
     * Brings the saved sign-in in line with Firebase before the session is read, as the old startup
     * check did. A shop already saved always opens, offline too.
     * - Firebase can hold a user whose sign-in was never saved here (an older version, or a sign-in
     *   interrupted between the two): saving them sends them to shop setup, as signing in does.
     * - A user saved without a shop whom Firebase no longer knows would only fail the shop lookup;
     *   they sign in again instead.
     */
    private suspend fun reconcileWithFirebase() {
        if (userSession.getShopId().isNotEmpty()) return
        val user = firebaseSignIn.currentUser()
        val savedUid = userSession.getUid()
        when {
            user != null && savedUid.isEmpty() ->
                userSession.saveUser(user.email, user.displayName ?: user.email.substringBefore("@"), user.uid)

            user == null && savedUid.isNotEmpty() -> userSession.clearSession()
        }
    }

    /**
     * Starts listening to the shop the session opens. A shop opened at startup was already on this
     * device, so listening is enough; a shop just chosen, created or opened in Demo Mode also gets its
     * first download (or its demo products), here and not in the setup screen, whose ViewModel ends as
     * soon as the shop opens. Leaving the shop (logging out) cancels that work, so it never writes
     * or listens for a shop that is no longer open.
     */
    private fun openShopsAsTheyAreChosen() {
        var previous: SessionState? = null
        viewModelScope.launch {
            state.collectLatest { current ->
                val before = previous
                previous = current
                if (current !is SessionState.InShop) return@collectLatest
                // Steps in between can be conflated away, so compare shops, not states.
                if (before is SessionState.InShop && before.shopId == current.shopId) return@collectLatest
                // The first state seen can already be the saved shop: that is startup too.
                if (before == null || before is SessionState.Checking) {
                    productRepository.startRealtimeSync(current.shopId)
                } else {
                    // Each does nothing for the other kind of shop: demo shops never sync.
                    productRepository.seedDemoProductsIfEmpty()
                    productRepository.syncFromRemote()
                    // Listen even when that download failed, as opening a shop always did.
                    productRepository.startRealtimeSync(current.shopId)
                }
            }
        }
    }

    /** The shell's sync button: upload what is pending and download the shop's products. */
    fun refreshSync() {
        viewModelScope.launch { productRepository.syncFromRemote() }
    }

    /**
     * Signs out without losing data. Unsynced changes are uploaded first while the user is still
     * signed in; any that cannot be uploaded stay on the device for their shop and upload the next
     * time anyone signs in to it.
     */
    fun logout() {
        // A second tap while the first logout is still uploading changes does nothing.
        if (signingOut.value) return
        signingOut.value = true
        viewModelScope.launch {
            runCatching { productRepository.prepareForLogout() }
                .onSuccess { kept -> if (kept > 0) Log.i(TAG, "Logout kept $kept unsynced change(s) on this device") }
                .onFailure { Log.e(TAG, "Logout: could not prepare local data: ${it.message}", it) }
            runCatching { firebaseSignIn.signOut() }
                .onFailure { Log.w(TAG, "Logout: signOut failed: ${it.message}") }
            runCatching { userSession.clearSession() }
                // Only once the state shows the cleared session, so it never shows the old shop again.
                // Bounded, so a write racing the clear can never leave sign-in busy for good.
                .onSuccess { withTimeoutOrNull(CLEAR_WAIT_MS) { state.first { it is SessionState.SignedOut } } }
                // Otherwise the shop shows again, rather than sign-in staying busy for good.
                .onFailure { Log.e(TAG, "Logout: could not clear the session: ${it.message}", it) }
            signingOut.value = false
        }
    }

    private companion object {
        const val TAG = "SessionViewModel"
        const val CLEAR_WAIT_MS = 2_000L
    }
}
