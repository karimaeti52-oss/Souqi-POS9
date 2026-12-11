package com.example.domain.model

import com.example.core.util.FinancialMath
import com.example.core.util.ParsedScaleBarcode
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.PriceMode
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
    val itemDiscount: Double = 0.0,
    val isWeighted: Boolean = false,
    val weightGrams: Long = 0L,
    val overrideLineTotal: Double? = null,
    val priceMode: PriceMode = PriceMode.RETAIL,
    val promotionId: String? = null,
    val promotionDiscount: Double = 0.0
) {
    val grossTotal: Double
        get() = when {
            overrideLineTotal != null -> FinancialMath.roundMoneyDouble(overrideLineTotal)
            isWeighted && weightGrams > 0L -> FinancialMath.calculateWeightedTotalDouble(unitPrice, weightGrams)
            else -> FinancialMath.calculateLineTotal(unitPrice, quantity, 0.0)
        }

    val lineTotal: Double
        get() = FinancialMath.subtractMoney(grossTotal, itemDiscount).coerceAtLeast(0.0)

    val baseQuantity: Double
        get() = if (isWeighted && weightGrams > 0L && conversionFactor == 1.0) {
            FinancialMath.gramsToKg(weightGrams)
        } else {
            quantity * conversionFactor
        }
}

data class ScaleBarcodeParseOutcome(
    val product: ProductEntity,
    val conversion: ProductUnitConversionEntity? = null,
    val parsedScale: ParsedScaleBarcode? = null,
    val weightGrams: Long? = null,
    val embeddedTotalPrice: Double? = null
)

data class SaleCheckoutRequest(
    val invoiceId: String,
    val items: List<CartItemDraft>,
    val customerId: String?,
    val currencyCode: String,
    val exchangeRateToBase: Double,
    val invoiceDiscount: Double,
    val cashTendered: Double,
    val paymentMethod: PaymentMethod,
    val notes: String = "",
    val priceMode: PriceMode = PriceMode.RETAIL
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
    val lineTotal: Double get() = FinancialMath.calculateLineTotal(unitCost, quantity, 0.0)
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

data class SupplierSummaryStat(
    val supplier: SupplierEntity,
    val totalPurchasesAmount: Double,
    val purchaseCount: Int,
    val lastPurchaseAt: Long?
)

data class InventoryValuationReport(
    val totalCostValue: Double = 0.0,
    val totalRetailValue: Double = 0.0,
    val expectedProfitValue: Double = 0.0,
    val activeProductCount: Int = 0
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
    val stagnantProducts: List<ProductEntity> = emptyList(),
    val inventoryValuation: InventoryValuationReport = InventoryValuationReport(),
    val supplierSummaries: List<SupplierSummaryStat> = emptyList(),
    val expiringSoonBatches: List<ProductBatchEntity> = emptyList(),
    val totalCustomerPaymentsCollected: Double = 0.0,
    val totalRefunds: Double = 0.0
)

data class StockAuditLineInput(
    val productId: String,
    val productName: String,
    val expectedStock: Double,
    val countedStock: Double,
    val unitCost: Double
)

data class ProductImportRow(
    val name: String,
    val barcode: String? = null,
    val categoryName: String? = null,
    val unitName: String? = null,
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val currentStock: Double = 0.0,
    val minStockAlert: Double = 5.0,
    val isWeighted: Boolean = false
)

data class ExcelImportSummary(
    val insertedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val errors: List<String> = emptyList()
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
