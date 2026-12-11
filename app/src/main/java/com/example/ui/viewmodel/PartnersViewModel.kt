package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.StoreSettings
import com.example.core.sync.newUuid
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.DebtAuditLogEntity
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.PurchaseInvoiceItemEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionEntity
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.PurchaseCheckoutRequest
import com.example.domain.model.PurchaseItemDraft
import com.example.domain.repository.CurrencyRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PartnerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PartnersViewModel(
    private val partnerRepository: PartnerRepository,
    inventoryRepository: InventoryRepository,
    currencyRepository: CurrencyRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val settings: StateFlow<StoreSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettings())

    val customers: StateFlow<List<CustomerEntity>> = partnerRepository.observeCustomers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomerTransactions: StateFlow<List<CustomerTransactionEntity>> =
        partnerRepository.observeAllCustomerTransactions()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = partnerRepository.observeSuppliers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchases: StateFlow<List<PurchaseInvoiceEntity>> = partnerRepository.observeAllPurchases()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchasePriceHistory: StateFlow<List<PurchasePriceHistoryEntity>> =
        inventoryRepository.observePurchasePriceHistory()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val products: StateFlow<List<ProductEntity>> = inventoryRepository.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val units: StateFlow<List<UnitEntity>> = inventoryRepository.observeUnits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepository.observeCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedCustomerId = MutableStateFlow<String?>(null)
    val selectedCustomerId: StateFlow<String?> = _selectedCustomerId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedCustomerTransactions: StateFlow<List<CustomerTransactionEntity>> = _selectedCustomerId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else partnerRepository.observeCustomerTransactions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedCustomerAuditLogs: StateFlow<List<DebtAuditLogEntity>> = _selectedCustomerId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else partnerRepository.observeDebtAuditLogs(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedCustomerInvoices: StateFlow<List<SaleInvoiceEntity>> = _selectedCustomerId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else partnerRepository.observeCustomerInvoices(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedSupplierId = MutableStateFlow<String?>(null)
    val selectedSupplierId: StateFlow<String?> = _selectedSupplierId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedSupplierTransactions: StateFlow<List<SupplierTransactionEntity>> = _selectedSupplierId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else partnerRepository.observeSupplierTransactions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedSupplierPurchases: StateFlow<List<PurchaseInvoiceEntity>> = _selectedCustomerId
        .let { _selectedSupplierId }
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else partnerRepository.observeSupplierPurchases(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun selectCustomer(id: String?) {
        _selectedCustomerId.value = id
    }

    fun selectSupplier(id: String?) {
        _selectedSupplierId.value = id
    }

    fun saveCustomer(existing: CustomerEntity?, name: String, phone: String, address: String, notes: String) {
        viewModelScope.launch {
            val entity = (existing ?: CustomerEntity(id = newUuid(), name = name)).copy(
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                notes = notes.trim()
            )
            partnerRepository.saveCustomer(entity)
                .onSuccess { _message.value = "تم حفظ الزبون" }
                .onFailure { _message.value = it.message }
        }
    }

    fun recordCustomerPayment(customerId: String, amount: Double, notes: String) {
        viewModelScope.launch {
            partnerRepository.recordCustomerPayment(customerId, amount, notes)
                .onSuccess { _message.value = "تم تسجيل الدفعة وتحديث الرصيد والصندوق" }
                .onFailure { _message.value = it.message }
        }
    }

    fun addManualCustomerDebt(
        customerId: String,
        totalAmount: Double,
        paidNow: Double,
        itemsSummary: String,
        notes: String,
        addPaidToDrawer: Boolean = true
    ) {
        viewModelScope.launch {
            partnerRepository.addManualCustomerDebt(
                customerId = customerId,
                totalAmount = totalAmount,
                paidNow = paidNow,
                itemsSummary = itemsSummary,
                notes = notes,
                addPaidToDrawer = addPaidToDrawer
            )
                .onSuccess { _message.value = "تمت إضافة الدين في الدفتر بنجاح" }
                .onFailure { _message.value = it.message }
        }
    }

    fun editCustomerTransaction(
        transactionId: String,
        newAmount: Double,
        newPaidAmount: Double,
        newItemsSummary: String,
        newNotes: String,
        reason: String
    ) {
        viewModelScope.launch {
            partnerRepository.editCustomerTransaction(
                transactionId = transactionId,
                newAmount = newAmount,
                newPaidAmount = newPaidAmount,
                newItemsSummary = newItemsSummary,
                newNotes = newNotes,
                reason = reason
            )
                .onSuccess { _message.value = "تم تعديل الحركة وإعادة احتساب الرصيد وتسجيل التدقيق" }
                .onFailure { _message.value = it.message }
        }
    }

    fun voidCustomerTransaction(transactionId: String, reason: String) {
        viewModelScope.launch {
            partnerRepository.voidCustomerTransaction(transactionId, reason)
                .onSuccess { _message.value = "تم إلغاء الحركة وإعادة احتساب رصيد الزبون" }
                .onFailure { _message.value = it.message }
        }
    }

    fun saveSupplier(existing: SupplierEntity?, name: String, phone: String, address: String, notes: String) {
        viewModelScope.launch {
            val entity = (existing ?: SupplierEntity(id = newUuid(), name = name)).copy(
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                notes = notes.trim()
            )
            partnerRepository.saveSupplier(entity)
                .onSuccess { _message.value = "تم حفظ المورد" }
                .onFailure { _message.value = it.message }
        }
    }

    fun recordSupplierPayment(supplierId: String, amount: Double, payFromDrawer: Boolean, notes: String) {
        viewModelScope.launch {
            partnerRepository.recordSupplierPayment(supplierId, amount, payFromDrawer, notes)
                .onSuccess { _message.value = "تم تسجيل دفعة المورد" }
                .onFailure { _message.value = it.message }
        }
    }

    fun completePurchase(
        supplierId: String?,
        items: List<PurchaseItemDraft>,
        discount: Double,
        paidAmount: Double,
        payFromDrawer: Boolean,
        currencyCode: String,
        exchangeRate: Double,
        notes: String
    ) {
        viewModelScope.launch {
            partnerRepository.completePurchase(
                PurchaseCheckoutRequest(
                    purchaseId = newUuid(),
                    supplierId = supplierId,
                    items = items,
                    currencyCode = currencyCode,
                    exchangeRateToBase = exchangeRate,
                    discountAmount = discount,
                    paidAmount = paidAmount,
                    payFromDrawer = payFromDrawer,
                    notes = notes
                )
            )
                .onSuccess { _message.value = "تم حفظ فاتورة الشراء #${it.invoiceNumber} وتحديث المخزون" }
                .onFailure { _message.value = it.message }
        }
    }

    suspend fun loadPurchaseItems(purchaseId: String): Pair<PurchaseInvoiceEntity, List<PurchaseInvoiceItemEntity>>? {
        return partnerRepository.getPurchaseWithItems(purchaseId)
    }

    fun returnPurchaseItems(purchaseId: String, returnQuantities: Map<String, Double>, notes: String) {
        viewModelScope.launch {
            partnerRepository.processPurchaseReturn(purchaseId, returnQuantities, notes)
                .onSuccess { _message.value = "تم تنفيذ مرتجع الشراء وتحديث المخزون والمورد" }
                .onFailure { _message.value = it.message }
        }
    }
}
