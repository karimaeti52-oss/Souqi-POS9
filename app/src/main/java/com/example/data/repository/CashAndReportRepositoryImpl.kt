package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.core.util.FinancialMath
import com.example.core.util.FormatUtils
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.CashShiftStatus
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.SupplierEntity
import com.example.domain.model.BusinessReport
import com.example.domain.model.DashboardSummary
import com.example.domain.model.InventoryValuationReport
import com.example.domain.model.SalesChartPoint
import com.example.domain.model.SupplierSummaryStat
import com.example.domain.model.TopProductStat
import com.example.domain.repository.CashAndReportRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class CashAndReportRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : CashAndReportRepository {

    private val transactionDao = db.transactionDao()
    private val inventoryDao = db.inventoryDao()
    private val partnerDao = db.partnerDao()
    private val catalogDao = db.catalogDao()

    override fun observeOpenShift(): Flow<CashShiftEntity?> = transactionDao.observeOpenShift()
    override fun observeAllShifts(): Flow<List<CashShiftEntity>> = transactionDao.observeAllShifts()
    override fun observeCashMovements(): Flow<List<CashMovementEntity>> = transactionDao.observeAllCashMovements()

    override fun observeDashboardSummary(expiryAlertDays: Int): Flow<DashboardSummary> {
        val now = System.currentTimeMillis()
        val threshold = now + expiryAlertDays * 86_400_000L

        return combine(
            transactionDao.observeAllSaleInvoices(),
            inventoryDao.observeAllProducts(),
            inventoryDao.observeExpiringBatches(threshold),
            partnerDao.observeTotalCustomerDebt(),
            partnerDao.observeTotalSupplierDebt(),
            transactionDao.observeAllCashMovements(),
            catalogDao.observeCurrencies(),
            transactionDao.observeOpenShift()
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val sales = values[0] as List<SaleInvoiceEntity>
            @Suppress("UNCHECKED_CAST")
            val products = values[1] as List<ProductEntity>
            @Suppress("UNCHECKED_CAST")
            val expiringBatches = values[2] as List<ProductBatchEntity>
            val customerDebt = values[3] as Double
            val supplierDebt = values[4] as Double
            @Suppress("UNCHECKED_CAST")
            val movements = values[5] as List<CashMovementEntity>
            @Suppress("UNCHECKED_CAST")
            val currencies = values[6] as List<com.example.data.local.entities.CurrencyEntity>
            val openShift = values[7] as CashShiftEntity?

            val todayStart = FormatUtils.startOfTodayMillis()
            val todaySalesList = sales.filter { it.createdAt >= todayStart }
            val todaySalesTotal = todaySalesList.sumOf { it.totalAmount }
            // Historical profit strictly uses immutable COGS snapshot at sale time
            val todayGrossProfit = todaySalesList.sumOf { it.totalAmount - it.totalCostOfGoodsSold }
            val todayExpenses = movements
                .filter { it.createdAt >= todayStart && it.type == CashMovementType.EXPENSE }
                .sumOf { it.amount }
            val todayOtherIncome = movements
                .filter { it.createdAt >= todayStart && it.type == CashMovementType.OTHER_INCOME }
                .sumOf { it.amount }

            val dailyChart = buildDailyChart(sales, movements)
            val weeklyChart = buildWeeklyChart(sales, movements)
            val monthlyChart = buildMonthlyChart(sales, movements)

            DashboardSummary(
                todaySales = FinancialMath.roundMoneyDouble(todaySalesTotal),
                todayNetProfit = FinancialMath.roundMoneyDouble(todayGrossProfit + todayOtherIncome - todayExpenses),
                todayInvoiceCount = todaySalesList.size,
                totalProductCount = products.size,
                lowStockCount = products.count { it.currentStock <= it.minStockAlert },
                expiredOrExpiringCount = expiringBatches.map { it.productId }.distinct().size,
                totalCustomerDebt = customerDebt,
                totalSupplierDebt = supplierDebt,
                todayExpenses = todayExpenses,
                baseCurrency = currencies.firstOrNull { it.isBase } ?: currencies.firstOrNull(),
                openShift = openShift,
                recentSales = sales.take(8),
                dailyChart = dailyChart,
                weeklyChart = weeklyChart,
                monthlyChart = monthlyChart
            )
        }
    }

    override fun observeBusinessReport(startMillis: Long, endMillis: Long): Flow<BusinessReport> {
        val now = System.currentTimeMillis()
        val expThreshold = now + 30L * 86_400_000L

        return combine(
            transactionDao.observeAllSaleInvoices(),
            transactionDao.observeAllSaleItems(),
            transactionDao.observeAllPurchaseInvoices(),
            transactionDao.observeAllCashMovements(),
            inventoryDao.observeAllProducts(),
            partnerDao.observeTotalCustomerDebt(),
            partnerDao.observeTotalSupplierDebt(),
            transactionDao.observeOpenShift(),
            partnerDao.observeSuppliers(),
            inventoryDao.observeExpiringBatches(expThreshold)
        ) { values ->
            @Suppress("UNCHECKED_CAST")
            val allSales = values[0] as List<SaleInvoiceEntity>
            @Suppress("UNCHECKED_CAST")
            val allSaleItems = values[1] as List<SaleInvoiceItemEntity>
            @Suppress("UNCHECKED_CAST")
            val allPurchases = values[2] as List<PurchaseInvoiceEntity>
            @Suppress("UNCHECKED_CAST")
            val allCash = values[3] as List<CashMovementEntity>
            @Suppress("UNCHECKED_CAST")
            val allProducts = values[4] as List<ProductEntity>
            val custDebt = values[5] as Double
            val supDebt = values[6] as Double
            val openShift = values[7] as CashShiftEntity?
            @Suppress("UNCHECKED_CAST")
            val allSuppliers = values[8] as List<SupplierEntity>
            @Suppress("UNCHECKED_CAST")
            val expiringBatches = values[9] as List<ProductBatchEntity>

            val todayStart = FormatUtils.startOfTodayMillis()
            val weekStart = FormatUtils.startOfDaysAgoMillis(6)
            val monthStart = FormatUtils.startOfDaysAgoMillis(29)

            val filteredSales = allSales.filter { it.createdAt in startMillis..endMillis }
            val filteredSaleIds = filteredSales.map { it.id }.toSet()
            val filteredPurchases = allPurchases.filter { it.createdAt in startMillis..endMillis }
            val filteredCash = allCash.filter { it.createdAt in startMillis..endMillis }

            // Strictly BigDecimal sum over stored invoice COGS snapshots (immutable historical cost)
            val totalSalesBd = filteredSales.fold(BigDecimal.ZERO) { acc, inv -> acc.add(BigDecimal.valueOf(inv.totalAmount)) }
            val cogsBd = filteredSales.fold(BigDecimal.ZERO) { acc, inv -> acc.add(BigDecimal.valueOf(inv.totalCostOfGoodsSold)) }
            val grossProfitBd = totalSalesBd.subtract(cogsBd)
            val expensesBd = filteredCash.filter { it.type == CashMovementType.EXPENSE }
                .fold(BigDecimal.ZERO) { acc, c -> acc.add(BigDecimal.valueOf(c.amount)) }
            val otherIncomeBd = filteredCash.filter { it.type == CashMovementType.OTHER_INCOME }
                .fold(BigDecimal.ZERO) { acc, c -> acc.add(BigDecimal.valueOf(c.amount)) }
            val netProfitBd = grossProfitBd.add(otherIncomeBd).subtract(expensesBd)

            val totalDebtCollected = filteredCash
                .filter { it.type == CashMovementType.CUSTOMER_DEBT_PAYMENT }
                .sumOf { it.amount }
            val totalRefunds = filteredCash
                .filter { it.type == CashMovementType.SALE_REFUND }
                .sumOf { it.amount }

            val itemsInPeriod = allSaleItems.filter { it.invoiceId in filteredSaleIds }
            val topProducts = itemsInPeriod
                .groupBy { it.productId }
                .map { (productId, list) ->
                    val netQty = list.sumOf { (it.quantitySold - it.returnedQuantity).coerceAtLeast(0.0) }
                    val netRev = list.sumOf {
                        val ratio = if (it.quantitySold > 0) (it.quantitySold - it.returnedQuantity).coerceAtLeast(0.0) / it.quantitySold else 0.0
                        it.lineTotal * ratio
                    }
                    // Strictly uses unitCostAtSale snapshot captured when item was sold
                    val netCost = list.sumOf {
                        val remQty = (it.quantitySold - it.returnedQuantity).coerceAtLeast(0.0)
                        remQty * it.unitCostAtSale
                    }
                    TopProductStat(
                        productId = productId,
                        productName = list.first().productNameSnapshot,
                        totalQuantitySold = netQty,
                        totalRevenue = FinancialMath.roundMoneyDouble(netRev),
                        totalProfit = FinancialMath.roundMoneyDouble(netRev - netCost)
                    )
                }
                .filter { it.totalQuantitySold > 0.0 }
                .sortedByDescending { it.totalRevenue }
                .take(10)

            val soldIdsInMonth = allSaleItems
                .filter { item -> allSales.any { s -> s.id == item.invoiceId && s.createdAt >= monthStart } }
                .map { it.productId }
                .toSet()

            val stagnant = allProducts.filter { it.id !in soldIdsInMonth && it.currentStock > 0.0 }.take(20)

            // Current Inventory Valuation (at cost & at retail price)
            val activeWithStock = allProducts.filter { it.currentStock > 0.0 }
            val valCostBd = activeWithStock.fold(BigDecimal.ZERO) { acc, p ->
                acc.add(BigDecimal.valueOf(p.currentStock).multiply(BigDecimal.valueOf(p.purchasePrice)))
            }
            val valRetailBd = activeWithStock.fold(BigDecimal.ZERO) { acc, p ->
                acc.add(BigDecimal.valueOf(p.currentStock).multiply(BigDecimal.valueOf(p.salePrice)))
            }
            val inventoryValuation = InventoryValuationReport(
                totalCostValue = FinancialMath.roundMoney(valCostBd).toDouble(),
                totalRetailValue = FinancialMath.roundMoney(valRetailBd).toDouble(),
                expectedProfitValue = FinancialMath.roundMoney(valRetailBd.subtract(valCostBd)).toDouble(),
                activeProductCount = activeWithStock.size
            )

            // Supplier movement summary
            val supplierSummaries = allSuppliers.map { sup ->
                val supPurchases = filteredPurchases.filter { it.supplierId == sup.id }
                SupplierSummaryStat(
                    supplier = sup,
                    totalPurchasesAmount = FinancialMath.roundMoneyDouble(supPurchases.sumOf { it.totalAmount }),
                    purchaseCount = supPurchases.size,
                    lastPurchaseAt = supPurchases.maxOfOrNull { it.createdAt }
                )
            }.sortedByDescending { it.totalPurchasesAmount + it.supplier.currentBalance }

            BusinessReport(
                todaySales = FinancialMath.roundMoneyDouble(allSales.filter { it.createdAt >= todayStart }.sumOf { it.totalAmount }),
                weekSales = FinancialMath.roundMoneyDouble(allSales.filter { it.createdAt >= weekStart }.sumOf { it.totalAmount }),
                monthSales = FinancialMath.roundMoneyDouble(allSales.filter { it.createdAt >= monthStart }.sumOf { it.totalAmount }),
                totalPurchases = FinancialMath.roundMoneyDouble(filteredPurchases.sumOf { it.totalAmount }),
                costOfGoodsSold = FinancialMath.roundMoney(cogsBd).toDouble(),
                grossProfit = FinancialMath.roundMoney(grossProfitBd).toDouble(),
                totalExpenses = FinancialMath.roundMoney(expensesBd).toDouble(),
                otherIncome = FinancialMath.roundMoney(otherIncomeBd).toDouble(),
                netProfit = FinancialMath.roundMoney(netProfitBd).toDouble(),
                totalCustomerDebt = custDebt,
                totalSupplierDebt = supDebt,
                currentDrawerCash = openShift?.expectedCashBalance ?: 0.0,
                topSellingProducts = topProducts,
                stagnantProducts = stagnant,
                inventoryValuation = inventoryValuation,
                supplierSummaries = supplierSummaries,
                expiringSoonBatches = expiringBatches,
                totalCustomerPaymentsCollected = FinancialMath.roundMoneyDouble(totalDebtCollected),
                totalRefunds = FinancialMath.roundMoneyDouble(totalRefunds)
            )
        }
    }

    override suspend fun openShift(openingBalance: Double, notes: String): Result<CashShiftEntity> = runCatching {
        require(openingBalance >= 0.0) { "الرصيد الافتتاحي لا يمكن أن يكون سالباً" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val currentOpen = transactionDao.getOpenShift()
            require(currentOpen == null) { "يوجد وردية مفتوحة حالياً، أغلقها قبل فتح وردية جديدة" }
            val shift = CashShiftEntity(
                id = newUuid(),
                openedAt = now,
                openingBalance = openingBalance,
                expectedCashBalance = openingBalance,
                status = CashShiftStatus.OPEN,
                notes = notes,
                deviceId = deviceId
            )
            transactionDao.insertShift(shift)
            shift
        }
    }

    override suspend fun closeShift(
        shiftId: String,
        actualCashCounted: Double,
        notes: String
    ): Result<CashShiftEntity> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val shift = transactionDao.getOpenShift() ?: error("لا توجد وردية مفتوحة")
            require(shift.id == shiftId) { "الوردية المحددة غير مفتوحة" }
            val discrepancy = FinancialMath.subtractMoney(actualCashCounted, shift.expectedCashBalance)
            val closed = shift.copy(
                closedAt = now,
                actualCashCounted = actualCashCounted,
                discrepancy = discrepancy,
                status = CashShiftStatus.CLOSED,
                notes = if (notes.isNotBlank()) notes else shift.notes
            )
            transactionDao.updateShift(closed)
            closed
        }
    }

    override suspend fun recordCashMovement(
        type: CashMovementType,
        amount: Double,
        category: String,
        description: String
    ): Result<Unit> = runCatching {
        require(amount > 0.0) { "المبلغ يجب أن يكون أكبر من صفر" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val openShift = transactionDao.getOpenShift()
            transactionDao.insertCashMovement(
                CashMovementEntity(
                    id = newUuid(),
                    shiftId = openShift?.id,
                    type = type,
                    amount = amount,
                    category = category.ifBlank { type.name },
                    description = description,
                    createdAt = now,
                    deviceId = deviceId
                )
            )
            if (openShift != null) {
                val delta = when (type) {
                    CashMovementType.CASH_IN,
                    CashMovementType.OTHER_INCOME,
                    CashMovementType.SALE_CASH_RECEIPT,
                    CashMovementType.CUSTOMER_DEBT_PAYMENT -> amount
                    CashMovementType.CASH_OUT,
                    CashMovementType.EXPENSE,
                    CashMovementType.SUPPLIER_PAYMENT,
                    CashMovementType.SALE_REFUND -> -amount
                }
                transactionDao.updateShift(
                    openShift.copy(expectedCashBalance = FinancialMath.addMoney(openShift.expectedCashBalance, delta))
                )
            }
        }
    }

    private fun buildDailyChart(
        sales: List<SaleInvoiceEntity>,
        movements: List<CashMovementEntity>
    ): List<SalesChartPoint> {
        val dayFormat = SimpleDateFormat("MM/dd", Locale.US)
        val cal = Calendar.getInstance()
        return (6 downTo 0).map { daysAgo ->
            cal.timeInMillis = FormatUtils.startOfDaysAgoMillis(daysAgo)
            val start = cal.timeInMillis
            val end = start + 86_400_000L - 1
            val daySales = sales.filter { it.createdAt in start..end }
            val dayExpenses = movements.filter { it.createdAt in start..end && it.type == CashMovementType.EXPENSE }
                .sumOf { it.amount }
            val total = daySales.sumOf { it.totalAmount }
            val profit = daySales.sumOf { it.totalAmount - it.totalCostOfGoodsSold } - dayExpenses
            SalesChartPoint(
                label = dayFormat.format(Date(start)),
                totalSales = total,
                netProfit = profit
            )
        }
    }

    private fun buildWeeklyChart(
        sales: List<SaleInvoiceEntity>,
        movements: List<CashMovementEntity>
    ): List<SalesChartPoint> {
        return (3 downTo 0).map { weekOffset ->
            val start = FormatUtils.startOfDaysAgoMillis((weekOffset + 1) * 7 - 1)
            val end = FormatUtils.startOfDaysAgoMillis(weekOffset * 7) + 86_400_000L - 1
            val wSales = sales.filter { it.createdAt in start..end }
            val wExp = movements.filter { it.createdAt in start..end && it.type == CashMovementType.EXPENSE }
                .sumOf { it.amount }
            SalesChartPoint(
                label = "أسبوع ${4 - weekOffset}",
                totalSales = wSales.sumOf { it.totalAmount },
                netProfit = wSales.sumOf { it.totalAmount - it.totalCostOfGoodsSold } - wExp
            )
        }
    }

    private fun buildMonthlyChart(
        sales: List<SaleInvoiceEntity>,
        movements: List<CashMovementEntity>
    ): List<SalesChartPoint> {
        val monthFormat = SimpleDateFormat("MM/yy", Locale.US)
        val cal = Calendar.getInstance()
        return (5 downTo 0).map { monthsAgo ->
            cal.timeInMillis = System.currentTimeMillis()
            cal.add(Calendar.MONTH, -monthsAgo)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            val end = cal.timeInMillis - 1
            val mSales = sales.filter { it.createdAt in start..end }
            val mExp = movements.filter { it.createdAt in start..end && it.type == CashMovementType.EXPENSE }
                .sumOf { it.amount }
            SalesChartPoint(
                label = monthFormat.format(Date(start)),
                totalSales = mSales.sumOf { it.totalAmount },
                netProfit = mSales.sumOf { it.totalAmount - it.totalCostOfGoodsSold } - mExp
            )
        }
    }
}
