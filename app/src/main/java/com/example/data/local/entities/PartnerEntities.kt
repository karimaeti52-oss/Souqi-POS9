package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.sync.newUuid

@Entity(
    tableName = "customers",
    indices = [Index(value = ["name"]), Index(value = ["phone"])]
)
data class CustomerEntity(
    @PrimaryKey val id: String = newUuid(),
    val name: String,
    val phone: String = "",
    val address: String = "",
    val totalPurchases: Double = 0.0,
    val currentDebt: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

enum class CustomerTransactionType {
    INVOICE_DEBT,
    PAYMENT_RECEIVED,
    RETURN_CREDIT,
    OPENING_BALANCE
}

@Entity(
    tableName = "customer_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["customerId"]), Index(value = ["createdAt"])]
)
data class CustomerTransactionEntity(
    @PrimaryKey val id: String = newUuid(),
    val customerId: String,
    val type: CustomerTransactionType,
    val amount: Double,
    val balanceAfter: Double,
    val referenceId: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    // v2 Pro Debt Ledger fields
    val paidAmount: Double = 0.0,
    val remainingAmount: Double = 0.0,
    val itemsSummary: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isEdited: Boolean = false,
    val isVoided: Boolean = false
)

@Entity(
    tableName = "suppliers",
    indices = [Index(value = ["name"]), Index(value = ["phone"])]
)
data class SupplierEntity(
    @PrimaryKey val id: String = newUuid(),
    val name: String,
    val phone: String = "",
    val address: String = "",
    val currentBalance: Double = 0.0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

enum class SupplierTransactionType {
    PURCHASE_DEBT,
    PAYMENT_MADE,
    PURCHASE_RETURN,
    OPENING_BALANCE
}

@Entity(
    tableName = "supplier_transactions",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["supplierId"]), Index(value = ["createdAt"])]
)
data class SupplierTransactionEntity(
    @PrimaryKey val id: String = newUuid(),
    val supplierId: String,
    val type: SupplierTransactionType,
    val amount: Double,
    val balanceAfter: Double,
    val referenceId: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
)
