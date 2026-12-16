package com.shopkeeper.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.shopkeeper.R
import com.shopkeeper.data.export.InventoryExport
import com.shopkeeper.data.export.InventoryExporter
import com.shopkeeper.data.repository.NotShopOwnerException
import com.shopkeeper.data.repository.NothingToExportException
import com.shopkeeper.data.repository.OfflineException
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.util.AppLanguage
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import com.shopkeeper.util.NetworkMonitor
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Every action of the Settings screen except account deletion, which `AccountDeletionTest` covers
 * (ADR-0007 part 10).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var session: UserSessionRepository
    private lateinit var repository: ProductRepository
    private lateinit var exporter: InventoryExporter
    private var online = true
    private val savedState = SavedStateHandle()
    private val created = mutableListOf<SettingsViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        session = mockk(relaxed = true)
        every { session.shopNameFlow } returns MutableStateFlow("Corner Shop")
        every { session.currencySymbolFlow } returns MutableStateFlow("৳")
        every { session.userEmailFlow } returns MutableStateFlow("owner@shop.test")
        every { session.isOwnerFlow } returns MutableStateFlow(true)
        every { session.lastSyncTimeFlow } returns MutableStateFlow(1_765_000_000_000L)
        coEvery { session.getShopId() } returns "SHOP_A"
        every { session.shopIdFlow } returns MutableStateFlow("SHOP_A")

        val network = mockk<NetworkMonitor>()
        every { network.isCurrentlyOnline() } answers { online }
        repository = mockk(relaxed = true)
        every { repository.networkMonitor } returns network
        every { repository.pendingCount } returns MutableStateFlow(3)
        coEvery { repository.syncFromRemote() } returns Result.success(0)
        exporter = mockk()
    }

    @After
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    /** A ViewModel whose state is being watched, as the screen does. */
    private fun TestScope.viewModel(state: SavedStateHandle = savedState): SettingsViewModel {
        val vm = SettingsViewModel(session, repository, mockk(relaxed = true), mockk(relaxed = true), exporter, state)
        created += vm
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    private fun message(kind: UserMessage.Kind, resId: Int, vararg args: Any): SettingsEffect {
        val text = UiText.StringResource(resId, *args)
        return SettingsEffect.ShowMessage(UserMessage(text, kind))
    }

    @Test
    fun `the state shows the shop, the account and the unsynced changes`() = runTest(dispatcher) {
        val state = viewModel().state.value

        assertEquals("Corner Shop", state.shopName)
        assertEquals("৳", state.currencySymbol)
        assertEquals("owner@shop.test", state.email)
        assertTrue(state.isOwner)
        assertEquals(1_765_000_000_000L, state.lastSyncTime)
        assertEquals(3, state.pendingCount)
        assertNull(state.dialog)
        assertFalse(state.isDemoShop)
    }

    @Test
    fun `syncing now uploads, downloads, records the time and says so`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SettingsAction.SyncClicked)
            assertEquals(message(UserMessage.Kind.Success, R.string.settings_sync_success), awaitItem())
        }
        coVerify { repository.pushPendingChanges("SHOP_A") }
        coVerify { session.updateLastSyncTime(any()) }
        assertTrue(vm.state.value.showSyncSuccess)
        assertFalse(vm.state.value.isSyncing)
    }

    @Test
    fun `a demo shop offers no sync, and a stray Sync tap does nothing`() = runTest(dispatcher) {
        every { session.shopIdFlow } returns MutableStateFlow("DEMO_SHOP_LOCAL")
        coEvery { session.getShopId() } returns "DEMO_SHOP_LOCAL"
        val vm = viewModel()
        assertTrue(vm.state.value.isDemoShop)

        vm.effects.test {
            vm.onAction(SettingsAction.SyncClicked)
            expectNoEvents()
        }
        coVerify(exactly = 0) { repository.pushPendingChanges(any()) }
        coVerify(exactly = 0) { repository.syncFromRemote() }
        coVerify(exactly = 0) { session.updateLastSyncTime(any()) }
        assertFalse(vm.state.value.showSyncSuccess)
        assertFalse(vm.state.value.isSyncing)

        // Offline it still says nothing: no "you are offline" for a shop that never syncs.
        online = false
        vm.effects.test {
            vm.onAction(SettingsAction.SyncClicked)
            expectNoEvents()
        }
    }

    @Test
    fun `a second tap on Sync while syncing is ignored`() = runTest(dispatcher) {
        val download = CompletableDeferred<Result<Int>>()
        coEvery { repository.syncFromRemote() } coAnswers { download.await() }
        val vm = viewModel()

        vm.onAction(SettingsAction.SyncClicked)
        vm.onAction(SettingsAction.SyncClicked)
        assertTrue(vm.state.value.isSyncing)
        download.complete(Result.success(0))

        coVerify(exactly = 1) { repository.syncFromRemote() }
        assertFalse(vm.state.value.isSyncing)
    }

    @Test
    fun `syncing offline or failing says why`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            online = false
            vm.onAction(SettingsAction.SyncClicked)
            assertEquals(message(UserMessage.Kind.Error, R.string.settings_sync_offline_error), awaitItem())

            online = true
            coEvery { repository.syncFromRemote() } returns Result.failure(IllegalStateException("timeout"))
            vm.onAction(SettingsAction.SyncClicked)
            assertEquals(message(UserMessage.Kind.Error, R.string.settings_sync_failed, "timeout"), awaitItem())
        }
        assertFalse(vm.state.value.showSyncSuccess)
    }

    @Test
    fun `exporting says so and opens the share sheet`() = runTest(dispatcher) {
        val uri = mockk<Uri>()
        coEvery { exporter.export() } returns Result.success(InventoryExport(uri, exportedAt = 42L))
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SettingsAction.ExportClicked)
            assertEquals(message(UserMessage.Kind.Success, R.string.settings_export_success), awaitItem())
            assertEquals(SettingsEffect.ShareExport(uri, "Corner Shop", exportedAt = 42L), awaitItem())
        }
    }

    @Test
    fun `exporting an empty shop is information, any other failure an error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            coEvery { exporter.export() } returns Result.failure(NothingToExportException())
            vm.onAction(SettingsAction.ExportClicked)
            assertEquals(message(UserMessage.Kind.Info, R.string.settings_export_empty), awaitItem())

            coEvery { exporter.export() } returns Result.failure(IllegalStateException("disk full"))
            vm.onAction(SettingsAction.ExportClicked)
            assertEquals(message(UserMessage.Kind.Error, R.string.settings_export_error, "disk full"), awaitItem())
        }
    }

    @Test
    fun `changing the currency reports success, owner-only, offline and other failures`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            coEvery { repository.updateShopCurrency("€") } returns Result.success(Unit)
            vm.onAction(SettingsAction.CurrencyChosen("€"))
            assertEquals(message(UserMessage.Kind.Success, R.string.settings_currency_updated, "€"), awaitItem())

            coEvery { repository.updateShopCurrency(any()) } returns Result.failure(NotShopOwnerException())
            vm.onAction(SettingsAction.CurrencyChosen("€"))
            assertEquals(message(UserMessage.Kind.Error, R.string.settings_currency_owner_only), awaitItem())

            coEvery { repository.updateShopCurrency(any()) } returns Result.failure(OfflineException())
            vm.onAction(SettingsAction.CurrencyChosen("€"))
            assertEquals(message(UserMessage.Kind.Error, R.string.settings_currency_offline), awaitItem())

            coEvery { repository.updateShopCurrency(any()) } returns Result.failure(IllegalStateException("denied"))
            vm.onAction(SettingsAction.CurrencyChosen("€"))
            assertEquals(message(UserMessage.Kind.Error, R.string.settings_currency_failed, "denied"), awaitItem())
        }
    }

    @Test
    fun `the Staff row opens the Staff screen`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(SettingsAction.StaffClicked)
            assertEquals(SettingsEffect.OpenStaff, awaitItem())
        }
    }

    @Test
    fun `logging out asks first, then hands it to the session`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SettingsAction.LogoutClicked)
        assertEquals(SettingsDialog.Logout, vm.state.value.dialog)

        vm.effects.test {
            vm.onAction(SettingsAction.LogoutConfirmed)
            assertEquals(SettingsEffect.LogOut, awaitItem())
        }
        assertNull(vm.state.value.dialog)
    }

    @Test
    fun `choosing a language closes the picker and applies it`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SettingsAction.LanguageClicked)
        assertEquals(SettingsDialog.Language, vm.state.value.dialog)

        vm.effects.test {
            vm.onAction(SettingsAction.LanguageChosen(AppLanguage.BENGALI))
            assertEquals(SettingsEffect.ApplyLanguage(AppLanguage.BENGALI), awaitItem())
        }
        assertNull(vm.state.value.dialog)
    }

    @Test
    fun `dismissing closes the dialog and does nothing else`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(SettingsAction.DeleteAccountClicked)
        vm.onAction(SettingsAction.DialogDismissed)

        assertNull(vm.state.value.dialog)
        coVerify(exactly = 0) { repository.clearLocalData() }
    }

    @Test
    fun `an open dialog survives the process being recreated`() = runTest(dispatcher) {
        viewModel().onAction(SettingsAction.LogoutClicked)

        val restored = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) })
        assertEquals(SettingsDialog.Logout, viewModel(restored).state.value.dialog)
    }

    @Test
    fun `a saved dialog the app no longer has opens nothing`() = runTest(dispatcher) {
        val restored = SavedStateHandle(mapOf("settings_dialog" to "Removed"))

        assertNull(viewModel(restored).state.value.dialog)
    }
}
