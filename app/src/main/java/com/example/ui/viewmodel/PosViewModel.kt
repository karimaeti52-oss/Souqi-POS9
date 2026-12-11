package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.StoreSettings
import com.example.core.sync.newUuid
import com.example.core.util.BarcodeFeedbackManager
import com.example.core.util.FinancialMath
import com.example.core.util.FormatUtils
import com.example.data.local.entities.CategoryEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.PaymentMethod
import com.example.data.local.entities.PriceMode
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.ProductUnitConversionEntity
import com.example.data.local.entities.PromotionDiscountType
import com.example.data.local.entities.PromotionEntity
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
    val priceMode: PriceMode = PriceMode.RETAIL,
    val cart: List<CartItemDraft> = emptyList(),
    val selectedCustomer: CustomerEntity? = null,
    val selectedCurrency: CurrencyEntity? = null,
    val invoiceDiscount: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val cashTenderedInput: String = "",
    val notes: String = "",
    val isSubmitting: Boolean = false,
    val completedSale: SaleCompletionResult? = null,
    val pendingWeightedProduct: ProductEntity? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val subtotal: Double get() = FinancialMath.roundMoneyDouble(cart.sumOf { it.lineTotal })
    val totalAmount: Double
        get() = FinancialMath.subtractMoney(
            subtotal,
            invoiceDiscount.coerceIn(0.0, subtotal)
        ).coerceAtLeast(0.0)
    val rate: Double get() = (selectedCurrency?.exchangeRateToBase ?: 1.0).takeIf { it > 0.0 } ?: 1.0
    val parsedTenderedBase: Double
        get() = (cashTenderedInput.toDoubleOrNull() ?: 0.0) * rate
    val changeToReturnBase: Double
        get() = if (paymentMethod == PaymentMethod.CASH) {
            FinancialMath.subtractMoney(parsedTenderedBase, totalAmount).coerceAtLeast(0.0)
        } else 0.0
    val remainingDebtBase: Double
        get() = when (paymentMethod) {
            PaymentMethod.CASH -> 0.0
            PaymentMethod.PARTIAL -> FinancialMath.subtractMoney(totalAmount, parsedTenderedBase).coerceAtLeast(0.0)
            PaymentMethod.CREDIT -> totalAmount
        }
}

class PosViewModel(
    private val posRepository: PosRepository,
    inventoryRepository: InventoryRepository,
    partnerRepository: PartnerRepository,
    currencyRepository: CurrencyRepository,
    settingsDataStore: SettingsDataStore,
    private val barcodeFeedbackManager: BarcodeFeedbackManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    val settings: StateFlow<StoreSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettings())

    val products: StateFlow<List<ProductEntity>> = inventoryRepository.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val quickAccessProducts: StateFlow<List<ProductEntity>> = posRepository.observeQuickAccessProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePromotions: StateFlow<List<PromotionEntity>> = posRepository.observeActivePromotions()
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
                (p.barcode?.lowercase()?.contains(q) == true) ||
                (p.scalePluCode?.lowercase()?.contains(q) == true)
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

    fun setPriceMode(mode: PriceMode) {
        _uiState.update { state ->
            val convMap = conversions.value.associateBy { "${it.productId}:${it.unitId}" }
            val updatedCart = state.cart.map { item ->
                val conv = convMap["${item.product.id}:${item.unitId}"]
                val newPrice = resolveUnitPrice(item.product, conv, mode)
                val withNewPrice = item.copy(unitPrice = newPrice, priceMode = mode)
                applyBestPromotion(withNewPrice)
            }
            state.copy(priceMode = mode, cart = updatedCart)
        }
    }

    fun onBarcodeScanned(rawBarcode: String) {
        val code = rawBarcode.trim()
        if (code.isEmpty()) return
        val s = settings.value
        viewModelScope.launch {
            val outcome = posRepository.resolveBarcodeOrScale(code)
            if (outcome != null) {
                barcodeFeedbackManager?.playSuccess(
                    soundEnabled = s.barcodeSoundEnabled,
                    vibrationEnabled = s.barcodeVibrationEnabled
                )
                val product = outcome.product
                val weightGrams = outcome.weightGrams
                if (weightGrams != null && weightGrams > 0L) {
                    addWeightedProductToCart(
                        product = product,
                        weightGrams = weightGrams,
                        overrideLineTotal = outcome.embeddedTotalPrice
                    )
                    _uiState.update {
                        it.copy(
                            feedbackMessage = "تمت إضافة: ${product.name} (${FormatUtils.formatWeightDisplay(weightGrams, product.baseUnitId == "unit-liter")})",
                            errorMessage = null
                        )
                    }
                } else if (product.isWeighted && outcome.conversion == null) {
                    _uiState.update { it.copy(pendingWeightedProduct = product, errorMessage = null) }
                } else {
                    addProductToCart(product, outcome.conversion)
                    _uiState.update {
                        it.copy(feedbackMessage = "تمت إضافة: ${product.name}", errorMessage = null)
                    }
                }
            } else {
                barcodeFeedbackManager?.playError(
                    soundEnabled = s.barcodeSoundEnabled,
                    vibrationEnabled = s.barcodeVibrationEnabled
                )
                _uiState.update { it.copy(errorMessage = "لم يتم العثور على منتج بالباركود: $code") }
            }
        }
    }

    fun onProductTapped(product: ProductEntity) {
        if (product.isWeighted) {
            _uiState.update { it.copy(pendingWeightedProduct = product, errorMessage = null) }
        } else {
            addProductToCart(product)
        }
    }

    fun requestWeightEntry(product: ProductEntity) {
        _uiState.update { it.copy(pendingWeightedProduct = product, errorMessage = null) }
    }

    fun dismissWeightEntry() {
        _uiState.update { it.copy(pendingWeightedProduct = null) }
    }

    fun confirmWeightEntry(product: ProductEntity, weightGrams: Long) {
        if (weightGrams <= 0L) {
            _uiState.update { it.copy(errorMessage = "أدخل وزناً أكبر من صفر") }
            return
        }
        addWeightedProductToCart(product, weightGrams, overrideLineTotal = null)
        _uiState.update { it.copy(pendingWeightedProduct = null, errorMessage = null) }
    }

    fun addWeightedProductToCart(
        product: ProductEntity,
        weightGrams: Long,
        overrideLineTotal: Double? = null
    ) {
        val mode = _uiState.value.priceMode
        val pricePerRef = resolveUnitPrice(product, null, mode)
        val unitName = units.value.firstOrNull { it.id == product.baseUnitId }?.name
            ?: if (product.baseUnitId == "unit-liter") "لتر" else "كيلو"
        val qtyKg = FinancialMath.gramsToKg(weightGrams)

        val draft = applyBestPromotion(
            CartItemDraft(
                lineId = newUuid(),
                product = product,
                unitId = product.baseUnitId,
                unitName = unitName,
                conversionFactor = 1.0,
                quantity = qtyKg,
                unitPrice = pricePerRef,
                isWeighted = true,
                weightGrams = weightGrams,
                overrideLineTotal = overrideLineTotal,
                priceMode = mode
            )
        )
        _uiState.update { state ->
            state.copy(cart = state.cart + draft, errorMessage = null)
        }
    }

    fun addProductToCart(
        product: ProductEntity,
        conversion: ProductUnitConversionEntity? = null
    ) {
        val mode = _uiState.value.priceMode
        val unitId = conversion?.unitId ?: product.baseUnitId
        val unitName = conversion?.unitName ?: units.value.firstOrNull { it.id == product.baseUnitId }?.name ?: "قطعة"
        val factor = conversion?.factorToBase ?: 1.0
        val price = resolveUnitPrice(product, conversion, mode)

        _uiState.update { state ->
            val existingIdx = state.cart.indexOfFirst {
                it.product.id == product.id && it.unitId == unitId && !it.isWeighted
            }
            val updatedCart = if (existingIdx >= 0) {
                state.cart.toMutableList().apply {
                    val cur = this[existingIdx]
                    this[existingIdx] = applyBestPromotion(cur.copy(quantity = cur.quantity + 1.0))
                }
            } else {
                val created = applyBestPromotion(
                    CartItemDraft(
                        lineId = newUuid(),
                        product = product,
                        unitId = unitId,
                        unitName = unitName,
                        conversionFactor = factor,
                        quantity = 1.0,
                        unitPrice = price,
                        priceMode = mode
                    )
                )
                state.cart + created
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
                    cart = state.cart.map { item ->
                        if (item.lineId == lineId) {
                            val updated = if (item.isWeighted) {
                                val grams = FinancialMath.kgToGrams(newQty)
                                item.copy(quantity = newQty, weightGrams = grams, overrideLineTotal = null)
                            } else {
                                item.copy(quantity = newQty)
                            }
                            applyBestPromotion(updated)
                        } else item
                    }
                )
            }
        }
    }

    fun updateCartItemWeightGrams(lineId: String, grams: Long) {
        _uiState.update { state ->
            if (grams <= 0L) {
                state.copy(cart = state.cart.filterNot { it.lineId == lineId })
            } else {
                state.copy(
                    cart = state.cart.map { item ->
                        if (item.lineId == lineId) {
                            val updated = item.copy(
                                isWeighted = true,
                                weightGrams = grams,
                                quantity = FinancialMath.gramsToKg(grams),
                                overrideLineTotal = null
                            )
                            applyBestPromotion(updated)
                        } else item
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
                        applyBestPromotion(
                            it.copy(
                                unitId = unitId,
                                unitName = unitName,
                                conversionFactor = factor,
                                unitPrice = unitPrice,
                                isWeighted = false,
                                weightGrams = 0L,
                                overrideLineTotal = null
                            )
                        )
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
                        val maxDisc = it.grossTotal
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
                        FormatUtils.formatRawNumber(dispTotal)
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
        _uiState.update {
            it.copy(
                cashTenderedInput = FormatUtils.formatRawNumber(disp),
                paymentMethod = PaymentMethod.CASH
            )
        }
    }

    fun updateNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun startNewInvoice() {
        val keepCurrency = _uiState.value.selectedCurrency
        val keepMode = _uiState.value.priceMode
        _uiState.value = PosUiState(
            activeInvoiceId = newUuid(),
            selectedCurrency = keepCurrency,
            priceMode = keepMode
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
                    notes = state.notes,
                    priceMode = state.priceMode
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

    fun resolveUnitPrice(
        product: ProductEntity,
        conversion: ProductUnitConversionEntity?,
        mode: PriceMode
    ): Double {
        return if (conversion != null) {
            if (mode == PriceMode.WHOLESALE && conversion.wholesalePrice > 0.0) {
                conversion.wholesalePrice
            } else {
                conversion.salePrice
            }
        } else {
            if (mode == PriceMode.WHOLESALE && product.wholesalePrice > 0.0) {
                product.wholesalePrice
            } else {
                product.salePrice
            }
        }
    }

    private fun applyBestPromotion(draft: CartItemDraft): CartItemDraft {
        val now = System.currentTimeMillis()
        val promos = activePromotions.value.filter { promo ->
            promo.isActive &&
                !promo.isDeleted &&
                promo.startAt <= now &&
                (promo.endAt == null || promo.endAt >= now) &&
                draft.quantity >= promo.minQuantity &&
                (promo.productId == draft.product.id ||
                    (promo.productId == null && promo.categoryId != null && promo.categoryId == draft.product.categoryId) ||
                    (promo.productId == null && promo.categoryId == null))
        }
        if (promos.isEmpty()) {
            val manualOnly = if (draft.promotionId != null) 0.0 else draft.itemDiscount
            return draft.copy(promotionId = null, promotionDiscount = 0.0, itemDiscount = manualOnly)
        }

        val gross = draft.grossTotal
        var bestPromo: PromotionEntity? = null
        var bestDiscount = 0.0
        for (p in promos) {
            val d = when (p.discountType) {
                PromotionDiscountType.PERCENTAGE ->
                    FinancialMath.roundMoneyDouble(gross * (p.discountValue.coerceIn(0.0, 100.0) / 100.0))
                PromotionDiscountType.FIXED_AMOUNT ->
                    FinancialMath.roundMoneyDouble(p.discountValue.coerceAtMost(gross))
            }
            if (d > bestDiscount) {
                bestDiscount = d
                bestPromo = p
            }
        }

        val effectiveDisc = maxOf(
            if (draft.promotionId == null) draft.itemDiscount else 0.0,
            bestDiscount
        ).coerceAtMost(gross)

        return draft.copy(
            promotionId = bestPromo?.id,
            promotionDiscount = bestDiscount,
            itemDiscount = effectiveDisc
        )
    }
}
