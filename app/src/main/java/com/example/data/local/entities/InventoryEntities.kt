package com.example.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.sync.newUuid

enum class MeasurementType(val labelAr: String) {
    PIECE("بالقطعة"),
    WEIGHT_GRAM("بالوزن (كغ / غرام)"),
    VOLUME_ML("بالحجم (لتر / مل)")
}

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["baseUnitId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["barcode"]),
        Index(value = ["categoryId"]),
        Index(value = ["baseUnitId"]),
        Index(value = ["name"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String = newUuid(),
    val name: String,
    val imageUri: String? = null,
    val barcode: String? = null,
    val categoryId: String? = null,
    val baseUnitId: String,
    val purchasePrice: Double,
    val salePrice: Double,
    val currentStock: Double = 0.0,
    val minStockAlert: Double = 5.0,
    val trackExpiry: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false,
    // v2 Pro fields
    val isWeighted: Boolean = false,
    val measurementType: MeasurementType = MeasurementType.PIECE,
    val stockBaseGramsOrUnits: Long = 0L,
    val wholesalePrice: Double = 0.0,
    val isQuickAccess: Boolean = false,
    val scalePluCode: String? = null
)

@Entity(
    tableName = "product_unit_conversions",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["unitId"]),
        Index(value = ["barcode"])
    ]
)
data class ProductUnitConversionEntity(
    @PrimaryKey val id: String = newUuid(),
    val productId: String,
    val unitId: String,
    val unitName: String,
    val barcode: String? = null,
    val factorToBase: Double,
    val salePrice: Double,
    val purchasePrice: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false,
    // v2 Pro field
    val wholesalePrice: Double = 0.0
)

@Entity(
    tableName = "product_batches",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["expiryDate"])
    ]
)
data class ProductBatchEntity(
    @PrimaryKey val id: String = newUuid(),
    val productId: String,
    val batchNumber: String,
    val productionDate: Long? = null,
    val expiryDate: Long,
    val initialQuantity: Double,
    val remainingQuantity: Double,
    val costPricePerBaseUnit: Double,
    val purchaseInvoiceId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local",
    val isDeleted: Boolean = false
)

enum class StockMovementType {
    SALE,
    PURCHASE,
    STOCK_IN,
    STOCK_OUT,
    AUDIT_ADJUSTMENT,
    RETURN_IN,
    PURCHASE_RETURN_OUT,
    DAMAGED
}

@Entity(
    tableName = "stock_movements",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["productId"]),
        Index(value = ["createdAt"]),
        Index(value = ["referenceId"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey val id: String = newUuid(),
    val productId: String,
    val batchId: String? = null,
    val movementType: StockMovementType,
    val quantityDelta: Double,
    val unitCostAtTime: Double,
    val referenceId: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deviceId: String = "local"
)
