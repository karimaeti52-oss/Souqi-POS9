package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.StockMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    @Query("SELECT * FROM products WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isDeleted = 0 AND isQuickAccess = 1 ORDER BY name ASC")
    fun observeQuickAccessProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isDeleted = 0 AND currentStock <= minStockAlert ORDER BY currentStock ASC")
    fun observeLowStockProducts(): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM products WHERE isDeleted = 0")
    fun observeProductCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM products WHERE isDeleted = 0 AND currentStock <= minStockAlert")
    fun observeLowStockCount(): Flow<Int>

    @Query("SELECT * FROM products WHERE isDeleted = 0")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :barcode AND isDeleted = 0 LIMIT 1")
    suspend fun getProductByBarcode(barcode: String): ProductEntity?

    @Query("SELECT * FROM products WHERE scalePluCode = :pluCode AND isDeleted = 0 LIMIT 1")
    suspend fun getProductByPluCode(pluCode: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET currentStock = currentStock + :delta, updatedAt = :now WHERE id = :productId")
    suspend fun adjustProductStock(productId: String, delta: Double, now: Long)

    @Query(
        "UPDATE products SET currentStock = currentStock + :delta, " +
            "stockBaseGramsOrUnits = stockBaseGramsOrUnits + :deltaIntUnits, " +
            "updatedAt = :now WHERE id = :productId"
    )
    suspend fun adjustProductStockWithInt(productId: String, delta: Double, deltaIntUnits: Long, now: Long)

    @Query("UPDATE products SET isDeleted = 1, updatedAt = :now WHERE id = :productId")
    suspend fun softDeleteProduct(productId: String, now: Long)

    // Unit conversions
    @Query("SELECT * FROM product_unit_conversions WHERE isDeleted = 0")
    fun observeAllConversions(): Flow<List<ProductUnitConversionEntity>>

    @Query("SELECT * FROM product_unit_conversions WHERE productId = :productId AND isDeleted = 0")
    fun observeConversionsForProduct(productId: String): Flow<List<ProductUnitConversionEntity>>

    @Query("SELECT * FROM product_unit_conversions WHERE productId = :productId AND isDeleted = 0")
    suspend fun getConversionsForProduct(productId: String): List<ProductUnitConversionEntity>

    @Query("SELECT * FROM product_unit_conversions WHERE barcode = :barcode AND isDeleted = 0 LIMIT 1")
    suspend fun getConversionByBarcode(barcode: String): ProductUnitConversionEntity?

    @Query("SELECT * FROM product_unit_conversions WHERE isDeleted = 0")
    suspend fun getAllConversions(): List<ProductUnitConversionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversion(conversion: ProductUnitConversionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversions(conversions: List<ProductUnitConversionEntity>)

    @Query("UPDATE product_unit_conversions SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteConversion(id: String, now: Long)

    // Product batches (expiry tracking & FEFO)
    @Query("SELECT * FROM product_batches WHERE isDeleted = 0 ORDER BY expiryDate ASC")
    fun observeAllBatches(): Flow<List<ProductBatchEntity>>

    @Query("SELECT * FROM product_batches WHERE productId = :productId AND isDeleted = 0 ORDER BY expiryDate ASC")
    fun observeBatchesForProduct(productId: String): Flow<List<ProductBatchEntity>>

    @Query("SELECT * FROM product_batches WHERE productId = :productId AND remainingQuantity > 0 AND isDeleted = 0 ORDER BY expiryDate ASC")
    suspend fun getAvailableBatchesFefo(productId: String): List<ProductBatchEntity>

    @Query("SELECT * FROM product_batches WHERE id = :batchId LIMIT 1")
    suspend fun getBatchById(batchId: String): ProductBatchEntity?

    @Query("SELECT * FROM product_batches WHERE isDeleted = 0 AND remainingQuantity > 0 AND expiryDate <= :thresholdMillis ORDER BY expiryDate ASC")
    fun observeExpiringBatches(thresholdMillis: Long): Flow<List<ProductBatchEntity>>

    @Query("SELECT COUNT(DISTINCT productId) FROM product_batches WHERE isDeleted = 0 AND remainingQuantity > 0 AND expiryDate <= :nowMillis")
    fun observeExpiredProductCount(nowMillis: Long): Flow<Int>

    @Query("SELECT * FROM product_batches")
    suspend fun getAllBatchesRaw(): List<ProductBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: ProductBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatches(batches: List<ProductBatchEntity>)

    @Query("UPDATE product_batches SET remainingQuantity = remainingQuantity + :delta, updatedAt = :now WHERE id = :batchId")
    suspend fun adjustBatchRemaining(batchId: String, delta: Double, now: Long)

    // Stock movements
    @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC LIMIT 300")
    fun observeRecentMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY createdAt DESC")
    fun observeMovementsForProduct(productId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements")
    suspend fun getAllMovements(): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovements(movements: List<StockMovementEntity>)
}
