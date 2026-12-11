package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.core.util.FinancialMath
import com.example.core.util.ScaleValueType
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.LocalLicenseStateEntity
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
import com.example.data.local.entities.StockAuditStatus
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.ExcelImportSummary
import com.example.domain.model.ProductImportRow
import com.example.domain.model.StockAuditLineInput
import com.example.domain.repository.InventoryRepository
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

class InventoryRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : InventoryRepository {

    private val inventoryDao = db.inventoryDao()
    private val catalogDao = db.catalogDao()
    private val proDao = db.proFeaturesDao()

    override fun observeProducts(): Flow<List<ProductEntity>> = inventoryDao.observeAllProducts()
    override fun observeLowStockProducts(): Flow<List<ProductEntity>> = inventoryDao.observeLowStockProducts()
    override fun observeCategories(): Flow<List<CategoryEntity>> = catalogDao.observeCategories()
    override fun observeUnits(): Flow<List<UnitEntity>> = catalogDao.observeUnits()
    override fun observeAllConversions(): Flow<List<ProductUnitConversionEntity>> =
        inventoryDao.observeAllConversions()
    override fun observeAllBatches(): Flow<List<ProductBatchEntity>> = inventoryDao.observeAllBatches()
    override fun observeExpiringBatches(thresholdMillis: Long): Flow<List<ProductBatchEntity>> =
        inventoryDao.observeExpiringBatches(thresholdMillis)
    override fun observeRecentMovements(): Flow<List<StockMovementEntity>> =
        inventoryDao.observeRecentMovements()
    override fun observeAllProductBarcodes(): Flow<List<ProductBarcodeEntity>> =
        proDao.observeAllProductBarcodes()
    override fun observePurchasePriceHistory(): Flow<List<PurchasePriceHistoryEntity>> =
        proDao.observeAllPurchasePriceHistory()
    override fun observePromotions(): Flow<List<PromotionEntity>> =
        proDao.observeAllPromotions()
    override fun observeScaleConfigs(): Flow<List<ScaleBarcodeConfigEntity>> =
        proDao.observeScaleConfigs()
    override fun observeStockAudits(): Flow<List<StockAuditEntity>> =
        proDao.observeStockAudits()
    override fun observeStockAuditItems(auditId: String): Flow<List<StockAuditItemEntity>> =
        proDao.observeStockAuditItems(auditId)

    override suspend fun ensureMasterDefaults() {
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (catalogDao.getAllCurrencies().isEmpty()) {
                catalogDao.insertCurrencies(
                    listOf(
                        CurrencyEntity(
                            id = "curr-syp",
                            code = "SYP",
                            nameAr = "الليرة السورية",
                            symbol = "ل.س",
                            exchangeRateToBase = 1.0,
                            isBase = true,
                            isActive = true,
                            createdAt = now,
                            updatedAt = now,
                            deviceId = deviceId
                        ),
                        CurrencyEntity(
                            id = "curr-usd",
                            code = "USD",
                            nameAr = "الدولار الأمريكي",
                            symbol = "$",
                            exchangeRateToBase = 13500.0,
                            isBase = false,
                            isActive = true,
                            createdAt = now,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                    )
                )
            }
            if (catalogDao.getAllUnits().isEmpty()) {
                catalogDao.insertUnits(
                    listOf(
                        UnitEntity(id = "unit-piece", name = "قطعة", symbol = "قطعة", isBaseUnit = true, createdAt = now, updatedAt = now, deviceId = deviceId),
                        UnitEntity(id = "unit-pack", name = "حبة", symbol = "حبة", isBaseUnit = true, createdAt = now, updatedAt = now, deviceId = deviceId),
                        UnitEntity(id = "unit-carton", name = "كرتونة", symbol = "كرتونة", isBaseUnit = false, createdAt = now, updatedAt = now, deviceId = deviceId),
                        UnitEntity(id = "unit-kg", name = "كيلوغرام", symbol = "كغ", isBaseUnit = true, createdAt = now, updatedAt = now, deviceId = deviceId),
                        UnitEntity(id = "unit-g", name = "غرام", symbol = "غ", isBaseUnit = true, createdAt = now, updatedAt = now, deviceId = deviceId),
                        UnitEntity(id = "unit-liter", name = "لتر", symbol = "لتر", isBaseUnit = true, createdAt = now, updatedAt = now, deviceId = deviceId),
                        UnitEntity(id = "unit-ml", name = "ملليلتر", symbol = "مل", isBaseUnit = true, createdAt = now, updatedAt = now, deviceId = deviceId)
                    )
                )
            }
            if (catalogDao.getAllCategories().isEmpty()) {
                catalogDao.insertCategories(
                    listOf(
                        CategoryEntity(id = "cat-grocery", name = "مواد غذائية", colorHex = "#0B6E5C", createdAt = now, updatedAt = now, deviceId = deviceId),
                        CategoryEntity(id = "cat-drinks", name = "مشروبات وعصائر", colorHex = "#0284C7", createdAt = now, updatedAt = now, deviceId = deviceId),
                        CategoryEntity(id = "cat-dairy", name = "ألبان وأجبان", colorHex = "#0D9488", createdAt = now, updatedAt = now, deviceId = deviceId),
                        CategoryEntity(id = "cat-bakery", name = "مخبوزات وحلويات", colorHex = "#D97706", createdAt = now, updatedAt = now, deviceId = deviceId),
                        CategoryEntity(id = "cat-cleaning", name = "منظفات وعناية", colorHex = "#4F46E5", createdAt = now, updatedAt = now, deviceId = deviceId),
                        CategoryEntity(id = "cat-frozen", name = "مجمدات", colorHex = "#0891B2", createdAt = now, updatedAt = now, deviceId = deviceId)
                    )
                )
            }
            if (proDao.getAllScaleConfigs().isEmpty()) {
                proDao.insertScaleConfigs(
                    listOf(
                        ScaleBarcodeConfigEntity(
                            id = "scale-weight-20",
                            name = "ميزان إلكتروني قياسي (بادئة 20 - وزن بالغرام)",
                            prefix = "20",
                            totalLength = 13,
                            itemCodeStart = 2,
                            itemCodeLength = 5,
                            valueType = ScaleValueType.WEIGHT_GRAMS,
                            valueStart = 7,
                            valueLength = 5,
                            valueDivisor = 1,
                            isActive = true,
                            createdAt = now
                        ),
                        ScaleBarcodeConfigEntity(
                            id = "scale-price-22",
                            name = "ميزان إلكتروني (بادئة 22 - السعر الإجمالي)",
                            prefix = "22",
                            totalLength = 13,
                            itemCodeStart = 2,
                            itemCodeLength = 5,
                            valueType = ScaleValueType.TOTAL_PRICE,
                            valueStart = 7,
                            valueLength = 5,
                            valueDivisor = 1,
                            isActive = true,
                            createdAt = now
                        )
                    )
                )
            }
            if (proDao.getLocalLicenseState() == null) {
                proDao.upsertLocalLicenseState(
                    LocalLicenseStateEntity(
                        storeId = deviceId.take(12),
                        deviceId = deviceId,
                        updatedAt = now
                    )
                )
            }
        }
    }

    override suspend fun saveProduct(
        product: ProductEntity,
        conversions: List<ProductUnitConversionEntity>
    ): Result<Unit> = saveProductWithBarcodes(product, conversions, emptyList())

    override suspend fun saveProductWithBarcodes(
        product: ProductEntity,
        conversions: List<ProductUnitConversionEntity>,
        extraBarcodes: List<ProductBarcodeEntity>
    ): Result<Unit> = runCatching {
        require(product.name.isNotBlank()) { "اسم المنتج مطلوب" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = inventoryDao.getProductById(product.id)
            val isWeightedResolved = product.isWeighted ||
                product.baseUnitId in setOf("unit-kg", "unit-g", "unit-liter", "unit-ml")
            val measurementResolved = when {
                product.baseUnitId in setOf("unit-liter", "unit-ml") -> MeasurementType.VOLUME_ML
                isWeightedResolved -> MeasurementType.WEIGHT_GRAM
                else -> MeasurementType.PIECE
            }
            val intUnits = if (product.baseUnitId in setOf("unit-kg", "unit-liter")) {
                FinancialMath.kgToGrams(product.currentStock)
            } else {
                Math.round(product.currentStock)
            }

            val savedProduct = product.copy(
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deviceId = deviceId,
                isWeighted = isWeightedResolved,
                measurementType = measurementResolved,
                stockBaseGramsOrUnits = intUnits
            )
            if (existing != null) {
                inventoryDao.updateProduct(savedProduct)
            } else {
                inventoryDao.insertProduct(savedProduct)
            }

            if (existing != null && abs(existing.purchasePrice - savedProduct.purchasePrice) > 0.0001) {
                proDao.insertPriceHistory(
                    PurchasePriceHistoryEntity(
                        id = newUuid(),
                        productId = savedProduct.id,
                        supplierId = null,
                        supplierNameSnapshot = null,
                        oldPurchasePrice = existing.purchasePrice,
                        newPurchasePrice = savedProduct.purchasePrice,
                        notes = "تحديث سعر الشراء من بطاقة المنتج",
                        createdAt = now,
                        deviceId = deviceId
                    )
                )
            }

            val existingConvs = inventoryDao.getConversionsForProduct(savedProduct.id)
            val keptIds = conversions.map { it.id }.toSet()
            existingConvs.filter { it.id !in keptIds }.forEach {
                inventoryDao.softDeleteConversion(it.id, now)
            }
            if (conversions.isNotEmpty()) {
                inventoryDao.insertConversions(
                    conversions.map {
                        it.copy(
                            productId = savedProduct.id,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                    }
                )
            }

            if (extraBarcodes.isNotEmpty() || existing != null) {
                proDao.softDeleteAllBarcodesForProduct(savedProduct.id, now)
                val cleanExtras = extraBarcodes
                    .filter { it.barcode.isNotBlank() && it.barcode.trim() != savedProduct.barcode?.trim() }
                    .distinctBy { it.barcode.trim() }
                    .map {
                        it.copy(
                            productId = savedProduct.id,
                            barcode = it.barcode.trim(),
                            updatedAt = now,
                            deviceId = deviceId,
                            isDeleted = false
                        )
                    }
                if (cleanExtras.isNotEmpty()) {
                    proDao.insertProductBarcodes(cleanExtras)
                }
            }

            if (existing == null && savedProduct.currentStock > 0.0) {
                inventoryDao.insertMovement(
                    StockMovementEntity(
                        id = newUuid(),
                        productId = savedProduct.id,
                        movementType = StockMovementType.STOCK_IN,
                        quantityDelta = savedProduct.currentStock,
                        unitCostAtTime = savedProduct.purchasePrice,
                        notes = "رصيد افتتاحي عند إضافة المنتج",
                        createdAt = now,
                        updatedAt = now,
                        deviceId = deviceId
                    )
                )
            }

            catalogDao.insertChangeLog(
                ChangeLogEntity(
                    id = newUuid(),
                    entityType = "Product",
                    entityId = savedProduct.id,
                    operation = if (existing == null) "INSERT" else "UPDATE",
                    payloadJson = "{\"name\":\"${savedProduct.name.replace("\"", "")}\"}",
                    createdAt = now,
                    deviceId = deviceId
                )
            )
        }
    }

    override suspend fun deleteProduct(productId: String) {
        val now = System.currentTimeMillis()
        inventoryDao.softDeleteProduct(productId, now)
    }

    override suspend fun saveCategory(name: String, colorHex: String): Result<CategoryEntity> = runCatching {
        require(name.isNotBlank()) { "اسم التصنيف مطلوب" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val cat = CategoryEntity(
            id = newUuid(),
            name = name.trim(),
            colorHex = colorHex,
            createdAt = now,
            updatedAt = now,
            deviceId = deviceId
        )
        catalogDao.insertCategory(cat)
        cat
    }

    override suspend fun deleteCategory(categoryId: String) {
        catalogDao.softDeleteCategory(categoryId, System.currentTimeMillis())
    }

    override suspend fun saveUnit(name: String, symbol: String, isBaseUnit: Boolean): Result<UnitEntity> = runCatching {
        require(name.isNotBlank()) { "اسم الوحدة مطلوب" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val unit = UnitEntity(
            id = newUuid(),
            name = name.trim(),
            symbol = symbol.ifBlank { name.trim() },
            isBaseUnit = isBaseUnit,
            createdAt = now,
            updatedAt = now,
            deviceId = deviceId
        )
        catalogDao.insertUnit(unit)
        unit
    }

    override suspend fun addBatch(batch: ProductBatchEntity): Result<Unit> = runCatching {
        require(batch.initialQuantity > 0.0) { "الكمية يجب أن تكون أكبر من صفر" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val saved = batch.copy(
                createdAt = now,
                updatedAt = now,
                deviceId = deviceId
            )
            val prod = inventoryDao.getProductById(saved.productId) ?: error("المنتج غير موجود")
            val deltaInt = if (prod.baseUnitId in setOf("unit-kg", "unit-liter")) {
                FinancialMath.kgToGrams(saved.initialQuantity)
            } else Math.round(saved.initialQuantity)

            inventoryDao.insertBatch(saved)
            inventoryDao.adjustProductStockWithInt(saved.productId, saved.initialQuantity, deltaInt, now)
            inventoryDao.insertMovement(
                StockMovementEntity(
                    id = newUuid(),
                    productId = saved.productId,
                    batchId = saved.id,
                    movementType = StockMovementType.STOCK_IN,
                    quantityDelta = saved.initialQuantity,
                    unitCostAtTime = saved.costPricePerBaseUnit,
                    notes = "إضافة دفعة صلاحية #${saved.batchNumber}",
                    createdAt = now,
                    updatedAt = now,
                    deviceId = deviceId
                )
            )
        }
    }

    override suspend fun adjustStock(
        productId: String,
        quantityDeltaBase: Double,
        movementType: StockMovementType,
        batchId: String?,
        unitCost: Double?,
        notes: String
    ): Result<Unit> = runCatching {
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val product = inventoryDao.getProductById(productId) ?: error("المنتج غير موجود")
            val deltaInt = if (product.baseUnitId in setOf("unit-kg", "unit-liter")) {
                Math.round(quantityDeltaBase * 1000.0)
            } else {
                Math.round(quantityDeltaBase)
            }
            inventoryDao.adjustProductStockWithInt(productId, quantityDeltaBase, deltaInt, now)
            if (batchId != null) {
                val batch = inventoryDao.getBatchById(batchId)
                if (batch != null) {
                    val newRem = (batch.remainingQuantity + quantityDeltaBase).coerceAtLeast(0.0)
                    inventoryDao.insertBatch(batch.copy(remainingQuantity = newRem, updatedAt = now))
                }
            }
            inventoryDao.insertMovement(
                StockMovementEntity(
                    id = newUuid(),
                    productId = productId,
                    batchId = batchId,
                    movementType = movementType,
                    quantityDelta = quantityDeltaBase,
                    unitCostAtTime = unitCost ?: product.purchasePrice,
                    notes = notes,
                    createdAt = now,
                    updatedAt = now,
                    deviceId = deviceId
                )
            )
        }
    }

    override suspend fun savePromotion(promotion: PromotionEntity): Result<Unit> = runCatching {
        require(promotion.title.isNotBlank()) { "عنوان العرض مطلوب" }
        require(promotion.discountValue > 0.0) { "قيمة الخصم يجب أن تكون أكبر من صفر" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        proDao.insertPromotion(
            promotion.copy(
                updatedAt = now,
                deviceId = deviceId
            )
        )
    }

    override suspend fun deletePromotion(promotionId: String) {
        proDao.softDeletePromotion(promotionId, System.currentTimeMillis())
    }

    override suspend fun saveScaleConfig(config: ScaleBarcodeConfigEntity): Result<Unit> = runCatching {
        require(config.name.isNotBlank() && config.prefix.isNotBlank()) {
            "اسم القاعدة والبادئة مطلوبان"
        }
        require(config.totalLength >= 8) { "طول الباركود الإجمالي غير صالح" }
        proDao.insertScaleConfig(config)
    }

    override suspend fun deleteScaleConfig(configId: String) {
        proDao.deleteScaleConfig(configId)
    }

    override suspend fun applyStockAudit(
        title: String,
        lines: List<StockAuditLineInput>,
        notes: String
    ): Result<StockAuditEntity> = runCatching {
        require(lines.isNotEmpty()) { "أضف منتجاً واحداً على الأقل للجرد" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val auditId = newUuid()

        db.withTransaction {
            val items = mutableListOf<StockAuditItemEntity>()
            var totalVarianceVal = 0.0

            for (line in lines) {
                val varianceQty = line.countedStock - line.expectedStock
                val varianceVal = FinancialMath.multiplyMoney(varianceQty, line.unitCost)
                totalVarianceVal = FinancialMath.addMoney(totalVarianceVal, varianceVal)

                items.add(
                    StockAuditItemEntity(
                        id = newUuid(),
                        auditId = auditId,
                        productId = line.productId,
                        productNameSnapshot = line.productName,
                        expectedStock = line.expectedStock,
                        countedStock = line.countedStock,
                        varianceQty = varianceQty,
                        unitCostSnapshot = line.unitCost,
                        varianceValue = varianceVal
                    )
                )

                if (abs(varianceQty) > 0.0001) {
                    val product = inventoryDao.getProductById(line.productId)
                    if (product != null) {
                        val deltaInt = if (product.baseUnitId in setOf("unit-kg", "unit-liter")) {
                            Math.round(varianceQty * 1000.0)
                        } else Math.round(varianceQty)
                        inventoryDao.adjustProductStockWithInt(product.id, varianceQty, deltaInt, now)
                        inventoryDao.insertMovement(
                            StockMovementEntity(
                                id = newUuid(),
                                productId = product.id,
                                movementType = StockMovementType.AUDIT_ADJUSTMENT,
                                quantityDelta = varianceQty,
                                unitCostAtTime = line.unitCost,
                                referenceId = auditId,
                                notes = "تسوية جرد: $title",
                                createdAt = now,
                                updatedAt = now,
                                deviceId = deviceId
                            )
                        )
                    }
                }
            }

            val audit = StockAuditEntity(
                id = auditId,
                title = title.ifBlank { "جرد مخزون" },
                status = StockAuditStatus.APPLIED,
                totalItemsCounted = lines.size,
                totalVarianceValue = totalVarianceVal,
                notes = notes,
                createdAt = now,
                appliedAt = now,
                deviceId = deviceId
            )
            proDao.insertStockAudit(audit)
            proDao.insertStockAuditItems(items)
            audit
        }
    }

    override suspend fun importProductsFromSpreadsheet(
        rows: List<ProductImportRow>,
        updateExisting: Boolean
    ): Result<ExcelImportSummary> = runCatching {
        ensureMasterDefaults()
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        var inserted = 0
        var updated = 0
        var skipped = 0
        val errors = mutableListOf<String>()

        db.withTransaction {
            val categories = catalogDao.getAllCategories().toMutableList()
            val units = catalogDao.getAllUnits().toMutableList()
            val existingProducts = inventoryDao.getAllProducts().toMutableList()

            for ((idx, row) in rows.withIndex()) {
                if (row.name.isBlank()) {
                    skipped++
                    continue
                }
                try {
                    val catId = row.categoryName?.let { cName ->
                        val found = categories.firstOrNull { it.name.equals(cName, ignoreCase = true) }
                        if (found != null) found.id
                        else {
                            val created = CategoryEntity(
                                id = newUuid(),
                                name = cName,
                                colorHex = "#0B6E5C",
                                createdAt = now,
                                updatedAt = now,
                                deviceId = deviceId
                            )
                            catalogDao.insertCategory(created)
                            categories.add(created)
                            created.id
                        }
                    }

                    val unitId = row.unitName?.let { uName ->
                        units.firstOrNull {
                            it.name.equals(uName, ignoreCase = true) || it.symbol.equals(uName, ignoreCase = true)
                        }?.id
                    } ?: if (row.isWeighted) "unit-kg" else "unit-piece"

                    val match = row.barcode?.let { bc ->
                        existingProducts.firstOrNull { it.barcode == bc }
                    } ?: existingProducts.firstOrNull { it.name.equals(row.name, ignoreCase = true) }

                    val isWeighted = row.isWeighted || unitId in setOf("unit-kg", "unit-g", "unit-liter", "unit-ml")
                    val intStock = if (unitId in setOf("unit-kg", "unit-liter")) {
                        FinancialMath.kgToGrams(row.currentStock)
                    } else Math.round(row.currentStock)

                    if (match != null) {
                        if (!updateExisting) {
                            skipped++
                            continue
                        }
                        if (abs(match.purchasePrice - row.purchasePrice) > 0.0001 && row.purchasePrice > 0.0) {
                            proDao.insertPriceHistory(
                                PurchasePriceHistoryEntity(
                                    id = newUuid(),
                                    productId = match.id,
                                    oldPurchasePrice = match.purchasePrice,
                                    newPurchasePrice = row.purchasePrice,
                                    notes = "استيراد إكسل",
                                    createdAt = now,
                                    deviceId = deviceId
                                )
                            )
                        }
                        val upd = match.copy(
                            name = row.name,
                            barcode = row.barcode ?: match.barcode,
                            categoryId = catId ?: match.categoryId,
                            baseUnitId = unitId,
                            purchasePrice = if (row.purchasePrice > 0) row.purchasePrice else match.purchasePrice,
                            salePrice = if (row.salePrice > 0) row.salePrice else match.salePrice,
                            wholesalePrice = if (row.wholesalePrice > 0) row.wholesalePrice else match.wholesalePrice,
                            currentStock = row.currentStock,
                            minStockAlert = row.minStockAlert,
                            isWeighted = isWeighted,
                            measurementType = if (isWeighted) MeasurementType.WEIGHT_GRAM else MeasurementType.PIECE,
                            stockBaseGramsOrUnits = intStock,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                        inventoryDao.updateProduct(upd)
                        updated++
                    } else {
                        val prod = ProductEntity(
                            id = newUuid(),
                            name = row.name,
                            barcode = row.barcode,
                            categoryId = catId,
                            baseUnitId = unitId,
                            purchasePrice = row.purchasePrice,
                            salePrice = row.salePrice,
                            wholesalePrice = row.wholesalePrice,
                            currentStock = row.currentStock,
                            minStockAlert = row.minStockAlert,
                            isWeighted = isWeighted,
                            measurementType = if (isWeighted) MeasurementType.WEIGHT_GRAM else MeasurementType.PIECE,
                            stockBaseGramsOrUnits = intStock,
                            createdAt = now,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                        inventoryDao.insertProduct(prod)
                        existingProducts.add(prod)
                        inserted++
                    }
                } catch (e: Exception) {
                    skipped++
                    errors.add("صف ${idx + 1}: ${e.message}")
                }
            }
        }
        ExcelImportSummary(inserted, updated, skipped, errors)
    }
}
