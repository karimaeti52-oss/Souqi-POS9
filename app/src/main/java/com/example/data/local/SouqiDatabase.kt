package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.CatalogDao
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.PartnerDao
import com.example.data.local.dao.ProFeaturesDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.DebtAuditLogEntity
import com.example.data.local.entities.LocalLicenseStateEntity
import com.example.data.local.entities.ProductBarcodeEntity
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.PromotionEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.PurchaseInvoiceItemEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.ScaleBarcodeConfigEntity
import com.example.data.local.entities.StockAuditEntity
import com.example.data.local.entities.StockAuditItemEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionEntity
import com.example.data.local.entities.UnitEntity

@Database(
    entities = [
        CurrencyEntity::class,
        CategoryEntity::class,
        UnitEntity::class,
        ProductEntity::class,
        ProductUnitConversionEntity::class,
        ProductBatchEntity::class,
        StockMovementEntity::class,
        CustomerEntity::class,
        CustomerTransactionEntity::class,
        SupplierEntity::class,
        SupplierTransactionEntity::class,
        SaleInvoiceEntity::class,
        SaleInvoiceItemEntity::class,
        PurchaseInvoiceEntity::class,
        PurchaseInvoiceItemEntity::class,
        CashShiftEntity::class,
        CashMovementEntity::class,
        ChangeLogEntity::class,
        ProductBarcodeEntity::class,
        PurchasePriceHistoryEntity::class,
        PromotionEntity::class,
        DebtAuditLogEntity::class,
        ScaleBarcodeConfigEntity::class,
        StockAuditEntity::class,
        StockAuditItemEntity::class,
        LocalLicenseStateEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(SouqiConverters::class)
abstract class SouqiDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun partnerDao(): PartnerDao
    abstract fun transactionDao(): TransactionDao
    abstract fun proFeaturesDao(): ProFeaturesDao

    companion object {
        const val DATABASE_NAME = "souqi_pos_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend products table safely without losing existing products
                db.execSQL("ALTER TABLE products ADD COLUMN isWeighted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN measurementType TEXT NOT NULL DEFAULT 'PIECE'")
                db.execSQL("ALTER TABLE products ADD COLUMN stockBaseGramsOrUnits INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN wholesalePrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE products ADD COLUMN isQuickAccess INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN scalePluCode TEXT")

                // Backfill weighted & base unit integer stock for existing v1 products
                db.execSQL(
                    "UPDATE products SET isWeighted = 1, measurementType = 'WEIGHT_GRAM' " +
                        "WHERE baseUnitId IN ('unit-kg', 'unit-g')"
                )
                db.execSQL(
                    "UPDATE products SET isWeighted = 1, measurementType = 'VOLUME_ML' " +
                        "WHERE baseUnitId IN ('unit-liter', 'unit-ml')"
                )
                db.execSQL(
                    "UPDATE products SET stockBaseGramsOrUnits = CAST(ROUND(currentStock * 1000.0) AS INTEGER) " +
                        "WHERE baseUnitId IN ('unit-kg', 'unit-liter')"
                )
                db.execSQL(
                    "UPDATE products SET stockBaseGramsOrUnits = CAST(ROUND(currentStock) AS INTEGER) " +
                        "WHERE baseUnitId NOT IN ('unit-kg', 'unit-liter')"
                )

                // 2. Extend product_unit_conversions
                db.execSQL("ALTER TABLE product_unit_conversions ADD COLUMN wholesalePrice REAL NOT NULL DEFAULT 0.0")

                // 3. Extend customer_transactions for independent Debt Ledger
                db.execSQL("ALTER TABLE customer_transactions ADD COLUMN paidAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE customer_transactions ADD COLUMN remainingAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE customer_transactions ADD COLUMN itemsSummary TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE customer_transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE customer_transactions ADD COLUMN isEdited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE customer_transactions ADD COLUMN isVoided INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE customer_transactions SET updatedAt = createdAt")
                db.execSQL(
                    "UPDATE customer_transactions SET remainingAmount = amount " +
                        "WHERE type IN ('INVOICE_DEBT', 'OPENING_BALANCE')"
                )
                db.execSQL(
                    "UPDATE customer_transactions SET paidAmount = amount " +
                        "WHERE type IN ('PAYMENT_RECEIVED', 'RETURN_CREDIT')"
                )

                // 4. Extend sale_invoices & sale_invoice_items
                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN priceMode TEXT NOT NULL DEFAULT 'RETAIL'")
                db.execSQL("ALTER TABLE sale_invoices ADD COLUMN promotionDiscount REAL NOT NULL DEFAULT 0.0")

                db.execSQL("ALTER TABLE sale_invoice_items ADD COLUMN isWeighted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_invoice_items ADD COLUMN weightGrams INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_invoice_items ADD COLUMN priceMode TEXT NOT NULL DEFAULT 'RETAIL'")
                db.execSQL("ALTER TABLE sale_invoice_items ADD COLUMN promotionId TEXT")

                // 5. Create new Pro tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_barcodes (
                        id TEXT NOT NULL PRIMARY KEY,
                        productId TEXT NOT NULL,
                        barcode TEXT NOT NULL,
                        label TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deviceId TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_barcodes_productId ON product_barcodes(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_product_barcodes_barcode ON product_barcodes(barcode)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS purchase_price_history (
                        id TEXT NOT NULL PRIMARY KEY,
                        productId TEXT NOT NULL,
                        supplierId TEXT,
                        supplierNameSnapshot TEXT,
                        oldPurchasePrice REAL NOT NULL,
                        newPurchasePrice REAL NOT NULL,
                        purchaseInvoiceId TEXT,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        deviceId TEXT NOT NULL,
                        FOREIGN KEY(productId) REFERENCES products(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_price_history_productId ON purchase_price_history(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_price_history_supplierId ON purchase_price_history(supplierId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_purchase_price_history_createdAt ON purchase_price_history(createdAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS promotions (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        productId TEXT,
                        categoryId TEXT,
                        discountType TEXT NOT NULL,
                        discountValue REAL NOT NULL,
                        minQuantity REAL NOT NULL,
                        startAt INTEGER NOT NULL,
                        endAt INTEGER,
                        isActive INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deviceId TEXT NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_promotions_productId ON promotions(productId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_promotions_categoryId ON promotions(categoryId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_promotions_isActive ON promotions(isActive)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS debt_audit_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        customerId TEXT NOT NULL,
                        transactionId TEXT NOT NULL,
                        actionType TEXT NOT NULL,
                        oldAmount REAL NOT NULL,
                        newAmount REAL NOT NULL,
                        oldPaidAmount REAL NOT NULL,
                        newPaidAmount REAL NOT NULL,
                        oldNotes TEXT NOT NULL,
                        newNotes TEXT NOT NULL,
                        oldItemsSummary TEXT NOT NULL,
                        newItemsSummary TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        deviceId TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debt_audit_logs_customerId ON debt_audit_logs(customerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debt_audit_logs_transactionId ON debt_audit_logs(transactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debt_audit_logs_createdAt ON debt_audit_logs(createdAt)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS scale_barcode_configs (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        prefix TEXT NOT NULL,
                        totalLength INTEGER NOT NULL,
                        itemCodeStart INTEGER NOT NULL,
                        itemCodeLength INTEGER NOT NULL,
                        valueType TEXT NOT NULL,
                        valueStart INTEGER NOT NULL,
                        valueLength INTEGER NOT NULL,
                        valueDivisor INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_audits (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        status TEXT NOT NULL,
                        totalItemsCounted INTEGER NOT NULL,
                        totalVarianceValue REAL NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        appliedAt INTEGER,
                        deviceId TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS stock_audit_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        auditId TEXT NOT NULL,
                        productId TEXT NOT NULL,
                        productNameSnapshot TEXT NOT NULL,
                        expectedStock REAL NOT NULL,
                        countedStock REAL NOT NULL,
                        varianceQty REAL NOT NULL,
                        unitCostSnapshot REAL NOT NULL,
                        varianceValue REAL NOT NULL,
                        FOREIGN KEY(auditId) REFERENCES stock_audits(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_audit_items_auditId ON stock_audit_items(auditId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_stock_audit_items_productId ON stock_audit_items(productId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_license_state (
                        id TEXT NOT NULL PRIMARY KEY,
                        storeId TEXT NOT NULL,
                        deviceId TEXT NOT NULL,
                        planCode TEXT NOT NULL,
                        status TEXT NOT NULL,
                        freeSalesCount INTEGER NOT NULL,
                        expiresAt INTEGER,
                        activatedAt INTEGER,
                        lastVerifiedAt INTEGER,
                        licenseTokenHash TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): SouqiDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                SouqiDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
