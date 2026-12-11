package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.printing.InvoicePrintAdapter
import com.example.core.util.BarcodeScannerDialog
import com.example.core.util.FinancialMath
import com.example.core.util.FormatUtils
import com.example.core.util.hardwareBarcodeScanner
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.PriceMode
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.CartItemDraft
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SendInvoiceWhatsAppDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.PosUiState
import com.example.ui.viewmodel.PosViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    viewModel: PosViewModel,
    systemPrintAdapter: InvoicePrintAdapter,
    bluetoothPrintAdapter: InvoicePrintAdapter,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val quickAccessProducts by viewModel.quickAccessProducts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val conversions by viewModel.conversions.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val context = LocalContext.current

    var showScannerDialog by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var compactTabIndex by remember { mutableIntStateOf(0) }
    var editingWeightLine by remember { mutableStateOf<CartItemDraft?>(null) }

    LaunchedEffect(uiState.feedbackMessage, uiState.errorMessage) {
        val msg = uiState.errorMessage ?: uiState.feedbackMessage
        if (msg != null) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.dismissMessages()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .hardwareBarcodeScanner(enabled = !showScannerDialog) { scanned ->
                viewModel.onBarcodeScanned(scanned)
            }
    ) {
        val isWide = maxWidth >= 780.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProductPickerPane(
                    uiState = uiState,
                    products = filteredProducts,
                    quickAccessProducts = quickAccessProducts,
                    categories = categories,
                    units = units,
                    onSearchChange = viewModel::updateSearchQuery,
                    onSearchSubmit = { viewModel.onBarcodeScanned(uiState.searchQuery) },
                    onOpenCamera = { showScannerDialog = true },
                    onSelectCategory = viewModel::selectCategory,
                    onTogglePriceMode = viewModel::setPriceMode,
                    onAddProduct = { viewModel.onProductTapped(it) },
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                )
                CartCheckoutPane(
                    uiState = uiState,
                    conversions = conversions,
                    units = units,
                    currencies = currencies,
                    onQtyChange = viewModel::updateCartItemQuantity,
                    onEditWeight = { editingWeightLine = it },
                    onUnitChange = viewModel::changeCartItemUnit,
                    onItemDiscountChange = viewModel::updateCartItemDiscount,
                    onRemoveItem = viewModel::removeCartItem,
                    onInvoiceDiscountChange = viewModel::updateInvoiceDiscount,
                    onSelectCustomerClick = { showCustomerPicker = true },
                    onSelectCurrency = viewModel::selectCurrency,
                    onSelectPaymentMethod = viewModel::setPaymentMethod,
                    onCashTenderedChange = viewModel::updateCashTenderedInput,
                    onExactCash = viewModel::fillExactCash,
                    onCompleteSale = viewModel::completeSale,
                    onClearInvoice = viewModel::startNewInvoice,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryTabRow(
                    selectedTabIndex = compactTabIndex,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = compactTabIndex == 0,
                        onClick = { compactTabIndex = 0 },
                        modifier = Modifier.testTag("pos_tab_products"),
                        text = { Text("المنتجات", fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = compactTabIndex == 1,
                        onClick = { compactTabIndex = 1 },
                        modifier = Modifier.testTag("pos_tab_cart"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("الفاتورة والدفع", fontWeight = FontWeight.Bold)
                                if (uiState.cart.isNotEmpty()) {
                                    Badge { Text("${uiState.cart.size}") }
                                }
                            }
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    if (compactTabIndex == 0) {
                        ProductPickerPane(
                            uiState = uiState,
                            products = filteredProducts,
                            quickAccessProducts = quickAccessProducts,
                            categories = categories,
                            units = units,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSearchSubmit = { viewModel.onBarcodeScanned(uiState.searchQuery) },
                            onOpenCamera = { showScannerDialog = true },
                            onSelectCategory = viewModel::selectCategory,
                            onTogglePriceMode = viewModel::setPriceMode,
                            onAddProduct = { viewModel.onProductTapped(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CartCheckoutPane(
                            uiState = uiState,
                            conversions = conversions,
                            units = units,
                            currencies = currencies,
                            onQtyChange = viewModel::updateCartItemQuantity,
                            onEditWeight = { editingWeightLine = it },
                            onUnitChange = viewModel::changeCartItemUnit,
                            onItemDiscountChange = viewModel::updateCartItemDiscount,
                            onRemoveItem = viewModel::removeCartItem,
                            onInvoiceDiscountChange = viewModel::updateInvoiceDiscount,
                            onSelectCustomerClick = { showCustomerPicker = true },
                            onSelectCurrency = viewModel::selectCurrency,
                            onSelectPaymentMethod = viewModel::setPaymentMethod,
                            onCashTenderedChange = viewModel::updateCashTenderedInput,
                            onExactCash = viewModel::fillExactCash,
                            onCompleteSale = viewModel::completeSale,
                            onClearInvoice = viewModel::startNewInvoice,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (compactTabIndex == 0 && uiState.cart.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        tonalElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currCode = uiState.selectedCurrency?.symbol ?: "ل.س"
                            Column {
                                Text(
                                    text = "${uiState.cart.size} أصناف في الفاتورة",
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = FormatUtils.formatMoney(uiState.totalAmount / uiState.rate, currCode),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Button(
                                onClick = { compactTabIndex = 1 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("pos_go_to_checkout_button")
                            ) {
                                Text("الدفع وإتمام البيع", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScannerDialog) {
        BarcodeScannerDialog(
            allowContinuousMode = true,
            onBarcodeDetected = { code ->
                viewModel.onBarcodeScanned(code)
            },
            onDismiss = { showScannerDialog = false }
        )
    }

    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = customers,
            selectedCustomer = uiState.selectedCustomer,
            onSelect = {
                viewModel.selectCustomer(it)
                showCustomerPicker = false
            },
            onDismiss = { showCustomerPicker = false }
        )
    }

    uiState.pendingWeightedProduct?.let { product ->
        val unitPrice = viewModel.resolveUnitPrice(product, null, uiState.priceMode)
        WeightedProductInputDialog(
            product = product,
            pricePerKgOrLiter = unitPrice,
            currencySymbol = uiState.selectedCurrency?.symbol ?: "ل.س",
            rate = uiState.rate,
            initialGrams = 500L,
            onDismiss = viewModel::dismissWeightEntry,
            onConfirm = { grams ->
                viewModel.confirmWeightEntry(product, grams)
            }
        )
    }

    editingWeightLine?.let { line ->
        WeightedProductInputDialog(
            product = line.product,
            pricePerKgOrLiter = line.unitPrice,
            currencySymbol = uiState.selectedCurrency?.symbol ?: "ل.س",
            rate = uiState.rate,
            initialGrams = line.weightGrams.takeIf { it > 0L } ?: 500L,
            onDismiss = { editingWeightLine = null },
            onConfirm = { grams ->
                viewModel.updateCartItemWeightGrams(line.lineId, grams)
                editingWeightLine = null
            }
        )
    }

    uiState.completedSale?.let { completed ->
        val customerPhone = customers.firstOrNull { it.id == completed.invoice.customerId }?.phone.orEmpty()
        SendInvoiceWhatsAppDialog(
            invoice = completed.invoice,
            items = completed.items,
            initialPhone = customerPhone,
            settings = settings,
            systemPrintAdapter = systemPrintAdapter,
            bluetoothPrintAdapter = bluetoothPrintAdapter,
            primaryDismissLabel = "فاتورة جديدة",
            onDismiss = { viewModel.dismissCompletedSaleDialog() }
        )
    }
}

@Composable
private fun ProductPickerPane(
    uiState: PosUiState,
    products: List<ProductEntity>,
    quickAccessProducts: List<ProductEntity>,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onOpenCamera: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onTogglePriceMode: (PriceMode) -> Unit,
    onAddProduct: (ProductEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val rate = uiState.rate
    val symbol = uiState.selectedCurrency?.symbol ?: "ل.س"

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث بالاسم أو امسح الباركود...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("pos_search_input"),
                shape = MaterialTheme.shapes.medium
            )
            Button(
                onClick = onOpenCamera,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("pos_camera_scan_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "مسح بالكاميرا")
            }
        }

        // Price Mode (Retail / Wholesale) + Categories
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.priceMode == PriceMode.RETAIL,
                onClick = { onTogglePriceMode(PriceMode.RETAIL) },
                label = { Text("تجزئة") },
                modifier = Modifier.testTag("pos_retail_mode_chip")
            )
            FilterChip(
                selected = uiState.priceMode == PriceMode.WHOLESALE,
                onClick = { onTogglePriceMode(PriceMode.WHOLESALE) },
                label = { Text("جملة") },
                modifier = Modifier.testTag("pos_wholesale_mode_chip")
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("الكل") }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = uiState.selectedCategoryId == cat.id,
                        onClick = { onSelectCategory(cat.id) },
                        label = { Text(cat.name) }
                    )
                }
            }
        }

        // Quick-Access POS Strip
        if (quickAccessProducts.isNotEmpty() && uiState.searchQuery.isBlank()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(quickAccessProducts, key = { "quick-${it.id}" }) { quick ->
                    val displayPrice = if (uiState.priceMode == PriceMode.WHOLESALE && quick.wholesalePrice > 0) {
                        quick.wholesalePrice
                    } else quick.salePrice
                    Card(
                        onClick = { onAddProduct(quick) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("pos_quick_product_${quick.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (quick.isWeighted) Icons.Default.Scale else Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(quick.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(
                                FormatUtils.formatMoney(displayPrice / rate, symbol),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        if (products.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxSize(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                EmptyStatePanel(
                    icon = Icons.Default.PointOfSale,
                    title = "لا توجد منتجات مطابقة",
                    subtitle = "أضف منتجاتك من تبويب المخزون أو استوردها من ملف Excel."
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(products, key = { it.id }) { product ->
                    val unitName = units.firstOrNull { it.id == product.baseUnitId }?.symbol ?: "قطعة"
                    val lowStock = product.currentStock <= product.minStockAlert
                    val displayPrice = if (uiState.priceMode == PriceMode.WHOLESALE && product.wholesalePrice > 0.0) {
                        product.wholesalePrice
                    } else {
                        product.salePrice
                    }

                    Card(
                        onClick = { onAddProduct(product) },
                        modifier = Modifier.testTag("pos_product_card_${product.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (lowStock) AlertRed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (product.isWeighted) {
                                    Icon(
                                        Icons.Default.Scale,
                                        contentDescription = "منتج بالوزن",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = FormatUtils.formatMoney(displayPrice / rate, symbol) +
                                    if (product.isWeighted) " / $unitName" else "",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPill(
                                text = "${FormatUtils.formatQty(product.currentStock)} $unitName",
                                color = if (lowStock) AlertRed else EmeraldSuccess
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartCheckoutPane(
    uiState: PosUiState,
    conversions: List<ProductUnitConversionEntity>,
    units: List<UnitEntity>,
    currencies: List<CurrencyEntity>,
    onQtyChange: (String, Double) -> Unit,
    onEditWeight: (CartItemDraft) -> Unit,
    onUnitChange: (String, String, String, Double, Double) -> Unit,
    onItemDiscountChange: (String, Double) -> Unit,
    onRemoveItem: (String) -> Unit,
    onInvoiceDiscountChange: (Double) -> Unit,
    onSelectCustomerClick: () -> Unit,
    onSelectCurrency: (CurrencyEntity) -> Unit,
    onSelectPaymentMethod: (PaymentMethod) -> Unit,
    onCashTenderedChange: (String) -> Unit,
    onExactCash: () -> Unit,
    onCompleteSale: () -> Unit,
    onClearInvoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rate = uiState.rate
    val symbol = uiState.selectedCurrency?.symbol ?: "ل.س"
    var currencyMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onSelectCustomerClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pos_select_customer_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = uiState.selectedCustomer?.name ?: "زبون نقدي",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    OutlinedButton(
                        onClick = { currencyMenuExpanded = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pos_currency_button")
                    ) {
                        Icon(Icons.Default.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(uiState.selectedCurrency?.code ?: "SYP")
                    }
                    DropdownMenu(
                        expanded = currencyMenuExpanded,
                        onDismissRequest = { currencyMenuExpanded = false }
                    ) {
                        currencies.forEach { curr ->
                            DropdownMenuItem(
                                text = { Text("${curr.nameAr} (${curr.symbol})") },
                                onClick = {
                                    onSelectCurrency(curr)
                                    currencyMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onClearInvoice,
                    modifier = Modifier.testTag("pos_clear_invoice_button")
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "فاتورة جديدة", tint = AlertRed)
                }
            }

            HorizontalDivider()

            if (uiState.cart.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStatePanel(
                        icon = Icons.Default.ShoppingCart,
                        title = "الفاتورة فارغة",
                        subtitle = "اضغط على أي منتج أو امسح الباركود لإضافته إلى السلة."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.cart, key = { it.lineId }) { item ->
                        val productConvs = conversions.filter { it.productId == item.product.id }
                        val baseUnitName = units.firstOrNull { it.id == item.product.baseUnitId }?.name ?: "قطعة"
                        CartLineCard(
                            item = item,
                            baseUnitName = baseUnitName,
                            conversions = productConvs,
                            rate = rate,
                            symbol = symbol,
                            onQtyChange = { onQtyChange(item.lineId, it) },
                            onEditWeight = { onEditWeight(item) },
                            onUnitChange = { uId, uName, factor, price ->
                                onUnitChange(item.lineId, uId, uName, factor, price)
                            },
                            onDiscountChange = { onItemDiscountChange(item.lineId, it) },
                            onRemove = { onRemoveItem(item.lineId) }
                        )
                    }
                }
            }

            HorizontalDivider()

            var discountText by remember(uiState.activeInvoiceId) {
                mutableStateOf(if (uiState.invoiceDiscount > 0) FormatUtils.formatQty(uiState.invoiceDiscount / rate) else "")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { txt ->
                        discountText = txt
                        val valInCurr = txt.toDoubleOrNull() ?: 0.0
                        onInvoiceDiscountChange(valInCurr * rate)
                    },
                    label = { Text("خصم الفاتورة ($symbol)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text("الإجمالي النهائي", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = FormatUtils.formatMoney(uiState.totalAmount / rate, symbol),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val methods = listOf(
                    PaymentMethod.CASH to "نقدي",
                    PaymentMethod.PARTIAL to "دفع جزئي",
                    PaymentMethod.CREDIT to "آجل"
                )
                methods.forEach { (method, label) ->
                    FilterChip(
                        selected = uiState.paymentMethod == method,
                        onClick = { onSelectPaymentMethod(method) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (uiState.paymentMethod != PaymentMethod.CREDIT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = uiState.cashTenderedInput,
                        onValueChange = onCashTenderedChange,
                        label = { Text("المبلغ المدفوع ($symbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pos_cash_tendered_input")
                    )
                    OutlinedButton(
                        onClick = onExactCash,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("نفس المبلغ")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (uiState.changeToReturnBase > 0.0) {
                    Text(
                        text = "الباقي للزبون: ${FormatUtils.formatMoney(uiState.changeToReturnBase / rate, symbol)}",
                        color = EmeraldSuccess,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (uiState.remainingDebtBase > 0.0) {
                    Text(
                        text = "المتبقي ذمة: ${FormatUtils.formatMoney(uiState.remainingDebtBase / rate, symbol)}",
                        color = AlertRed,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Button(
                onClick = onCompleteSale,
                enabled = uiState.cart.isNotEmpty() && !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pos_complete_sale_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.isSubmitting) "جاري الحفظ..." else "إتمام البيع وحفظ الفاتورة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CartLineCard(
    item: CartItemDraft,
    baseUnitName: String,
    conversions: List<ProductUnitConversionEntity>,
    rate: Double,
    symbol: String,
    onQtyChange: (Double) -> Unit,
    onEditWeight: () -> Unit,
    onUnitChange: (String, String, Double, Double) -> Unit,
    onDiscountChange: (Double) -> Unit,
    onRemove: () -> Unit
) {
    var showUnitMenu by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.product.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.priceMode == PriceMode.WHOLESALE) {
                        StatusPill(text = "جملة", color = WarningAmber)
                    }
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "حذف الصنف", tint = AlertRed, modifier = Modifier.size(18.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.isWeighted) {
                    OutlinedButton(
                        onClick = onEditWeight,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.Scale, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${FormatUtils.formatWeightDisplay(item.weightGrams, item.product.baseUnitId == "unit-liter")} × ${FormatUtils.formatMoney(item.unitPrice / rate, symbol)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Box {
                        TextButton(onClick = { if (conversions.isNotEmpty()) showUnitMenu = true }) {
                            Text("${item.unitName} (${FormatUtils.formatMoney(item.unitPrice / rate, symbol)})")
                        }
                        DropdownMenu(expanded = showUnitMenu, onDismissRequest = { showUnitMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("$baseUnitName (1x)") },
                                onClick = {
                                    onUnitChange(item.product.baseUnitId, baseUnitName, 1.0, item.product.salePrice)
                                    showUnitMenu = false
                                }
                            )
                            conversions.forEach { conv ->
                                DropdownMenuItem(
                                    text = { Text("${conv.unitName} (${FormatUtils.formatQty(conv.factorToBase)}x)") },
                                    onClick = {
                                        onUnitChange(conv.unitId, conv.unitName, conv.factorToBase, conv.salePrice)
                                        showUnitMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onQtyChange(item.quantity - 1.0) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "إنقاص")
                        }
                        Text(
                            text = FormatUtils.formatQty(item.quantity),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        IconButton(
                            onClick = { onQtyChange(item.quantity + 1.0) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "زيادة")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TextButton(onClick = { showDiscountDialog = true }) {
                        Text(
                            if (item.itemDiscount > 0) "خصم: ${FormatUtils.formatMoney(item.itemDiscount / rate, symbol)}"
                            else "+ خصم صنف"
                        )
                    }
                    if (item.promotionDiscount > 0) {
                        StatusPill(text = "عرض", color = EmeraldSuccess)
                    }
                }
                Text(
                    text = FormatUtils.formatMoney(item.lineTotal / rate, symbol),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showDiscountDialog) {
        var discInput by remember { mutableStateOf(FormatUtils.formatQty(item.itemDiscount / rate)) }
        AlertDialog(
            onDismissRequest = { showDiscountDialog = false },
            title = { Text("خصم على الصنف") },
            text = {
                OutlinedTextField(
                    value = discInput,
                    onValueChange = { discInput = it },
                    label = { Text("قيمة الخصم ($symbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDiscountChange((discInput.toDoubleOrNull() ?: 0.0) * rate)
                    showDiscountDialog = false
                }) { Text("تطبيق") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscountDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun WeightedProductInputDialog(
    product: ProductEntity,
    pricePerKgOrLiter: Double,
    currencySymbol: String,
    rate: Double,
    initialGrams: Long = 500L,
    onDismiss: () -> Unit,
    onConfirm: (grams: Long) -> Unit
) {
    val isLiquid = product.baseUnitId == "unit-liter"
    val bigLabel = if (isLiquid) "لتر" else "كغ"
    val smallLabel = if (isLiquid) "مل" else "غرام"

    var useBigUnit by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf(initialGrams.toString()) }

    val parsedGrams: Long = remember(inputText, useBigUnit) {
        val v = inputText.toDoubleOrNull() ?: 0.0
        if (useBigUnit) FinancialMath.kgToGrams(v) else kotlin.math.round(v).toLong().coerceAtLeast(0L)
    }
    val liveTotalBase = remember(parsedGrams, pricePerKgOrLiter) {
        FinancialMath.calculateWeightedTotalDouble(pricePerKgOrLiter, parsedGrams)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Scale, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("${product.name} — تحديد الوزن", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "سعر $bigLabel: ${FormatUtils.formatMoney(pricePerKgOrLiter / rate, currencySymbol)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useBigUnit,
                        onClick = {
                            if (useBigUnit) {
                                inputText = parsedGrams.toString()
                                useBigUnit = false
                            }
                        },
                        label = { Text("بالـ $smallLabel") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = useBigUnit,
                        onClick = {
                            if (!useBigUnit) {
                                inputText = FormatUtils.formatRawNumber(FinancialMath.gramsToKg(parsedGrams))
                                useBigUnit = true
                            }
                        },
                        label = { Text("بالـ $bigLabel") },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text(if (useBigUnit) "الكمية ($bigLabel)" else "الوزن ($smallLabel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weighted_amount_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presets = listOf(100L, 250L, 500L, 750L, 1000L, 2000L)
                    items(presets) { g ->
                        FilterChip(
                            selected = parsedGrams == g,
                            onClick = {
                                inputText = if (useBigUnit) {
                                    FormatUtils.formatRawNumber(FinancialMath.gramsToKg(g))
                                } else {
                                    g.toString()
                                }
                            },
                            label = { Text(FormatUtils.formatWeightDisplay(g, isLiquid)) }
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "السعر = ${FormatUtils.formatRawNumber(pricePerKgOrLiter / rate)} × $parsedGrams ÷ 1000",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "الإجمالي: ${FormatUtils.formatMoney(liveTotalBase / rate, currencySymbol)}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedGrams > 0L,
                onClick = { onConfirm(parsedGrams) },
                modifier = Modifier.testTag("confirm_weight_button")
            ) {
                Text("إضافة للسلة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun CustomerPickerDialog(
    customers: List<CustomerEntity>,
    selectedCustomer: CustomerEntity?,
    onSelect: (CustomerEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختيار الزبون", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Card(
                        onClick = { onSelect(null) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedCustomer == null) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            "زبون نقدي عام (بدون حساب)",
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(customers, key = { it.id }) { cust ->
                    Card(
                        onClick = { onSelect(cust) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedCustomer?.id == cust.id) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(cust.name, fontWeight = FontWeight.Bold)
                            Text(
                                "الذمة الحالية: ${FormatUtils.formatMoney(cust.currentDebt)} • ${cust.phone}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
