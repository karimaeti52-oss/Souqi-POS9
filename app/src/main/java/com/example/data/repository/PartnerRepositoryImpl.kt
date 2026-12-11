package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.datastore.SettingsDataStore
import com.example.core.sync.newUuid
import com.example.core.util.FinancialMath
import com.example.data.local.SouqiDatabase
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.DebtAuditAction
import com.example.data.local.entities.DebtAuditLogEntity
import com.example.data.local.entities.InvoiceStatus
import com.example.data.local.entities.ProductBatchEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.PurchaseInvoiceItemEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.StockMovementEntity
import com.example.data.local.entities.StockMovementType
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionEntity
import com.example.data.local.entities.SupplierTransactionType
import com.example.domain.model.PurchaseCheckoutRequest
import com.example.domain.repository.PartnerRepository
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs

class PartnerRepositoryImpl(
    private val db: SouqiDatabase,
    private val settingsDataStore: SettingsDataStore
) : PartnerRepository {

    private val partnerDao = db.partnerDao()
    private val transactionDao = db.transactionDao()
    private val inventoryDao = db.inventoryDao()
    private val proDao = db.proFeaturesDao()

    override fun observeCustomers(): Flow<List<CustomerEntity>> = partnerDao.observeCustomers()

    override fun observeCustomerTransactions(customerId: String): Flow<List<CustomerTransactionEntity>> =
        partnerDao.observeCustomerTransactions(customerId)

    override fun observeAllCustomerTransactions(): Flow<List<CustomerTransactionEntity>> =
        partnerDao.observeAllCustomerTransactions()

    override fun observeDebtAuditLogs(customerId: String): Flow<List<DebtAuditLogEntity>> =
        proDao.observeDebtAuditLogsForCustomer(customerId)

    override fun observeCustomerInvoices(customerId: String): Flow<List<SaleInvoiceEntity>> =
        transactionDao.observeCustomerSaleInvoices(customerId)

    override suspend fun saveCustomer(customer: CustomerEntity): Result<Unit> = runCatching {
        require(customer.name.isNotBlank()) { "اسم الزبون مطلوب" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val existing = partnerDao.getCustomerById(customer.id)
        val toSave = customer.copy(
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deviceId = deviceId
        )
        if (existing != null) {
            partnerDao.updateCustomer(toSave)
        } else {
            partnerDao.insertCustomer(toSave)
        }
    }

    override suspend fun deleteCustomer(customerId: String) {
        partnerDao.softDeleteCustomer(customerId, System.currentTimeMillis())
    }

    override suspend fun recordCustomerPayment(
        customerId: String,
        amount: Double,
        notes: String
    ): Result<Unit> = runCatching {
        require(amount > 0.0) { "مبلغ الدفعة يجب أن يكون أكبر من صفر" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val customer = partnerDao.getCustomerById(customerId) ?: error("الزبون غير موجود")
            val newDebt = FinancialMath.subtractMoney(customer.currentDebt, amount).coerceAtLeast(0.0)
            partnerDao.updateCustomer(
                customer.copy(
                    currentDebt = newDebt,
                    updatedAt = now
                )
            )
            val txId = newUuid()
            partnerDao.insertCustomerTransaction(
                CustomerTransactionEntity(
                    id = txId,
                    customerId = customerId,
                    type = CustomerTransactionType.PAYMENT_RECEIVED,
                    amount = amount,
                    balanceAfter = newDebt,
                    notes = notes.ifBlank { "دفعة نقدية من الزبون" },
                    createdAt = now,
                    deviceId = deviceId,
                    paidAmount = amount,
                    remainingAmount = 0.0,
                    updatedAt = now
                )
            )
            proDao.insertDebtAuditLog(
                DebtAuditLogEntity(
                    id = newUuid(),
                    customerId = customerId,
                    transactionId = txId,
                    actionType = DebtAuditAction.CREATED,
                    oldAmount = 0.0,
                    newAmount = amount,
                    oldPaidAmount = 0.0,
                    newPaidAmount = amount,
                    oldNotes = "",
                    newNotes = notes.ifBlank { "دفعة نقدية من الزبون" },
                    reason = "تسديد من دفتر الديون",
                    createdAt = now,
                    deviceId = deviceId
                )
            )

            val openShift = transactionDao.getOpenShift()
            transactionDao.insertCashMovement(
                CashMovementEntity(
                    id = newUuid(),
                    shiftId = openShift?.id,
                    type = CashMovementType.CUSTOMER_DEBT_PAYMENT,
                    amount = amount,
                    category = "تحصيل ديون",
                    description = "دفعة زبون: ${customer.name}",
                    referenceId = customerId,
                    createdAt = now,
                    deviceId = deviceId
                )
            )
            if (openShift != null) {
                transactionDao.updateShift(
                    openShift.copy(expectedCashBalance = FinancialMath.addMoney(openShift.expectedCashBalance, amount))
                )
            }
        }
    }

    override suspend fun addManualCustomerDebt(
        customerId: String,
        totalAmount: Double,
        paidNow: Double,
        itemsSummary: String,
        notes: String,
        addPaidToDrawer: Boolean
    ): Result<CustomerTransactionEntity> = runCatching {
        require(totalAmount > 0.0) { "إجمالي الدين يجب أن يكون أكبر من صفر" }
        require(paidNow >= 0.0 && paidNow <= totalAmount + 0.001) {
            "المبلغ المدفوع لا يمكن أن يتجاوز إجمالي الدين"
        }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val customer = partnerDao.getCustomerById(customerId) ?: error("الزبون غير موجود")
            val clampedPaid = paidNow.coerceIn(0.0, totalAmount)
            val remaining = FinancialMath.subtractMoney(totalAmount, clampedPaid).coerceAtLeast(0.0)
            val newDebt = FinancialMath.addMoney(customer.currentDebt, remaining)

            partnerDao.updateCustomer(
                customer.copy(
                    currentDebt = newDebt,
                    updatedAt = now
                )
            )

            val tx = CustomerTransactionEntity(
                id = newUuid(),
                customerId = customerId,
                type = CustomerTransactionType.INVOICE_DEBT,
                amount = totalAmount,
                balanceAfter = newDebt,
                referenceId = null,
                notes = notes.ifBlank { "تقييد دين مباشر في دفتر الديون" },
                createdAt = now,
                deviceId = deviceId,
                paidAmount = clampedPaid,
                remainingAmount = remaining,
                itemsSummary = itemsSummary.trim(),
                updatedAt = now
            )
            partnerDao.insertCustomerTransaction(tx)

            proDao.insertDebtAuditLog(
                DebtAuditLogEntity(
                    id = newUuid(),
                    customerId = customerId,
                    transactionId = tx.id,
                    actionType = DebtAuditAction.CREATED,
                    oldAmount = 0.0,
                    newAmount = totalAmount,
                    oldPaidAmount = 0.0,
                    newPaidAmount = clampedPaid,
                    oldNotes = "",
                    newNotes = tx.notes,
                    oldItemsSummary = "",
                    newItemsSummary = tx.itemsSummary,
                    reason = "تقييد دين يدوي",
                    createdAt = now,
                    deviceId = deviceId
                )
            )

            if (addPaidToDrawer && clampedPaid > 0.0001) {
                val openShift = transactionDao.getOpenShift()
                transactionDao.insertCashMovement(
                    CashMovementEntity(
                        id = newUuid(),
                        shiftId = openShift?.id,
                        type = CashMovementType.CUSTOMER_DEBT_PAYMENT,
                        amount = clampedPaid,
                        category = "دفعة مقدمة على دين",
                        description = "دفعة على حساب الزبون: ${customer.name}",
                        referenceId = tx.id,
                        createdAt = now,
                        deviceId = deviceId
                    )
                )
                if (openShift != null) {
                    transactionDao.updateShift(
                        openShift.copy(
                            expectedCashBalance = FinancialMath.addMoney(openShift.expectedCashBalance, clampedPaid)
                        )
                    )
                }
            }
            tx
        }
    }

    override suspend fun editCustomerTransaction(
        transactionId: String,
        newAmount: Double,
        newPaidAmount: Double,
        newItemsSummary: String,
        newNotes: String,
        reason: String
    ): Result<Unit> = runCatching {
        require(newAmount > 0.0) { "المبلغ الجديد يجب أن يكون أكبر من صفر" }
        require(newPaidAmount >= 0.0 && newPaidAmount <= newAmount + 0.001) {
            "المدفوع لا يمكن أن يتجاوز الإجمالي"
        }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val oldTx = partnerDao.getCustomerTransactionById(transactionId) ?: error("الحركة غير موجودة")
            require(!oldTx.isVoided) { "لا يمكن تعديل حركة ملغاة" }

            val clampedPaid = if (oldTx.type == CustomerTransactionType.PAYMENT_RECEIVED ||
                oldTx.type == CustomerTransactionType.RETURN_CREDIT
            ) {
                newAmount
            } else {
                newPaidAmount.coerceIn(0.0, newAmount)
            }
            val newRemaining = if (oldTx.type == CustomerTransactionType.PAYMENT_RECEIVED ||
                oldTx.type == CustomerTransactionType.RETURN_CREDIT
            ) {
                0.0
            } else {
                FinancialMath.subtractMoney(newAmount, clampedPaid).coerceAtLeast(0.0)
            }

            proDao.insertDebtAuditLog(
                DebtAuditLogEntity(
                    id = newUuid(),
                    customerId = oldTx.customerId,
                    transactionId = oldTx.id,
                    actionType = DebtAuditAction.EDITED,
                    oldAmount = oldTx.amount,
                    newAmount = newAmount,
                    oldPaidAmount = oldTx.paidAmount,
                    newPaidAmount = clampedPaid,
                    oldNotes = oldTx.notes,
                    newNotes = newNotes,
                    oldItemsSummary = oldTx.itemsSummary,
                    newItemsSummary = newItemsSummary,
                    reason = reason.ifBlank { "تعديل حركة دين" },
                    createdAt = now,
                    deviceId = deviceId
                )
            )

            partnerDao.updateCustomerTransaction(
                oldTx.copy(
                    amount = newAmount,
                    paidAmount = clampedPaid,
                    remainingAmount = newRemaining,
                    itemsSummary = newItemsSummary,
                    notes = newNotes,
                    isEdited = true,
                    updatedAt = now
                )
            )

            recalculateCustomerLedgerBalances(oldTx.customerId, now)
        }
    }

    override suspend fun voidCustomerTransaction(transactionId: String, reason: String): Result<Unit> = runCatching {
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val oldTx = partnerDao.getCustomerTransactionById(transactionId) ?: error("الحركة غير موجودة")
            require(!oldTx.isVoided) { "الحركة ملغاة مسبقاً" }

            proDao.insertDebtAuditLog(
                DebtAuditLogEntity(
                    id = newUuid(),
                    customerId = oldTx.customerId,
                    transactionId = oldTx.id,
                    actionType = DebtAuditAction.VOIDED,
                    oldAmount = oldTx.amount,
                    newAmount = 0.0,
                    oldPaidAmount = oldTx.paidAmount,
                    newPaidAmount = 0.0,
                    oldNotes = oldTx.notes,
                    newNotes = oldTx.notes,
                    oldItemsSummary = oldTx.itemsSummary,
                    newItemsSummary = oldTx.itemsSummary,
                    reason = reason.ifBlank { "إلغاء حركة من دفتر الديون" },
                    createdAt = now,
                    deviceId = deviceId
                )
            )

            partnerDao.updateCustomerTransaction(
                oldTx.copy(
                    isVoided = true,
                    updatedAt = now
                )
            )

            recalculateCustomerLedgerBalances(oldTx.customerId, now)
        }
    }

    private suspend fun recalculateCustomerLedgerBalances(customerId: String, now: Long) {
        val activeTxs = partnerDao.getActiveCustomerTransactionsAsc(customerId)
        var runningBalance = 0.0
        for (tx in activeTxs) {
            runningBalance = when (tx.type) {
                CustomerTransactionType.INVOICE_DEBT,
                CustomerTransactionType.OPENING_BALANCE -> {
                    val netDebtIncrease = FinancialMath.subtractMoney(tx.amount, tx.paidAmount).coerceAtLeast(0.0)
                    FinancialMath.addMoney(runningBalance, netDebtIncrease)
                }
                CustomerTransactionType.PAYMENT_RECEIVED,
                CustomerTransactionType.RETURN_CREDIT -> {
                    FinancialMath.subtractMoney(runningBalance, tx.amount).coerceAtLeast(0.0)
                }
            }
            if (abs(tx.balanceAfter - runningBalance) > 0.001) {
                partnerDao.updateCustomerTransaction(tx.copy(balanceAfter = runningBalance))
            }
        }
        val customer = partnerDao.getCustomerById(customerId)
        if (customer != null) {
            partnerDao.updateCustomer(
                customer.copy(
                    currentDebt = runningBalance.coerceAtLeast(0.0),
                    updatedAt = now
                )
            )
        }
    }

    override fun observeSuppliers(): Flow<List<SupplierEntity>> = partnerDao.observeSuppliers()

    override fun observeSupplierTransactions(supplierId: String): Flow<List<SupplierTransactionEntity>> =
        partnerDao.observeSupplierTransactions(supplierId)

    override fun observeSupplierPurchases(supplierId: String): Flow<List<PurchaseInvoiceEntity>> =
        transactionDao.observeSupplierPurchaseInvoices(supplierId)

    override fun observeAllPurchases(): Flow<List<PurchaseInvoiceEntity>> =
        transactionDao.observeAllPurchaseInvoices()

    override suspend fun getPurchaseWithItems(
        purchaseId: String
    ): Pair<PurchaseInvoiceEntity, List<PurchaseInvoiceItemEntity>>? {
        val p = transactionDao.getPurchaseInvoiceById(purchaseId) ?: return null
        val items = transactionDao.getPurchaseItemsForInvoice(purchaseId)
        return p to items
    }

    override suspend fun saveSupplier(supplier: SupplierEntity): Result<Unit> = runCatching {
        require(supplier.name.isNotBlank()) { "اسم المورد مطلوب" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        val existing = partnerDao.getSupplierById(supplier.id)
        val toSave = supplier.copy(
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deviceId = deviceId
        )
        if (existing != null) {
            partnerDao.updateSupplier(toSave)
        } else {
            partnerDao.insertSupplier(toSave)
        }
    }

    override suspend fun deleteSupplier(supplierId: String) {
        partnerDao.softDeleteSupplier(supplierId, System.currentTimeMillis())
    }

    override suspend fun recordSupplierPayment(
        supplierId: String,
        amount: Double,
        payFromDrawer: Boolean,
        notes: String
    ): Result<Unit> = runCatching {
        require(amount > 0.0) { "مبلغ الدفعة يجب أن يكون أكبر من صفر" }
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val supplier = partnerDao.getSupplierById(supplierId) ?: error("المورد غير موجود")
            val newBal = FinancialMath.subtractMoney(supplier.currentBalance, amount).coerceAtLeast(0.0)
            partnerDao.updateSupplier(
                supplier.copy(currentBalance = newBal, updatedAt = now)
            )
            partnerDao.insertSupplierTransaction(
                SupplierTransactionEntity(
                    id = newUuid(),
                    supplierId = supplierId,
                    type = SupplierTransactionType.PAYMENT_MADE,
                    amount = amount,
                    balanceAfter = newBal,
                    notes = notes.ifBlank { "دفعة للمورد" },
                    createdAt = now,
                    deviceId = deviceId
                )
            )
            if (payFromDrawer) {
                val openShift = transactionDao.getOpenShift()
                transactionDao.insertCashMovement(
                    CashMovementEntity(
                        id = newUuid(),
                        shiftId = openShift?.id,
                        type = CashMovementType.SUPPLIER_PAYMENT,
                        amount = amount,
                        category = "دفعات موردين",
                        description = "دفعة للمورد: ${supplier.name}",
                        referenceId = supplierId,
                        createdAt = now,
                        deviceId = deviceId
                    )
                )
                if (openShift != null) {
                    transactionDao.updateShift(
                        openShift.copy(expectedCashBalance = FinancialMath.subtractMoney(openShift.expectedCashBalance, amount))
                    )
                }
            }
        }
    }

    override suspend fun completePurchase(request: PurchaseCheckoutRequest): Result<PurchaseInvoiceEntity> =
        runCatching {
            require(request.items.isNotEmpty()) { "أضف منتجاً واحداً على الأقل لفاتورة الشراء" }
            val deviceId = settingsDataStore.getOrCreateDeviceId()
            val now = System.currentTimeMillis()

            db.withTransaction {
                val invoiceNumber = transactionDao.getMaxPurchaseInvoiceNumber() + 1L
                val supplier = request.supplierId?.let { partnerDao.getSupplierById(it) }
                val purchaseItems = mutableListOf<PurchaseInvoiceItemEntity>()
                var subtotal = 0.0

                for (draft in request.items) {
                    require(draft.quantity > 0.0) { "الكمية يجب أن تكون أكبر من صفر" }
                    val product = inventoryDao.getProductById(draft.productId)
                        ?: error("المنتج غير موجود: ${draft.productName}")

                    val baseAdded = draft.quantity * draft.conversionFactor
                    val costPerBase = if (draft.conversionFactor > 0.0) draft.unitCost / draft.conversionFactor else draft.unitCost
                    subtotal = FinancialMath.addMoney(subtotal, draft.lineTotal)

                    val newStock = product.currentStock + baseAdded
                    val newIntStock = if (product.baseUnitId in setOf("unit-kg", "unit-liter")) {
                        FinancialMath.kgToGrams(newStock)
                    } else Math.round(newStock)

                    if (abs(product.purchasePrice - costPerBase) > 0.0001 || supplier != null) {
                        proDao.insertPriceHistory(
                            PurchasePriceHistoryEntity(
                                id = newUuid(),
                                productId = product.id,
                                supplierId = supplier?.id,
                                supplierNameSnapshot = supplier?.name,
                                oldPurchasePrice = product.purchasePrice,
                                newPurchasePrice = costPerBase,
                                purchaseInvoiceId = request.purchaseId,
                                notes = "فاتورة شراء #$invoiceNumber",
                                createdAt = now,
                                deviceId = deviceId
                            )
                        )
                    }

                    inventoryDao.updateProduct(
                        product.copy(
                            currentStock = newStock,
                            stockBaseGramsOrUnits = newIntStock,
                            purchasePrice = costPerBase,
                            trackExpiry = product.trackExpiry || (draft.expiryDate != null),
                            updatedAt = now
                        )
                    )

                    var createdBatchId: String? = null
                    if (draft.expiryDate != null) {
                        val batchId = newUuid()
                        createdBatchId = batchId
                        inventoryDao.insertBatch(
                            ProductBatchEntity(
                                id = batchId,
                                productId = product.id,
                                batchNumber = draft.batchNumber.ifBlank { "B-$invoiceNumber" },
                                productionDate = draft.productionDate,
                                expiryDate = draft.expiryDate,
                                initialQuantity = baseAdded,
                                remainingQuantity = baseAdded,
                                costPricePerBaseUnit = costPerBase,
                                purchaseInvoiceId = request.purchaseId,
                                createdAt = now,
                                updatedAt = now,
                                deviceId = deviceId
                            )
                        )
                    }

                    inventoryDao.insertMovement(
                        StockMovementEntity(
                            id = newUuid(),
                            productId = product.id,
                            batchId = createdBatchId,
                            movementType = StockMovementType.PURCHASE,
                            quantityDelta = baseAdded,
                            unitCostAtTime = costPerBase,
                            referenceId = request.purchaseId,
                            notes = "فاتورة شراء #$invoiceNumber",
                            createdAt = now,
                            updatedAt = now,
                            deviceId = deviceId
                        )
                    )

                    purchaseItems.add(
                        PurchaseInvoiceItemEntity(
                            id = newUuid(),
                            purchaseInvoiceId = request.purchaseId,
                            productId = product.id,
                            productNameSnapshot = product.name,
                            unitId = draft.unitId,
                            unitNameSnapshot = draft.unitName,
                            conversionFactor = draft.conversionFactor,
                            quantityPurchased = draft.quantity,
                            baseQuantityAdded = baseAdded,
                            unitCost = draft.unitCost,
                            lineTotal = draft.lineTotal,
                            batchId = createdBatchId,
                            expiryDate = draft.expiryDate,
                            productionDate = draft.productionDate
                        )
                    )
                }

                val discount = request.discountAmount.coerceIn(0.0, subtotal)
                val totalAmount = FinancialMath.subtractMoney(subtotal, discount).coerceAtLeast(0.0)
                val paidAmount = request.paidAmount.coerceIn(0.0, totalAmount)
                val remaining = FinancialMath.subtractMoney(totalAmount, paidAmount).coerceAtLeast(0.0)

                val invoice = PurchaseInvoiceEntity(
                    id = request.purchaseId,
                    invoiceNumber = invoiceNumber,
                    supplierId = supplier?.id,
                    supplierNameSnapshot = supplier?.name,
                    currencyCode = request.currencyCode,
                    exchangeRateAtPurchase = request.exchangeRateToBase,
                    subtotal = subtotal,
                    discountAmount = discount,
                    totalAmount = totalAmount,
                    paidAmount = paidAmount,
                    remainingBalance = remaining,
                    status = InvoiceStatus.COMPLETED,
                    notes = request.notes,
                    createdAt = now,
                    updatedAt = now,
                    deviceId = deviceId
                )

                transactionDao.insertPurchaseInvoice(invoice)
                transactionDao.insertPurchaseItems(purchaseItems)

                if (supplier != null && remaining > 0.0001) {
                    val newBal = FinancialMath.addMoney(supplier.currentBalance, remaining)
                    partnerDao.updateSupplier(
                        supplier.copy(currentBalance = newBal, updatedAt = now)
                    )
                    partnerDao.insertSupplierTransaction(
                        SupplierTransactionEntity(
                            id = newUuid(),
                            supplierId = supplier.id,
                            type = SupplierTransactionType.PURCHASE_DEBT,
                            amount = remaining,
                            balanceAfter = newBal,
                            referenceId = invoice.id,
                            notes = "متبقي فاتورة شراء #$invoiceNumber",
                            createdAt = now,
                            deviceId = deviceId
                        )
                    )
                }

                if (request.payFromDrawer && paidAmount > 0.0001) {
                    val openShift = transactionDao.getOpenShift()
                    transactionDao.insertCashMovement(
                        CashMovementEntity(
                            id = newUuid(),
                            shiftId = openShift?.id,
                            type = CashMovementType.SUPPLIER_PAYMENT,
                            amount = paidAmount,
                            category = "مشتريات",
                            description = "سداد فاتورة شراء #$invoiceNumber",
                            referenceId = invoice.id,
                            createdAt = now,
                            deviceId = deviceId
                        )
                    )
                    if (openShift != null) {
                        transactionDao.updateShift(
                            openShift.copy(expectedCashBalance = FinancialMath.subtractMoney(openShift.expectedCashBalance, paidAmount))
                        )
                    }
                }

                invoice
            }
        }

    override suspend fun processPurchaseReturn(
        purchaseId: String,
        returnQuantitiesByItemId: Map<String, Double>,
        notes: String
    ): Result<Unit> = runCatching {
        val deviceId = settingsDataStore.getOrCreateDeviceId()
        val now = System.currentTimeMillis()
        db.withTransaction {
            val purchase = transactionDao.getPurchaseInvoiceById(purchaseId) ?: error("فاتورة الشراء غير موجودة")
            val items = transactionDao.getPurchaseItemsForInvoice(purchaseId)
            var totalReturnValue = 0.0

            for (item in items) {
                val reqQty = returnQuantitiesByItemId[item.id] ?: 0.0
                if (reqQty <= 0.0) continue
                val maxRem = (item.quantityPurchased - item.returnedQuantity).coerceAtLeast(0.0)
                val actualQty = minOf(reqQty, maxRem)
                if (actualQty <= 0.0) continue

                val baseOut = actualQty * item.conversionFactor
                val lineReturnVal = FinancialMath.multiplyMoney(actualQty, item.unitCost)
                totalReturnValue = FinancialMath.addMoney(totalReturnValue, lineReturnVal)

                val prod = inventoryDao.getProductById(item.productId)
                val deltaInt = if (prod?.baseUnitId in setOf("unit-kg", "unit-liter")) {
                    FinancialMath.kgToGrams(baseOut)
                } else Math.round(baseOut)

                inventoryDao.adjustProductStockWithInt(item.productId, -baseOut, -deltaInt, now)
                if (item.batchId != null) {
                    val batch = inventoryDao.getBatchById(item.batchId)
                    if (batch != null) {
                        inventoryDao.insertBatch(
                            batch.copy(
                                remainingQuantity = (batch.remainingQuantity - baseOut).coerceAtLeast(0.0),
                                updatedAt = now
                            )
                        )
                    }
                }
                inventoryDao.insertMovement(
                    StockMovementEntity(
                        id = newUuid(),
                        productId = item.productId,
                        batchId = item.batchId,
                        movementType = StockMovementType.PURCHASE_RETURN_OUT,
                        quantityDelta = -baseOut,
                        unitCostAtTime = item.unitCost / item.conversionFactor,
                        referenceId = purchase.id,
                        notes = "مرتجع شراء #${purchase.invoiceNumber}: $notes",
                        createdAt = now,
                        updatedAt = now,
                        deviceId = deviceId
                    )
                )
                transactionDao.updatePurchaseItem(
                    item.copy(returnedQuantity = item.returnedQuantity + actualQty)
                )
            }

            if (totalReturnValue > 0.0) {
                val newTotal = FinancialMath.subtractMoney(purchase.totalAmount, totalReturnValue).coerceAtLeast(0.0)
                val balReduce = minOf(purchase.remainingBalance, totalReturnValue)
                val newRemBal = FinancialMath.subtractMoney(purchase.remainingBalance, balReduce).coerceAtLeast(0.0)
                val updatedItems = transactionDao.getPurchaseItemsForInvoice(purchaseId)
                val allReturned = updatedItems.all { it.returnedQuantity + 0.0001 >= it.quantityPurchased }

                transactionDao.updatePurchaseInvoice(
                    purchase.copy(
                        totalAmount = newTotal,
                        remainingBalance = newRemBal,
                        status = if (allReturned) InvoiceStatus.RETURNED else InvoiceStatus.PARTIAL_RETURN,
                        updatedAt = now
                    )
                )

                if (purchase.supplierId != null && balReduce > 0.0) {
                    val supplier = partnerDao.getSupplierById(purchase.supplierId)
                    if (supplier != null) {
                        val newSupBal = FinancialMath.subtractMoney(supplier.currentBalance, balReduce).coerceAtLeast(0.0)
                        partnerDao.updateSupplier(supplier.copy(currentBalance = newSupBal, updatedAt = now))
                        partnerDao.insertSupplierTransaction(
                            SupplierTransactionEntity(
                                id = newUuid(),
                                supplierId = supplier.id,
                                type = SupplierTransactionType.PURCHASE_RETURN,
                                amount = balReduce,
                                balanceAfter = newSupBal,
                                referenceId = purchase.id,
                                notes = "مرتجع شراء #${purchase.invoiceNumber}",
                                createdAt = now,
                                deviceId = deviceId
                            )
                        )
                    }
                }
            }
        }
    }
}
