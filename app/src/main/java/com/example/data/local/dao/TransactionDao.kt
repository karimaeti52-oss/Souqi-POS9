package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.PurchaseInvoiceItemEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    // Sales Invoices
    @Query("SELECT * FROM sale_invoices ORDER BY createdAt DESC")
    fun observeAllSaleInvoices(): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT * FROM sale_invoices ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentSaleInvoices(limit: Int): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT * FROM sale_invoices WHERE createdAt >= :startMillis AND createdAt <= :endMillis ORDER BY createdAt DESC")
    fun observeSaleInvoicesInRange(startMillis: Long, endMillis: Long): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT * FROM sale_invoices WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun observeCustomerSaleInvoices(customerId: String): Flow<List<SaleInvoiceEntity>>

    @Query("SELECT * FROM sale_invoices WHERE id = :invoiceId LIMIT 1")
    suspend fun getSaleInvoiceById(invoiceId: String): SaleInvoiceEntity?

    @Query("SELECT COALESCE(MAX(invoiceNumber), 1000) FROM sale_invoices")
    suspend fun getMaxSaleInvoiceNumber(): Long

    @Query("SELECT * FROM sale_invoices")
    suspend fun getAllSaleInvoices(): List<SaleInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSaleInvoice(invoice: SaleInvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleInvoices(invoices: List<SaleInvoiceEntity>)

    @Update
    suspend fun updateSaleInvoice(invoice: SaleInvoiceEntity)

    @Query("SELECT * FROM sale_invoice_items WHERE invoiceId = :invoiceId")
    suspend fun getSaleItemsForInvoice(invoiceId: String): List<SaleInvoiceItemEntity>

    @Query("SELECT * FROM sale_invoice_items WHERE invoiceId = :invoiceId")
    fun observeSaleItemsForInvoice(invoiceId: String): Flow<List<SaleInvoiceItemEntity>>

    @Query("SELECT * FROM sale_invoice_items")
    fun observeAllSaleItems(): Flow<List<SaleInvoiceItemEntity>>

    @Query("SELECT * FROM sale_invoice_items")
    suspend fun getAllSaleItems(): List<SaleInvoiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleInvoiceItemEntity>)

    @Update
    suspend fun updateSaleItem(item: SaleInvoiceItemEntity)

    // Purchase Invoices
    @Query("SELECT * FROM purchase_invoices ORDER BY createdAt DESC")
    fun observeAllPurchaseInvoices(): Flow<List<PurchaseInvoiceEntity>>

    @Query("SELECT * FROM purchase_invoices WHERE supplierId = :supplierId ORDER BY createdAt DESC")
    fun observeSupplierPurchaseInvoices(supplierId: String): Flow<List<PurchaseInvoiceEntity>>

    @Query("SELECT * FROM purchase_invoices WHERE id = :id LIMIT 1")
    suspend fun getPurchaseInvoiceById(id: String): PurchaseInvoiceEntity?

    @Query("SELECT COALESCE(MAX(invoiceNumber), 2000) FROM purchase_invoices")
    suspend fun getMaxPurchaseInvoiceNumber(): Long

    @Query("SELECT * FROM purchase_invoices")
    suspend fun getAllPurchaseInvoices(): List<PurchaseInvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseInvoice(invoice: PurchaseInvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseInvoices(invoices: List<PurchaseInvoiceEntity>)

    @Update
    suspend fun updatePurchaseInvoice(invoice: PurchaseInvoiceEntity)

    @Query("SELECT * FROM purchase_invoice_items WHERE purchaseInvoiceId = :purchaseId")
    suspend fun getPurchaseItemsForInvoice(purchaseId: String): List<PurchaseInvoiceItemEntity>

    @Query("SELECT * FROM purchase_invoice_items")
    suspend fun getAllPurchaseItems(): List<PurchaseInvoiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseInvoiceItemEntity>)

    @Update
    suspend fun updatePurchaseItem(item: PurchaseInvoiceItemEntity)

    // Cash Shifts & Movements
    @Query("SELECT * FROM cash_shifts WHERE status = 'OPEN' ORDER BY openedAt DESC LIMIT 1")
    fun observeOpenShift(): Flow<CashShiftEntity?>

    @Query("SELECT * FROM cash_shifts WHERE status = 'OPEN' ORDER BY openedAt DESC LIMIT 1")
    suspend fun getOpenShift(): CashShiftEntity?

    @Query("SELECT * FROM cash_shifts ORDER BY openedAt DESC")
    fun observeAllShifts(): Flow<List<CashShiftEntity>>

    @Query("SELECT * FROM cash_shifts")
    suspend fun getAllShifts(): List<CashShiftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShift(shift: CashShiftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShifts(shifts: List<CashShiftEntity>)

    @Update
    suspend fun updateShift(shift: CashShiftEntity)

    @Query("SELECT * FROM cash_movements ORDER BY createdAt DESC")
    fun observeAllCashMovements(): Flow<List<CashMovementEntity>>

    @Query("SELECT * FROM cash_movements WHERE shiftId = :shiftId ORDER BY createdAt DESC")
    fun observeShiftCashMovements(shiftId: String): Flow<List<CashMovementEntity>>

    @Query("SELECT * FROM cash_movements WHERE shiftId = :shiftId")
    suspend fun getCashMovementsForShift(shiftId: String): List<CashMovementEntity>

    @Query("SELECT * FROM cash_movements")
    suspend fun getAllCashMovements(): List<CashMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashMovement(movement: CashMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashMovements(movements: List<CashMovementEntity>)
}
