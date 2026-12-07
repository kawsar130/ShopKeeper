package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.data.model.StaffMember
import com.shopkeeper.data.repository.DemoModeException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import com.shopkeeper.util.NetworkMonitor
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Every action of the Staff screen (ADR-0007 part 10), with the repository faked. */
@OptIn(ExperimentalCoroutinesApi::class)
class StaffViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private val isOwner = MutableStateFlow(true)
    private var online = true
    private var staffInCloud = listOf(StaffMember(email = "ana@shop.test", displayName = "Ana"))
    private val savedState = SavedStateHandle()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        session = mockk(relaxed = true)
        every { session.isOwnerFlow } returns isOwner
        every { session.userEmailFlow } returns MutableStateFlow("owner@shop.test")

        val network = mockk<NetworkMonitor>()
        every { network.isCurrentlyOnline() } answers { online }
        repository = mockk(relaxed = true)
        every { repository.networkMonitor } returns network
        coEvery { repository.getStaffList() } answers { Result.success(staffInCloud) }
        coEvery { repository.addStaffMember(any()) } returns Result.success(Unit)
        coEvery { repository.removeStaffMember(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** A ViewModel whose state is being watched, as the screen does. */
    private fun TestScope.viewModel(): StaffViewModel = StaffViewModel(session, repository, savedState).also { vm ->
        backgroundScope.launch { vm.state.collect {} }
    }

    private fun StaffViewModel.typeAndAdd(email: String) {
        onAction(StaffAction.EmailChanged(email))
        onAction(StaffAction.AddClicked)
    }

    private fun message(resId: Int, vararg args: Any) = UiText.StringResource(resId, *args)

    private fun errorEffect(resId: Int, vararg args: Any): StaffEffect {
        val text = message(resId, *args)
        return StaffEffect.ShowMessage(UserMessage.error(text))
    }

    private fun successEffect(resId: Int, vararg args: Any): StaffEffect {
        val text = message(resId, *args)
        return StaffEffect.ShowMessage(UserMessage.success(text))
    }

    @Test
    fun `opening the screen loads the staff list`() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(staffInCloud, vm.state.value.staff)
    }

    @Test
    fun `offline, the list is not loaded and nothing fails`() = runTest(dispatcher) {
        online = false
        val vm = viewModel()
        assertEquals(emptyList<StaffMember>(), vm.state.value.staff)
        coVerify(exactly = 0) { repository.getStaffList() }
    }

    @Test
    fun `typing stores the address and clears the error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.typeAndAdd("")
        assertEquals(message(R.string.staff_error_empty_email), vm.state.value.emailError)

        vm.onAction(StaffAction.EmailChanged("b"))
        assertEquals("b", vm.state.value.emailInput)
        assertNull(vm.state.value.emailError)
    }

    @Test
    fun `an address that cannot be added shows why and opens no dialog`() = runTest(dispatcher) {
        val vm = viewModel()
        val cases = mapOf(
            "  " to R.string.staff_error_empty_email,
            "not-an-address" to R.string.staff_error_invalid_email,
            "Owner@Shop.test" to R.string.staff_error_cannot_add_self,
            "ANA@shop.test" to R.string.staff_error_already_added
        )
        cases.forEach { (input, error) ->
            vm.typeAndAdd(input)
            assertEquals(input, message(error), vm.state.value.emailError)
            assertNull(input, vm.state.value.pendingAdd)
        }
    }

    @Test
    fun `a valid address asks for confirmation before adding`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.typeAndAdd("  Ben@Shop.test ")

        assertEquals("Ben@Shop.test", vm.state.value.pendingAdd)
        coVerify(exactly = 0) { repository.addStaffMember(any()) }
    }

    @Test
    fun `confirming adds the person, says so, clears the field and reloads the list`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.typeAndAdd("Ben@Shop.test")
        staffInCloud = staffInCloud + StaffMember(email = "ben@shop.test")

        vm.effects.test {
            vm.onAction(StaffAction.AddConfirmed)
            assertEquals(
                successEffect(R.string.staff_added_success, "ben@shop.test"),
                awaitItem()
            )
        }
        coVerify { repository.addStaffMember("ben@shop.test") }
        assertEquals("", vm.state.value.emailInput)
        assertNull(vm.state.value.pendingAdd)
        assertEquals(2, vm.state.value.staff.size)
    }

    @Test
    fun `dismissing the add dialog keeps what was typed`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.typeAndAdd("ben@shop.test")
        vm.onAction(StaffAction.AddDismissed)

        assertNull(vm.state.value.pendingAdd)
        assertEquals("ben@shop.test", vm.state.value.emailInput)
    }

    @Test
    fun `only the owner can add, and only online`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            isOwner.value = false
            vm.typeAndAdd("ben@shop.test")
            vm.onAction(StaffAction.AddConfirmed)
            assertEquals(errorEffect(R.string.staff_owner_only_error), awaitItem())

            isOwner.value = true
            online = false
            vm.typeAndAdd("ben@shop.test")
            vm.onAction(StaffAction.AddConfirmed)
            assertEquals(errorEffect(R.string.staff_add_offline_error), awaitItem())
        }
        coVerify(exactly = 0) { repository.addStaffMember(any()) }
    }

    @Test
    fun `a failed add says why, with its own message in Demo Mode`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            coEvery { repository.addStaffMember(any()) } returns Result.failure(DemoModeException())
            vm.typeAndAdd("ben@shop.test")
            vm.onAction(StaffAction.AddConfirmed)
            assertEquals(errorEffect(R.string.staff_demo_mode_error), awaitItem())

            coEvery { repository.addStaffMember(any()) } returns Result.failure(IllegalStateException("denied"))
            vm.typeAndAdd("ben@shop.test")
            vm.onAction(StaffAction.AddConfirmed)
            assertEquals(errorEffect(R.string.staff_add_failed, "denied"), awaitItem())
        }
    }

    @Test
    fun `removing asks first, then removes the person and reloads the list`() = runTest(dispatcher) {
        val vm = viewModel()
        val ana = staffInCloud.single()

        vm.onAction(StaffAction.RemoveClicked(ana))
        assertEquals(ana, vm.state.value.pendingRemoval)
        coVerify(exactly = 0) { repository.removeStaffMember(any()) }

        staffInCloud = emptyList()
        vm.effects.test {
            vm.onAction(StaffAction.RemoveConfirmed)
            assertEquals(successEffect(R.string.staff_removed_success), awaitItem())
        }
        coVerify { repository.removeStaffMember("ana@shop.test") }
        assertNull(vm.state.value.pendingRemoval)
        assertEquals(emptyList<StaffMember>(), vm.state.value.staff)
    }

    @Test
    fun `dismissing the remove dialog removes nobody`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(StaffAction.RemoveClicked(staffInCloud.single()))
        vm.onAction(StaffAction.RemoveDismissed)
        vm.onAction(StaffAction.RemoveConfirmed)

        assertNull(vm.state.value.pendingRemoval)
        coVerify(exactly = 0) { repository.removeStaffMember(any()) }
    }

    @Test
    fun `removing offline is refused`() = runTest(dispatcher) {
        val vm = viewModel()
        online = false
        vm.effects.test {
            vm.onAction(StaffAction.RemoveClicked(staffInCloud.single()))
            vm.onAction(StaffAction.RemoveConfirmed)
            assertEquals(errorEffect(R.string.staff_remove_offline_error), awaitItem())
        }
        coVerify(exactly = 0) { repository.removeStaffMember(any()) }
    }

    @Test
    fun `a message sent while nothing is watching waits for the screen`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.typeAndAdd("ben@shop.test")
        vm.onAction(StaffAction.AddConfirmed) // no collector yet, as during a rotation

        vm.effects.test {
            assertEquals(
                successEffect(R.string.staff_added_success, "ben@shop.test"),
                awaitItem()
            )
        }
    }

    @Test
    fun `the form and open dialogs survive the process being recreated`() = runTest(dispatcher) {
        viewModel().typeAndAdd("ben@shop.test")
        viewModel().onAction(StaffAction.RemoveClicked(staffInCloud.single()))

        val recreated = viewModel()
        assertEquals("ben@shop.test", recreated.state.value.emailInput)
        assertEquals("ben@shop.test", recreated.state.value.pendingAdd)
        assertEquals(staffInCloud.single(), recreated.state.value.pendingRemoval)
    }

    @Test
    fun `the remove dialog comes back after process death even offline`() = runTest(dispatcher) {
        viewModel().onAction(StaffAction.RemoveClicked(staffInCloud.single()))

        online = false // the recreated screen cannot load the list
        val recreated = viewModel()
        assertEquals(emptyList<StaffMember>(), recreated.state.value.staff)
        assertEquals(StaffMember(email = "ana@shop.test", displayName = "Ana"), recreated.state.value.pendingRemoval)

        recreated.onAction(StaffAction.RemoveDismissed)
        assertNull("Dismissed for good: nothing pops up later", viewModel().state.value.pendingRemoval)
    }

    @Test
    fun `a valid address clears the previous error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.typeAndAdd("ana@shop.test")
        assertEquals(message(R.string.staff_error_already_added), vm.state.value.emailError)

        staffInCloud = emptyList()
        vm.onAction(StaffAction.RemoveClicked(StaffMember(email = "ana@shop.test")))
        vm.onAction(StaffAction.RemoveConfirmed) // reloads the list without Ana
        vm.onAction(StaffAction.AddClicked)

        assertNull(vm.state.value.emailError)
        assertEquals("ana@shop.test", vm.state.value.pendingAdd)
    }

    @Test
    fun `only the owner can remove, and a failed removal says why`() = runTest(dispatcher) {
        val vm = viewModel()
        val ana = staffInCloud.single()
        vm.effects.test {
            isOwner.value = false
            vm.onAction(StaffAction.RemoveClicked(ana))
            vm.onAction(StaffAction.RemoveConfirmed)
            assertEquals(errorEffect(R.string.staff_owner_only_error), awaitItem())

            isOwner.value = true
            coEvery { repository.removeStaffMember(any()) } returns Result.failure(DemoModeException())
            vm.onAction(StaffAction.RemoveClicked(ana))
            vm.onAction(StaffAction.RemoveConfirmed)
            assertEquals(errorEffect(R.string.staff_demo_mode_error), awaitItem())

            coEvery { repository.removeStaffMember(any()) } returns Result.failure(IllegalStateException("denied"))
            vm.onAction(StaffAction.RemoveClicked(ana))
            vm.onAction(StaffAction.RemoveConfirmed)
            assertEquals(errorEffect(R.string.staff_remove_failed, "denied"), awaitItem())
        }
    }
}
