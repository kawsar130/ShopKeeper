package com.shopkeeper.ui.screenshot

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.shopkeeper.R
import com.shopkeeper.data.model.Product
import com.shopkeeper.data.model.SyncStatus
import com.shopkeeper.ui.screens.components.CategoryPickerBottomSheet
import com.shopkeeper.ui.screens.components.CurrencyPickerDialog
import com.shopkeeper.ui.screens.components.ProductCard
import com.shopkeeper.ui.screens.components.QuantityUnitRow
import com.shopkeeper.ui.screens.components.SearchBarComponent
import com.shopkeeper.ui.screens.components.ShopCard
import com.shopkeeper.ui.screens.components.ShopConfirmationDialog
import com.shopkeeper.ui.screens.components.ShopDialog
import com.shopkeeper.ui.screens.components.ShopEmptyState
import com.shopkeeper.ui.screens.components.ShopErrorBanner
import com.shopkeeper.ui.screens.components.ShopFilterChip
import com.shopkeeper.ui.screens.components.ShopMoreChip
import com.shopkeeper.ui.screens.components.ShopSectionCard
import com.shopkeeper.ui.screens.components.ShopSectionHeader
import com.shopkeeper.ui.screens.components.ShopSnackbar
import com.shopkeeper.ui.screens.components.ShopTopBar
import com.shopkeeper.ui.screens.components.SyncStatusIndicator
import com.shopkeeper.ui.theme.ShopKeeperTheme
import com.shopkeeper.ui.util.UserMessage
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class CanonicalComponentsScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    // -------------------------------------------------------------------------
    // ShopEmptyState Tests
    // -------------------------------------------------------------------------

    @Test
    fun shopEmptyState_inventory_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface {
                    ShopEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = "No products yet",
                        subtitle = "Add your first product to begin tracking stock.",
                        actionText = "Add Product",
                        actionIcon = Icons.Default.Add,
                        onActionClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopEmptyState_inventory_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface {
                    ShopEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = "No products yet",
                        subtitle = "Add your first product to begin tracking stock.",
                        actionText = "Add Product",
                        actionIcon = Icons.Default.Add,
                        onActionClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopEmptyState_search_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface {
                    ShopEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No matching products",
                        subtitle = "No products match your search query or category filter.",
                        actionText = "Clear Filters",
                        actionIcon = Icons.Default.Refresh,
                        onActionClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopEmptyState_search_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface {
                    ShopEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No matching products",
                        subtitle = "No products match your search query or category filter.",
                        actionText = "Clear Filters",
                        actionIcon = Icons.Default.Refresh,
                        onActionClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopEmptyState_staff_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface {
                    ShopEmptyState(
                        icon = Icons.Outlined.People,
                        title = "No staff members yet",
                        subtitle = "Invite team members by email to help manage your store inventory."
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopEmptyState_staff_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface {
                    ShopEmptyState(
                        icon = Icons.Outlined.People,
                        title = "No staff members yet",
                        subtitle = "Invite team members by email to help manage your store inventory."
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // SearchBarComponent Tests
    // -------------------------------------------------------------------------

    @Test
    fun searchBar_empty_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SearchBarComponent(
                        query = "",
                        onQueryChange = {},
                        placeholderText = "Search products or enter #code..."
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun searchBar_empty_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SearchBarComponent(
                        query = "",
                        onQueryChange = {},
                        placeholderText = "Search products or enter #code..."
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun searchBar_populated_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SearchBarComponent(
                        query = "Cotton Bath Towel",
                        onQueryChange = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun searchBar_populated_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SearchBarComponent(
                        query = "Cotton Bath Towel",
                        onQueryChange = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // ProductCard Tests
    // -------------------------------------------------------------------------

    private val sampleInStockProduct = Product(
        id = "prod_1",
        code = "101",
        name = "Organic Green Tea (500g)",
        category = "Beverages",
        purchasePriceMinor = 12000L,
        salesPriceMinor = 18000L,
        quantity = 45,
        unit = "pcs"
    )

    private val sampleLowStockProduct = Product(
        id = "prod_2",
        code = "102",
        name = "Ceramic Coffee Mug",
        category = "Kitchen",
        purchasePriceMinor = 5000L,
        salesPriceMinor = 7500L,
        quantity = 3,
        unit = "pcs"
    )

    private val sampleOutOfStockProduct = Product(
        id = "prod_3",
        code = "103",
        name = "Wireless Optical Mouse",
        category = "Electronics",
        purchasePriceMinor = 25000L,
        salesPriceMinor = 22000L,
        quantity = 0,
        unit = "pcs"
    )

    // Prices with many digits: none may be cut (U-26).
    private fun productCardLongPrice(
        currencySymbol: String,
        salesPriceMinor: Long,
        purchasePriceMinor: Long,
        outerPadding: Dp = 16.dp
    ) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(outerPadding)) {
                    ProductCard(
                        product = sampleInStockProduct.copy(
                            salesPriceMinor = salesPriceMinor,
                            purchasePriceMinor = purchasePriceMinor
                        ),
                        currencySymbol = currencySymbol,
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    /** The badges fit side by side only with less than the least gap between them, so they wrap (U-29). */
    @Test
    fun productCard_longPrice_light() = productCardLongPrice("$", 7_300_055L, 6_000_013L, outerPadding = 0.dp)

    /** The largest system font size (200%): the prices stack and the badges wrap. */
    @Test
    @Config(fontScale = 2.0f)
    fun productCard_longPrice_fontScale2() = productCardLongPrice("$", 1_250_050L, 990_025L)

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun productCard_longPrice_bengali() = productCardLongPrice("৳", 123_456_750L, 98_765_425L)

    @Test
    fun productCard_inStock_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleInStockProduct,
                        currencySymbol = "$",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productCard_inStock_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleInStockProduct,
                        currencySymbol = "$",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun productCard_inStock_bengali() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleInStockProduct,
                        currencySymbol = "৳",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun productCard_inStock_spanish() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleInStockProduct,
                        currencySymbol = "€",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productCard_lowStock_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleLowStockProduct,
                        currencySymbol = "$",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productCard_lowStock_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleLowStockProduct,
                        currencySymbol = "$",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productCard_outOfStock_loss_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleOutOfStockProduct,
                        currencySymbol = "$",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun productCard_outOfStock_loss_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    ProductCard(
                        product = sampleOutOfStockProduct,
                        currencySymbol = "$",
                        onEditClick = {},
                        onDeleteClick = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // QuantityUnitRow Tests
    // -------------------------------------------------------------------------

    @Test
    fun quantityUnitRow_normal_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    QuantityUnitRow(
                        quantityStr = "25",
                        onQuantityChange = {},
                        selectedUnit = "pcs",
                        onUnitSelected = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun quantityUnitRow_normal_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    QuantityUnitRow(
                        quantityStr = "25",
                        onQuantityChange = {},
                        selectedUnit = "pcs",
                        onUnitSelected = {}
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun quantityUnitRow_error_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    QuantityUnitRow(
                        quantityStr = "0",
                        onQuantityChange = {},
                        selectedUnit = "kg",
                        onUnitSelected = {},
                        errorMessage = "Quantity cannot be zero."
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun quantityUnitRow_error_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    QuantityUnitRow(
                        quantityStr = "0",
                        onQuantityChange = {},
                        selectedUnit = "kg",
                        onUnitSelected = {},
                        errorMessage = "Quantity cannot be zero."
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // SyncStatusIndicator Tests
    // -------------------------------------------------------------------------

    @Test
    fun syncStatusIndicator_synced_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SyncStatusIndicator(
                        status = SyncStatus.Success("Synced with Cloud Database")
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun syncStatusIndicator_offlinePending_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SyncStatusIndicator(
                        status = SyncStatus.Offline(pendingChangesCount = 4)
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun syncStatusIndicator_error_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                Surface(modifier = Modifier.padding(16.dp)) {
                    SyncStatusIndicator(
                        status = SyncStatus.Error("Network failure")
                    )
                }
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // ShopConfirmationDialog Tests
    // -------------------------------------------------------------------------

    @Test
    fun shopConfirmationDialog_delete_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopConfirmationDialog(
                    onDismissRequest = {},
                    title = "Delete Product?",
                    subtitle = "Are you sure you want to delete this product? This action cannot be undone.",
                    icon = Icons.Outlined.Delete,
                    confirmButtonText = "Delete",
                    cancelButtonText = "Cancel",
                    onConfirm = {},
                    content = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Organic Green Tea",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Code: #101 • Beverages",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopConfirmationDialog_delete_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                ShopConfirmationDialog(
                    onDismissRequest = {},
                    title = "Delete Product?",
                    subtitle = "Are you sure you want to delete this product? This action cannot be undone.",
                    icon = Icons.Outlined.Delete,
                    confirmButtonText = "Delete",
                    cancelButtonText = "Cancel",
                    onConfirm = {},
                    content = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Organic Green Tea",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Code: #101 • Beverages",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopConfirmationDialog_delete_bengali() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopConfirmationDialog(
                    onDismissRequest = {},
                    title = stringResource(R.string.category_dialog_delete_title),
                    subtitle = stringResource(R.string.category_dialog_delete_empty_desc, "Organic Green Tea"),
                    icon = Icons.Outlined.Delete,
                    confirmButtonText = stringResource(R.string.action_delete),
                    cancelButtonText = stringResource(R.string.action_cancel),
                    onConfirm = {},
                    content = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Organic Green Tea",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Code: #101 • Beverages",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "es-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopConfirmationDialog_delete_spanish() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopConfirmationDialog(
                    onDismissRequest = {},
                    title = stringResource(R.string.category_dialog_delete_title),
                    subtitle = stringResource(R.string.category_dialog_delete_empty_desc, "Organic Green Tea"),
                    icon = Icons.Outlined.Delete,
                    confirmButtonText = stringResource(R.string.action_delete),
                    cancelButtonText = stringResource(R.string.action_cancel),
                    onConfirm = {},
                    content = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Organic Green Tea",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Code: #101 • Beverages",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // ShopSnackbar Tests: the icon follows the message kind, not its (translated) wording
    // -------------------------------------------------------------------------

    @Test
    fun shopSnackbar_success_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopSnackbar(message = stringResource(R.string.product_toast_added), kind = UserMessage.Kind.Success)
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopSnackbar_info_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                ShopSnackbar(message = stringResource(R.string.barcode_scanner_coming_soon), kind = UserMessage.Kind.Info)
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // The dark snackbar is light (inverseSurface), so its icons take the light theme's green and red.
    @Test
    fun shopSnackbar_success_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                ShopSnackbar(message = stringResource(R.string.product_toast_added), kind = UserMessage.Kind.Success)
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopSnackbar_error_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                ShopSnackbar(
                    message = stringResource(R.string.error_product_code_taken, "101"),
                    kind = UserMessage.Kind.Error
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopSnackbar_error_bengali() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                ShopSnackbar(
                    message = stringResource(R.string.error_product_code_taken, "101"),
                    kind = UserMessage.Kind.Error
                )
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // -------------------------------------------------------------------------
    // ShopTopBar Tests
    // -------------------------------------------------------------------------

    @Composable
    private fun TopBarSample() {
        ShopTopBar(title = stringResource(R.string.staff_title), onBack = {})
    }

    @Test
    fun shopTopBar_light() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { TopBarSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopTopBar_dark() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = true) { TopBarSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopTopBar_bengali() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { TopBarSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    // ShopFilterChip, selected and not, in primary and in the units' secondary, then ShopMoreChip.
    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun ChipsSample() {
        FlowRow(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShopFilterChip(label = "General", selected = true, onClick = {})
            ShopFilterChip(label = "Groceries", selected = false, onClick = {})
            ShopFilterChip(label = "pcs", selected = true, onClick = {}, accent = MaterialTheme.colorScheme.secondary)
            ShopFilterChip(label = "kg", selected = false, onClick = {}, accent = MaterialTheme.colorScheme.secondary)
            ShopMoreChip(label = stringResource(R.string.currency_more_button), onClick = {})
        }
    }

    @Test
    fun shopFilterChip_light() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { ChipsSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopFilterChip_dark() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = true) { ChipsSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopFilterChip_bengali() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { ChipsSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    // ShopSectionCard and IconBadge: the Settings sync card (default badge), the privacy card (error
    // badge), and a large ShopSectionHeader with a subtitle, as at the top of shop setup.
    @Composable
    private fun SectionCardsSample() {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShopSectionCard(
                title = stringResource(R.string.settings_cloud_sync),
                icon = Icons.Default.CloudSync
            ) {
                Text(
                    text = stringResource(R.string.settings_cloud_sync_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ShopSectionCard(
                title = stringResource(R.string.settings_privacy_section),
                icon = Icons.Default.DeleteForever,
                badgeContainerColor = MaterialTheme.colorScheme.errorContainer,
                badgeContentColor = MaterialTheme.colorScheme.onErrorContainer
            ) {
                Text(
                    text = stringResource(R.string.settings_privacy_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ShopCard(modifier = Modifier.fillMaxWidth()) {
                ShopSectionHeader(
                    title = stringResource(R.string.setup_title),
                    icon = Icons.Default.Store,
                    subtitle = stringResource(R.string.setup_subtitle),
                    large = true,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    @Test
    fun shopSectionCard_light() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { SectionCardsSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopSectionCard_dark() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = true) { SectionCardsSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopSectionCard_bengali() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { SectionCardsSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    // ShopErrorBanner: the lookup failure from shop setup, with the sign-in demo note as its details.
    @Composable
    private fun ErrorBannerSample() {
        Column(modifier = Modifier.padding(16.dp)) {
            ShopErrorBanner(
                message = stringResource(R.string.auth_error_shop_lookup_failed, "UNAVAILABLE"),
                details = stringResource(R.string.auth_demo_suggestion)
            )
        }
    }

    @Test
    fun shopErrorBanner_light() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { ErrorBannerSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopErrorBanner_dark() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = true) { ErrorBannerSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopErrorBanner_bengali() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { ErrorBannerSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    // ShopDialog with its slots: the title (red, as a deletion sets it), the content, then Cancel and
    // the confirm button at the end.
    @Composable
    private fun SlottedDialogSample() {
        ShopDialog(
            onDismissRequest = {},
            title = {
                Text(
                    text = stringResource(R.string.category_dialog_delete_title),
                    color = MaterialTheme.colorScheme.error
                )
            },
            confirmButton = {
                Button(
                    onClick = {},
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.category_action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = {}) { Text(stringResource(R.string.action_cancel)) }
            }
        ) {
            Text(
                text = stringResource(R.string.category_dialog_delete_empty_desc, "Kitchen"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    @Test
    fun shopDialog_slots_light() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { SlottedDialogSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun shopDialog_slots_dark() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = true) { SlottedDialogSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    @Config(qualifiers = "bn-" + RobolectricDeviceQualifiers.Pixel7)
    fun shopDialog_slots_bengali() {
        composeTestRule.setContent { ShopKeeperTheme(darkTheme = false) { SlottedDialogSample() } }
        composeTestRule.onRoot().captureScreenshot()
    }

    // The currency list with its search and the custom-symbol field; US Dollar, the first row, is selected.
    @Test
    fun currencyPickerDialog_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CurrencyPickerDialog(currentCurrency = "$", onDismiss = {}, onSelectCurrency = {})
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // A search that matches no currency: ShopEmptyState with the offer to use the text as the symbol.
    @Test
    fun currencyPickerDialog_noResults_light() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = false) {
                CurrencyPickerDialog(currentCurrency = "$", onDismiss = {}, onSelectCurrency = {})
            }
        }
        composeTestRule.onAllNodes(hasSetTextAction())[0].performTextReplacement("zzz")
        // Let the dialog window draw the new state before the capture.
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun currencyPickerDialog_dark() {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = true) {
                CurrencyPickerDialog(currentCurrency = "$", onDismiss = {}, onSelectCurrency = {})
            }
        }
        composeTestRule.onRoot().captureScreenshot()
    }

    // A search for "All": no "Create new" offer, the reserved-name note, and every category listed.
    private fun categoryPickerReserved(darkTheme: Boolean) {
        composeTestRule.setContent {
            ShopKeeperTheme(darkTheme = darkTheme) {
                CategoryPickerBottomSheet(
                    selectedCategory = "Groceries",
                    availableCategories = persistentListOf("General", "Electrical", "Groceries", "Hardware"),
                    onCategorySelected = {}
                )
            }
        }
        composeTestRule.onNodeWithText(context.getString(R.string.category_add_new_chip))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.onAllNodes(hasSetTextAction())[0].performTextReplacement("All")
        // Let the sheet finish opening and the note expand before the capture.
        composeTestRule.mainClock.advanceTimeBy(1_000)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureScreenshot()
    }

    @Test
    fun categoryPickerSheet_reservedSearch_light() = categoryPickerReserved(darkTheme = false)

    @Test
    fun categoryPickerSheet_reservedSearch_dark() = categoryPickerReserved(darkTheme = true)
}
