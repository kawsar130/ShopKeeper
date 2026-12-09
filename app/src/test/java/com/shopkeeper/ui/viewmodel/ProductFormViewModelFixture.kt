package com.shopkeeper.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.testing.invoke
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.ui.navigation.Destination
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// The shop the tests share: three products in Room.

internal val rice = Product(
    id = "1",
    code = "101",
    name = "Miniket Rice 5kg",
    category = "Groceries",
    purchasePriceMinor = 36_000L,
    salesPriceMinor = 42_050L,
    quantity = 2,
    unit = "kg",
    lowStockThreshold = 5
)

/** [rice] as the form shows it: prices as the user would type them. */
internal val riceDraft = ProductDraft(
    name = "Miniket Rice 5kg",
    code = "101",
    category = "Groceries",
    buyingPriceText = "360",
    sellingPriceText = "420.50",
    quantityText = "2",
    unit = "kg",
    isLowStockAlertOn = true,
    lowStockThreshold = 5
)

/** No Buying Price, no low-stock alert, and oversold (sales merged from several phones). */
internal val oil = Product(
    id = "2",
    code = "102",
    name = "Soybean Oil 1L",
    category = "Groceries",
    salesPriceMinor = 19_500L,
    quantity = -3,
    unit = "L"
)
internal val bulb = Product(id = "3", code = "#1007", name = "LED Bulb 15W", category = "Electronics", quantity = 4)

/** The product a complete new-product form saves: the next code after #1007 is #1008. */
internal val sugar = Product(
    code = "#1008",
    name = "Sugar 1kg",
    category = "Baking",
    purchasePriceMinor = 9_000L,
    salesPriceMinor = 11_000L,
    quantity = 10,
    unit = "kg",
    lowStockThreshold = 2
)

/**
 * What the product form's ViewModel tests share: the shop in Room, mocked repositories, and
 * ViewModels whose state is watched as the screen does. Robolectric because `toRoute` reads the
 * product id through an Android `Bundle`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
abstract class ProductFormViewModelFixture {

    protected val dispatcher = UnconfinedTestDispatcher()
    protected val rows = MutableStateFlow(listOf(rice, oil, bulb))
    protected val custom = MutableStateFlow(setOf("Snacks"))
    protected lateinit var repository: ProductRepository
    protected lateinit var session: UserSessionRepository
    protected val created = mutableListOf<ProductFormViewModel>()
    protected val comingSoon = ProductFormEffect.ShowMessage(
        UserMessage(UiText.StringResource(R.string.barcode_scanner_coming_soon), UserMessage.Kind.Info)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk(relaxed = true)
        every { repository.allProducts } returns rows
        coEvery { repository.addProduct(any()) } answers { Result.success(firstArg()) }
        coEvery { repository.updateProduct(any()) } answers { Result.success(firstArg()) }
        session = mockk(relaxed = true)
        every { session.currencySymbolFlow } returns MutableStateFlow("৳")
        every { session.customCategoriesFlow } returns custom
    }

    @After
    fun tearDown() {
        // Their flows outlive the test otherwise, and fail a later one when the main dispatcher is reset.
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    /** The form's arguments when adding, as navigation passes them. */
    protected fun addHandle() = SavedStateHandle(route = Destination.ProductForm())

    /** The form's arguments when editing product [id]. */
    protected fun editHandle(id: String) = SavedStateHandle(route = Destination.ProductForm(productId = id))

    /** What process death keeps: a new handle with the saved values only. */
    protected fun SavedStateHandle.afterProcessDeath() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    /** Room answers only when the returned deferred completes. */
    protected fun roomAnswersLater(): CompletableDeferred<Unit> {
        val answer = CompletableDeferred<Unit>()
        every { repository.allProducts } returns flow {
            answer.await()
            emitAll(rows)
        }
        return answer
    }

    /** A ViewModel whose state is being watched, as the screen does. */
    protected fun TestScope.viewModel(handle: SavedStateHandle = addHandle()): ProductFormViewModel {
        val vm = ProductFormViewModel(repository, session, handle, dispatcher)
        created += vm
        backgroundScope.launch { vm.state.collect {} }
        return vm
    }

    protected fun ProductFormViewModel.fill(
        name: String = "Sugar 1kg",
        buying: String = "90",
        selling: String = "110"
    ) {
        onAction(ProductFormAction.NameChanged(name))
        onAction(ProductFormAction.BuyingPriceChanged(buying))
        onAction(ProductFormAction.SellingPriceChanged(selling))
    }

    protected fun text(id: Int, vararg args: Any) = UiText.StringResource(id, *args)
}
