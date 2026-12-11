package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.sync.newUuid
import com.example.core.util.ExcelWorkbookHelper
import com.example.core.util.FinancialMath
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.MeasurementType
import com.example.data.local.entities.ProductBarcodeEntity
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.PromotionEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.ScaleBarcodeConfigEntity
import com.example.data.local.entities.StockAuditEntity
import com.example.data.local.entities.StockAuditItemEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.StockAuditLineInput
import com.example.domain.repository.InventoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

class InventoryViewModel(
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _onlyLowStock = MutableStateFlow(false)
    val onlyLowStock: StateFlow<Boolean> = _onlyLowStock.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val products: StateFlow<List<ProductEntity>> = inventoryRepository.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredProducts: StateFlow<List<ProductEntity>> = combine(
        products,
        _searchQuery,
        _onlyLowStock
    ) { list, q, lowOnly ->
        val clean = q.trim().lowercase()
        list.filter { p ->
            val matchQ = clean.isEmpty() ||
                p.name.lowercase().contains(clean) ||
                (p.barcode?.lowercase()?.contains(clean) == true) ||
                (p.scalePluCode?.lowercase()?.contains(clean) == true)
            val matchLow = !lowOnly || p.currentStock <= p.minStockAlert
            matchQ && matchLow
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = inventoryRepository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val units: StateFlow<List<UnitEntity>> = inventoryRepository.observeUnits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversions: StateFlow<List<ProductUnitConversionEntity>> = inventoryRepository.observeAllConversions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productBarcodes: StateFlow<List<ProductBarcodeEntity>> = inventoryRepository.observeAllProductBarcodes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val priceHistory: StateFlow<List<PurchasePriceHistoryEntity>> = inventoryRepository.observePurchasePriceHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val promotions: StateFlow<List<PromotionEntity>> = inventoryRepository.observePromotions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scaleConfigs: StateFlow<List<ScaleBarcodeConfigEntity>> = inventoryRepository.observeScaleConfigs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockAudits: StateFlow<List<StockAuditEntity>> = inventoryRepository.observeStockAudits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val batches: StateFlow<List<ProductBatchEntity>> = inventoryRepository.observeAllBatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val movements: StateFlow<List<StockMovementEntity>> = inventoryRepository.observeRecentMovements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeAuditItems(auditId: String): Flow<List<StockAuditItemEntity>> =
        inventoryRepository.observeStockAuditItems(auditId)

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleLowStockFilter() {
        _onlyLowStock.value = !_onlyLowStock.value
    }

    fun clearMessage() {
        _message.value = null
    }

    fun saveProduct(
        existingId: String?,
        name: String,
        barcode: String?,
        categoryId: String?,
        baseUnitId: String,
        purchasePrice: Double,
        salePrice: Double,
        currentStock: Double,
        minStockAlert: Double,
        trackExpiry: Boolean,
        imageUri: String?,
        conversions: List<ProductUnitConversionEntity>,
        wholesalePrice: Double = 0.0,
        isWeighted: Boolean = false,
        isQuickAccess: Boolean = false,
        scalePluCode: String? = null,
        extraBarcodes: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val productId = existingId ?: newUuid()
            val measurement = when {
                baseUnitId == "unit-liter" -> MeasurementType.VOLUME_ML
                isWeighted || baseUnitId == "unit-kg" -> MeasurementType.WEIGHT_GRAM
                else -> MeasurementType.PIECE
            }
            val intUnits = if (isWeighted || baseUnitId in setOf("unit-kg", "unit-liter")) {
                FinancialMath.kgToGrams(currentStock)
            } else {
                Math.round(currentStock)
            }

            val product = ProductEntity(
                id = productId,
                name = name.trim(),
                imageUri = imageUri,
                barcode = barcode?.trim()?.takeIf { it.isNotEmpty() },
                categoryId = categoryId,
                baseUnitId = baseUnitId,
                purchasePrice = purchasePrice,
                salePrice = salePrice,
                currentStock = currentStock,
                minStockAlert = minStockAlert,
                trackExpiry = trackExpiry,
                isWeighted = isWeighted,
                measurementType = measurement,
                stockBaseGramsOrUnits = intUnits,
                wholesalePrice = wholesalePrice,
                isQuickAccess = isQuickAccess,
                scalePluCode = scalePluCode?.trim()?.takeIf { it.isNotEmpty() }
            )
            val barcodeEntities = extraBarcodes
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != product.barcode }
                .distinct()
                .map { code ->
                    ProductBarcodeEntity(
                        id = newUuid(),
                        productId = productId,
                        barcode = code,
                        label = "باركود إضافي"
                    )
                }

            inventoryRepository.saveProductWithBarcodes(product, conversions, barcodeEntities)
                .onSuccess { _message.value = "تم حفظ المنتج بنجاح" }
                .onFailure { _message.value = it.message ?: "تعذر حفظ المنتج" }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            inventoryRepository.deleteProduct(productId)
            _message.value = "تم حذف المنتج"
        }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            inventoryRepository.saveCategory(name)
                .onSuccess { _message.value = "تمت إضافة التصنيف: ${it.name}" }
                .onFailure { _message.value = it.message }
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            inventoryRepository.deleteCategory(id)
        }
    }

    fun addCustomUnit(name: String, symbol: String) {
        viewModelScope.launch {
            inventoryRepository.saveUnit(name, symbol, isBaseUnit = false)
                .onSuccess { _message.value = "تمت إضافة الوحدة: ${it.name}" }
                .onFailure { _message.value = it.message }
        }
    }

    fun addBatch(
        productId: String,
        batchNumber: String,
        productionDate: Long?,
        expiryDate: Long,
        quantity: Double,
        costPerBaseUnit: Double
    ) {
        viewModelScope.launch {
            inventoryRepository.addBatch(
                ProductBatchEntity(
                    id = newUuid(),
                    productId = productId,
                    batchNumber = batchNumber.ifBlank { "B-${System.currentTimeMillis() % 10000}" },
                    productionDate = productionDate,
                    expiryDate = expiryDate,
                    initialQuantity = quantity,
                    remainingQuantity = quantity,
                    costPricePerBaseUnit = costPerBaseUnit
                )
            )
                .onSuccess { _message.value = "تمت إضافة الدفعة وتحديث المخزون" }
                .onFailure { _message.value = it.message }
        }
    }

    fun adjustStock(
        productId: String,
        deltaBase: Double,
        movementType: StockMovementType,
        notes: String
    ) {
        viewModelScope.launch {
            inventoryRepository.adjustStock(
                productId = productId,
                quantityDeltaBase = deltaBase,
                movementType = movementType,
                notes = notes
            )
                .onSuccess { _message.value = "تم تسجيل حركة المخزون" }
                .onFailure { _message.value = it.message }
        }
    }

    fun savePromotion(promotion: PromotionEntity) {
        viewModelScope.launch {
            inventoryRepository.savePromotion(promotion)
                .onSuccess { _message.value = "تم حفظ العرض الترويجي" }
                .onFailure { _message.value = it.message }
        }
    }

    fun deletePromotion(id: String) {
        viewModelScope.launch {
            inventoryRepository.deletePromotion(id)
            _message.value = "تم حذف العرض"
        }
    }

    fun applyStockAudit(title: String, lines: List<StockAuditLineInput>, notes: String) {
        viewModelScope.launch {
            inventoryRepository.applyStockAudit(title, lines, notes)
                .onSuccess { _message.value = "تم اعتماد الجرد وتحديث الأرصدة (${it.totalItemsCounted} صنف)" }
                .onFailure { _message.value = it.message }
        }
    }

    fun exportProductsToXlsx(outputStream: OutputStream) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    outputStream.use { out ->
                        ExcelWorkbookHelper.exportProductsToXlsx(
                            outputStream = out,
                            products = products.value,
                            categories = categories.value,
                            units = units.value
                        )
                    }
                }
            }.onSuccess {
                _message.value = "تم تصدير ملف Excel (.xlsx) بنجاح"
            }.onFailure {
                _message.value = "فشل التصدير: ${it.message}"
            }
        }
    }

    fun exportProductsToCsv(outputStream: OutputStream) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    outputStream.use { out ->
                        ExcelWorkbookHelper.exportProductsToCsv(
                            outputStream = out,
                            products = products.value,
                            categories = categories.value,
                            units = units.value
                        )
                    }
                }
            }.onSuccess {
                _message.value = "تم تصدير ملف CSV بنجاح"
            }.onFailure {
                _message.value = "فشل التصدير: ${it.message}"
            }
        }
    }

    fun importProductsFromStream(inputStream: InputStream, fileName: String) {
        viewModelScope.launch {
            runCatching {
                val rows = withContext(Dispatchers.IO) {
                    inputStream.use { input ->
                        ExcelWorkbookHelper.parseProductsFromStream(input, fileName)
                    }
                }
                inventoryRepository.importProductsFromSpreadsheet(rows, updateExisting = true).getOrThrow()
            }.onSuccess { summary ->
                _message.value = "تم الاستيراد: ${summary.insertedCount} جديد، ${summary.updatedCount} محدث"
            }.onFailure {
                _message.value = "فشل استيراد الملف: ${it.message}"
            }
        }
    }
}
