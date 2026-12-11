package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.sync.newUuid
import com.example.core.util.ScaleValueType

@Entity(
    tableName = "product_barcodes",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["productId"]), Index(value = ["barcode"])]
)
data class ProductBarcodeEntity(
    @PrimaryKey val id: String = newUuid(),
    val productId: String,
    val barcode: String,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "purchase_price_history",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["productId"]), Index(value = ["supplierId"]), Index(value = ["createdAt"])]
)
data class PurchasePriceHistoryEntity(
    @PrimaryKey val id: String = newUuid(),
    val productId: String,
    val supplierId: String? = null,
    val supplierNameSnapshot: String? = null,
    val oldPurchasePrice: Double,
    val newPurchasePrice: Double,
    val purchaseInvoiceId: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
)

enum class PromotionDiscountType(val labelAr: String) {
    PERCENTAGE("نسبة مئوية %"),
    FIXED_AMOUNT("مبلغ ثابت")
}

@Entity(
    tableName = "promotions",
    indices = [Index(value = ["productId"]), Index(value = ["categoryId"]), Index(value = ["isActive"])]
)
data class PromotionEntity(
    @PrimaryKey val id: String = newUuid(),
    val title: String,
    val productId: String? = null,
    val categoryId: String? = null,
    val discountType: PromotionDiscountType = PromotionDiscountType.PERCENTAGE,
    val discountValue: Double,
    val minQuantity: Double = 1.0,
    val startAt: Long = System.currentTimeMillis(),
    val endAt: Long? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

enum class DebtAuditAction(val labelAr: String) {
    CREATED("إنشاء حركة"),
    EDITED("تعديل حركة"),
    VOIDED("إلغاء حركة")
}

@Entity(
    tableName = "debt_audit_logs",
    indices = [Index(value = ["customerId"]), Index(value = ["transactionId"]), Index(value = ["createdAt"])]
)
data class DebtAuditLogEntity(
    @PrimaryKey val id: String = newUuid(),
    val customerId: String,
    val transactionId: String,
    val actionType: DebtAuditAction = DebtAuditAction.EDITED,
    val oldAmount: Double,
    val newAmount: Double,
    val oldPaidAmount: Double,
    val newPaidAmount: Double,
    val oldNotes: String = "",
    val newNotes: String = "",
    val oldItemsSummary: String = "",
    val newItemsSummary: String = "",
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
)

@Entity(tableName = "scale_barcode_configs")
data class ScaleBarcodeConfigEntity(
    @PrimaryKey val id: String = newUuid(),
    val name: String,
    val prefix: String,
    val totalLength: Int = 13,
    val itemCodeStart: Int = 2,
    val itemCodeLength: Int = 5,
    val valueType: ScaleValueType = ScaleValueType.WEIGHT_GRAMS,
    val valueStart: Int = 7,
    val valueLength: Int = 5,
    val valueDivisor: Int = 1,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

enum class StockAuditStatus(val labelAr: String) {
    DRAFT("مسودة"),
    APPLIED("معتمد ومطبق")
}

@Entity(tableName = "stock_audits")
data class StockAuditEntity(
    @PrimaryKey val id: String = newUuid(),
    val title: String,
    val status: StockAuditStatus = StockAuditStatus.APPLIED,
    val totalItemsCounted: Int,
    val totalVarianceValue: Double,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val appliedAt: Long? = null,
    val deviceId: String = "local"
)

@Entity(
    tableName = "stock_audit_items",
    foreignKeys = [
        ForeignKey(
            entity = StockAuditEntity::class,
            parentColumns = ["id"],
            childColumns = ["auditId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["auditId"]), Index(value = ["productId"])]
)
data class StockAuditItemEntity(
    @PrimaryKey val id: String = newUuid(),
    val auditId: String,
    val productId: String,
    val productNameSnapshot: String,
    val expectedStock: Double,
    val countedStock: Double,
    val varianceQty: Double,
    val unitCostSnapshot: Double,
    val varianceValue: Double
)

@Entity(tableName = "local_license_state")
data class LocalLicenseStateEntity(
    @PrimaryKey val id: String = "primary",
    val storeId: String,
    val deviceId: String,
    val planCode: String = "FREE_TRIAL_40",
    val status: String = "UNRESTRICTED_V1",
    val freeSalesCount: Int = 0,
    val expiresAt: Long? = null,
    val activatedAt: Long? = null,
    val lastVerifiedAt: Long? = null,
    val licenseTokenHash: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
