package com.shopkeeper.ui.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.ShopInfo
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Which part of shop setup is showing. */
enum class SetupStep {
    /** Looking up the account's shops, or opening the one picked. */
    Loading,

    /** The lookup failed. Never treated as "no shops", which would offer to create a duplicate shop. */
    LookupFailed,

    /** The account belongs to several shops: pick one, or create another. */
    ChooseShop,

    CreateShop
}

/** Everything the shop setup screen shows (ADR-0007 part 2). */
@Immutable
data class ShopSetupUiState(
    val step: SetupStep = SetupStep.Loading,
    val shops: ImmutableList<ShopInfo> = persistentListOf(),
    val shopName: String = "",
    val currency: String = DEFAULT_CURRENCY,
    val shopNameError: UiText? = null,
    /** Creating the shop; the create button shows progress. */
    val isCreating: Boolean = false,
    /** Why the lookup or the creation failed. */
    val error: UiText? = null
) {
    private companion object {
        const val DEFAULT_CURRENCY = "$"
    }
}

/** Every interaction on the shop setup screen (ADR-0007 part 3). Logging out goes up to the session. */
sealed interface ShopSetupAction {
    data object RetryClicked : ShopSetupAction
    data class ShopChosen(val shop: ShopInfo) : ShopSetupAction
    data object CreateInsteadClicked : ShopSetupAction
    data class ShopNameChanged(val name: String) : ShopSetupAction
    data class CurrencyChanged(val currency: String) : ShopSetupAction
    data object CreateClicked : ShopSetupAction
}

/**
 * Shop setup for a signed-in account without a shop on this device. It looks up the account's
 * shops: one opens at once, several are offered to pick from, and none leads to creating one.
 * Saving the shop is the last step; the session then opens it (ADR-0007 part 9).
 */
@HiltViewModel
class ShopSetupViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val productRepository: ProductRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val progress = MutableStateFlow(Progress())

    val state: StateFlow<ShopSetupUiState> = combine(
        progress,
        savedState.getStateFlow(KEY_SHOP_NAME, ""),
        savedState.getStateFlow(KEY_CURRENCY, ShopSetupUiState().currency)
    ) { progress, name, currency ->
        ShopSetupUiState(
            step = progress.step,
            shops = progress.shops,
            shopName = name,
            currency = currency,
            shopNameError = progress.shopNameError,
            isCreating = progress.isCreating,
            error = progress.error
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShopSetupUiState())

    init {
        lookUpShops()
    }

    fun onAction(action: ShopSetupAction) {
        when (action) {
            // Each only from the step that offers it, so a failed lookup can never lead to creating a
            // (possibly duplicate) shop, whatever the screen shows.
            ShopSetupAction.RetryClicked ->
                if (progress.value.step == SetupStep.LookupFailed) lookUpShops()

            is ShopSetupAction.ShopChosen ->
                if (progress.value.step == SetupStep.ChooseShop) openShop(action.shop)

            ShopSetupAction.CreateInsteadClicked ->
                if (progress.value.step == SetupStep.ChooseShop) {
                    progress.value = progress.value.copy(step = SetupStep.CreateShop, error = null)
                }

            is ShopSetupAction.ShopNameChanged -> {
                savedState[KEY_SHOP_NAME] = action.name
                if (progress.value.shopNameError != null) progress.value = progress.value.copy(shopNameError = null)
            }

            is ShopSetupAction.CurrencyChanged -> savedState[KEY_CURRENCY] = action.currency

            ShopSetupAction.CreateClicked -> createShop()
        }
    }

    private fun lookUpShops() {
        progress.value = Progress(step = SetupStep.Loading)
        viewModelScope.launch {
            val result = productRepository.findUserShops(userSession.getEmail(), userSession.getUid())
            val shops = result.getOrElse { err ->
                Log.e(TAG, "Shop lookup failed: ${err.message}", err)
                progress.value = Progress(
                    step = SetupStep.LookupFailed,
                    error = UiText.StringResource(
                        R.string.auth_error_shop_lookup_failed,
                        err.localizedMessage ?: err.message ?: ""
                    )
                )
                return@launch
            }
            when (shops.size) {
                0 -> progress.value = Progress(step = SetupStep.CreateShop)
                1 -> openShop(shops.single())
                else -> progress.value = Progress(step = SetupStep.ChooseShop, shops = shops.toImmutableList())
            }
        }
    }

    private fun openShop(shop: ShopInfo) {
        progress.value = progress.value.copy(step = SetupStep.Loading, error = null)
        // The session opens the shop and downloads its products.
        viewModelScope.launch { userSession.saveShopInfo(shop) }
    }

    private fun createShop() {
        val current = progress.value
        if (current.step != SetupStep.CreateShop || current.isCreating) return
        val name = savedState.get<String>(KEY_SHOP_NAME).orEmpty().trim()
        if (name.isEmpty()) {
            val required = UiText.StringResource(R.string.setup_shop_name_required_error)
            progress.value = current.copy(shopNameError = required)
            return
        }
        val currency = savedState.get<String>(KEY_CURRENCY).orEmpty().trim().ifEmpty { ShopSetupUiState().currency }
        progress.value = current.copy(isCreating = true, error = null)
        viewModelScope.launch {
            val created = productRepository.createShop(
                shopName = name,
                currency = currency,
                ownerEmail = userSession.getEmail(),
                ownerUid = userSession.getUid()
            )
            created
                .onSuccess { shop -> userSession.saveShopInfo(shop) }
                .onFailure { err ->
                    progress.value = progress.value.copy(
                        isCreating = false,
                        error = UiText.StringResource(R.string.auth_error_shop_creation_failed, err.message ?: "")
                    )
                }
        }
    }

    /** What the ViewModel works out; the form fields live in [SavedStateHandle]. */
    private data class Progress(
        val step: SetupStep = SetupStep.Loading,
        val shops: ImmutableList<ShopInfo> = persistentListOf(),
        val shopNameError: UiText? = null,
        val isCreating: Boolean = false,
        val error: UiText? = null
    )

    private companion object {
        const val TAG = "ShopSetupViewModel"
        const val KEY_SHOP_NAME = "shopName"
        const val KEY_CURRENCY = "currency"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
