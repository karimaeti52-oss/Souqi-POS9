package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entities.DebtAuditLogEntity
import com.example.data.local.entities.LocalLicenseStateEntity
import com.example.data.local.entities.ProductBarcodeEntity
import com.example.data.local.entities.PromotionEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.ScaleBarcodeConfigEntity
import com.example.data.local.entities.StockAuditEntity
import com.example.data.local.entities.StockAuditItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProFeaturesDao {
    // Multiple barcodes per product
    @Query("SELECT * FROM product_barcodes WHERE isDeleted = 0")
    fun observeAllProductBarcodes(): Flow<List<ProductBarcodeEntity>>

    @Query("SELECT * FROM product_barcodes WHERE productId = :productId AND isDeleted = 0")
    fun observeBarcodesForProduct(productId: String): Flow<List<ProductBarcodeEntity>>

    @Query("SELECT * FROM product_barcodes WHERE productId = :productId AND isDeleted = 0")
    suspend fun getBarcodesForProduct(productId: String): List<ProductBarcodeEntity>

    @Query("SELECT * FROM product_barcodes WHERE barcode = :barcode AND isDeleted = 0 LIMIT 1")
    suspend fun getProductBarcodeByCode(barcode: String): ProductBarcodeEntity?

    @Query("SELECT * FROM product_barcodes WHERE isDeleted = 0")
    suspend fun getAllProductBarcodes(): List<ProductBarcodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductBarcodes(items: List<ProductBarcodeEntity>)

    @Query("UPDATE product_barcodes SET isDeleted = 1, updatedAt = :now WHERE productId = :productId")
    suspend fun softDeleteAllBarcodesForProduct(productId: String, now: Long)

    // Purchase Price History & Supplier Comparison
    @Query("SELECT * FROM purchase_price_history ORDER BY createdAt DESC LIMIT 500")
    fun observeAllPurchasePriceHistory(): Flow<List<PurchasePriceHistoryEntity>>

    @Query("SELECT * FROM purchase_price_history WHERE productId = :productId ORDER BY createdAt DESC")
    fun observePriceHistoryForProduct(productId: String): Flow<List<PurchasePriceHistoryEntity>>

    @Query("SELECT * FROM purchase_price_history")
    suspend fun getAllPurchasePriceHistory(): List<PurchasePriceHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPriceHistory(entry: PurchasePriceHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPriceHistoryList(entries: List<PurchasePriceHistoryEntity>)

    // Promotions
    @Query("SELECT * FROM promotions WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAllPromotions(): Flow<List<PromotionEntity>>

    @Query(
        "SELECT * FROM promotions WHERE isDeleted = 0 AND isActive = 1 " +
            "AND startAt <= :now AND (endAt IS NULL OR endAt >= :now)"
    )
    fun observeActivePromotions(now: Long): Flow<List<PromotionEntity>>

    @Query(
        "SELECT * FROM promotions WHERE isDeleted = 0 AND isActive = 1 " +
            "AND startAt <= :now AND (endAt IS NULL OR endAt >= :now)"
    )
    suspend fun getActivePromotions(now: Long): List<PromotionEntity>

    @Query("SELECT * FROM promotions WHERE isDeleted = 0")
    suspend fun getAllPromotions(): List<PromotionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromotion(promotion: PromotionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPromotions(promotions: List<PromotionEntity>)

    @Query("UPDATE promotions SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeletePromotion(id: String, now: Long)

    // Debt Ledger Immutable Audit Logs
    @Query("SELECT * FROM debt_audit_logs WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun observeDebtAuditLogsForCustomer(customerId: String): Flow<List<DebtAuditLogEntity>>

    @Query("SELECT * FROM debt_audit_logs WHERE transactionId = :txId ORDER BY createdAt DESC")
    fun observeDebtAuditLogsForTransaction(txId: String): Flow<List<DebtAuditLogEntity>>

    @Query("SELECT * FROM debt_audit_logs")
    suspend fun getAllDebtAuditLogs(): List<DebtAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebtAuditLog(log: DebtAuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebtAuditLogs(logs: List<DebtAuditLogEntity>)

    // Electronic Scale Barcode Rules
    @Query("SELECT * FROM scale_barcode_configs ORDER BY createdAt ASC")
    fun observeScaleConfigs(): Flow<List<ScaleBarcodeConfigEntity>>

    @Query("SELECT * FROM scale_barcode_configs WHERE isActive = 1 ORDER BY createdAt ASC")
    suspend fun getActiveScaleConfigs(): List<ScaleBarcodeConfigEntity>

    @Query("SELECT * FROM scale_barcode_configs")
    suspend fun getAllScaleConfigs(): List<ScaleBarcodeConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScaleConfig(config: ScaleBarcodeConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScaleConfigs(configs: List<ScaleBarcodeConfigEntity>)

    @Query("DELETE FROM scale_barcode_configs WHERE id = :id")
    suspend fun deleteScaleConfig(id: String)

    // Stock Audits (Stocktaking)
    @Query("SELECT * FROM stock_audits ORDER BY createdAt DESC")
    fun observeStockAudits(): Flow<List<StockAuditEntity>>

    @Query("SELECT * FROM stock_audit_items WHERE auditId = :auditId")
    fun observeStockAuditItems(auditId: String): Flow<List<StockAuditItemEntity>>

    @Query("SELECT * FROM stock_audits")
    suspend fun getAllStockAudits(): List<StockAuditEntity>

    @Query("SELECT * FROM stock_audit_items")
    suspend fun getAllStockAuditItems(): List<StockAuditItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockAudit(audit: StockAuditEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockAudits(audits: List<StockAuditEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockAuditItems(items: List<StockAuditItemEntity>)

    // Local License State (Non-blocking in v1)
    @Query("SELECT * FROM local_license_state WHERE id = 'primary' LIMIT 1")
    fun observeLocalLicenseState(): Flow<LocalLicenseStateEntity?>

    @Query("SELECT * FROM local_license_state WHERE id = 'primary' LIMIT 1")
    suspend fun getLocalLicenseState(): LocalLicenseStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalLicenseState(state: LocalLicenseStateEntity)

    @Query("UPDATE local_license_state SET freeSalesCount = freeSalesCount + 1, updatedAt = :now WHERE id = 'primary'")
    suspend fun incrementSalesCounter(now: Long)
}
