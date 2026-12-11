package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.sync.newUuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "souqi_settings")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class PrinterPaperFormat(val labelAr: String, val widthMm: Int) {
    THERMAL_58MM("طابعة حرارية 58mm", 58),
    THERMAL_80MM("طابعة حرارية 80mm", 80),
    A4("ورق A4 قياسي", 210)
}

enum class PrinterConnectionType(val labelAr: String) {
    PDF_SYSTEM("طباعة النظام / PDF"),
    BLUETOOTH("طابعة بلوتوث حرارية"),
    USB("طابعة USB حرارية")
}

data class StoreSettings(
    val storeName: String = "سوقي سوبر ماركت",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val logoUri: String? = null,
    val invoiceHeaderNote: String = "أهلاً بكم في متجرنا",
    val invoiceFooterNote: String = "شكراً لتسوقكم معنا — البضاعة المباعة ترد خلال 24 ساعة مع الفاتورة",
    val showLogoOnInvoice: Boolean = true,
    val printerPaperFormat: PrinterPaperFormat = PrinterPaperFormat.THERMAL_80MM,
    val printerConnectionType: PrinterConnectionType = PrinterConnectionType.PDF_SYSTEM,
    val bluetoothPrinterAddress: String = "",
    val bluetoothPrinterName: String = "",
    val lowStockAlertEnabled: Boolean = true,
    val expiryAlertDays: Int = 14,
    val languageCode: String = "ar",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val deviceId: String = "",
    val barcodeSoundEnabled: Boolean = true,
    val barcodeVibrationEnabled: Boolean = true,
    val defaultCountryCode: String = "+963",
    val scaleBarcodeEnabled: Boolean = true
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val STORE_NAME = stringPreferencesKey("store_name")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val PHONE = stringPreferencesKey("phone")
        val ADDRESS = stringPreferencesKey("address")
        val LOGO_URI = stringPreferencesKey("logo_uri")
        val INVOICE_HEADER = stringPreferencesKey("invoice_header")
        val INVOICE_FOOTER = stringPreferencesKey("invoice_footer")
        val SHOW_LOGO = booleanPreferencesKey("show_logo")
        val PRINTER_FORMAT = stringPreferencesKey("printer_format")
        val PRINTER_CONN = stringPreferencesKey("printer_conn")
        val BT_ADDRESS = stringPreferencesKey("bt_address")
        val BT_NAME = stringPreferencesKey("bt_name")
        val LOW_STOCK_ALERT = booleanPreferencesKey("low_stock_alert")
        val EXPIRY_ALERT_DAYS = intPreferencesKey("expiry_alert_days")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val BARCODE_SOUND = booleanPreferencesKey("barcode_sound_enabled")
        val BARCODE_VIBRATION = booleanPreferencesKey("barcode_vibration_enabled")
        val DEFAULT_COUNTRY_CODE = stringPreferencesKey("default_country_code")
        val SCALE_BARCODE_ENABLED = booleanPreferencesKey("scale_barcode_enabled")
    }

    val settingsFlow: Flow<StoreSettings> = context.dataStore.data.map { prefs ->
        StoreSettings(
            storeName = prefs[Keys.STORE_NAME] ?: "سوقي سوبر ماركت",
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            phone = prefs[Keys.PHONE] ?: "",
            address = prefs[Keys.ADDRESS] ?: "",
            logoUri = prefs[Keys.LOGO_URI]?.takeIf { it.isNotBlank() },
            invoiceHeaderNote = prefs[Keys.INVOICE_HEADER] ?: "أهلاً بكم في متجرنا",
            invoiceFooterNote = prefs[Keys.INVOICE_FOOTER]
                ?: "شكراً لتسوقكم معنا — البضاعة المباعة ترد خلال 24 ساعة مع الفاتورة",
            showLogoOnInvoice = prefs[Keys.SHOW_LOGO] ?: true,
            printerPaperFormat = prefs[Keys.PRINTER_FORMAT]
                ?.let { runCatching { PrinterPaperFormat.valueOf(it) }.getOrNull() }
                ?: PrinterPaperFormat.THERMAL_80MM,
            printerConnectionType = prefs[Keys.PRINTER_CONN]
                ?.let { runCatching { PrinterConnectionType.valueOf(it) }.getOrNull() }
                ?: PrinterConnectionType.PDF_SYSTEM,
            bluetoothPrinterAddress = prefs[Keys.BT_ADDRESS] ?: "",
            bluetoothPrinterName = prefs[Keys.BT_NAME] ?: "",
            lowStockAlertEnabled = prefs[Keys.LOW_STOCK_ALERT] ?: true,
            expiryAlertDays = prefs[Keys.EXPIRY_ALERT_DAYS] ?: 14,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "ar",
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.LIGHT,
            deviceId = prefs[Keys.DEVICE_ID] ?: "",
            barcodeSoundEnabled = prefs[Keys.BARCODE_SOUND] ?: true,
            barcodeVibrationEnabled = prefs[Keys.BARCODE_VIBRATION] ?: true,
            defaultCountryCode = prefs[Keys.DEFAULT_COUNTRY_CODE] ?: "+963",
            scaleBarcodeEnabled = prefs[Keys.SCALE_BARCODE_ENABLED] ?: true
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.dataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = newUuid()
        context.dataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun updateStoreProfile(
        storeName: String,
        ownerName: String,
        phone: String,
        address: String,
        logoUri: String?
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = storeName
            prefs[Keys.OWNER_NAME] = ownerName
            prefs[Keys.PHONE] = phone
            prefs[Keys.ADDRESS] = address
            if (logoUri.isNullOrBlank()) prefs.remove(Keys.LOGO_URI) else prefs[Keys.LOGO_URI] = logoUri
        }
    }

    suspend fun updateInvoiceAndPrinterSettings(
        headerNote: String,
        footerNote: String,
        showLogo: Boolean,
        paperFormat: PrinterPaperFormat,
        connectionType: PrinterConnectionType,
        btAddress: String = "",
        btName: String = ""
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INVOICE_HEADER] = headerNote
            prefs[Keys.INVOICE_FOOTER] = footerNote
            prefs[Keys.SHOW_LOGO] = showLogo
            prefs[Keys.PRINTER_FORMAT] = paperFormat.name
            prefs[Keys.PRINTER_CONN] = connectionType.name
            prefs[Keys.BT_ADDRESS] = btAddress
            prefs[Keys.BT_NAME] = btName
        }
    }

    suspend fun updateAlertsAndAppearance(
        lowStockAlertEnabled: Boolean,
        expiryAlertDays: Int,
        languageCode: String,
        themeMode: ThemeMode
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOW_STOCK_ALERT] = lowStockAlertEnabled
            prefs[Keys.EXPIRY_ALERT_DAYS] = expiryAlertDays.coerceIn(1, 365)
            prefs[Keys.LANGUAGE_CODE] = languageCode
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun updateScannerAndWhatsAppSettings(
        barcodeSoundEnabled: Boolean,
        barcodeVibrationEnabled: Boolean,
        defaultCountryCode: String,
        scaleBarcodeEnabled: Boolean
    ) {
        val cleanCode = defaultCountryCode.trim().let {
            if (it.isBlank()) "+963" else if (it.startsWith("+")) it else "+$it"
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.BARCODE_SOUND] = barcodeSoundEnabled
            prefs[Keys.BARCODE_VIBRATION] = barcodeVibrationEnabled
            prefs[Keys.DEFAULT_COUNTRY_CODE] = cleanCode
            prefs[Keys.SCALE_BARCODE_ENABLED] = scaleBarcodeEnabled
        }
    }
}
