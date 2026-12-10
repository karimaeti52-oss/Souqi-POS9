package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.ChangeLogEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.InvoiceStatus
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.domain.model.BatchDeduction
import com.example.domain.model.SaleCheckoutRequest
import com.example.domain.model.SaleCompletionResult
import com.example.domain.repository.PosRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PosRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : PosRepository {

    private val transactionDao = db.transactionDao()
    private val inventoryDao = db.inventoryDao()
    private val partnerDao = db.partnerDao()
    private val catalogDao = db.catalogDao()
    private val json = Json { ignoreUnknownKeys = true }

    override fun observeRecentSales(limit: Int): Flow<List<SaleInvoiceEntity>> =
        transactionDao.observeRecentSaleInvoices(limit)

    override fun observeAllSales(): Flow<List<SaleInvoiceEntity>> =
        transactionDao.observeAllSaleInvoices()

    override fun observeSaleItems(invoiceId: String): Flow<List<SaleInvoiceItemEntity>> =
        transactionDao.observeSaleItemsForInvoice(invoiceId)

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
        val clean = barcode.trim()
        if (clean.isEmpty()) return null
        val directProduct = inventoryDao.getProductByBarcode(clean)
        if (directProduct != null) return directProduct to null
        val conversion = inventoryDao.getConversionByBarcode(clean) ?: return null
        val product = inventoryDao.getProductById(conversion.productId) ?: return null
        if (product.isDeleted) return null
        return product to conversion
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
                // Guard against duplicate stock deduction when re-processing the same invoice ID
                val existing = transactionDao.getSaleInvoiceById(request.invoiceId)
                if (existing != null && existing.isProcessed) {
                    val existingItems = transactionDao.getSaleItemsForInvoice(existing.id)
                    return@withTransaction SaleCompletionResult(existing, existingItems)
                }

                val invoiceNumber = transactionDao.getMaxSaleInvoiceNumber() + 1L
                val builtItems = mutableListOf<SaleInvoiceItemEntity>()
                var subtotal = 0.0
                var totalCogs = 0.0

                for (draft in request.items) {
                    require(draft.quantity > 0.0) { "الكمية يجب أن تكون أكبر من صفر" }
                    val product = inventoryDao.getProductById(draft.product.id)
                        ?: error("المنتج غير موجود: ${draft.product.name}")

                    val baseQtyNeeded = draft.quantity * draft.conversionFactor
                    val allAvailableBatches = inventoryDao.getAvailableBatchesFefo(product.id)
                    // Prefer non-expired batches closest to expiry (FEFO), then expired if unavoidable
                    val sortedBatches = allAvailableBatches.sortedWith(
                        compareBy<com.example.data.local.entities.ProductBatchEntity> { it.expiryDate <= now }
                            .thenBy { it.expiryDate }
                    )

                    var remainingToDeduct = baseQtyNeeded
                    var itemBaseCost = 0.0
                    val batchDeductions = mutableListOf<BatchDeduction>()

                    for (batch in sortedBatches) {
                        if (remainingToDeduct <= 0.000001) break
                        val take = minOf(remainingToDeduct, batch.remainingQuantity)
                        if (take > 0.0) {
                            inventoryDao.adjustBatchRemaining(batch.id, -take, now)
                            itemBaseCost += take * batch.costPricePerBaseUnit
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
                        itemBaseCost += remainingToDeduct * product.purchasePrice
                    }

                    val actualCostPerBase = if (baseQtyNeeded > 0.0) itemBaseCost / baseQtyNeeded else product.purchasePrice
                    val unitCostAtSale = actualCostPerBase * draft.conversionFactor
                    val lineTotal = draft.lineTotal

                    subtotal += lineTotal
                    totalCogs += itemBaseCost

                    inventoryDao.adjustProductStock(product.id, -baseQtyNeeded, now)

                    inventoryDao.insertMovement(
                        StockMovementEntity(
                            id = newUuid(),
                            productId = product.id,
                            batchId = batchDeductions.firstOrNull()?.batchId,
                            movementType = StockMovementType.SALE,
                            quantityDelta = -baseQtyNeeded,
                            unitCostAtTime = actualCostPerBase,
                            referenceId = request.invoiceId,
                            notes = "فاتورة بيع #$invoiceNumber (${draft.quantity} ${draft.unitName})",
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
                            batchDeductionsJson = json.encodeToString(batchDeductions)
                        )
                    )
                }

                val discount = request.invoiceDiscount.coerceIn(0.0, subtotal)
                val totalAmount = (subtotal - discount).coerceAtLeast(0.0)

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
                        changeReturned = (request.cashTendered - totalAmount).coerceAtLeast(0.0)
                    }
                    PaymentMethod.PARTIAL -> {
                        paidAmount = request.cashTendered.coerceIn(0.0, totalAmount)
                        remainingDebt = (totalAmount - paidAmount).coerceAtLeast(0.0)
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
                    deviceId = deviceId
                )

                transactionDao.insertSaleInvoice(invoice)
                transactionDao.insertSaleItems(builtItems)

                // Update customer ledger and debt
                if (customer != null) {
                    val newBalance = customer.currentDebt + remainingDebt
                    partnerDao.updateCustomer(
                        customer.copy(
                            totalPurchases = customer.totalPurchases + totalAmount,
                            currentDebt = newBalance,
                            updatedAt = now
                        )
                    )
                    if (remainingDebt > 0.0001) {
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
                                deviceId = deviceId
                            )
                        )
                    }
                }

                // Separate credit sales from actual cash receipts!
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
                                expectedCashBalance = openShift.expectedCashBalance + paidAmount
                            )
                        )
                    }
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
                    val itemRefundNet = (item.lineTotal * returnRatioOfItem) * discountRatio
                    val itemCostReturned = item.unitCostAtSale * actualReturnQty

                    totalRefundValue += itemRefundNet
                    totalReturnedCogs += itemCostReturned

                    // Restore stock and batches
                    inventoryDao.adjustProductStock(item.productId, returnBaseQty, now)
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

                // Adjust invoice totals so profit & sales reports reflect exact net values
                val newTotalAmount = (invoice.totalAmount - totalRefundValue).coerceAtLeast(0.0)
                val newCogs = (invoice.totalCostOfGoodsSold - totalReturnedCogs).coerceAtLeast(0.0)

                val debtReduction = minOf(invoice.remainingDebt, totalRefundValue)
                val cashRefundPortion = (totalRefundValue - debtReduction).coerceAtLeast(0.0)
                val newRemainingDebt = (invoice.remainingDebt - debtReduction).coerceAtLeast(0.0)
                val newPaidAmount = (invoice.paidAmount - cashRefundPortion).coerceAtLeast(0.0)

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

                // Adjust customer balance if linked
                if (invoice.customerId != null) {
                    val customer = partnerDao.getCustomerById(invoice.customerId)
                    if (customer != null) {
                        val newCustDebt = (customer.currentDebt - debtReduction).coerceAtLeast(0.0)
                        partnerDao.updateCustomer(
                            customer.copy(
                                totalPurchases = (customer.totalPurchases - totalRefundValue).coerceAtLeast(0.0),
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
                                    deviceId = deviceId
                                )
                            )
                        }
                    }
                }

                // Record cash refund if paid back from drawer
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
                                expectedCashBalance = openShift.expectedCashBalance - cashRefundPortion
                            )
                        )
                    }
                }
            }
        }
    }
}
