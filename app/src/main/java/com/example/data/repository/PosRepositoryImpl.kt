package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.core.util.FinancialMath
import com.example.core.util.FormatUtils
import com.example.core.util.ScaleBarcodeParser
import com.example.core.util.ScaleBarcodeRule
import com.example.core.util.ScaleValueType
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.InvoiceStatus
import com.example.data.local.entities.LocalLicenseStateEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.PromotionEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.domain.model.BatchDeduction
import com.example.domain.model.SaleCheckoutRequest
import com.example.domain.model.SaleCompletionResult
import com.example.domain.model.ScaleBarcodeParseOutcome
import com.example.domain.repository.PosRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.RoundingMode

class PosRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : PosRepository {

    private val transactionDao = db.transactionDao()
    private val inventoryDao = db.inventoryDao()
    private val partnerDao = db.partnerDao()
    private val catalogDao = db.catalogDao()
    private val proDao = db.proFeaturesDao()
    private val json = Json { ignoreUnknownKeys = true }

    override fun observeRecentSales(limit: Int): Flow<List<SaleInvoiceEntity>> =
        transactionDao.observeRecentSaleInvoices(limit)

    override fun observeAllSales(): Flow<List<SaleInvoiceEntity>> =
        transactionDao.observeAllSaleInvoices()

    override fun observeSaleItems(invoiceId: String): Flow<List<SaleInvoiceItemEntity>> =
        transactionDao.observeSaleItemsForInvoice(invoiceId)

    override fun observeQuickAccessProducts(): Flow<List<ProductEntity>> =
        inventoryDao.observeQuickAccessProducts()

    override fun observeActivePromotions(): Flow<List<PromotionEntity>> =
        proDao.observeActivePromotions(System.currentTimeMillis())

    override fun observeLocalLicenseState(): Flow<LocalLicenseStateEntity?> =
        proDao.observeLocalLicenseState()

    override suspend fun getSaleWithItems(
        invoiceId: String
    ): Pair<SaleInvoiceEntity, List<SaleInvoiceItemEntity>>? {
        val invoice = transactionDao.getSaleInvoiceById(invoiceId) ?: return null
        val items = transactionDao.getSaleItemsForInvoice(invoiceId)
        return invoice to items
    }

    override suspend fun findProductByBarcode(
        barcode: String
    ): Pair<ProductEntity, ProductUnitConversionEntity?>? {
        val outcome = resolveBarcodeOrScale(barcode) ?: return null
        return outcome.product to outcome.conversion
    }

    override suspend fun resolveBarcodeOrScale(barcode: String): ScaleBarcodeParseOutcome? {
        val clean = barcode.trim()
        if (clean.isEmpty()) return null

        // 1. Direct primary barcode on product
        val directProduct = inventoryDao.getProductByBarcode(clean)
        if (directProduct != null) {
            return ScaleBarcodeParseOutcome(product = directProduct)
        }

        // 2. Additional barcodes table (multiple barcodes per product)
        val extraBarcode = proDao.getProductBarcodeByCode(clean)
        if (extraBarcode != null) {
            val product = inventoryDao.getProductById(extraBarcode.productId)
            if (product != null && !product.isDeleted) {
                return ScaleBarcodeParseOutcome(product = product)
            }
        }

        // 3. Unit conversion barcode (e.g., carton/pack barcode)
        val conversion = inventoryDao.getConversionByBarcode(clean)
        if (conversion != null) {
            val product = inventoryDao.getProductById(conversion.productId)
            if (product != null && !product.isDeleted) {
                return ScaleBarcodeParseOutcome(product = product, conversion = conversion)
            }
        }

        // 4. Configurable Electronic Scale Barcode Rules
        val scaleEnabled = settingsDataStore.settingsFlow.first().scaleBarcodeEnabled
        if (!scaleEnabled) return null

        val configs = proDao.getActiveScaleConfigs()
        val rules = configs.map {
            ScaleBarcodeRule(
                id = it.id,
                name = it.name,
                prefix = it.prefix,
                totalLength = it.totalLength,
                itemCodeStart = it.itemCodeStart,
                itemCodeLength = it.itemCodeLength,
                valueType = it.valueType,
                valueStart = it.valueStart,
                valueLength = it.valueLength,
                valueDivisor = it.valueDivisor,
                isActive = it.isActive
            )
        }
        val parsed = ScaleBarcodeParser.parse(clean, rules) ?: return null
        val pluTrimmed = parsed.itemPluCode.trimStart('0').ifBlank { parsed.itemPluCode }

        val product = inventoryDao.getProductByPluCode(parsed.itemPluCode)
            ?: inventoryDao.getProductByPluCode(pluTrimmed)
            ?: inventoryDao.getProductByBarcode(parsed.itemPluCode)
            ?: inventoryDao.getProductByBarcode(pluTrimmed)
            ?: return null
        if (product.isDeleted) return null

        val computedWeightGrams = when {
            parsed.weightGrams != null -> parsed.weightGrams
            parsed.embeddedTotalPrice != null && product.salePrice > 0.0 -> {
                parsed.embeddedTotalPrice
                    .multiply(BigDecimal(1000))
                    .divide(BigDecimal.valueOf(product.salePrice), 0, RoundingMode.HALF_UP)
                    .toLong()
                    .coerceAtLeast(1L)
            }
            else -> null
        }

        return ScaleBarcodeParseOutcome(
            product = product,
            conversion = null,
            parsedScale = parsed,
            weightGrams = computedWeightGrams,
            embeddedTotalPrice = parsed.embeddedTotalPrice?.toDouble()
        )
    }

    override suspend fun completeSale(request: SaleCheckoutRequest): Result<SaleCompletionResult> {
        return runCatching {
            require(request.items.isNotEmpty()) { "السلة فارغة، أضف منتجاً واحداً على الأقل" }
            if (request.paymentMethod != PaymentMethod.CASH) {
                require(!request.customerId.isNullOrBlank()) {
                    "يجب اختيار الزبون عند الدفع الجزئي أو البيع الآجل"
                }
            }

            val deviceId = settingsDataStore.getOrCreateDeviceId()
            val now = System.currentTimeMillis()

            db.withTransaction {
                val existing = transactionDao.getSaleInvoiceById(request.invoiceId)
                if (existing != null && existing.isProcessed) {
                    val existingItems = transactionDao.getSaleItemsForInvoice(existing.id)
                    return@withTransaction SaleCompletionResult(existing, existingItems)
                }

                val invoiceNumber = transactionDao.getMaxSaleInvoiceNumber() + 1L
                val builtItems = mutableListOf<SaleInvoiceItemEntity>()
                var subtotalBd = BigDecimal.ZERO
                var totalCogsBd = BigDecimal.ZERO
                var totalPromoDiscountBd = BigDecimal.ZERO
                val summaryParts = mutableListOf<String>()

                for (draft in request.items) {
                    require(draft.quantity > 0.0 || draft.weightGrams > 0L) {
                        "الكمية أو الوزن يجب أن يكون أكبر من صفر"
                    }
                    val product = inventoryDao.getProductById(draft.product.id)
                        ?: error("المنتج غير موجود: ${draft.product.name}")

                    val baseQtyNeeded = draft.baseQuantity
                    val deltaIntUnits = when {
                        draft.isWeighted && draft.weightGrams > 0L &&
                            product.baseUnitId in setOf("unit-kg", "unit-liter") -> draft.weightGrams
                        product.baseUnitId in setOf("unit-kg", "unit-liter") ->
                            FinancialMath.kgToGrams(baseQtyNeeded)
                        else -> Math.round(baseQtyNeeded)
                    }

                    val allAvailableBatches = inventoryDao.getAvailableBatchesFefo(product.id)
                    val sortedBatches = allAvailableBatches.sortedWith(
                        compareBy<com.example.data.local.entities.ProductBatchEntity> { it.expiryDate <= now }
                            .thenBy { it.expiryDate }
                    )

                    var remainingToDeduct = baseQtyNeeded
                    var itemBaseCostBd = BigDecimal.ZERO
                    val batchDeductions = mutableListOf<BatchDeduction>()

                    for (batch in sortedBatches) {
                        if (remainingToDeduct <= 0.000001) break
                        val take = minOf(remainingToDeduct, batch.remainingQuantity)
                        if (take > 0.0) {
                            inventoryDao.adjustBatchRemaining(batch.id, -take, now)
                            itemBaseCostBd = itemBaseCostBd.add(
                                BigDecimal.valueOf(take).multiply(BigDecimal.valueOf(batch.costPricePerBaseUnit))
                            )
                            batchDeductions.add(
                                BatchDeduction(
                                    batchId = batch.id,
                                    baseQuantity = take,
                                    costPerBaseUnit = batch.costPricePerBaseUnit
                                )
                            )
                            remainingToDeduct -= take
                        }
                    }

                    if (remainingToDeduct > 0.000001) {
                        itemBaseCostBd = itemBaseCostBd.add(
                            BigDecimal.valueOf(remainingToDeduct).multiply(BigDecimal.valueOf(product.purchasePrice))
                        )
                    }

                    val itemBaseCost = FinancialMath.roundMoney(itemBaseCostBd, 4).toDouble()
                    val actualCostPerBase = if (baseQtyNeeded > 0.0) {
                        itemBaseCostBd.divide(BigDecimal.valueOf(baseQtyNeeded), 4, RoundingMode.HALF_UP).toDouble()
                    } else product.purchasePrice
                    val unitCostAtSale = FinancialMath.roundMoney(
                        BigDecimal.valueOf(actualCostPerBase).multiply(BigDecimal.valueOf(draft.conversionFactor)),
                        4
                    ).toDouble()

                    val lineTotal = draft.lineTotal
                    subtotalBd = subtotalBd.add(BigDecimal.valueOf(lineTotal))
                    totalCogsBd = totalCogsBd.add(BigDecimal.valueOf(itemBaseCost))
                    totalPromoDiscountBd = totalPromoDiscountBd.add(BigDecimal.valueOf(draft.promotionDiscount))

                    inventoryDao.adjustProductStockWithInt(
                        productId = product.id,
                        delta = -baseQtyNeeded,
                        deltaIntUnits = -deltaIntUnits,
                        now = now
                    )

                    val qtyDesc = if (draft.isWeighted && draft.weightGrams > 0L) {
                        FormatUtils.formatWeightDisplay(draft.weightGrams, product.baseUnitId in setOf("unit-liter", "unit-ml"))
                    } else {
                        "${FormatUtils.formatRawNumber(draft.quantity)} ${draft.unitName}"
                    }
                    summaryParts.add("${product.name} ($qtyDesc) ${FormatUtils.formatRawNumber(lineTotal)}")

                    inventoryDao.insertMovement(
                        StockMovementEntity(
                            id = newUuid(),
                            productId = product.id,
                            batchId = batchDeductions.firstOrNull()?.batchId,
                            movementType = StockMovementType.SALE,
                            quantityDelta = -baseQtyNeeded,
                            unitCostAtTime = actualCostPerBase,
                            referenceId = request.invoiceId,
                            notes = "فاتورة بيع #$invoiceNumber ($qtyDesc)",
                            createdAt = now,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                    )

                    builtItems.add(
                        SaleInvoiceItemEntity(
                            id = newUuid(),
                            invoiceId = request.invoiceId,
                            productId = product.id,
                            productNameSnapshot = product.name,
                            unitId = draft.unitId,
                            unitNameSnapshot = draft.unitName,
                            conversionFactor = draft.conversionFactor,
                            quantitySold = draft.quantity,
                            baseQuantityDeducted = baseQtyNeeded,
                            unitSalePrice = draft.unitPrice,
                            unitCostAtSale = unitCostAtSale,
                            itemDiscount = draft.itemDiscount,
                            lineTotal = lineTotal,
                            returnedQuantity = 0.0,
                            batchDeductionsJson = json.encodeToString(batchDeductions),
                            isWeighted = draft.isWeighted,
                            weightGrams = draft.weightGrams,
                            priceMode = draft.priceMode,
                            promotionId = draft.promotionId
                        )
                    )
                }

                val subtotal = FinancialMath.roundMoney(subtotalBd).toDouble()
                val discount = request.invoiceDiscount.coerceIn(0.0, subtotal)
                val totalAmount = FinancialMath.subtractMoney(subtotal, discount).coerceAtLeast(0.0)
                val totalCogs = FinancialMath.roundMoney(totalCogsBd, 4).toDouble()
                val totalPromoDiscount = FinancialMath.roundMoney(totalPromoDiscountBd).toDouble()

                val paidAmount: Double
                val remainingDebt: Double
                val changeReturned: Double

                when (request.paymentMethod) {
                    PaymentMethod.CASH -> {
                        require(request.cashTendered + 0.001 >= totalAmount) {
                            "المبلغ المدفوع أقل من إجمالي الفاتورة للدفع النقدي"
                        }
                        paidAmount = totalAmount
                        remainingDebt = 0.0
                        changeReturned = FinancialMath.subtractMoney(request.cashTendered, totalAmount).coerceAtLeast(0.0)
                    }
                    PaymentMethod.PARTIAL -> {
                        paidAmount = request.cashTendered.coerceIn(0.0, totalAmount)
                        remainingDebt = FinancialMath.subtractMoney(totalAmount, paidAmount).coerceAtLeast(0.0)
                        changeReturned = 0.0
                    }
                    PaymentMethod.CREDIT -> {
                        paidAmount = 0.0
                        remainingDebt = totalAmount
                        changeReturned = 0.0
                    }
                }

                val customer = request.customerId?.let { partnerDao.getCustomerById(it) }

                val invoice = SaleInvoiceEntity(
                    id = request.invoiceId,
                    invoiceNumber = invoiceNumber,
                    customerId = customer?.id,
                    customerNameSnapshot = customer?.name,
                    currencyCode = request.currencyCode,
                    exchangeRateAtSale = request.exchangeRateToBase,
                    subtotal = subtotal,
                    discountAmount = discount,
                    totalAmount = totalAmount,
                    totalCostOfGoodsSold = totalCogs,
                    paidAmount = paidAmount,
                    remainingDebt = remainingDebt,
                    changeReturned = changeReturned,
                    paymentMethod = request.paymentMethod,
                    status = InvoiceStatus.COMPLETED,
                    isProcessed = true,
                    notes = request.notes,
                    createdAt = now,
                    updatedAt = now,
                    deviceId = deviceId,
                    priceMode = request.priceMode,
                    promotionDiscount = totalPromoDiscount
                )

                transactionDao.insertSaleInvoice(invoice)
                transactionDao.insertSaleItems(builtItems)

                if (customer != null) {
                    val newBalance = FinancialMath.addMoney(customer.currentDebt, remainingDebt)
                    partnerDao.updateCustomer(
                        customer.copy(
                            totalPurchases = FinancialMath.addMoney(customer.totalPurchases, totalAmount),
                            currentDebt = newBalance,
                            updatedAt = now
                        )
                    )
                    if (remainingDebt > 0.0001) {
                        val ledgerItemsText = "${summaryParts.joinToString(" • ")} = ${FormatUtils.formatRawNumber(totalAmount)}"
                        partnerDao.insertCustomerTransaction(
                            CustomerTransactionEntity(
                                id = newUuid(),
                                customerId = customer.id,
                                type = CustomerTransactionType.INVOICE_DEBT,
                                amount = remainingDebt,
                                balanceAfter = newBalance,
                                referenceId = invoice.id,
                                notes = "دين فاتورة #$invoiceNumber",
                                createdAt = now,
                                deviceId = deviceId,
                                paidAmount = 0.0,
                                remainingAmount = remainingDebt,
                                itemsSummary = ledgerItemsText,
                                updatedAt = now
                            )
                        )
                    }
                }

                if (paidAmount > 0.0001) {
                    val openShift = transactionDao.getOpenShift()
                    transactionDao.insertCashMovement(
                        CashMovementEntity(
                            id = newUuid(),
                            shiftId = openShift?.id,
                            type = CashMovementType.SALE_CASH_RECEIPT,
                            amount = paidAmount,
                            category = "مبيعات",
                            description = "مقبوضات فاتورة #$invoiceNumber",
                            referenceId = invoice.id,
                            createdAt = now,
                            deviceId = deviceId
                        )
                    )
                    if (openShift != null) {
                        transactionDao.updateShift(
                            openShift.copy(
                                expectedCashBalance = FinancialMath.addMoney(openShift.expectedCashBalance, paidAmount)
                            )
                        )
                    }
                }

                // Increment non-blocking local sales counter for future licensing architecture
                if (proDao.getLocalLicenseState() == null) {
                    proDao.upsertLocalLicenseState(
                        LocalLicenseStateEntity(
                            storeId = deviceId.take(12),
                            deviceId = deviceId,
                            freeSalesCount = 1,
                            updatedAt = now
                        )
                    )
                } else {
                    proDao.incrementSalesCounter(now)
                }

                catalogDao.insertChangeLog(
                    ChangeLogEntity(
                        id = newUuid(),
                        entityType = "SaleInvoice",
                        entityId = invoice.id,
                        operation = "INSERT",
                        payloadJson = "{\"invoiceNumber\":$invoiceNumber,\"total\":$totalAmount}",
                        createdAt = now,
                        deviceId = deviceId
                    )
                )

                SaleCompletionResult(invoice, builtItems)
            }
        }
    }

    override suspend fun processSaleReturn(
        invoiceId: String,
        returnQuantitiesByItemId: Map<String, Double>,
        refundCashFromDrawer: Boolean,
        reason: String
    ): Result<Unit> {
        return runCatching {
            val deviceId = settingsDataStore.getOrCreateDeviceId()
            val now = System.currentTimeMillis()

            db.withTransaction {
                val invoice = transactionDao.getSaleInvoiceById(invoiceId)
                    ?: error("الفاتورة غير موجودة")
                val items = transactionDao.getSaleItemsForInvoice(invoiceId)
                require(returnQuantitiesByItemId.values.any { it > 0.0 }) {
                    "حدد كمية واحدة على الأقل للإرجاع"
                }

                var totalRefundValue = 0.0
                var totalReturnedCogs = 0.0
                val discountRatio = if (invoice.subtotal > 0.0) {
                    (invoice.totalAmount / invoice.subtotal).coerceIn(0.0, 1.0)
                } else 1.0

                for (item in items) {
                    val reqReturnQty = returnQuantitiesByItemId[item.id] ?: 0.0
                    if (reqReturnQty <= 0.0) continue
                    val maxReturnable = (item.quantitySold - item.returnedQuantity).coerceAtLeast(0.0)
                    require(reqReturnQty <= maxReturnable + 0.0001) {
                        "الكمية المرتجعة للمنتج ${item.productNameSnapshot} تتجاوز المتاح"
                    }

                    val actualReturnQty = minOf(reqReturnQty, maxReturnable)
                    val returnRatioOfItem = actualReturnQty / item.quantitySold
                    val returnBaseQty = actualReturnQty * item.conversionFactor
                    val itemRefundNet = FinancialMath.roundMoneyDouble((item.lineTotal * returnRatioOfItem) * discountRatio)
                    val itemCostReturned = item.unitCostAtSale * actualReturnQty

                    totalRefundValue = FinancialMath.addMoney(totalRefundValue, itemRefundNet)
                    totalReturnedCogs += itemCostReturned

                    val prod = inventoryDao.getProductById(item.productId)
                    val deltaInt = if (prod?.baseUnitId in setOf("unit-kg", "unit-liter")) {
                        FinancialMath.kgToGrams(returnBaseQty)
                    } else Math.round(returnBaseQty)

                    inventoryDao.adjustProductStockWithInt(item.productId, returnBaseQty, deltaInt, now)
                    val deductions = runCatching {
                        json.decodeFromString<List<BatchDeduction>>(item.batchDeductionsJson)
                    }.getOrDefault(emptyList())

                    var remainingBatchRestore = returnBaseQty
                    for (ded in deductions) {
                        if (remainingBatchRestore <= 0.0001) break
                        val restoreQty = minOf(remainingBatchRestore, ded.baseQuantity)
                        inventoryDao.adjustBatchRemaining(ded.batchId, restoreQty, now)
                        remainingBatchRestore -= restoreQty
                    }

                    inventoryDao.insertMovement(
                        StockMovementEntity(
                            id = newUuid(),
                            productId = item.productId,
                            batchId = deductions.firstOrNull()?.batchId,
                            movementType = StockMovementType.RETURN_IN,
                            quantityDelta = returnBaseQty,
                            unitCostAtTime = item.unitCostAtSale / item.conversionFactor,
                            referenceId = invoice.id,
                            notes = "مرتجع فاتورة #${invoice.invoiceNumber}: $reason",
                            createdAt = now,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                    )

                    transactionDao.updateSaleItem(
                        item.copy(returnedQuantity = item.returnedQuantity + actualReturnQty)
                    )
                }

                val updatedItems = transactionDao.getSaleItemsForInvoice(invoiceId)
                val allReturned = updatedItems.all { it.returnedQuantity + 0.0001 >= it.quantitySold }

                val newTotalAmount = FinancialMath.subtractMoney(invoice.totalAmount, totalRefundValue).coerceAtLeast(0.0)
                val newCogs = (invoice.totalCostOfGoodsSold - totalReturnedCogs).coerceAtLeast(0.0)

                val debtReduction = minOf(invoice.remainingDebt, totalRefundValue)
                val cashRefundPortion = FinancialMath.subtractMoney(totalRefundValue, debtReduction).coerceAtLeast(0.0)
                val newRemainingDebt = FinancialMath.subtractMoney(invoice.remainingDebt, debtReduction).coerceAtLeast(0.0)
                val newPaidAmount = FinancialMath.subtractMoney(invoice.paidAmount, cashRefundPortion).coerceAtLeast(0.0)

                transactionDao.updateSaleInvoice(
                    invoice.copy(
                        totalAmount = newTotalAmount,
                        totalCostOfGoodsSold = newCogs,
                        paidAmount = newPaidAmount,
                        remainingDebt = newRemainingDebt,
                        status = if (allReturned) InvoiceStatus.RETURNED else InvoiceStatus.PARTIAL_RETURN,
                        updatedAt = now
                    )
                )

                if (invoice.customerId != null) {
                    val customer = partnerDao.getCustomerById(invoice.customerId)
                    if (customer != null) {
                        val newCustDebt = FinancialMath.subtractMoney(customer.currentDebt, debtReduction).coerceAtLeast(0.0)
                        partnerDao.updateCustomer(
                            customer.copy(
                                totalPurchases = FinancialMath.subtractMoney(customer.totalPurchases, totalRefundValue).coerceAtLeast(0.0),
                                currentDebt = newCustDebt,
                                updatedAt = now
                            )
                        )
                        if (debtReduction > 0.0001) {
                            partnerDao.insertCustomerTransaction(
                                CustomerTransactionEntity(
                                    id = newUuid(),
                                    customerId = customer.id,
                                    type = CustomerTransactionType.RETURN_CREDIT,
                                    amount = debtReduction,
                                    balanceAfter = newCustDebt,
                                    referenceId = invoice.id,
                                    notes = "خصم دين مقابل مرتجع فاتورة #${invoice.invoiceNumber}",
                                    createdAt = now,
                                    deviceId = deviceId,
                                    paidAmount = debtReduction,
                                    remainingAmount = 0.0,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }

                if (refundCashFromDrawer && cashRefundPortion > 0.0001) {
                    val openShift = transactionDao.getOpenShift()
                    transactionDao.insertCashMovement(
                        CashMovementEntity(
                            id = newUuid(),
                            shiftId = openShift?.id,
                            type = CashMovementType.SALE_REFUND,
                            amount = cashRefundPortion,
                            category = "مرتجعات",
                            description = "رد نقدي لمرتجع فاتورة #${invoice.invoiceNumber}",
                            referenceId = invoice.id,
                            createdAt = now,
                            deviceId = deviceId
                        )
                    )
                    if (openShift != null) {
                        transactionDao.updateShift(
                            openShift.copy(
                                expectedCashBalance = FinancialMath.subtractMoney(openShift.expectedCashBalance, cashRefundPortion)
                            )
                        )
                    }
                }
            }
        }
    }
}
