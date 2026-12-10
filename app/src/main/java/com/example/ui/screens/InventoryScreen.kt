package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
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
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.UnitEntity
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
    var showBatchDialog by remember { mutableStateOf(false) }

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
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("المنتجات") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("التصنيفات والوحدات") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الصلاحية والدفعات") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("سجل الحركة") })
            }

            when (selectedTab) {
                0 -> ProductsTab(
                    searchQuery = searchQuery,
                    onlyLowStock = onlyLowStock,
                    products = products,
                    categories = categories,
                    units = units,
                    conversions = conversions,
                    onSearchChange = viewModel::setSearchQuery,
                    onToggleLowStock = viewModel::toggleLowStockFilter,
                    onEditProduct = {
                        editingProduct = it
                        showProductDialog = true
                    },
                    onAdjustStock = { adjustProduct = it },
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
                3 -> MovementsTab(
                    movements = movements,
                    products = allProducts
                )
            }
        }
    }

    if (showProductDialog) {
        val existing = editingProduct
        val existingConvs = if (existing != null) conversions.filter { it.productId == existing.id } else emptyList()
        ProductEditorDialog(
            existing = existing,
            existingConversions = existingConvs,
            categories = categories,
            units = units,
            onDismiss = { showProductDialog = false },
            onSave = { name, barcode, catId, unitId, buyPrice, sellPrice, stock, minAlert, trackExp, imgUri, convs ->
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
                    conversions = convs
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
}

@Composable
private fun ProductsTab(
    searchQuery: String,
    onlyLowStock: Boolean,
    products: List<ProductEntity>,
    categories: List<CategoryEntity>,
    units: List<UnitEntity>,
    conversions: List<ProductUnitConversionEntity>,
    onSearchChange: (String) -> Unit,
    onToggleLowStock: () -> Unit,
    onEditProduct: (ProductEntity) -> Unit,
    onAdjustStock: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("بحث بالاسم أو الباركود...") },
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

        if (products.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Default.Inventory2,
                title = "لا توجد منتجات",
                subtitle = "اضغط على زر (+) لإضافة منتج جديد مع الباركود والوحدات."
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
                    val isLow = prod.currentStock <= prod.minStockAlert

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isLow) AlertRed.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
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
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(prod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "$catName • شراء: ${FormatUtils.formatMoney(prod.purchasePrice)} • بيع: ${FormatUtils.formatMoney(prod.salePrice)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = "المخزون: ${FormatUtils.formatQty(prod.currentStock)} $unitName",
                                        color = if (isLow) AlertRed else EmeraldSuccess
                                    )
                                    if (convCount > 0) {
                                        StatusPill(text = "$convCount وحدة بيع", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }

                            Column {
                                IconButton(onClick = { onAdjustStock(prod) }) {
                                    Icon(Icons.Default.Tune, contentDescription = "تسوية المخزون", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onEditProduct(prod) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل")
                                }
                                IconButton(onClick = { onDeleteProduct(prod) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed)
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
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
private fun MovementsTab(
    movements: List<com.example.data.local.entities.StockMovementEntity>,
    products: List<ProductEntity>
) {
    if (movements.isEmpty()) {
        EmptyStatePanel(
            icon = Icons.Default.History,
            title = "سجل حركات المخزون فارغ",
            subtitle = "تُسجل هنا كل عمليات البيع، الشراء، الجرد، التالف والمرتجعات تلقائياً."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
        stock: Double,
        minAlert: Double,
        trackExp: Boolean,
        imageUri: String?,
        conversions: List<ProductUnitConversionEntity>
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: "") }
    var selectedCatId by remember { mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id) }
    var selectedUnitId by remember { mutableStateOf(existing?.baseUnitId ?: units.firstOrNull()?.id ?: "unit-piece") }
    var purchasePrice by remember { mutableStateOf(existing?.purchasePrice?.let { FormatUtils.formatQty(it) } ?: "") }
    var salePrice by remember { mutableStateOf(existing?.salePrice?.let { FormatUtils.formatQty(it) } ?: "") }
    var stock by remember { mutableStateOf(existing?.currentStock?.let { FormatUtils.formatQty(it) } ?: "0") }
    var minAlert by remember { mutableStateOf(existing?.minStockAlert?.let { FormatUtils.formatQty(it) } ?: "5") }
    var trackExpiry by remember { mutableStateOf(existing?.trackExpiry ?: false) }
    var imageUri by remember { mutableStateOf(existing?.imageUri) }
    var showScanner by remember { mutableStateOf(false) }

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
            // Persist locally into app filesDir so backup & offline display always work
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
                modifier = Modifier.height(440.dp),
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
                            label = { Text("الباركود") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showScanner = true }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "مسح الباركود")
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
                                    DropdownMenuItem(text = { Text(u.name) }, onClick = { selectedUnitId = u.id; unitMenu = false })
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
                            label = { Text("سعر البيع") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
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
                        Checkbox(checked = trackExpiry, onCheckedChange = { trackExpiry = it })
                        Text("تفعيل تتبع تواريخ الصلاحية (FEFO)")
                    }
                }
                item {
                    Text("وحدات البيع الإضافية (مثل: كرتونة = 12 قطعة)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = convUnitName,
                            onValueChange = { convUnitName = it },
                            label = { Text("الوحدة") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = convFactor,
                            onValueChange = { convFactor = it },
                            label = { Text("المعامل") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.width(72.dp)
                        )
                        OutlinedTextField(
                            value = convSalePrice,
                            onValueChange = { convSalePrice = it },
                            label = { Text("السعر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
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
                            stock.toDoubleOrNull() ?: 0.0,
                            minAlert.toDoubleOrNull() ?: 5.0,
                            trackExpiry,
                            imageUri,
                            conversionsList.toList()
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

    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeDetected = {
                barcode = it
                showScanner = false
            },
            onDismiss = { showScanner = false }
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
        StockMovementType.DAMAGED to "منتج تالف (-)"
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
                OutlinedTextField(
                    value = batchNo,
                    onValueChange = { batchNo = it },
                    label = { Text("رقم الدفعة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("الكمية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("التكلفة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = prodDateText,
                    onValueChange = { prodDateText = it },
                    label = { Text("تاريخ الإنتاج (YYYY-MM-DD اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = expDateText,
                    onValueChange = { expDateText = it },
                    label = { Text("تاريخ الانتهاء (YYYY-MM-DD) *") },
                    placeholder = { Text("2027-06-30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = selectedProduct ?: return@Button
                val q = qtyText.toDoubleOrNull() ?: return@Button
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val expMillis = runCatching { sdf.parse(expDateText.trim())?.time }.getOrNull()
                    ?: (System.currentTimeMillis() + 90 * 86_400_000L)
                val prodMillis = prodDateText.trim().takeIf { it.isNotEmpty() }?.let {
                    runCatching { sdf.parse(it)?.time }.getOrNull()
                }
                onSave(p.id, batchNo, prodMillis, expMillis, q, costText.toDoubleOrNull() ?: p.purchasePrice)
            }) { Text("حفظ الدفعة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
