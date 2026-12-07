package com.shopkeeper.ui.viewmodel

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.data.repository.DemoModeException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the Staff screen shows (ADR-0007 part 2). */
@Immutable
data class StaffUiState(
    /** Only the owner adds and removes staff; staff see a notice instead of the form. */
    val isOwner: Boolean = true,
    val staff: ImmutableList<StaffMember> = persistentListOf(),
    val emailInput: String = "",
    val emailError: UiText? = null,
    /** Set while the "add this person?" dialog is open. */
    val pendingAdd: String? = null,
    /** Set while the "remove this person?" dialog is open. */
    val pendingRemoval: StaffMember? = null
)

/** Every interaction on the Staff screen (ADR-0007 part 3). */
sealed interface StaffAction {
    data class EmailChanged(val email: String) : StaffAction
    data object AddClicked : StaffAction
    data object AddConfirmed : StaffAction
    data object AddDismissed : StaffAction
    data class RemoveClicked(val member: StaffMember) : StaffAction
    data object RemoveConfirmed : StaffAction
    data object RemoveDismissed : StaffAction
}

/** One-time things the Staff screen does (ADR-0007 part 4). */
sealed interface StaffEffect {
    data class ShowMessage(val message: UserMessage) : StaffEffect
}

/** Why an e-mail address cannot be added as staff. */
enum class StaffEmailProblem(@StringRes val message: Int) {
    Empty(R.string.staff_error_empty_email),
    Invalid(R.string.staff_error_invalid_email),
    Self(R.string.staff_error_cannot_add_self),
    AlreadyAdded(R.string.staff_error_already_added)
}

/** The checks before an e-mail address is offered for adding, in the order they are reported. */
object StaffEmailValidator {
    fun validate(input: String, ownEmail: String, staff: List<StaffMember>): StaffEmailProblem? {
        val email = input.trim()
        return when {
            email.isEmpty() -> StaffEmailProblem.Empty
            !email.contains("@") || !email.contains(".") -> StaffEmailProblem.Invalid
            email.equals(ownEmail.trim(), ignoreCase = true) -> StaffEmailProblem.Self
            staff.any { it.email.equals(email, ignoreCase = true) } -> StaffEmailProblem.AlreadyAdded
            else -> null
        }
    }
}

/**
 * The Staff screen: the shop's staff list, and for the owner adding and removing staff. Adding and
 * removing need a connection, because the list lives only in the cloud.
 */
@HiltViewModel
class StaffViewModel @Inject constructor(
    private val userSession: UserSessionRepository,
    private val repository: ProductRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val staff = MutableStateFlow<ImmutableList<StaffMember>>(persistentListOf())
    private val emailError = MutableStateFlow<UiText?>(null)

    /** Kept current, so checking the typed address needs no wait and sees what was just typed. */
    private val ownEmail = userSession.userEmailFlow.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val effectChannel = Channel<StaffEffect>(Channel.BUFFERED)
    val effects: Flow<StaffEffect> = effectChannel.receiveAsFlow()

    // The person to remove is saved whole (address and name), so the dialog comes back after process
    // death even before, or without, the list being loaded again.
    private val pendingRemoval = combine(
        savedState.getStateFlow<String?>(KEY_REMOVE_EMAIL, null),
        savedState.getStateFlow(KEY_REMOVE_NAME, "")
    ) { email, name -> email?.let { StaffMember(email = it, displayName = name) } }

    private val form = combine(
        savedState.getStateFlow(KEY_EMAIL, ""),
        emailError,
        savedState.getStateFlow<String?>(KEY_PENDING_ADD, null),
        pendingRemoval
    ) { input, error, pendingAdd, removal -> Form(input, error, pendingAdd, removal) }

    val state: StateFlow<StaffUiState> = combine(
        userSession.isOwnerFlow,
        staff,
        form
    ) { isOwner, members, form ->
        StaffUiState(
            isOwner = isOwner,
            staff = members,
            emailInput = form.input,
            emailError = form.error,
            pendingAdd = form.pendingAdd,
            pendingRemoval = form.pendingRemoval
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StaffUiState())

    init {
        loadStaff()
    }

    fun onAction(action: StaffAction) {
        when (action) {
            is StaffAction.EmailChanged -> {
                savedState[KEY_EMAIL] = action.email
                emailError.value = null
            }

            StaffAction.AddClicked -> checkEmail()

            StaffAction.AddConfirmed -> {
                val email = savedState.get<String>(KEY_PENDING_ADD) ?: return
                savedState[KEY_PENDING_ADD] = null
                savedState[KEY_EMAIL] = ""
                viewModelScope.launch { addStaff(email) }
            }

            StaffAction.AddDismissed -> savedState[KEY_PENDING_ADD] = null

            is StaffAction.RemoveClicked -> {
                savedState[KEY_REMOVE_NAME] = action.member.displayName
                savedState[KEY_REMOVE_EMAIL] = action.member.email
            }

            StaffAction.RemoveConfirmed -> {
                val email = savedState.get<String>(KEY_REMOVE_EMAIL) ?: return
                clearRemoval()
                viewModelScope.launch { removeStaff(email) }
            }

            StaffAction.RemoveDismissed -> clearRemoval()
        }
    }

    private fun clearRemoval() {
        savedState[KEY_REMOVE_EMAIL] = null
        savedState[KEY_REMOVE_NAME] = ""
    }

    private fun checkEmail() {
        val input = savedState.get<String>(KEY_EMAIL).orEmpty()
        val problem = StaffEmailValidator.validate(input, ownEmail.value, staff.value)
        emailError.value = problem?.let { UiText.StringResource(it.message) }
        if (problem == null) savedState[KEY_PENDING_ADD] = input.trim()
    }

    private fun loadStaff() {
        if (!repository.networkMonitor.isCurrentlyOnline()) return
        viewModelScope.launch {
            repository.getStaffList().onSuccess { staff.value = it.toImmutableList() }
        }
    }

    private suspend fun addStaff(email: String) {
        val trimmed = email.trim().lowercase()
        val refusal = when {
            !userSession.isOwnerFlow.first() -> R.string.staff_owner_only_error
            !repository.networkMonitor.isCurrentlyOnline() -> R.string.staff_add_offline_error
            else -> null
        }
        if (refusal != null) {
            showError(UiText.StringResource(refusal))
            return
        }
        repository.addStaffMember(trimmed)
            .onSuccess {
                show(UserMessage.success(UiText.StringResource(R.string.staff_added_success, trimmed)))
                loadStaff()
            }
            .onFailure { showError(failureText(it, R.string.staff_add_failed)) }
    }

    private suspend fun removeStaff(email: String) {
        val refusal = when {
            !userSession.isOwnerFlow.first() -> R.string.staff_owner_only_error
            !repository.networkMonitor.isCurrentlyOnline() -> R.string.staff_remove_offline_error
            else -> null
        }
        if (refusal != null) {
            showError(UiText.StringResource(refusal))
            return
        }
        repository.removeStaffMember(email.trim().lowercase())
            .onSuccess {
                show(UserMessage.success(UiText.StringResource(R.string.staff_removed_success)))
                loadStaff()
            }
            .onFailure { showError(failureText(it, R.string.staff_remove_failed)) }
    }

    private fun failureText(error: Throwable, failedMessage: Int): UiText = if (error is DemoModeException) {
        UiText.StringResource(R.string.staff_demo_mode_error)
    } else {
        UiText.StringResource(failedMessage, error.message ?: "")
    }

    private suspend fun showError(text: UiText) = show(UserMessage.error(text))

    private suspend fun show(message: UserMessage) = effectChannel.send(StaffEffect.ShowMessage(message))

    private data class Form(
        val input: String,
        val error: UiText?,
        val pendingAdd: String?,
        val pendingRemoval: StaffMember?
    )

    private companion object {
        const val KEY_EMAIL = "staff_email"
        const val KEY_PENDING_ADD = "staff_pending_add"
        const val KEY_REMOVE_EMAIL = "staff_remove_email"
        const val KEY_REMOVE_NAME = "staff_remove_name"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
