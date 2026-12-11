package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.PrinterConnectionType
import com.example.core.datastore.PrinterPaperFormat
import com.example.core.datastore.SettingsDataStore
import com.example.core.datastore.StoreSettings
import com.example.core.datastore.ThemeMode
import com.example.core.licensing.ActivationResult
import com.example.core.licensing.LicenseManager
import com.example.core.licensing.LicenseSnapshot
import com.example.core.sync.SyncAdapter
import com.example.core.util.FormatUtils
import com.example.data.local.dao.CatalogDao
import com.example.data.local.entities.CashMovementEntity
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CashShiftEntity
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.LocalLicenseStateEntity
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.data.local.entities.ScaleBarcodeConfigEntity
import com.example.domain.model.BackupValidationResult
import com.example.domain.model.BusinessReport
import com.example.domain.repository.BackupRepository
import com.example.domain.repository.CashAndReportRepository
import com.example.domain.repository.CurrencyRepository
import com.example.domain.repository.InventoryRepository
import com.example.domain.repository.PosRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class ReportRange(val labelAr: String) {
    TODAY("اليوم"),
    WEEK("آخر 7 أيام"),
    MONTH("آخر 30 يوم"),
    ALL("الكل")
}

class CashReportViewModel(
    private val cashAndReportRepository: CashAndReportRepository,
    private val posRepository: PosRepository,
    currencyRepository: CurrencyRepository
) : ViewModel() {

    val openShift: StateFlow<CashShiftEntity?> = cashAndReportRepository.observeOpenShift()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allShifts: StateFlow<List<CashShiftEntity>> = cashAndReportRepository.observeAllShifts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cashMovements: StateFlow<List<CashMovementEntity>> = cashAndReportRepository.observeCashMovements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val saleInvoices: StateFlow<List<SaleInvoiceEntity>> = posRepository.observeAllSales()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepository.observeCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedRange = MutableStateFlow(ReportRange.MONTH)
    val selectedRange: StateFlow<ReportRange> = _selectedRange.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val businessReport: StateFlow<BusinessReport> = _selectedRange
        .flatMapLatest { range ->
            val now = System.currentTimeMillis()
            val start = when (range) {
                ReportRange.TODAY -> FormatUtils.startOfTodayMillis(now)
                ReportRange.WEEK -> FormatUtils.startOfDaysAgoMillis(6, now)
                ReportRange.MONTH -> FormatUtils.startOfDaysAgoMillis(29, now)
                ReportRange.ALL -> 0L
            }
            cashAndReportRepository.observeBusinessReport(start, now + 86_400_000L)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessReport())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun selectReportRange(range: ReportRange) {
        _selectedRange.value = range
    }

    fun openShift(openingBalance: Double, notes: String) {
        viewModelScope.launch {
            cashAndReportRepository.openShift(openingBalance, notes)
                .onSuccess { _message.value = "تم فتح الوردية بنجاح" }
                .onFailure { _message.value = it.message }
        }
    }

    fun closeShift(shiftId: String, actualCashCounted: Double, notes: String) {
        viewModelScope.launch {
            cashAndReportRepository.closeShift(shiftId, actualCashCounted, notes)
                .onSuccess { closed ->
                    val diff = closed.discrepancy ?: 0.0
                    _message.value = when {
                        kotlin.math.abs(diff) < 0.01 -> "تم إغلاق الوردية: الصندوق مطابق تماماً"
                        diff > 0 -> "تم إغلاق الوردية بزيادة: ${FormatUtils.formatMoney(diff)}"
                        else -> "تم إغلاق الوردية بعجز: ${FormatUtils.formatMoney(-diff)}"
                    }
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun recordCashMovement(type: CashMovementType, amount: Double, category: String, description: String) {
        viewModelScope.launch {
            cashAndReportRepository.recordCashMovement(type, amount, category, description)
                .onSuccess { _message.value = "تم تسجيل الحركة المالية بنجاح" }
                .onFailure { _message.value = it.message }
        }
    }

    suspend fun getSaleWithItems(invoiceId: String): Pair<SaleInvoiceEntity, List<SaleInvoiceItemEntity>>? {
        return posRepository.getSaleWithItems(invoiceId)
    }

    fun processSaleReturn(
        invoiceId: String,
        returnQuantities: Map<String, Double>,
        refundCashFromDrawer: Boolean,
        reason: String
    ) {
        viewModelScope.launch {
            posRepository.processSaleReturn(invoiceId, returnQuantities, refundCashFromDrawer, reason)
                .onSuccess { _message.value = "تم تسجيل المرتجع وتحديث المخزون والحسابات" }
                .onFailure { _message.value = it.message }
        }
    }
}

class SettingsBackupViewModel(
    private val settingsDataStore: SettingsDataStore,
    private val currencyRepository: CurrencyRepository,
    private val backupRepository: BackupRepository,
    val syncAdapter: SyncAdapter,
    catalogDao: CatalogDao,
    private val inventoryRepository: InventoryRepository? = null,
    private val licenseManager: LicenseManager? = null,
    posRepository: PosRepository? = null
) : ViewModel() {

    val settings: StateFlow<StoreSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettings())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepository.observeCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSyncCount: StateFlow<Int> = catalogDao.observePendingChangeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val scaleConfigs: StateFlow<List<ScaleBarcodeConfigEntity>> =
        (inventoryRepository?.observeScaleConfigs() ?: kotlinx.coroutines.flow.flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localLicenseState: StateFlow<LocalLicenseStateEntity?> =
        (posRepository?.observeLocalLicenseState() ?: kotlinx.coroutines.flow.flowOf(null))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val licenseSnapshot: StateFlow<LicenseSnapshot?> =
        (licenseManager?.observeLicense() ?: kotlinx.coroutines.flow.flowOf(null))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _activationResult = MutableStateFlow<ActivationResult?>(null)
    val activationResult: StateFlow<ActivationResult?> = _activationResult.asStateFlow()

    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private val _lastExportedBackup = MutableStateFlow<File?>(null)
    val lastExportedBackup: StateFlow<File?> = _lastExportedBackup.asStateFlow()

    private val _pendingValidation = MutableStateFlow<Pair<File, BackupValidationResult>?>(null)
    val pendingValidation: StateFlow<Pair<File, BackupValidationResult>?> = _pendingValidation.asStateFlow()

    fun clearMessage() {
        _backupStatusMessage.value = null
    }

    fun clearActivationResult() {
        _activationResult.value = null
    }

    fun saveStoreProfile(
        storeName: String,
        ownerName: String,
        phone: String,
        address: String,
        logoUri: String?
    ) {
        viewModelScope.launch {
            settingsDataStore.updateStoreProfile(storeName, ownerName, phone, address, logoUri)
            _backupStatusMessage.value = "تم حفظ بيانات المتجر"
        }
    }

    fun saveInvoiceAndPrinter(
        headerNote: String,
        footerNote: String,
        showLogo: Boolean,
        paperFormat: PrinterPaperFormat,
        connectionType: PrinterConnectionType,
        btAddress: String,
        btName: String
    ) {
        viewModelScope.launch {
            settingsDataStore.updateInvoiceAndPrinterSettings(
                headerNote, footerNote, showLogo, paperFormat, connectionType, btAddress, btName
            )
            _backupStatusMessage.value = "تم حفظ إعدادات الفواتير والطباعة"
        }
    }

    fun saveAlertsAndAppearance(
        lowStockAlertEnabled: Boolean,
        expiryAlertDays: Int,
        languageCode: String,
        themeMode: ThemeMode
    ) {
        viewModelScope.launch {
            settingsDataStore.updateAlertsAndAppearance(
                lowStockAlertEnabled, expiryAlertDays, languageCode, themeMode
            )
            _backupStatusMessage.value = "تم تحديث المظهر والتنبيهات"
        }
    }

    fun saveScannerAndWhatsAppSettings(
        barcodeSoundEnabled: Boolean,
        barcodeVibrationEnabled: Boolean,
        defaultCountryCode: String,
        scaleBarcodeEnabled: Boolean
    ) {
        viewModelScope.launch {
            settingsDataStore.updateScannerAndWhatsAppSettings(
                barcodeSoundEnabled = barcodeSoundEnabled,
                barcodeVibrationEnabled = barcodeVibrationEnabled,
                defaultCountryCode = defaultCountryCode,
                scaleBarcodeEnabled = scaleBarcodeEnabled
            )
            _backupStatusMessage.value = "تم حفظ إعدادات الماسح والواتساب"
        }
    }

    fun saveScaleConfig(config: ScaleBarcodeConfigEntity) {
        viewModelScope.launch {
            inventoryRepository?.saveScaleConfig(config)
                ?.onSuccess { _backupStatusMessage.value = "تم حفظ قاعدة الميزان الإلكتروني" }
                ?.onFailure { _backupStatusMessage.value = it.message }
        }
    }

    fun deleteScaleConfig(id: String) {
        viewModelScope.launch {
            inventoryRepository?.deleteScaleConfig(id)
            _backupStatusMessage.value = "تم حذف قاعدة الميزان"
        }
    }

    fun submitActivationCode(code: String) {
        val mgr = licenseManager ?: return
        viewModelScope.launch {
            val result = mgr.submitActivationCode(settings.value.storeName, code)
            _activationResult.value = result
        }
    }

    fun addOrUpdateCurrency(code: String, nameAr: String, symbol: String, rateToBase: Double) {
        viewModelScope.launch {
            currencyRepository.saveCurrency(
                CurrencyEntity(
                    id = "curr-${code.trim().lowercase()}",
                    code = code.trim().uppercase(),
                    nameAr = nameAr.trim(),
                    symbol = symbol.trim(),
                    exchangeRateToBase = rateToBase,
                    isBase = false
                )
            )
                .onSuccess { _backupStatusMessage.value = "تم حفظ العملة" }
                .onFailure { _backupStatusMessage.value = it.message }
        }
    }

    fun updateExchangeRate(currencyId: String, newRate: Double) {
        viewModelScope.launch {
            currencyRepository.updateExchangeRate(currencyId, newRate)
                .onSuccess { _backupStatusMessage.value = "تم تحديث سعر الصرف" }
                .onFailure { _backupStatusMessage.value = it.message }
        }
    }

    fun setBaseCurrency(currencyId: String) {
        viewModelScope.launch {
            currencyRepository.setBaseCurrency(currencyId)
                .onSuccess { _backupStatusMessage.value = "تم تغيير العملة الأساسية" }
                .onFailure { _backupStatusMessage.value = it.message }
        }
    }

    fun exportBackup(destinationDir: File) {
        viewModelScope.launch {
            backupRepository.exportBackupToFile(destinationDir)
                .onSuccess { file ->
                    _lastExportedBackup.value = file
                    _backupStatusMessage.value = "تم إنشاء النسخة الاحتياطية بنجاح: ${file.name}"
                }
                .onFailure {
                    _backupStatusMessage.value = "فشل التصدير: ${it.message}"
                }
        }
    }

    fun validateBackupForRestore(file: File) {
        viewModelScope.launch {
            val res = backupRepository.validateBackupFile(file)
            if (res.isValid) {
                _pendingValidation.value = file to res
            } else {
                _backupStatusMessage.value = res.summaryMessage
            }
        }
    }

    fun confirmRestore() {
        val pair = _pendingValidation.value ?: return
        _pendingValidation.value = null
        viewModelScope.launch {
            backupRepository.restoreFromBackupFile(pair.first)
                .onSuccess { res ->
                    _backupStatusMessage.value = "${res.summaryMessage} (${res.productCount} منتج، ${res.invoiceCount} فاتورة)"
                }
                .onFailure {
                    _backupStatusMessage.value = "تم إلغاء الاستعادة وحماية البيانات الحالية: ${it.message}"
                }
        }
    }

    fun cancelRestore() {
        _pendingValidation.value = null
    }

    fun seedDemoData() {
        viewModelScope.launch {
            backupRepository.seedOptionalDemoData()
                .onSuccess { _backupStatusMessage.value = "تمت إضافة بيانات تجريبية للسوبر ماركت" }
                .onFailure { _backupStatusMessage.value = it.message }
        }
    }

    fun clearDemoData() {
        viewModelScope.launch {
            backupRepository.clearDemoData()
                .onSuccess { _backupStatusMessage.value = "تم حذف البيانات التجريبية بنجاح" }
                .onFailure { _backupStatusMessage.value = it.message }
        }
    }
}
