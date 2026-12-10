package com.example.domain.repository

import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.CategoryEntity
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
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionEntity
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.BackupValidationResult
import com.example.domain.model.BusinessReport
import com.example.domain.model.DashboardSummary
import com.example.domain.model.PurchaseCheckoutRequest
import com.example.domain.model.SaleCheckoutRequest
import com.example.domain.model.SaleCompletionResult
import kotlinx.coroutines.flow.Flow
import java.io.File

interface PosRepository {
    fun observeRecentSales(limit: Int = 50): Flow<List<SaleInvoiceEntity>>
    fun observeAllSales(): Flow<List<SaleInvoiceEntity>>
    fun observeSaleItems(invoiceId: String): Flow<List<SaleInvoiceItemEntity>>
    suspend fun getSaleWithItems(invoiceId: String): Pair<SaleInvoiceEntity, List<SaleInvoiceItemEntity>>?
    suspend fun findProductByBarcode(barcode: String): Pair<ProductEntity, ProductUnitConversionEntity?>?
    suspend fun completeSale(request: SaleCheckoutRequest): Result<SaleCompletionResult>
    suspend fun processSaleReturn(
        invoiceId: String,
        returnQuantitiesByItemId: Map<String, Double>,
        refundCashFromDrawer: Boolean,
        reason: String
    ): Result<Unit>
}

interface InventoryRepository {
    fun observeProducts(): Flow<List<ProductEntity>>
    fun observeLowStockProducts(): Flow<List<ProductEntity>>
    fun observeCategories(): Flow<List<CategoryEntity>>
    fun observeUnits(): Flow<List<UnitEntity>>
    fun observeAllConversions(): Flow<List<ProductUnitConversionEntity>>
    fun observeAllBatches(): Flow<List<ProductBatchEntity>>
    fun observeExpiringBatches(thresholdMillis: Long): Flow<List<ProductBatchEntity>>
    fun observeRecentMovements(): Flow<List<StockMovementEntity>>

    suspend fun ensureMasterDefaults()
    suspend fun saveProduct(
        product: ProductEntity,
        conversions: List<ProductUnitConversionEntity>
    ): Result<Unit>
    suspend fun deleteProduct(productId: String)
    suspend fun saveCategory(name: String, colorHex: String = "#0B6E5C"): Result<CategoryEntity>
    suspend fun deleteCategory(categoryId: String)
    suspend fun saveUnit(name: String, symbol: String, isBaseUnit: Boolean = true): Result<UnitEntity>
    suspend fun addBatch(batch: ProductBatchEntity): Result<Unit>
    suspend fun adjustStock(
        productId: String,
        quantityDeltaBase: Double,
        movementType: StockMovementType,
        batchId: String? = null,
        unitCost: Double? = null,
        notes: String = ""
    ): Result<Unit>
}

interface PartnerRepository {
    fun observeCustomers(): Flow<List<CustomerEntity>>
    fun observeCustomerTransactions(customerId: String): Flow<List<CustomerTransactionEntity>>
    fun observeCustomerInvoices(customerId: String): Flow<List<SaleInvoiceEntity>>
    suspend fun saveCustomer(customer: CustomerEntity): Result<Unit>
    suspend fun deleteCustomer(customerId: String)
    suspend fun recordCustomerPayment(customerId: String, amount: Double, notes: String): Result<Unit>

    fun observeSuppliers(): Flow<List<SupplierEntity>>
    fun observeSupplierTransactions(supplierId: String): Flow<List<SupplierTransactionEntity>>
    fun observeSupplierPurchases(supplierId: String): Flow<List<PurchaseInvoiceEntity>>
    fun observeAllPurchases(): Flow<List<PurchaseInvoiceEntity>>
    suspend fun getPurchaseWithItems(purchaseId: String): Pair<PurchaseInvoiceEntity, List<PurchaseInvoiceItemEntity>>?
    suspend fun saveSupplier(supplier: SupplierEntity): Result<Unit>
    suspend fun deleteSupplier(supplierId: String)
    suspend fun recordSupplierPayment(supplierId: String, amount: Double, payFromDrawer: Boolean, notes: String): Result<Unit>
    suspend fun completePurchase(request: PurchaseCheckoutRequest): Result<PurchaseInvoiceEntity>
    suspend fun processPurchaseReturn(
        purchaseId: String,
        returnQuantitiesByItemId: Map<String, Double>,
        notes: String
    ): Result<Unit>
}

interface CashAndReportRepository {
    fun observeOpenShift(): Flow<CashShiftEntity?>
    fun observeAllShifts(): Flow<List<CashShiftEntity>>
    fun observeCashMovements(): Flow<List<CashMovementEntity>>
    fun observeDashboardSummary(expiryAlertDays: Int): Flow<DashboardSummary>
    fun observeBusinessReport(startMillis: Long, endMillis: Long): Flow<BusinessReport>

    suspend fun openShift(openingBalance: Double, notes: String = ""): Result<CashShiftEntity>
    suspend fun closeShift(shiftId: String, actualCashCounted: Double, notes: String = ""): Result<CashShiftEntity>
    suspend fun recordCashMovement(
        type: CashMovementType,
        amount: Double,
        category: String,
        description: String
    ): Result<Unit>
}

interface CurrencyRepository {
    fun observeCurrencies(): Flow<List<CurrencyEntity>>
    suspend fun saveCurrency(currency: CurrencyEntity): Result<Unit>
    suspend fun setBaseCurrency(currencyId: String): Result<Unit>
    suspend fun updateExchangeRate(currencyId: String, newRate: Double): Result<Unit>
}

interface BackupRepository {
    suspend fun exportBackupToFile(destinationDir: File): Result<File>
    suspend fun validateBackupFile(file: File): BackupValidationResult
    suspend fun restoreFromBackupFile(file: File): Result<BackupValidationResult>
    suspend fun seedOptionalDemoData(): Result<Unit>
    suspend fun clearDemoData(): Result<Unit>
}
