package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.CatalogDao
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.PartnerDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashShiftEntity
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
        ChangeLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(SouqiConverters::class)
abstract class SouqiDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun partnerDao(): PartnerDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        const val DATABASE_NAME = "souqi_pos_db"

        fun create(context: Context): SouqiDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                SouqiDatabase::class.java,
                DATABASE_NAME
            ).build()
        }
    }
}
