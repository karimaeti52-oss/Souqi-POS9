package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.UnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    // Currencies
    @Query("SELECT * FROM currencies WHERE isDeleted = 0 ORDER BY isBase DESC, code ASC")
    fun observeCurrencies(): Flow<List<CurrencyEntity>>

    @Query("SELECT * FROM currencies WHERE isDeleted = 0")
    suspend fun getAllCurrencies(): List<CurrencyEntity>

    @Query("SELECT * FROM currencies WHERE isBase = 1 AND isDeleted = 0 LIMIT 1")
    suspend fun getBaseCurrency(): CurrencyEntity?

    @Query("SELECT * FROM currencies WHERE code = :code AND isDeleted = 0 LIMIT 1")
    suspend fun getCurrencyByCode(code: String): CurrencyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCurrency(currency: CurrencyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCurrencies(currencies: List<CurrencyEntity>)

    @Update
    suspend fun updateCurrency(currency: CurrencyEntity)

    @Query("UPDATE currencies SET isBase = 0, updatedAt = :now WHERE isBase = 1")
    suspend fun clearBaseCurrency(now: Long)

    @Query("UPDATE currencies SET isBase = 1, exchangeRateToBase = 1.0, updatedAt = :now WHERE id = :currencyId")
    suspend fun setBaseCurrency(currencyId: String, now: Long)

    // Categories
    @Query("SELECT * FROM categories WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isDeleted = 0")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteCategory(id: String, now: Long)

    // Units
    @Query("SELECT * FROM units WHERE isDeleted = 0 ORDER BY isBaseUnit DESC, name ASC")
    fun observeUnits(): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE isDeleted = 0")
    suspend fun getAllUnits(): List<UnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnit(unit: UnitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnits(units: List<UnitEntity>)

    @Query("UPDATE units SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteUnit(id: String, now: Long)

    // Change logs for sync readiness
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChangeLog(log: ChangeLogEntity)

    @Query("SELECT * FROM change_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeRecentChangeLogs(): Flow<List<ChangeLogEntity>>

    @Query("SELECT COUNT(*) FROM change_logs WHERE syncState = 'PENDING'")
    fun observePendingChangeCount(): Flow<Int>

    @Query("SELECT * FROM change_logs")
    suspend fun getAllChangeLogs(): List<ChangeLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChangeLogs(logs: List<ChangeLogEntity>)
}
