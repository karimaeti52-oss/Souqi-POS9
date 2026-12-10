package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.SyncState
import com.example.core.sync.newUuid
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.PurchaseInvoiceItemEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionEntity
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.BackupValidationResult
import com.example.domain.repository.BackupRepository
import com.example.domain.repository.CurrencyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class CurrencyRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : CurrencyRepository {
    private val catalogDao = db.catalogDao()

    override fun observeCurrencies(): Flow<List<CurrencyEntity>> = catalogDao.observeCurrencies()

    override suspend fun saveCurrency(currency: CurrencyEntity): Result<Unit> = runCatching {
        require(currency.code.isNotBlank() && currency.nameAr.isNotBlank()) { "بيانات العملة غير مكتملة" }
        require(currency.exchangeRateToBase > 0.0) { "سعر الصرف يجب أن يكون أكبر من صفر" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        catalogDao.insertCurrency(
            currency.copy(
                code = currency.code.trim().uppercase(),
                updatedAt = now,
                deviceId = deviceId
            )
        )
    }

    override suspend fun setBaseCurrency(currencyId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            catalogDao.clearBaseCurrency(now)
            catalogDao.setBaseCurrency(currencyId, now)
        }
    }

    override suspend fun updateExchangeRate(currencyId: String, newRate: Double): Result<Unit> = runCatching {
        require(newRate > 0.0) { "سعر الصرف يجب أن يكون أكبر من صفر" }
        val curr = catalogDao.getAllCurrencies().firstOrNull { it.id == currencyId }
            ?: error("العملة غير موجودة")
        require(!curr.isBase) { "العملة الأساسية سعر صرفها دائماً 1.0" }
        catalogDao.updateCurrency(
            curr.copy(exchangeRateToBase = newRate, updatedAt = System.currentTimeMillis())
        )
    }
}

@Serializable
data class BackupPayload(
    val formatVersion: Int = 1,
    val createdAt: Long,
    val deviceId: String,
    val currencies: List<CurrencyDto>,
    val categories: List<CategoryDto>,
    val units: List<UnitDto>,
    val products: List<ProductDto>,
    val unitConversions: List<UnitConversionDto>,
    val batches: List<BatchDto>,
    val stockMovements: List<StockMovementDto>,
    val customers: List<CustomerDto>,
    val customerTransactions: List<CustomerTxDto>,
    val suppliers: List<SupplierDto>,
    val supplierTransactions: List<SupplierTxDto>,
    val saleInvoices: List<SaleInvoiceDto>,
    val saleItems: List<SaleItemDto>,
    val purchaseInvoices: List<PurchaseInvoiceDto>,
    val purchaseItems: List<PurchaseItemDto>,
    val cashShifts: List<CashShiftDto>,
    val cashMovements: List<CashMovementDto>
)

@Serializable data class CurrencyDto(val id: String, val code: String, val nameAr: String, val symbol: String, val exchangeRateToBase: Double, val isBase: Boolean, val isActive: Boolean, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class CategoryDto(val id: String, val name: String, val colorHex: String, val iconName: String, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class UnitDto(val id: String, val name: String, val symbol: String, val isBaseUnit: Boolean, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class ProductDto(val id: String, val name: String, val imageUri: String?, val barcode: String?, val categoryId: String?, val baseUnitId: String, val purchasePrice: Double, val salePrice: Double, val currentStock: Double, val minStockAlert: Double, val trackExpiry: Boolean, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class UnitConversionDto(val id: String, val productId: String, val unitId: String, val unitName: String, val barcode: String?, val factorToBase: Double, val salePrice: Double, val purchasePrice: Double, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class BatchDto(val id: String, val productId: String, val batchNumber: String, val productionDate: Long?, val expiryDate: Long, val initialQuantity: Double, val remainingQuantity: Double, val costPricePerBaseUnit: Double, val purchaseInvoiceId: String?, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class StockMovementDto(val id: String, val productId: String, val batchId: String?, val movementType: String, val quantityDelta: Double, val unitCostAtTime: Double, val referenceId: String?, val notes: String, val createdAt: Long, val updatedAt: Long, val deviceId: String)
@Serializable data class CustomerDto(val id: String, val name: String, val phone: String, val address: String, val totalPurchases: Double, val currentDebt: Double, val notes: String, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class CustomerTxDto(val id: String, val customerId: String, val type: String, val amount: Double, val balanceAfter: Double, val referenceId: String?, val notes: String, val createdAt: Long, val deviceId: String)
@Serializable data class SupplierDto(val id: String, val name: String, val phone: String, val address: String, val currentBalance: Double, val notes: String, val createdAt: Long, val updatedAt: Long, val deviceId: String, val isDeleted: Boolean)
@Serializable data class SupplierTxDto(val id: String, val supplierId: String, val type: String, val amount: Double, val balanceAfter: Double, val referenceId: String?, val notes: String, val createdAt: Long, val deviceId: String)
@Serializable data class SaleInvoiceDto(val id: String, val invoiceNumber: Long, val customerId: String?, val customerNameSnapshot: String?, val currencyCode: String, val exchangeRateAtSale: Double, val subtotal: Double, val discountAmount: Double, val totalAmount: Double, val totalCostOfGoodsSold: Double, val paidAmount: Double, val remainingDebt: Double, val changeReturned: Double, val paymentMethod: String, val status: String, val isProcessed: Boolean, val notes: String, val createdAt: Long, val updatedAt: Long, val deviceId: String)
@Serializable data class SaleItemDto(val id: String, val invoiceId: String, val productId: String, val productNameSnapshot: String, val unitId: String, val unitNameSnapshot: String, val conversionFactor: Double, val quantitySold: Double, val baseQuantityDeducted: Double, val unitSalePrice: Double, val unitCostAtSale: Double, val itemDiscount: Double, val lineTotal: Double, val returnedQuantity: Double, val batchDeductionsJson: String)
@Serializable data class PurchaseInvoiceDto(val id: String, val invoiceNumber: Long, val supplierId: String?, val supplierNameSnapshot: String?, val currencyCode: String, val exchangeRateAtPurchase: Double, val subtotal: Double, val discountAmount: Double, val totalAmount: Double, val paidAmount: Double, val remainingBalance: Double, val status: String, val notes: String, val createdAt: Long, val updatedAt: Long, val deviceId: String)
@Serializable data class PurchaseItemDto(val id: String, val purchaseInvoiceId: String, val productId: String, val productNameSnapshot: String, val unitId: String, val unitNameSnapshot: String, val conversionFactor: Double, val quantityPurchased: Double, val baseQuantityAdded: Double, val unitCost: Double, val lineTotal: Double, val batchId: String?, val expiryDate: Long?, val productionDate: Long?, val returnedQuantity: Double)
@Serializable data class CashShiftDto(val id: String, val openedAt: Long, val closedAt: Long?, val openingBalance: Double, val expectedCashBalance: Double, val actualCashCounted: Double?, val discrepancy: Double?, val status: String, val notes: String, val deviceId: String)
@Serializable data class CashMovementDto(val id: String, val shiftId: String?, val type: String, val amount: Double, val category: String, val description: String, val referenceId: String?, val createdAt: Long, val deviceId: String)

@Serializable
data class BackupManifest(
    val sha256: String,
    val createdAt: Long,
    val app: String = "SouqiPOS"
)

class BackupRepositoryImpl(
    private val context: Context,
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : BackupRepository {

    private val catalogDao = db.catalogDao()
    private val inventoryDao = db.inventoryDao()
    private val partnerDao = db.partnerDao()
    private val transactionDao = db.transactionDao()
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    override suspend fun exportBackupToFile(destinationDir: File): Result<File> = runCatching {
        if (!destinationDir.exists()) destinationDir.mkdirs()
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()

        val payload = BackupPayload(
            createdAt = now,
            deviceId = deviceId,
            currencies = catalogDao.getAllCurrencies().map { CurrencyDto(it.id, it.code, it.nameAr, it.symbol, it.exchangeRateToBase, it.isBase, it.isActive, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            categories = catalogDao.getAllCategories().map { CategoryDto(it.id, it.name, it.colorHex, it.iconName, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            units = catalogDao.getAllUnits().map { UnitDto(it.id, it.name, it.symbol, it.isBaseUnit, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            products = inventoryDao.getAllProducts().map { ProductDto(it.id, it.name, it.imageUri, it.barcode, it.categoryId, it.baseUnitId, it.purchasePrice, it.salePrice, it.currentStock, it.minStockAlert, it.trackExpiry, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            unitConversions = inventoryDao.getAllConversions().map { UnitConversionDto(it.id, it.productId, it.unitId, it.unitName, it.barcode, it.factorToBase, it.salePrice, it.purchasePrice, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            batches = inventoryDao.getAllBatchesRaw().map { BatchDto(it.id, it.productId, it.batchNumber, it.productionDate, it.expiryDate, it.initialQuantity, it.remainingQuantity, it.costPricePerBaseUnit, it.purchaseInvoiceId, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            stockMovements = inventoryDao.getAllMovements().map { StockMovementDto(it.id, it.productId, it.batchId, it.movementType.name, it.quantityDelta, it.unitCostAtTime, it.referenceId, it.notes, it.createdAt, it.updatedAt, it.deviceId) },
            customers = partnerDao.getAllCustomers().map { CustomerDto(it.id, it.name, it.phone, it.address, it.totalPurchases, it.currentDebt, it.notes, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            customerTransactions = partnerDao.getAllCustomerTransactions().map { CustomerTxDto(it.id, it.customerId, it.type.name, it.amount, it.balanceAfter, it.referenceId, it.notes, it.createdAt, it.deviceId) },
            suppliers = partnerDao.getAllSuppliers().map { SupplierDto(it.id, it.name, it.phone, it.address, it.currentBalance, it.notes, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) },
            supplierTransactions = partnerDao.getAllSupplierTransactions().map { SupplierTxDto(it.id, it.supplierId, it.type.name, it.amount, it.balanceAfter, it.referenceId, it.notes, it.createdAt, it.deviceId) },
            saleInvoices = transactionDao.getAllSaleInvoices().map { SaleInvoiceDto(it.id, it.invoiceNumber, it.customerId, it.customerNameSnapshot, it.currencyCode, it.exchangeRateAtSale, it.subtotal, it.discountAmount, it.totalAmount, it.totalCostOfGoodsSold, it.paidAmount, it.remainingDebt, it.changeReturned, it.paymentMethod.name, it.status.name, it.isProcessed, it.notes, it.createdAt, it.updatedAt, it.deviceId) },
            saleItems = transactionDao.getAllSaleItems().map { SaleItemDto(it.id, it.invoiceId, it.productId, it.productNameSnapshot, it.unitId, it.unitNameSnapshot, it.conversionFactor, it.quantitySold, it.baseQuantityDeducted, it.unitSalePrice, it.unitCostAtSale, it.itemDiscount, it.lineTotal, it.returnedQuantity, it.batchDeductionsJson) },
            purchaseInvoices = transactionDao.getAllPurchaseInvoices().map { PurchaseInvoiceDto(it.id, it.invoiceNumber, it.supplierId, it.supplierNameSnapshot, it.currencyCode, it.exchangeRateAtPurchase, it.subtotal, it.discountAmount, it.totalAmount, it.paidAmount, it.remainingBalance, it.status.name, it.notes, it.createdAt, it.updatedAt, it.deviceId) },
            purchaseItems = transactionDao.getAllPurchaseItems().map { PurchaseItemDto(it.id, it.purchaseInvoiceId, it.productId, it.productNameSnapshot, it.unitId, it.unitNameSnapshot, it.conversionFactor, it.quantityPurchased, it.baseQuantityAdded, it.unitCost, it.lineTotal, it.batchId, it.expiryDate, it.productionDate, it.returnedQuantity) },
            cashShifts = transactionDao.getAllShifts().map { CashShiftDto(it.id, it.openedAt, it.closedAt, it.openingBalance, it.expectedCashBalance, it.actualCashCounted, it.discrepancy, it.status.name, it.notes, it.deviceId) },
            cashMovements = transactionDao.getAllCashMovements().map { CashMovementDto(it.id, it.shiftId, it.type.name, it.amount, it.category, it.description, it.referenceId, it.createdAt, it.deviceId) }
        )

        val dataJsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val sha256 = sha256Hex(dataJsonBytes)
        val manifestBytes = json.encodeToString(BackupManifest(sha256 = sha256, createdAt = now)).toByteArray(Charsets.UTF_8)

        val outFile = File(destinationDir, "souqi_backup_$now.zip")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifestBytes)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(dataJsonBytes)
            zip.closeEntry()

            val imagesDir = File(context.filesDir, "product_images")
            if (imagesDir.exists()) {
                imagesDir.listFiles()?.forEach { imgFile ->
                    if (imgFile.isFile) {
                        zip.putNextEntry(ZipEntry("images/${imgFile.name}"))
                        FileInputStream(imgFile).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
        outFile
    }

    override suspend fun validateBackupFile(file: File): BackupValidationResult {
        return readAndVerifyZip(file).fold(
            onSuccess = { (payload, _) ->
                BackupValidationResult(
                    isValid = true,
                    summaryMessage = "النسخة الاحتياطية سليمة وجاهزة للاستعادة",
                    productCount = payload.products.size,
                    invoiceCount = payload.saleInvoices.size,
                    customerCount = payload.customers.size,
                    supplierCount = payload.suppliers.size,
                    createdAt = payload.createdAt
                )
            },
            onFailure = { err ->
                BackupValidationResult(
                    isValid = false,
                    summaryMessage = "فشل التحقق من النسخة: ${err.message ?: "ملف غير صالح"}"
                )
            }
        )
    }

    override suspend fun restoreFromBackupFile(file: File): Result<BackupValidationResult> = runCatching {
        // Verify checksum & structure completely BEFORE deleting or mutating existing DB!
        val (payload, extractedImages) = readAndVerifyZip(file).getOrThrow()

        // Stage images in temp folder first
        val targetImagesDir = File(context.filesDir, "product_images")
        if (!targetImagesDir.exists()) targetImagesDir.mkdirs()

        db.withTransaction {
            // Safe atomic wipe & restore only AFTER full validation succeeded
            db.clearAllTables()

            catalogDao.insertCurrencies(payload.currencies.map { CurrencyEntity(it.id, it.code, it.nameAr, it.symbol, it.exchangeRateToBase, it.isBase, it.isActive, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            catalogDao.insertCategories(payload.categories.map { CategoryEntity(it.id, it.name, it.colorHex, it.iconName, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            catalogDao.insertUnits(payload.units.map { UnitEntity(it.id, it.name, it.symbol, it.isBaseUnit, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            inventoryDao.insertProducts(payload.products.map { ProductEntity(it.id, it.name, it.imageUri, it.barcode, it.categoryId, it.baseUnitId, it.purchasePrice, it.salePrice, it.currentStock, it.minStockAlert, it.trackExpiry, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            inventoryDao.insertConversions(payload.unitConversions.map { ProductUnitConversionEntity(it.id, it.productId, it.unitId, it.unitName, it.barcode, it.factorToBase, it.salePrice, it.purchasePrice, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            inventoryDao.insertBatches(payload.batches.map { ProductBatchEntity(it.id, it.productId, it.batchNumber, it.productionDate, it.expiryDate, it.initialQuantity, it.remainingQuantity, it.costPricePerBaseUnit, it.purchaseInvoiceId, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            inventoryDao.insertMovements(payload.stockMovements.map { StockMovementEntity(it.id, it.productId, it.batchId, enumValueOf(it.movementType), it.quantityDelta, it.unitCostAtTime, it.referenceId, it.notes, it.createdAt, it.updatedAt, it.deviceId) })
            partnerDao.insertCustomers(payload.customers.map { CustomerEntity(it.id, it.name, it.phone, it.address, it.totalPurchases, it.currentDebt, it.notes, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            partnerDao.insertCustomerTransactions(payload.customerTransactions.map { CustomerTransactionEntity(it.id, it.customerId, enumValueOf(it.type), it.amount, it.balanceAfter, it.referenceId, it.notes, it.createdAt, it.deviceId) })
            partnerDao.insertSuppliers(payload.suppliers.map { SupplierEntity(it.id, it.name, it.phone, it.address, it.currentBalance, it.notes, it.createdAt, it.updatedAt, it.deviceId, it.isDeleted) })
            partnerDao.insertSupplierTransactions(payload.supplierTransactions.map { SupplierTransactionEntity(it.id, it.supplierId, enumValueOf(it.type), it.amount, it.balanceAfter, it.referenceId, it.notes, it.createdAt, it.deviceId) })
            transactionDao.insertSaleInvoices(payload.saleInvoices.map { SaleInvoiceEntity(it.id, it.invoiceNumber, it.customerId, it.customerNameSnapshot, it.currencyCode, it.exchangeRateAtSale, it.subtotal, it.discountAmount, it.totalAmount, it.totalCostOfGoodsSold, it.paidAmount, it.remainingDebt, it.changeReturned, enumValueOf(it.paymentMethod), enumValueOf(it.status), it.isProcessed, it.notes, it.createdAt, it.updatedAt, it.deviceId) })
            transactionDao.insertSaleItems(payload.saleItems.map { SaleInvoiceItemEntity(it.id, it.invoiceId, it.productId, it.productNameSnapshot, it.unitId, it.unitNameSnapshot, it.conversionFactor, it.quantitySold, it.baseQuantityDeducted, it.unitSalePrice, it.unitCostAtSale, it.itemDiscount, it.lineTotal, it.returnedQuantity, it.batchDeductionsJson) })
            transactionDao.insertPurchaseInvoices(payload.purchaseInvoices.map { PurchaseInvoiceEntity(it.id, it.invoiceNumber, it.supplierId, it.supplierNameSnapshot, it.currencyCode, it.exchangeRateAtPurchase, it.subtotal, it.discountAmount, it.totalAmount, it.paidAmount, it.remainingBalance, enumValueOf(it.status), it.notes, it.createdAt, it.updatedAt, it.deviceId) })
            transactionDao.insertPurchaseItems(payload.purchaseItems.map { PurchaseInvoiceItemEntity(it.id, it.purchaseInvoiceId, it.productId, it.productNameSnapshot, it.unitId, it.unitNameSnapshot, it.conversionFactor, it.quantityPurchased, it.baseQuantityAdded, it.unitCost, it.lineTotal, it.batchId, it.expiryDate, it.productionDate, it.returnedQuantity) })
            transactionDao.insertShifts(payload.cashShifts.map { CashShiftEntity(it.id, it.openedAt, it.closedAt, it.openingBalance, it.expectedCashBalance, it.actualCashCounted, it.discrepancy, enumValueOf(it.status), it.notes, it.deviceId) })
            transactionDao.insertCashMovements(payload.cashMovements.map { CashMovementEntity(it.id, it.shiftId, enumValueOf(it.type), it.amount, it.category, it.description, it.referenceId, it.createdAt, it.deviceId) })
        }

        extractedImages.forEach { (name, bytes) ->
            File(targetImagesDir, name).writeBytes(bytes)
        }

        BackupValidationResult(
            isValid = true,
            summaryMessage = "تمت استعادة البيانات بنجاح",
            productCount = payload.products.size,
            invoiceCount = payload.saleInvoices.size,
            customerCount = payload.customers.size,
            supplierCount = payload.suppliers.size,
            createdAt = payload.createdAt
        )
    }

    override suspend fun seedOptionalDemoData(): Result<Unit> = runCatching {
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val demoProducts = listOf(
                ProductEntity("demo-p1", "حليب كامل الدسم 1 لتر", null, "6210000100011", "cat-dairy", "unit-piece", 9500.0, 12000.0, 48.0, 10.0, true, now, now, deviceId),
                ProductEntity("demo-p2", "زيت دوار الشمس 1 لتر", null, "6210000100028", "cat-grocery", "unit-piece", 19000.0, 23500.0, 30.0, 6.0, true, now, now, deviceId),
                ProductEntity("demo-p3", "أرز بسمتي فاخر 1 كغ", null, "6210000100035", "cat-grocery", "unit-kg", 15000.0, 19000.0, 50.0, 10.0, false, now, now, deviceId),
                ProductEntity("demo-p4", "عصير برتقال طبيعي 250 مل", null, "6210000100042", "cat-drinks", "unit-piece", 4000.0, 5500.0, 72.0, 12.0, true, now, now, deviceId),
                ProductEntity("demo-p5", "سائل جلي ليمون 750 مل", null, "6210000100059", "cat-cleaning", "unit-piece", 11000.0, 14500.0, 18.0, 5.0, false, now, now, deviceId),
                ProductEntity("demo-p6", "لبنة بلدية طازجة 500 غ", null, "6210000100066", "cat-dairy", "unit-piece", 16000.0, 21000.0, 4.0, 5.0, true, now, now, deviceId)
            )
            inventoryDao.insertProducts(demoProducts)
            inventoryDao.insertConversions(
                listOf(
                    ProductUnitConversionEntity("demo-c1", "demo-p1", "unit-carton", "كرتونة (12 حبة)", "6210000900011", 12.0, 138000.0, 114000.0, now, now, deviceId),
                    ProductUnitConversionEntity("demo-c2", "demo-p4", "unit-carton", "كرتونة (24 علبة)", "6210000900042", 24.0, 125000.0, 96000.0, now, now, deviceId)
                )
            )
            inventoryDao.insertBatches(
                listOf(
                    ProductBatchEntity("demo-b1", "demo-p1", "MILK-01", now - 5 * 86_400_000L, now + 6 * 86_400_000L, 24.0, 24.0, 9500.0, null, now, now, deviceId),
                    ProductBatchEntity("demo-b2", "demo-p1", "MILK-02", now - 2 * 86_400_000L, now + 45 * 86_400_000L, 24.0, 24.0, 9500.0, null, now, now, deviceId),
                    ProductBatchEntity("demo-b3", "demo-p6", "LAB-01", now - 20 * 86_400_000L, now - 1 * 86_400_000L, 4.0, 4.0, 16000.0, null, now, now, deviceId)
                )
            )
            partnerDao.insertCustomers(
                listOf(
                    CustomerEntity("demo-cust1", "أحمد المنصور", "0933123456", "شارع الثورة", 0.0, 0.0, "زبون دائم", now, now, deviceId),
                    CustomerEntity("demo-cust2", "سلمى الخطيب", "0944987654", "المزة", 0.0, 0.0, "", now, now, deviceId)
                )
            )
            partnerDao.insertSuppliers(
                listOf(
                    SupplierEntity("demo-sup1", "شركة البركة للمواد الغذائية", "0991112233", "المنطقة الصناعية", 0.0, "", now, now, deviceId),
                    SupplierEntity("demo-sup2", "مؤسسة الفجر للألبان", "0988445566", "ريف دمشق", 0.0, "", now, now, deviceId)
                )
            )
        }
    }

    override suspend fun clearDemoData(): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            listOf("demo-p1", "demo-p2", "demo-p3", "demo-p4", "demo-p5", "demo-p6").forEach {
                inventoryDao.softDeleteProduct(it, now)
            }
            listOf("demo-cust1", "demo-cust2").forEach {
                partnerDao.softDeleteCustomer(it, now)
            }
            listOf("demo-sup1", "demo-sup2").forEach {
                partnerDao.softDeleteSupplier(it, now)
            }
        }
    }

    private fun readAndVerifyZip(file: File): Result<Pair<BackupPayload, Map<String, ByteArray>>> = runCatching {
        require(file.exists() && file.length() > 0) { "ملف النسخة الاحتياطية غير موجود" }
        var manifestBytes: ByteArray? = null
        var dataBytes: ByteArray? = null
        val images = mutableMapOf<String, ByteArray>()

        ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val bytes = zip.readBytes()
                    when {
                        entry.name == "manifest.json" -> manifestBytes = bytes
                        entry.name == "data.json" -> dataBytes = bytes
                        entry.name.startsWith("images/") -> {
                            val imgName = entry.name.removePrefix("images/").substringAfterLast('/')
                            if (imgName.isNotBlank()) images[imgName] = bytes
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val mBytes = manifestBytes ?: error("ملف التحقق manifest.json مفقود")
        val dBytes = dataBytes ?: error("ملف البيانات data.json مفقود")
        val manifest = json.decodeFromString<BackupManifest>(mBytes.toString(Charsets.UTF_8))
        val actualHash = sha256Hex(dBytes)
        require(manifest.sha256 == actualHash) { "فشل تطابق بصمة SHA-256، النسخة تالفة أو معدلة" }

        val payload = json.decodeFromString<BackupPayload>(dBytes.toString(Charsets.UTF_8))
        require(payload.formatVersion == 1) { "إصدار النسخة الاحتياطية غير مدعوم" }
        payload to images
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
