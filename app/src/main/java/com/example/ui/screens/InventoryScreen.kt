package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.sync.newUuid
import com.example.core.util.BarcodeScannerDialog
import com.example.core.util.FormatUtils
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ProductBarcodeEntity
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.PromotionDiscountType
import com.example.data.local.entities.PromotionEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.StockAuditEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.StockAuditLineInput
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.InventoryViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    viewModel: InventoryViewModel,
    modifier: Modifier = Modifier
) {
    val products by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val allProducts by viewModel.products.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val conversions by viewModel.conversions.collectAsStateWithLifecycle()
    val productBarcodes by viewModel.productBarcodes.collectAsStateWithLifecycle()
    val priceHistory by viewModel.priceHistory.collectAsStateWithLifecycle()
    val promotions by viewModel.promotions.collectAsStateWithLifecycle()
    val stockAudits by viewModel.stockAudits.collectAsStateWithLifecycle()
    val batches by viewModel.batches.collectAsStateWithLifecycle()
    val movements by viewModel.movements.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val onlyLowStock by viewModel.onlyLowStock.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var adjustProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var priceHistoryProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var showPromotionDialog by remember { mutableStateOf(false) }
    var showStockAuditDialog by remember { mutableStateOf(false) }

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.let { out ->
                viewModel.exportProductsToXlsx(out)
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.let { out ->
                viewModel.exportProductsToCsv(out)
            }
        }
    }

    val importExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveFileName(context, uri)
            context.contentResolver.openInputStream(uri)?.let { input ->
                viewModel.importProductsFromStream(input, fileName)
            }
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            when (selectedTab) {
                0 -> FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    modifier = Modifier.testTag("inventory_add_product_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة منتج")
                }
                2 -> FloatingActionButton(
                    onClick = { showBatchDialog = true },
                    modifier = Modifier.testTag("inventory_add_batch_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة دفعة صلاحية")
                }
                3 -> FloatingActionButton(
                    onClick = { showPromotionDialog = true },
                    modifier = Modifier.testTag("inventory_add_promo_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة عرض")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("المنتجات") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("التصنيفات والوحدات") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الصلاحية والدفعات") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("العروض") })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("الجرد والحركات") })
            }

            when (selectedTab) {
                0 -> ProductsTab(
                    searchQuery = searchQuery,
                    onlyLowStock = onlyLowStock,
                    products = products,
                    categories = categories,
                    units = units,
                    conversions = conversions,
                    productBarcodes = productBarcodes,
                    onSearchChange = viewModel::setSearchQuery,
                    onToggleLowStock = viewModel::toggleLowStockFilter,
                    onExportXlsx = { exportXlsxLauncher.launch("souqi_products.xlsx") },
                    onExportCsv = { exportCsvLauncher.launch("souqi_products.csv") },
                    onImportSpreadsheet = {
                        importExcelLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/csv",
                                "text/comma-separated-values",
                                "*/*"
                            )
                        )
                    },
                    onOpenStockAudit = { showStockAuditDialog = true },
                    onEditProduct = {
                        editingProduct = it
                        showProductDialog = true
                    },
                    onAdjustStock = { adjustProduct = it },
                    onViewPriceHistory = { priceHistoryProduct = it },
                    onDeleteProduct = { viewModel.deleteProduct(it.id) }
                )
                1 -> CategoriesUnitsTab(
                    categories = categories,
                    units = units,
                    onAddCategory = viewModel::addCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    onAddUnit = viewModel::addCustomUnit
                )
                2 -> BatchesExpiryTab(
                    batches = batches,
                    products = allProducts
                )
                3 -> PromotionsTab(
                    promotions = promotions,
                    products = allProducts,
                    categories = categories,
                    onDeletePromotion = viewModel::deletePromotion
                )
                4 -> AuditsAndMovementsTab(
                    audits = stockAudits,
                    movements = movements,
                    products = allProducts,
                    onOpenStockAudit = { showStockAuditDialog = true }
                )
            }
        }
    }

    if (showProductDialog) {
        val existing = editingProduct
        val existingConvs = if (existing != null) conversions.filter { it.productId == existing.id } else emptyList()
        val existingExtras = if (existing != null) {
            productBarcodes.filter { it.productId == existing.id }.map { it.barcode }
        } else emptyList()

        ProductEditorDialog(
            existing = existing,
            existingConversions = existingConvs,
            existingExtraBarcodes = existingExtras,
            categories = categories,
            units = units,
            onDismiss = { showProductDialog = false },
            onSave = { name, barcode, catId, unitId, buyPrice, sellPrice, wholesalePrice, stock, minAlert, trackExp, isWeighted, isQuick, plu, imgUri, convs, extras ->
                viewModel.saveProduct(
                    existingId = existing?.id,
                    name = name,
                    barcode = barcode,
                    categoryId = catId,
                    baseUnitId = unitId,
                    purchasePrice = buyPrice,
                    salePrice = sellPrice,
                    currentStock = stock,
                    minStockAlert = minAlert,
                    trackExpiry = trackExp,
                    imageUri = imgUri,
                    conversions = convs,
                    wholesalePrice = wholesalePrice,
                    isWeighted = isWeighted,
                    isQuickAccess = isQuick,
                    scalePluCode = plu,
                    extraBarcodes = extras
                )
                showProductDialog = false
            }
        )
    }

    adjustProduct?.let { prod ->
        StockAdjustmentDialog(
            product = prod,
            onDismiss = { adjustProduct = null },
            onConfirm = { delta, type, notes ->
                viewModel.adjustStock(prod.id, delta, type, notes)
                adjustProduct = null
            }
        )
    }

    priceHistoryProduct?.let { prod ->
        val logs = priceHistory.filter { it.productId == prod.id }
        AlertDialog(
            onDismissRequest = { priceHistoryProduct = null },
            title = { Text("سجل أسعار الشراء: ${prod.name}", fontWeight = FontWeight.Bold) },
            text = {
                if (logs.isEmpty()) {
                    Text("لم يتغير سعر الشراء لهذا المنتج منذ إضافته.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(logs, key = { it.id }) { h ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${FormatUtils.formatMoney(h.oldPurchasePrice)} -> ${FormatUtils.formatMoney(h.newPurchasePrice)}",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${h.supplierNameSnapshot ?: "تعديل مباشر"} • ${FormatUtils.formatDateTime(h.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { priceHistoryProduct = null }) { Text("إغلاق") } }
        )
    }

    if (showBatchDialog) {
        AddBatchDialog(
            products = allProducts,
            onDismiss = { showBatchDialog = false },
            onSave = { prodId, batchNo, prodDate, expDate, qty, cost ->
                viewModel.addBatch(prodId, batchNo, prodDate, expDate, qty, cost)
                showBatchDialog = false
            }
        )
    }

    if (showPromotionDialog) {
        AddPromotionDialog(
            products = allProducts,
            categories = categories,
            onDismiss = { showPromotionDialog = false },
            onSave = { promo ->
                viewModel.savePromotion(promo)
                showPromotionDialog = false
            }
        )
    }

    if (showStockAuditDialog) {
        StockAuditDialog(
            products = allProducts,
            onDismiss = { showStockAuditDialog = false },
            onApply = { title, lines, notes ->
                viewModel.applyStockAudit(title, lines, notes)
                showStockAuditDialog = false
            }
        )
    }
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String {
    var name = uri.lastPathSegment.orEmpty()
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = cursor.getString(idx) ?: name
            }
        }
    }
    return name
}

@Composable
private fun ProductsTab(
    searchQuery: String,
    onlyLowStock: Boolean,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    conversions: List<ProductUnitConversionEntity>,
    productBarcodes: List<ProductBarcodeEntity>,
    onSearchChange: (String) -> Unit,
    onToggleLowStock: () -> Unit,
    onExportXlsx: () -> Unit,
    onExportCsv: () -> Unit,
    onImportSpreadsheet: () -> Unit,
    onOpenStockAudit: () -> Unit,
    onEditProduct: (ProductEntity) -> Unit,
    onAdjustStock: (ProductEntity) -> Unit,
    onViewPriceHistory: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("بحث بالاسم أو الباركود أو PLU...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = onlyLowStock,
                onClick = onToggleLowStock,
                label = { Text("المنخفضة") },
                leadingIcon = { Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        // Commercial Bulk Tools: Excel Export/Import + Stock Audit
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedButton(
                    onClick = onOpenStockAudit,
                    modifier = Modifier.testTag("inventory_stock_audit_button")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("جرد شامل")
                }
            }
            item {
                OutlinedButton(
                    onClick = onExportXlsx,
                    modifier = Modifier.testTag("inventory_export_xlsx_button")
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تصدير Excel")
                }
            }
            item {
                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier.testTag("inventory_export_csv_button")
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تصدير CSV")
                }
            }
            item {
                OutlinedButton(
                    onClick = onImportSpreadsheet,
                    modifier = Modifier.testTag("inventory_import_excel_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("استيراد Excel/CSV")
                }
            }
        }

        if (products.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Default.Inventory2,
                title = "لا توجد منتجات",
                subtitle = "اضغط على زر (+) لإضافة منتج جديد أو استورد من ملف Excel."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(products, key = { it.id }) { prod ->
                    val catName = categories.firstOrNull { it.id == prod.categoryId }?.name ?: "عام"
                    val unitName = units.firstOrNull { it.id == prod.baseUnitId }?.symbol ?: "قطعة"
                    val convCount = conversions.count { it.productId == prod.id }
                    val extraBarcodeCount = productBarcodes.count { it.productId == prod.id }
                    val isLow = prod.currentStock <= prod.minStockAlert

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isLow) AlertRed.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!prod.imageUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = prod.imageUri,
                                    contentDescription = prod.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (prod.isWeighted) Icons.Default.Scale else Icons.Default.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(prod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (prod.isQuickAccess) {
                                        Icon(Icons.Default.Bolt, contentDescription = "سريع", tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("$catName • شراء: ${FormatUtils.formatMoney(prod.purchasePrice)} • بيع: ${FormatUtils.formatMoney(prod.salePrice)}")
                                        if (prod.wholesalePrice > 0.0) {
                                            append(" • جملة: ${FormatUtils.formatMoney(prod.wholesalePrice)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        StatusPill(
                                            text = "المخزون: ${FormatUtils.formatQty(prod.currentStock)} $unitName",
                                            color = if (isLow) AlertRed else EmeraldSuccess
                                        )
                                    }
                                    if (prod.isWeighted) {
                                        item { StatusPill(text = "بالوزن", color = MaterialTheme.colorScheme.primary) }
                                    }
                                    if (convCount > 0) {
                                        item { StatusPill(text = "$convCount وحدة", color = MaterialTheme.colorScheme.primary) }
                                    }
                                    if (extraBarcodeCount > 0) {
                                        item { StatusPill(text = "+$extraBarcodeCount باركود", color = MaterialTheme.colorScheme.primary) }
                                    }
                                }
                            }

                            Column {
                                IconButton(onClick = { onAdjustStock(prod) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Tune, contentDescription = "تسوية المخزون / تالف", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onViewPriceHistory(prod) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.PriceChange, contentDescription = "سجل الأسعار", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onEditProduct(prod) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteProduct(prod) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoriesUnitsTab(
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onAddUnit: (String, String) -> Unit
) {
    var catInput by remember { mutableStateOf("") }
    var unitNameInput by remember { mutableStateOf("") }
    var unitSymbolInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("التصنيفات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = catInput,
                    onValueChange = { catInput = it },
                    label = { Text("تصنيف جديد") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (catInput.isNotBlank()) {
                        onAddCategory(catInput)
                        catInput = ""
                    }
                }) { Text("إضافة") }
            }
        }

        items(categories, key = { it.id }) { cat ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(cat.name, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = { onDeleteCategory(cat.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text("وحدات القياس والبيع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = unitNameInput,
                    onValueChange = { unitNameInput = it },
                    label = { Text("اسم الوحدة (مثال: شدة)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unitSymbolInput,
                    onValueChange = { unitSymbolInput = it },
                    label = { Text("الرمز") },
                    singleLine = true,
                    modifier = Modifier.width(88.dp)
                )
                Button(onClick = {
                    if (unitNameInput.isNotBlank()) {
                        onAddUnit(unitNameInput, unitSymbolInput)
                        unitNameInput = ""
                        unitSymbolInput = ""
                    }
                }) { Text("إضافة") }
            }
        }

        items(units, key = { it.id }) { u ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${u.name} (${u.symbol})", fontWeight = FontWeight.SemiBold)
                    StatusPill(
                        text = if (u.isBaseUnit) "وحدة قياس" else "وحدة تعبئة/مخصصة",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchesExpiryTab(
    batches: List<ProductBatchEntity>,
    products: List<ProductEntity>
) {
    val now = System.currentTimeMillis()
    val twoWeeks = now + 14 * 86_400_000L

    if (batches.isEmpty()) {
        EmptyStatePanel(
            icon = Icons.Default.EventAvailable,
            title = "لا توجد دفعات صلاحية مسجلة",
            subtitle = "أضف دفعة من زر (+) أو عبر فاتورة شراء لتفعيل تتبع الصلاحية وصرف الأقرب انتهاءً (FEFO)."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(batches, key = { it.id }) { batch ->
                val prodName = products.firstOrNull { it.id == batch.productId }?.name ?: "منتج"
                val isExpired = batch.expiryDate <= now
                val isSoon = !isExpired && batch.expiryDate <= twoWeeks
                val statusColor = when {
                    isExpired -> AlertRed
                    isSoon -> WarningAmber
                    else -> EmeraldSuccess
                }
                val statusLabel = when {
                    isExpired -> "منتهي الصلاحية"
                    isSoon -> "قريب الانتهاء"
                    else -> "صالح"
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(prodName, fontWeight = FontWeight.Bold)
                            Text(
                                "دفعة: ${batch.batchNumber} • الانتهاء: ${FormatUtils.formatDate(batch.expiryDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "المتبقي: ${FormatUtils.formatQty(batch.remainingQuantity)} من ${FormatUtils.formatQty(batch.initialQuantity)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        StatusPill(text = statusLabel, color = statusColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun PromotionsTab(
    promotions: List<PromotionEntity>,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    onDeletePromotion: (String) -> Unit
) {
    if (promotions.isEmpty()) {
        EmptyStatePanel(
            icon = Icons.Default.LocalOffer,
            title = "لا توجد عروض ترويجية",
            subtitle = "اضغط على (+) لإضافة خصم نسبة أو مبلغ على منتج أو تصنيف يطبق تلقائياً في الكاشير."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(promotions, key = { it.id }) { promo ->
                val targetName = when {
                    promo.productId != null -> products.firstOrNull { it.id == promo.productId }?.name ?: "منتج"
                    promo.categoryId != null -> "تصنيف: ${categories.firstOrNull { it.id == promo.categoryId }?.name ?: ""}"
                    else -> "جميع المنتجات"
                }
                val valStr = if (promo.discountType == PromotionDiscountType.PERCENTAGE) {
                    "${FormatUtils.formatRawNumber(promo.discountValue)}%"
                } else {
                    FormatUtils.formatMoney(promo.discountValue)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(promo.title, fontWeight = FontWeight.Bold)
                            Text("$targetName • أقل كمية: ${FormatUtils.formatQty(promo.minQuantity)}", style = MaterialTheme.typography.bodySmall)
                            StatusPill(text = "خصم $valStr", color = EmeraldSuccess)
                        }
                        IconButton(onClick = { onDeletePromotion(promo.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف العرض", tint = AlertRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditsAndMovementsTab(
    audits: List<StockAuditEntity>,
    movements: List<StockMovementEntity>,
    products: List<ProductEntity>,
    onOpenStockAudit: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("عمليات الجرد المطبّقة (${audits.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Button(onClick = onOpenStockAudit) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("بدء جرد")
                }
            }
        }

        items(audits.take(10), key = { it.id }) { a ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.title, fontWeight = FontWeight.Bold)
                        Text("${a.totalItemsCounted} صنف • ${FormatUtils.formatDateTime(a.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    }
                    StatusPill(
                        text = "فارق: ${FormatUtils.formatMoney(a.totalVarianceValue)}",
                        color = if (a.totalVarianceValue < 0) AlertRed else EmeraldSuccess
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("سجل حركات المخزون والتالف", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (movements.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.History,
                    title = "سجل حركات المخزون فارغ",
                    subtitle = "تُسجل هنا كل عمليات البيع، الشراء، الجرد، التالف والمرتجعات تلقائياً."
                )
            }
        } else {
            items(movements, key = { it.id }) { m ->
                val prodName = products.firstOrNull { it.id == m.productId }?.name ?: "منتج"
                val typeAr = when (m.movementType) {
                    StockMovementType.SALE -> "بيع"
                    StockMovementType.PURCHASE -> "شراء"
                    StockMovementType.STOCK_IN -> "إدخال مخزون"
                    StockMovementType.STOCK_OUT -> "سحب مخزون"
                    StockMovementType.AUDIT_ADJUSTMENT -> "جرد وتسوية"
                    StockMovementType.RETURN_IN -> "مرتجع مبيعات"
                    StockMovementType.PURCHASE_RETURN_OUT -> "مرتجع مشتريات"
                    StockMovementType.DAMAGED -> "منتج تالف"
                }
                val isPositive = m.quantityDelta >= 0
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prodName, fontWeight = FontWeight.Bold)
                            Text(
                                "$typeAr • ${FormatUtils.formatDateTime(m.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (m.notes.isNotBlank()) {
                                Text(m.notes, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        StatusPill(
                            text = "${if (isPositive) "+" else ""}${FormatUtils.formatQty(m.quantityDelta)}",
                            color = if (isPositive) EmeraldSuccess else AlertRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductEditorDialog(
    existing: ProductEntity?,
    existingConversions: List<ProductUnitConversionEntity>,
    existingExtraBarcodes: List<String>,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        barcode: String?,
        catId: String?,
        unitId: String,
        buyPrice: Double,
        sellPrice: Double,
        wholesalePrice: Double,
        stock: Double,
        minAlert: Double,
        trackExp: Boolean,
        isWeighted: Boolean,
        isQuickAccess: Boolean,
        pluCode: String?,
        imageUri: String?,
        conversions: List<ProductUnitConversionEntity>,
        extraBarcodes: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: "") }
    var selectedCatId by remember { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id) }
    var selectedUnitId by remember { mutableStateOf(existing?.baseUnitId ?: units.firstOrNull()?.id ?: "unit-piece") }
    var purchasePrice by remember { mutableStateOf(existing?.purchasePrice?.let { FormatUtils.formatRawNumber(it) } ?: "") }
    var salePrice by remember { mutableStateOf(existing?.salePrice?.let { FormatUtils.formatRawNumber(it) } ?: "") }
    var wholesalePrice by remember { mutableStateOf(existing?.wholesalePrice?.takeIf { it > 0 }?.let { FormatUtils.formatRawNumber(it) } ?: "") }
    var stock by remember { mutableStateOf(existing?.currentStock?.let { FormatUtils.formatRawNumber(it) } ?: "0") }
    var minAlert by remember { mutableStateOf(existing?.minStockAlert?.let { FormatUtils.formatRawNumber(it) } ?: "5") }
    var trackExpiry by remember { mutableStateOf(existing?.trackExpiry ?: false) }
    var isWeighted by remember { mutableStateOf(existing?.isWeighted ?: false) }
    var isQuickAccess by remember { mutableStateOf(existing?.isQuickAccess ?: false) }
    var pluCode by remember { mutableStateOf(existing?.scalePluCode ?: "") }
    var imageUri by remember { mutableStateOf(existing?.imageUri) }
    var scanTarget by remember { mutableStateOf<String?>(null) } // "primary" or "extra"

    val extraBarcodesList = remember { mutableStateListOf<String>().apply { addAll(existingExtraBarcodes) } }
    var newExtraBarcode by remember { mutableStateOf("") }

    val conversionsList = remember { mutableStateListOf<ProductUnitConversionEntity>().apply { addAll(existingConversions) } }
    var convUnitName by remember { mutableStateOf("كرتونة") }
    var convFactor by remember { mutableStateOf("12") }
    var convSalePrice by remember { mutableStateOf("") }

    var catMenu by remember { mutableStateOf(false) }
    var unitMenu by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val dir = File(context.filesDir, "product_images").apply { if (!exists()) mkdirs() }
            val dest = File(dir, "prod_${System.currentTimeMillis()}.jpg")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                imageUri = dest.absolutePath
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة منتج جديد" else "تعديل المنتج", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (imageUri == null) "صورة المنتج" else "تغيير الصورة")
                        }
                        if (imageUri != null) {
                            AsyncImage(
                                model = imageUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المنتج *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = { barcode = it },
                            label = { Text("الباركود الأساسي") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { scanTarget = "primary" }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "مسح الباركود")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newExtraBarcode,
                            onValueChange = { newExtraBarcode = it },
                            label = { Text("باركود إضافي") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { scanTarget = "extra" }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "مسح إضافي")
                        }
                        IconButton(onClick = {
                            val code = newExtraBarcode.trim()
                            if (code.isNotEmpty() && code !in extraBarcodesList) {
                                extraBarcodesList.add(code)
                                newExtraBarcode = ""
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "إضافة باركود")
                        }
                    }
                }
                items(extraBarcodesList) { code ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("• باركود إضافي: $code", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { extraBarcodesList.remove(code) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            val catName = categories.firstOrNull { it.id == selectedCatId }?.name ?: "اختر التصنيف"
                            OutlinedButton(onClick = { catMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(catName)
                            }
                            DropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                                categories.forEach { c ->
                                    DropdownMenuItem(text = { Text(c.name) }, onClick = { selectedCatId = c.id; catMenu = false })
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            val uName = units.firstOrNull { it.id == selectedUnitId }?.name ?: "قطعة"
                            OutlinedButton(onClick = { unitMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("الوحدة: $uName")
                            }
                            DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                                units.forEach { u ->
                                    DropdownMenuItem(text = { Text(u.name) }, onClick = {
                                        selectedUnitId = u.id
                                        if (u.id in setOf("unit-kg", "unit-liter")) isWeighted = true
                                        unitMenu = false
                                    })
                                }
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = purchasePrice,
                            onValueChange = { purchasePrice = it },
                            label = { Text("سعر الشراء") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = salePrice,
                            onValueChange = { salePrice = it },
                            label = { Text(if (isWeighted) "سعر الكيلو/اللتر" else "سعر البيع") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = wholesalePrice,
                        onValueChange = { wholesalePrice = it },
                        label = { Text("سعر الجملة (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stock,
                            onValueChange = { stock = it },
                            label = { Text("الكمية الحالية") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minAlert,
                            onValueChange = { minAlert = it },
                            label = { Text("الحد الأدنى") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isWeighted, onCheckedChange = { isWeighted = it })
                        Text("منتج يباع بالوزن / اللتر (حساب تلقائي بالغرام)")
                    }
                    if (isWeighted) {
                        OutlinedTextField(
                            value = pluCode,
                            onValueChange = { pluCode = it },
                            label = { Text("رمز الميزان الإلكتروني (PLU اختياري)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isQuickAccess, onCheckedChange = { isQuickAccess = it })
                        Text("إظهار في شريط الوصول السريع بالكاشير")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = trackExpiry, onCheckedChange = { trackExpiry = it })
                        Text("تفعيل تتبع تواريخ الصلاحية (FEFO)")
                    }
                }
                item {
                    HorizontalDivider()
                    Text("وحدات البيع الإضافية (مثل: كرتونة = 12 قطعة)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = convUnitName, onValueChange = { convUnitName = it }, label = { Text("الوحدة") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = convFactor, onValueChange = { convFactor = it }, label = { Text("المعامل") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.width(72.dp))
                        OutlinedTextField(value = convSalePrice, onValueChange = { convSalePrice = it }, label = { Text("السعر") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    TextButton(onClick = {
                        val factor = convFactor.toDoubleOrNull() ?: 1.0
                        val price = convSalePrice.toDoubleOrNull() ?: ((salePrice.toDoubleOrNull() ?: 0.0) * factor)
                        if (convUnitName.isNotBlank() && factor > 0) {
                            val matchedUnit = units.firstOrNull { it.name == convUnitName.trim() }?.id ?: selectedUnitId
                            val buy = (purchasePrice.toDoubleOrNull() ?: 0.0) * factor
                            conversionsList.add(
                                ProductUnitConversionEntity(
                                    id = newUuid(),
                                    productId = existing?.id ?: "",
                                    unitId = matchedUnit,
                                    unitName = convUnitName.trim(),
                                    factorToBase = factor,
                                    salePrice = price,
                                    purchasePrice = buy
                                )
                            )
                        }
                    }) { Text("+ إضافة وحدة تحويل") }
                }
                items(conversionsList, key = { it.id }) { conv ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${conv.unitName} = ${FormatUtils.formatQty(conv.factorToBase)} • بيع: ${FormatUtils.formatMoney(conv.salePrice)}")
                        IconButton(onClick = { conversionsList.remove(conv) }) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name,
                            barcode,
                            selectedCatId,
                            selectedUnitId,
                            purchasePrice.toDoubleOrNull() ?: 0.0,
                            salePrice.toDoubleOrNull() ?: 0.0,
                            wholesalePrice.toDoubleOrNull() ?: 0.0,
                            stock.toDoubleOrNull() ?: 0.0,
                            minAlert.toDoubleOrNull() ?: 5.0,
                            trackExpiry,
                            isWeighted,
                            isQuickAccess,
                            pluCode,
                            imageUri,
                            conversionsList.toList(),
                            extraBarcodesList.toList()
                        )
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )

    scanTarget?.let { target ->
        BarcodeScannerDialog(
            allowContinuousMode = false,
            onBarcodeDetected = { code ->
                if (target == "primary") barcode = code
                else if (code.isNotBlank() && code !in extraBarcodesList) extraBarcodesList.add(code)
                scanTarget = null
            },
            onDismiss = { scanTarget = null }
        )
    }
}

@Composable
private fun StockAdjustmentDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onConfirm: (deltaBase: Double, type: StockMovementType, notes: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(StockMovementType.STOCK_IN) }

    val types = listOf(
        StockMovementType.STOCK_IN to "إضافة مخزون (+)",
        StockMovementType.STOCK_OUT to "سحب مخزون (-)",
        StockMovementType.AUDIT_ADJUSTMENT to "تسوية جرد (الكمية الفعلية)",
        StockMovementType.DAMAGED to "منتج تالف / هالك (-)"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل مخزون: ${product.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الرصيد الحالي: ${FormatUtils.formatQty(product.currentStock)}")
                types.forEach { (type, label) ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = {
                        Text(if (selectedType == StockMovementType.AUDIT_ADJUSTMENT) "الرصيد الفعلي بعد الجرد" else "الكمية")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات / السبب") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val q = qtyText.toDoubleOrNull() ?: return@Button
                val delta = when (selectedType) {
                    StockMovementType.STOCK_IN -> kotlin.math.abs(q)
                    StockMovementType.STOCK_OUT, StockMovementType.DAMAGED -> -kotlin.math.abs(q)
                    StockMovementType.AUDIT_ADJUSTMENT -> q - product.currentStock
                    else -> q
                }
                onConfirm(delta, selectedType, notes)
            }) { Text("تطبيق") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddBatchDialog(
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onSave: (productId: String, batchNo: String, prodDate: Long?, expDate: Long, qty: Double, cost: Double) -> Unit
) {
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var prodMenu by remember { mutableStateOf(false) }
    var batchNo by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf(selectedProduct?.purchasePrice?.let { FormatUtils.formatQty(it) } ?: "") }
    var expDateText by remember { mutableStateOf("") }
    var prodDateText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة دفعة صلاحية", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { prodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedProduct?.name ?: "اختر المنتج")
                    }
                    DropdownMenu(expanded = prodMenu, onDismissRequest = { prodMenu = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                selectedProduct = p
                                costText = FormatUtils.formatQty(p.purchasePrice)
                                prodMenu = false
                            })
                        }
                    }
                }
                OutlinedTextField(value = batchNo, onValueChange = { batchNo = it }, label = { Text("رقم الدفعة (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("التكلفة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = prodDateText, onValueChange = { prodDateText = it }, label = { Text("تاريخ الإنتاج (YYYY-MM-DD اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = expDateText, onValueChange = { expDateText = it }, label = { Text("تاريخ الانتهاء (YYYY-MM-DD) *") }, placeholder = { Text("2027-06-30") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = selectedProduct ?: return@Button
                val q = qtyText.toDoubleOrNull() ?: return@Button
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val expMillis = runCatching { sdf.parse(expDateText.trim())?.time }.getOrNull()
                    ?: (System.currentTimeMillis() + 90 * 86_400_000L)
                val prodMillis = prodDateText.trim().takeIf { it.isNotEmpty() }?.let { runCatching { sdf.parse(it)?.time }.getOrNull() }
                onSave(p.id, batchNo, prodMillis, expMillis, q, costText.toDoubleOrNull() ?: p.purchasePrice)
            }) { Text("حفظ الدفعة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AddPromotionDialog(
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (PromotionEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var targetCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var discountType by remember { mutableStateOf(PromotionDiscountType.PERCENTAGE) }
    var discountValue by remember { mutableStateOf("10") }
    var minQty by remember { mutableStateOf("1") }
    var prodMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة عرض أو خصم تلقائي", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان العرض *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    val label = targetProduct?.name ?: targetCategory?.name?.let { "تصنيف: $it" } ?: "الكل (جميع المنتجات)"
                    OutlinedButton(onClick = { prodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("النطاق: $label")
                    }
                    DropdownMenu(expanded = prodMenu, onDismissRequest = { prodMenu = false }) {
                        DropdownMenuItem(text = { Text("جميع المنتجات") }, onClick = {
                            targetProduct = null; targetCategory = null; prodMenu = false
                        })
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text("تصنيف: ${cat.name}") }, onClick = {
                                targetProduct = null; targetCategory = cat; prodMenu = false
                            })
                        }
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text("منتج: ${p.name}") }, onClick = {
                                targetProduct = p; targetCategory = null; prodMenu = false
                            })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discountType == PromotionDiscountType.PERCENTAGE,
                        onClick = { discountType = PromotionDiscountType.PERCENTAGE },
                        label = { Text("نسبة %") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = discountType == PromotionDiscountType.FIXED_AMOUNT,
                        onClick = { discountType = PromotionDiscountType.FIXED_AMOUNT },
                        label = { Text("مبلغ ثابت") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = discountValue, onValueChange = { discountValue = it }, label = { Text("قيمة الخصم") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minQty, onValueChange = { minQty = it }, label = { Text("أقل كمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && (discountValue.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    onSave(
                        PromotionEntity(
                            id = newUuid(),
                            title = title.trim(),
                            productId = targetProduct?.id,
                            categoryId = targetCategory?.id,
                            discountType = discountType,
                            discountValue = discountValue.toDoubleOrNull() ?: 0.0,
                            minQuantity = minQty.toDoubleOrNull() ?: 1.0
                        )
                    )
                }
            ) { Text("حفظ العرض") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun StockAuditDialog(
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onApply: (title: String, lines: List<StockAuditLineInput>, notes: String) -> Unit
) {
    var title by remember { mutableStateOf("جرد مخزون ${FormatUtils.formatDate(System.currentTimeMillis())}") }
    var notes by remember { mutableStateOf("") }
    val countedMap = remember {
        mutableStateMapOf<String, String>().apply {
            products.forEach { put(it.id, FormatUtils.formatRawNumber(it.currentStock)) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("جرد المخزون الشامل", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.height(380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم الجرد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }
                items(products, key = { it.id }) { p ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.SemiBold)
                            Text("المتوقع: ${FormatUtils.formatQty(p.currentStock)}", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedTextField(
                            value = countedMap[p.id] ?: "",
                            onValueChange = { countedMap[p.id] = it },
                            label = { Text("الفعلي") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(100.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = products.isNotEmpty(),
                onClick = {
                    val lines = products.map { p ->
                        val counted = countedMap[p.id]?.toDoubleOrNull() ?: p.currentStock
                        StockAuditLineInput(
                            productId = p.id,
                            productName = p.name,
                            expectedStock = p.currentStock,
                            countedStock = counted,
                            unitCost = p.purchasePrice
                        )
                    }
                    onApply(title, lines, notes)
                }
            ) { Text("اعتماد الجرد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
