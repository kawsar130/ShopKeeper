package com.shopkeeper.ui.viewmodel

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.repository.ProductRepository
import com.shopkeeper.data.repository.UserSessionRepository
import com.shopkeeper.di.Dispatcher
import com.shopkeeper.di.ShopDispatchers
import com.shopkeeper.ui.util.UiText
import com.shopkeeper.ui.util.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One category on the Categories screen, with its products and totals. */
@Immutable
data class CategoryGroup(
    val name: String,
    val products: ImmutableList<Product>,
    val buyingTotalMinor: Long,
    val sellingTotalMinor: Long
) {
    /** "General" collects uncategorized products and can be neither renamed nor deleted. */
    val isGeneral: Boolean get() = CatalogRules.isGeneral(name)
}

/** Builds the Categories screen's groups, as a plain function so tests and screenshots use the real code. */
object CategoryGroups {
    /**
     * Every category ("General" first, then the rest sorted, ignoring case) with its products and
     * totals. A product's category is matched ignoring case and spaces; a blank one counts as General.
     */
    fun build(products: List<Product>, customCategories: Collection<String>): ImmutableList<CategoryGroup> {
        val names = CatalogRules.managedCategories(customCategories, products)
        val byCategory = products.groupBy { it.category.trim().ifBlank { GENERAL }.lowercase() }
        return names.map { name ->
            val items = byCategory[name.lowercase()].orEmpty()
            CategoryGroup(
                name = name,
                products = items.toImmutableList(),
                buyingTotalMinor = items.sumOf { it.totalPurchaseValueMinor },
                sellingTotalMinor = items.sumOf { it.totalSalesValueMinor }
            )
        }.toImmutableList()
    }
}

/** The dialog open on the Categories screen, if any. */
@Immutable
sealed interface CategoryDialog {
    data class Add(val input: String, val error: UiText?) : CategoryDialog

    /** [mergesInto] is set when the new name is another existing category, so saving merges the two. */
    data class Rename(
        val oldName: String,
        val input: String,
        val error: UiText?,
        val mergesInto: Boolean
    ) : CategoryDialog

    /** [targets] are where the products of [name] can move; [target] is the chosen one. */
    data class Delete(
        val name: String,
        val productCount: Int,
        val targets: ImmutableList<String>,
        val target: String
    ) : CategoryDialog
}

/** Everything the Categories screen shows (ADR-0007 part 2). */
@Immutable
data class CategoriesUiState(
    /** False until Room answers: the screen draws nothing rather than an empty list, and no dialog opens. */
    val isLoaded: Boolean = false,
    val groups: ImmutableList<CategoryGroup> = persistentListOf(),
    val productCount: Int = 0,
    val currencySymbol: String = "$",
    val dialog: CategoryDialog? = null
)

/** Every interaction on the Categories screen (ADR-0007 part 3). */
sealed interface CategoriesAction {
    /** Show the shop's products in this category. */
    data class CategoryChosen(val name: String) : CategoriesAction

    /** Find this product on the product list. */
    data class ProductChosen(val product: Product) : CategoriesAction

    data object AddClicked : CategoriesAction
    data class RenameClicked(val name: String) : CategoriesAction
    data class DeleteClicked(val name: String) : CategoriesAction

    /** The text in the add or rename dialog changed. */
    data class InputChanged(val text: String) : CategoriesAction

    data class DeleteTargetChosen(val target: String) : CategoriesAction
    data object DialogConfirmed : CategoriesAction
    data object DialogDismissed : CategoriesAction
}

/** One-time things the Categories screen does (ADR-0007 part 4). */
sealed interface CategoriesEffect {
    data class ShowMessage(val message: UserMessage) : CategoriesEffect

    /** Leave for the product list, filtered to [category] and, for a product, searched for [code]. */
    data class ShowOnProductList(val category: String, val code: String? = null) : CategoriesEffect

    /** The product list's filter follows a renamed category, and falls back to "All" for a deleted one. */
    data class CategoryRenamed(val oldName: String, val newName: String) : CategoriesEffect
    data class CategoryDeleted(val name: String) : CategoriesEffect
}

/** Why a category name cannot be used. */
enum class CategoryNameProblem(@StringRes val message: Int) {
    Empty(R.string.category_name_empty_error),
    Exists(R.string.category_name_exists_error),
    Reserved(R.string.category_name_reserved)
}

/** The checks on a new or renamed category name, as plain functions (ADR-0007 part 8). */
object CategoryNameValidator {
    fun forNew(input: String, existing: Collection<String>): CategoryNameProblem? {
        val name = CatalogRules.storedName(input)
        return when {
            name.isEmpty() -> CategoryNameProblem.Empty
            name == CatalogRules.ALL_CATEGORIES -> CategoryNameProblem.Reserved
            existing.any { it.equals(name, ignoreCase = true) } -> CategoryNameProblem.Exists
            else -> null
        }
    }

    /** Renaming onto another existing category is allowed: it merges the two. */
    fun forRename(input: String): CategoryNameProblem? {
        val name = CatalogRules.storedName(input)
        return when {
            name.isEmpty() -> CategoryNameProblem.Empty
            name == CatalogRules.ALL_CATEGORIES -> CategoryNameProblem.Reserved
            else -> null
        }
    }
}

private const val GENERAL = "General"

/**
 * The Categories screen: every category with its products and totals, and adding, renaming
 * (or merging) and deleting categories. Renaming and deleting move the products in Room first,
 * so they work offline; sync uploads them later. Grouping runs on the injected Default dispatcher.
 */
@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val repository: ProductRepository,
    private val userSession: UserSessionRepository,
    private val savedState: SavedStateHandle,
    @param:Dispatcher(ShopDispatchers.Default) private val computeDispatcher: CoroutineDispatcher
) : ViewModel() {

    private val effectChannel = Channel<CategoriesEffect>(Channel.BUFFERED)
    val effects: Flow<CategoriesEffect> = effectChannel.receiveAsFlow()

    /** Null until Room and the custom categories have answered once. */
    private val catalog: StateFlow<Catalog?> = combine(
        repository.allProducts,
        userSession.customCategoriesFlow
    ) { products, custom -> Catalog.of(products, custom) }
        .flowOn(computeDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val dialogInput = combine(
        savedState.getStateFlow<String?>(KEY_DIALOG, null),
        savedState.getStateFlow(KEY_SUBJECT, ""),
        savedState.getStateFlow(KEY_INPUT, ""),
        savedState.getStateFlow<Int?>(KEY_ERROR, null),
        savedState.getStateFlow(KEY_TARGET, GENERAL)
    ) { kind, subject, input, error, target -> DialogInput(kind, subject, input, error, target) }

    val state: StateFlow<CategoriesUiState> = combine(
        catalog,
        userSession.currencySymbolFlow,
        dialogInput
    ) { catalog, currency, dialog ->
        CategoriesUiState(
            isLoaded = catalog != null,
            groups = catalog?.groups ?: persistentListOf(),
            productCount = catalog?.productCount ?: 0,
            currencySymbol = currency,
            // A dialog restored after process death waits for the data it describes.
            dialog = catalog?.let { dialog.toDialog(it) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CategoriesUiState())

    fun onAction(action: CategoriesAction) {
        when (action) {
            is CategoriesAction.CategoryChosen -> send(CategoriesEffect.ShowOnProductList(action.name))

            is CategoriesAction.ProductChosen ->
                send(CategoriesEffect.ShowOnProductList(action.product.category, action.product.code))

            CategoriesAction.AddClicked -> openDialog(DIALOG_ADD, subject = "", input = "")

            // The screen offers no Rename for General; every uncategorized product belongs to it.
            is CategoriesAction.RenameClicked -> if (!CatalogRules.isGeneral(action.name)) {
                openDialog(DIALOG_RENAME, subject = action.name, input = action.name)
            }

            is CategoriesAction.DeleteClicked -> openDialog(DIALOG_DELETE, subject = action.name, input = "")

            is CategoriesAction.InputChanged -> {
                savedState[KEY_INPUT] = action.text
                savedState[KEY_ERROR] = null
            }

            is CategoriesAction.DeleteTargetChosen -> savedState[KEY_TARGET] = action.target

            CategoriesAction.DialogConfirmed -> confirmDialog()

            CategoriesAction.DialogDismissed -> closeDialog()
        }
    }

    private fun confirmDialog() {
        // The checks and the delete dialog's numbers need the data; the dialog is hidden until then.
        val catalog = catalog.value ?: return
        val subject = savedState.get<String>(KEY_SUBJECT).orEmpty().trim()
        val input = savedState.get<String>(KEY_INPUT).orEmpty()
        when (savedState.get<String>(KEY_DIALOG)) {
            DIALOG_ADD -> add(input, catalog)
            DIALOG_RENAME -> rename(subject, input)
            DIALOG_DELETE -> delete(subject, savedState.get<String>(KEY_TARGET) ?: GENERAL)
        }
    }

    private fun add(input: String, catalog: Catalog) {
        val problem = CategoryNameValidator.forNew(input, catalog.names)
        if (problem != null) {
            savedState[KEY_ERROR] = problem.message
            return
        }
        closeDialog()
        viewModelScope.launch { userSession.saveCustomCategory(input.trim()) }
    }

    private fun rename(oldName: String, input: String) {
        // Unchanged, or a dialog on General saved by an older version: nothing to do.
        if (input.trim() == oldName || CatalogRules.isGeneral(oldName)) {
            closeDialog()
            return
        }
        // Typing "সাধারণ" merges into General rather than making a second one.
        val newName = CatalogRules.storedName(input)
        val problem = CategoryNameValidator.forRename(newName)
        if (problem != null) {
            savedState[KEY_ERROR] = problem.message
            return
        }
        closeDialog()
        viewModelScope.launch {
            // Products (Room) and the custom list (DataStore) change together, even if the screen
            // closes in between.
            val moved = withContext(NonCancellable) {
                repository.reassignCategory(oldName, newName).getOrDefault(0)
                    .also { userSession.renameCustomCategory(oldName, newName) }
            }
            send(CategoriesEffect.CategoryRenamed(oldName, newName))
            show(UserMessage.success(UiText.PluralsResource(R.plurals.category_renamed_success, moved, moved)))
        }
    }

    private fun delete(name: String, target: String) {
        closeDialog()
        if (name.equals(GENERAL, ignoreCase = true)) {
            show(UserMessage.error(UiText.StringResource(R.string.category_cannot_delete_general)))
            return
        }
        val moveTo = target.trim().ifBlank { GENERAL }
        viewModelScope.launch {
            val moved = withContext(NonCancellable) {
                repository.reassignCategory(name, moveTo).getOrDefault(0)
                    .also { userSession.deleteCustomCategory(name) }
            }
            send(CategoriesEffect.CategoryDeleted(name))
            show(
                if (moved > 0) {
                    // "General" is named in the app language; any other category as the owner typed it.
                    val place: Any = if (moveTo.equals(GENERAL, ignoreCase = true)) {
                        UiText.StringResource(R.string.category_default_general)
                    } else {
                        moveTo
                    }
                    val text = UiText.PluralsResource(R.plurals.category_deleted_reassigned, moved, moved, place)
                    UserMessage.success(text)
                } else {
                    UserMessage.success(UiText.StringResource(R.string.category_deleted_success))
                }
            )
        }
    }

    private fun openDialog(kind: String, subject: String, input: String) {
        savedState[KEY_SUBJECT] = subject
        savedState[KEY_INPUT] = input
        savedState[KEY_ERROR] = null
        savedState[KEY_TARGET] = GENERAL
        savedState[KEY_DIALOG] = kind
    }

    private fun closeDialog() {
        savedState[KEY_DIALOG] = null
        savedState[KEY_ERROR] = null
    }

    private fun show(message: UserMessage) = send(CategoriesEffect.ShowMessage(message))

    private fun send(effect: CategoriesEffect) {
        effectChannel.trySend(effect)
    }

    /** The shop's categories with their products, computed once per data change. */
    private data class Catalog(val groups: ImmutableList<CategoryGroup>, val productCount: Int) {
        val names: List<String> get() = groups.map { it.name }

        companion object {

            fun of(products: List<Product>, custom: Collection<String>): Catalog {
                val groups = CategoryGroups.build(products, custom)
                return Catalog(groups, products.size)
            }
        }
    }

    private data class DialogInput(
        val kind: String?,
        val subject: String,
        val input: String,
        @StringRes val error: Int?,
        val target: String
    ) {
        fun toDialog(catalog: Catalog): CategoryDialog? {
            val errorText = error?.let { UiText.StringResource(it) }
            return when (kind) {
                DIALOG_ADD -> CategoryDialog.Add(input, errorText)

                DIALOG_RENAME -> CategoryDialog.Rename(
                    oldName = subject,
                    input = input,
                    error = errorText,
                    mergesInto = CatalogRules.renameClashes(input, subject, catalog.names)
                )

                DIALOG_DELETE -> CategoryDialog.Delete(
                    name = subject,
                    productCount = catalog.groups.firstOrNull { it.name.equals(subject, ignoreCase = true) }
                        ?.products?.size ?: 0,
                    targets = catalog.names.filterNot { it.equals(subject, ignoreCase = true) }.toImmutableList(),
                    target = target
                )

                else -> null
            }
        }
    }

    private companion object {
        const val KEY_DIALOG = "categories_dialog"
        const val KEY_SUBJECT = "categories_dialog_subject"
        const val KEY_INPUT = "categories_dialog_input"
        const val KEY_ERROR = "categories_dialog_error"
        const val KEY_TARGET = "categories_delete_target"
        const val DIALOG_ADD = "add"
        const val DIALOG_RENAME = "rename"
        const val DIALOG_DELETE = "delete"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
