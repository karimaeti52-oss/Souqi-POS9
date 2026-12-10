package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.StoreSettings
import com.example.core.sync.newUuid
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.CartItemDraft
import com.example.domain.model.SaleCheckoutRequest
import com.example.domain.model.SaleCompletionResult
import com.example.domain.repository.CurrencyRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PartnerRepository
import com.example.domain.repository.PosRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PosUiState(
    val activeInvoiceId: String = newUuid(),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val cart: List<CartItemDraft> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val selectedCurrency: CurrencyEntity? = null,
    val invoiceDiscount: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val cashTenderedInput: String = "",
    val notes: String = "",
    val isSubmitting: Boolean = false,
    val completedSale: SaleCompletionResult? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val subtotal: Double get() = cart.sumOf { it.lineTotal }
    val totalAmount: Double get() = (subtotal - invoiceDiscount.coerceIn(0.0, subtotal)).coerceAtLeast(0.0)
    val rate: Double get() = (selectedCurrency?.exchangeRateToBase ?: 1.0).takeIf { it > 0.0 } ?: 1.0
    val parsedTenderedBase: Double
        get() = (cashTenderedInput.toDoubleOrNull() ?: 0.0) * rate
    val changeToReturnBase: Double
        get() = if (paymentMethod == PaymentMethod.CASH) {
            (parsedTenderedBase - totalAmount).coerceAtLeast(0.0)
        } else 0.0
    val remainingDebtBase: Double
        get() = when (paymentMethod) {
            PaymentMethod.CASH -> 0.0
            PaymentMethod.PARTIAL -> (totalAmount - parsedTenderedBase).coerceAtLeast(0.0)
            PaymentMethod.CREDIT -> totalAmount
        }
}

class PosViewModel(
    private val posRepository: PosRepository,
    inventoryRepository: InventoryRepository,
    partnerRepository: PartnerRepository,
    currencyRepository: CurrencyRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    val settings: StateFlow<StoreSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettings())

    val products: StateFlow<List<ProductEntity>> = inventoryRepository.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = inventoryRepository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val units: StateFlow<List<UnitEntity>> = inventoryRepository.observeUnits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversions: StateFlow<List<ProductUnitConversionEntity>> = inventoryRepository.observeAllConversions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = partnerRepository.observeCustomers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepository.observeCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredProducts: StateFlow<List<ProductEntity>> = combine(
        products,
        _uiState
    ) { list, state ->
        val q = state.searchQuery.trim().lowercase()
        list.filter { p ->
            val catOk = state.selectedCategoryId == null || p.categoryId == state.selectedCategoryId
            val queryOk = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                (p.barcode?.lowercase()?.contains(q) == true)
            catOk && queryOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            currencies.collect { list ->
                if (_uiState.value.selectedCurrency == null && list.isNotEmpty()) {
                    _uiState.update { it.copy(selectedCurrency = list.firstOrNull { c -> c.isBase } ?: list.first()) }
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query, errorMessage = null) }
    }

    fun selectCategory(categoryId: String?) {
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun onBarcodeScanned(rawBarcode: String) {
        val code = rawBarcode.trim()
        if (code.isEmpty()) return
        viewModelScope.launch {
            val found = posRepository.findProductByBarcode(code)
            if (found != null) {
                val (product, conversion) = found
                addProductToCart(product, conversion)
                _uiState.update { it.copy(feedbackMessage = "تمت إضافة: ${product.name}", errorMessage = null) }
            } else {
                _uiState.update { it.copy(errorMessage = "لم يتم العثور على منتج بالباركود: $code") }
            }
        }
    }

    fun addProductToCart(
        product: ProductEntity,
        conversion: ProductUnitConversionEntity? = null
    ) {
        val unitId = conversion?.unitId ?: product.baseUnitId
        val unitName = conversion?.unitName ?: units.value.firstOrNull { it.id == product.baseUnitId }?.name ?: "قطعة"
        val factor = conversion?.factorToBase ?: 1.0
        val price = conversion?.salePrice ?: product.salePrice

        _uiState.update { state ->
            val existingIdx = state.cart.indexOfFirst { it.product.id == product.id && it.unitId == unitId }
            val updatedCart = if (existingIdx >= 0) {
                state.cart.toMutableList().apply {
                    val cur = this[existingIdx]
                    this[existingIdx] = cur.copy(quantity = cur.quantity + 1.0)
                }
            } else {
                state.cart + CartItemDraft(
                    lineId = newUuid(),
                    product = product,
                    unitId = unitId,
                    unitName = unitName,
                    conversionFactor = factor,
                    quantity = 1.0,
                    unitPrice = price
                )
            }
            state.copy(cart = updatedCart, errorMessage = null)
        }
    }

    fun updateCartItemQuantity(lineId: String, newQty: Double) {
        _uiState.update { state ->
            if (newQty <= 0.0) {
                state.copy(cart = state.cart.filterNot { it.lineId == lineId })
            } else {
                state.copy(
                    cart = state.cart.map {
                        if (it.lineId == lineId) it.copy(quantity = newQty) else it
                    }
                )
            }
        }
    }

    fun changeCartItemUnit(lineId: String, unitId: String, unitName: String, factor: Double, unitPrice: Double) {
        _uiState.update { state ->
            state.copy(
                cart = state.cart.map {
                    if (it.lineId == lineId) {
                        it.copy(unitId = unitId, unitName = unitName, conversionFactor = factor, unitPrice = unitPrice)
                    } else it
                }
            )
        }
    }

    fun updateCartItemDiscount(lineId: String, discount: Double) {
        _uiState.update { state ->
            state.copy(
                cart = state.cart.map {
                    if (it.lineId == lineId) {
                        val maxDisc = it.quantity * it.unitPrice
                        it.copy(itemDiscount = discount.coerceIn(0.0, maxDisc))
                    } else it
                }
            )
        }
    }

    fun removeCartItem(lineId: String) {
        _uiState.update { state ->
            state.copy(cart = state.cart.filterNot { it.lineId == lineId })
        }
    }

    fun updateInvoiceDiscount(discount: Double) {
        _uiState.update { it.copy(invoiceDiscount = discount.coerceAtLeast(0.0)) }
    }

    fun selectCustomer(customer: CustomerEntity?) {
        _uiState.update { it.copy(selectedCustomer = customer, errorMessage = null) }
    }

    fun selectCurrency(currency: CurrencyEntity) {
        _uiState.update { it.copy(selectedCurrency = currency) }
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _uiState.update { state ->
            val autoInput = when (method) {
                PaymentMethod.CASH -> {
                    if (state.cashTenderedInput.isBlank()) {
                        val dispTotal = state.totalAmount / state.rate
                        String.format(java.util.Locale.US, "%.2f", dispTotal).trimEnd('0').trimEnd('.')
                    } else state.cashTenderedInput
                }
                PaymentMethod.CREDIT -> "0"
                PaymentMethod.PARTIAL -> state.cashTenderedInput
            }
            state.copy(paymentMethod = method, cashTenderedInput = autoInput, errorMessage = null)
        }
    }

    fun updateCashTenderedInput(input: String) {
        _uiState.update { it.copy(cashTenderedInput = input, errorMessage = null) }
    }

    fun fillExactCash() {
        val state = _uiState.value
        val disp = state.totalAmount / state.rate
        val formatted = String.format(java.util.Locale.US, "%.2f", disp).trimEnd('0').trimEnd('.')
        _uiState.update { it.copy(cashTenderedInput = formatted, paymentMethod = PaymentMethod.CASH) }
    }

    fun updateNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun startNewInvoice() {
        val keepCurrency = _uiState.value.selectedCurrency
        _uiState.value = PosUiState(
            activeInvoiceId = newUuid(),
            selectedCurrency = keepCurrency
        )
    }

    fun dismissMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun dismissCompletedSaleDialog() {
        startNewInvoice()
    }

    fun completeSale() {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (state.cart.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "السلة فارغة، أضف منتجات أولاً") }
            return
        }
        if (state.paymentMethod != PaymentMethod.CASH && state.selectedCustomer == null) {
            _uiState.update { it.copy(errorMessage = "يرجى اختيار الزبون عند الدفع الجزئي أو البيع الآجل") }
            return
        }

        val tenderedBase = when (state.paymentMethod) {
            PaymentMethod.CASH -> if (state.cashTenderedInput.isBlank()) state.totalAmount else state.parsedTenderedBase
            PaymentMethod.PARTIAL -> state.parsedTenderedBase
            PaymentMethod.CREDIT -> 0.0
        }

        if (state.paymentMethod == PaymentMethod.CASH && tenderedBase + 0.01 < state.totalAmount) {
            _uiState.update { it.copy(errorMessage = "المبلغ المدفوع أقل من إجمالي الفاتورة") }
            return
        }

        val curr = state.selectedCurrency
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = posRepository.completeSale(
                SaleCheckoutRequest(
                    invoiceId = state.activeInvoiceId,
                    items = state.cart,
                    customerId = state.selectedCustomer?.id,
                    currencyCode = curr?.code ?: "SYP",
                    exchangeRateToBase = state.rate,
                    invoiceDiscount = state.invoiceDiscount,
                    cashTendered = tenderedBase,
                    paymentMethod = state.paymentMethod,
                    notes = state.notes
                )
            )
            result.fold(
                onSuccess = { completed ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            completedSale = completed,
                            feedbackMessage = "تم إتمام الفاتورة #${completed.invoice.invoiceNumber} بنجاح"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.message ?: "حدث خطأ أثناء إتمام البيع"
                        )
                    }
                }
            )
        }
    }
}
