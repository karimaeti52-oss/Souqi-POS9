package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.sync.SyncState
import com.example.core.sync.newUuid

enum class PaymentMethod {
    CASH,
    PARTIAL,
    CREDIT
}

enum class InvoiceStatus {
    COMPLETED,
    PARTIAL_RETURN,
    RETURNED
}

enum class PriceMode(val labelAr: String) {
    RETAIL("تجزئة"),
    WHOLESALE("جملة")
}

@Entity(
    tableName = "sale_invoices",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["createdAt"])
    ]
)
data class SaleInvoiceEntity(
    @PrimaryKey val id: String = newUuid(),
    val invoiceNumber: Long,
    val customerId: String? = null,
    val customerNameSnapshot: String? = null,
    val currencyCode: String,
    val exchangeRateAtSale: Double,
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val totalAmount: Double,
    val totalCostOfGoodsSold: Double,
    val paidAmount: Double,
    val remainingDebt: Double,
    val changeReturned: Double = 0.0,
    val paymentMethod: PaymentMethod,
    val status: InvoiceStatus = InvoiceStatus.COMPLETED,
    val isProcessed: Boolean = true,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    // v2 Pro fields
    val priceMode: PriceMode = PriceMode.RETAIL,
    val promotionDiscount: Double = 0.0
)

@Entity(
    tableName = "sale_invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleInvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["invoiceId"]), Index(value = ["productId"])]
)
data class SaleInvoiceItemEntity(
    @PrimaryKey val id: String = newUuid(),
    val invoiceId: String,
    val productId: String,
    val productNameSnapshot: String,
    val unitId: String,
    val unitNameSnapshot: String,
    val conversionFactor: Double = 1.0,
    val quantitySold: Double,
    val baseQuantityDeducted: Double,
    val unitSalePrice: Double,
    val unitCostAtSale: Double,
    val itemDiscount: Double = 0.0,
    val lineTotal: Double,
    val returnedQuantity: Double = 0.0,
    val batchDeductionsJson: String = "[]",
    // v2 Pro fields
    val isWeighted: Boolean = false,
    val weightGrams: Long = 0L,
    val priceMode: PriceMode = PriceMode.RETAIL,
    val promotionId: String? = null
)

@Entity(
    tableName = "purchase_invoices",
    foreignKeys = [
        ForeignKey(
            entity = SupplierEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["supplierId"]),
        Index(value = ["createdAt"])
    ]
)
data class PurchaseInvoiceEntity(
    @PrimaryKey val id: String = newUuid(),
    val invoiceNumber: Long,
    val supplierId: String? = null,
    val supplierNameSnapshot: String? = null,
    val currencyCode: String,
    val exchangeRateAtPurchase: Double,
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val totalAmount: Double,
    val paidAmount: Double,
    val remainingBalance: Double,
    val status: InvoiceStatus = InvoiceStatus.COMPLETED,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
)

@Entity(
    tableName = "purchase_invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseInvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseInvoiceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["purchaseInvoiceId"]), Index(value = ["productId"])]
)
data class PurchaseInvoiceItemEntity(
    @PrimaryKey val id: String = newUuid(),
    val purchaseInvoiceId: String,
    val productId: String,
    val productNameSnapshot: String,
    val unitId: String,
    val unitNameSnapshot: String,
    val conversionFactor: Double = 1.0,
    val quantityPurchased: Double,
    val baseQuantityAdded: Double,
    val unitCost: Double,
    val lineTotal: Double,
    val batchId: String? = null,
    val expiryDate: Long? = null,
    val productionDate: Long? = null,
    val returnedQuantity: Double = 0.0
)

enum class CashShiftStatus {
    OPEN,
    CLOSED
}

@Entity(
    tableName = "cash_shifts",
    indices = [Index(value = ["status"]), Index(value = ["openedAt"])]
)
data class CashShiftEntity(
    @PrimaryKey val id: String = newUuid(),
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val openingBalance: Double = 0.0,
    val expectedCashBalance: Double = 0.0,
    val actualCashCounted: Double? = null,
    val discrepancy: Double? = null,
    val status: CashShiftStatus = CashShiftStatus.OPEN,
    val notes: String = "",
    val deviceId: String = "local"
)

enum class CashMovementType {
    CASH_IN,
    CASH_OUT,
    EXPENSE,
    OTHER_INCOME,
    SALE_CASH_RECEIPT,
    CUSTOMER_DEBT_PAYMENT,
    SUPPLIER_PAYMENT,
    SALE_REFUND
}

@Entity(
    tableName = "cash_movements",
    indices = [Index(value = ["shiftId"]), Index(value = ["createdAt"]), Index(value = ["type"])]
)
data class CashMovementEntity(
    @PrimaryKey val id: String = newUuid(),
    val shiftId: String? = null,
    val type: CashMovementType,
    val amount: Double,
    val category: String = "",
    val description: String = "",
    val referenceId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
)

@Entity(
    tableName = "change_logs",
    indices = [Index(value = ["syncState"]), Index(value = ["createdAt"])]
)
data class ChangeLogEntity(
    @PrimaryKey val id: String = newUuid(),
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val syncState: SyncState = SyncState.PENDING
)
