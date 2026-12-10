package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.UnitEntity
import com.example.domain.repository.InventoryRepository
import kotlinx.coroutines.flow.Flow

class InventoryRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : InventoryRepository {

    private val inventoryDao = db.inventoryDao()
    private val catalogDao = db.catalogDao()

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
        }
    }

    override suspend fun saveProduct(
        product: ProductEntity,
        conversions: List<ProductUnitConversionEntity>
    ): Result<Unit> = runCatching {
        require(product.name.isNotBlank()) { "اسم المنتج مطلوب" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = inventoryDao.getProductById(product.id)
            val savedProduct = product.copy(
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deviceId = deviceId
            )
            inventoryDao.insertProduct(savedProduct)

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
            inventoryDao.insertBatch(saved)
            inventoryDao.adjustProductStock(saved.productId, saved.initialQuantity, now)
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
            inventoryDao.adjustProductStock(productId, quantityDeltaBase, now)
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
}
