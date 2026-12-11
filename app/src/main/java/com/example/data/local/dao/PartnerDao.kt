package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PartnerDao {
    // Customers
    @Query("SELECT * FROM customers WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT COALESCE(SUM(currentDebt), 0.0) FROM customers WHERE isDeleted = 0 AND currentDebt > 0")
    fun observeTotalCustomerDebt(): Flow<Double>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE isDeleted = 0")
    suspend fun getAllCustomers(): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteCustomer(id: String, now: Long)

    @Query("SELECT * FROM customer_transactions WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun observeCustomerTransactions(customerId: String): Flow<List<CustomerTransactionEntity>>

    @Query("SELECT * FROM customer_transactions ORDER BY createdAt DESC")
    fun observeAllCustomerTransactions(): Flow<List<CustomerTransactionEntity>>

    @Query("SELECT * FROM customer_transactions WHERE customerId = :customerId AND isVoided = 0 ORDER BY createdAt ASC")
    suspend fun getActiveCustomerTransactionsAsc(customerId: String): List<CustomerTransactionEntity>

    @Query("SELECT * FROM customer_transactions WHERE id = :txId LIMIT 1")
    suspend fun getCustomerTransactionById(txId: String): CustomerTransactionEntity?

    @Query("SELECT * FROM customer_transactions")
    suspend fun getAllCustomerTransactions(): List<CustomerTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerTransaction(tx: CustomerTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerTransactions(txs: List<CustomerTransactionEntity>)

    @Update
    suspend fun updateCustomerTransaction(tx: CustomerTransactionEntity)

    // Suppliers
    @Query("SELECT * FROM suppliers WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT COALESCE(SUM(currentBalance), 0.0) FROM suppliers WHERE isDeleted = 0 AND currentBalance > 0")
    fun observeTotalSupplierDebt(): Flow<Double>

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getSupplierById(id: String): SupplierEntity?

    @Query("SELECT * FROM suppliers WHERE isDeleted = 0")
    suspend fun getAllSuppliers(): List<SupplierEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplier(supplier: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuppliers(suppliers: List<SupplierEntity>)

    @Update
    suspend fun updateSupplier(supplier: SupplierEntity)

    @Query("UPDATE suppliers SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteSupplier(id: String, now: Long)

    @Query("SELECT * FROM supplier_transactions WHERE supplierId = :supplierId ORDER BY createdAt DESC")
    fun observeSupplierTransactions(supplierId: String): Flow<List<SupplierTransactionEntity>>

    @Query("SELECT * FROM supplier_transactions")
    suspend fun getAllSupplierTransactions(): List<SupplierTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierTransaction(tx: SupplierTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierTransactions(txs: List<SupplierTransactionEntity>)
}
