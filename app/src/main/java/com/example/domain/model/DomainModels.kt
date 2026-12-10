package com.example.domain.model

import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.SupplierEntity
import kotlinx.serialization.Serializable

@Serializable
data class BatchDeduction(
    val batchId: String,
    val baseQuantity: Double,
    val costPerBaseUnit: Double
)

data class CartItemDraft(
    val lineId: String,
    val product: ProductEntity,
    val unitId: String,
    val unitName: String,
    val conversionFactor: Double,
    val quantity: Double,
    val unitPrice: Double,
    val itemDiscount: Double = 0.0
) {
    val lineTotal: Double
        get() = (quantity * unitPrice - itemDiscount).coerceAtLeast(0.0)
    val baseQuantity: Double
        get() = quantity * conversionFactor
}

data class SaleCheckoutRequest(
    val invoiceId: String,
    val items: List<CartItemDraft>,
    val customerId: String?,
    val currencyCode: String,
    val exchangeRateToBase: Double,
    val invoiceDiscount: Double,
    val cashTendered: Double,
    val paymentMethod: PaymentMethod,
    val notes: String = ""
)

data class SaleCompletionResult(
    val invoice: SaleInvoiceEntity,
    val items: List<SaleInvoiceItemEntity>
)

data class PurchaseItemDraft(
    val productId: String,
    val productName: String,
    val unitId: String,
    val unitName: String,
    val conversionFactor: Double,
    val quantity: Double,
    val unitCost: Double,
    val productionDate: Long? = null,
    val expiryDate: Long? = null,
    val batchNumber: String = ""
) {
    val lineTotal: Double get() = quantity * unitCost
    val baseQuantity: Double get() = quantity * conversionFactor
}

data class PurchaseCheckoutRequest(
    val purchaseId: String,
    val supplierId: String?,
    val items: List<PurchaseItemDraft>,
    val currencyCode: String,
    val exchangeRateToBase: Double,
    val discountAmount: Double,
    val paidAmount: Double,
    val payFromDrawer: Boolean = true,
    val notes: String = ""
)

data class ProductWithDetails(
    val product: ProductEntity,
    val categoryName: String,
    val baseUnitName: String,
    val conversions: List<ProductUnitConversionEntity>,
    val batches: List<ProductBatchEntity>
)

data class SalesChartPoint(
    val label: String,
    val totalSales: Double,
    val netProfit: Double
)

data class DashboardSummary(
    val todaySales: Double = 0.0,
    val todayNetProfit: Double = 0.0,
    val todayInvoiceCount: Int = 0,
    val totalProductCount: Int = 0,
    val lowStockCount: Int = 0,
    val expiredOrExpiringCount: Int = 0,
    val totalCustomerDebt: Double = 0.0,
    val totalSupplierDebt: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val baseCurrency: CurrencyEntity? = null,
    val openShift: CashShiftEntity? = null,
    val recentSales: List<SaleInvoiceEntity> = emptyList(),
    val dailyChart: List<SalesChartPoint> = emptyList(),
    val weeklyChart: List<SalesChartPoint> = emptyList(),
    val monthlyChart: List<SalesChartPoint> = emptyList()
)

data class TopProductStat(
    val productId: String,
    val productName: String,
    val totalQuantitySold: Double,
    val totalRevenue: Double,
    val totalProfit: Double
)

data class BusinessReport(
    val todaySales: Double = 0.0,
    val weekSales: Double = 0.0,
    val monthSales: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val costOfGoodsSold: Double = 0.0,
    val grossProfit: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val otherIncome: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalCustomerDebt: Double = 0.0,
    val totalSupplierDebt: Double = 0.0,
    val currentDrawerCash: Double = 0.0,
    val topSellingProducts: List<TopProductStat> = emptyList(),
    val stagnantProducts: List<ProductEntity> = emptyList()
)

data class BackupValidationResult(
    val isValid: Boolean,
    val summaryMessage: String,
    val productCount: Int = 0,
    val invoiceCount: Int = 0,
    val customerCount: Int = 0,
    val supplierCount: Int = 0,
    val createdAt: Long = 0L
)
