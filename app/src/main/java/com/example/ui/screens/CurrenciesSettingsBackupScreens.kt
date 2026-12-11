package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.datastore.PrinterConnectionType
import com.example.core.datastore.PrinterPaperFormat
import com.example.core.datastore.ThemeMode
import com.example.core.sync.newUuid
import com.example.core.util.FormatUtils
import com.example.core.util.ScaleValueType
import com.example.data.local.entities.CurrencyEntity
import com.example.data.local.entities.ScaleBarcodeConfigEntity
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.SettingsBackupViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrenciesScreen(
    viewModel: SettingsBackupViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val message by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editRateTarget by remember { mutableStateOf<CurrencyEntity?>(null) }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("العملات وأسعار الصرف", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "إضافة عملة")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "يتم تسجيل سعر الصرف مع كل فاتورة للحفاظ على دقة القيم التاريخية عند تعديل الأسعار.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(currencies, key = { it.id }) { curr ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (curr.isBase) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${curr.nameAr} (${curr.code} - ${curr.symbol})", fontWeight = FontWeight.Bold)
                                if (curr.isBase) StatusPill(text = "أساسية", color = EmeraldSuccess)
                            }
                            Text("سعر الصرف مقابل الأساسية: ${FormatUtils.formatMoney(curr.exchangeRateToBase)}")
                        }
                        if (!curr.isBase) {
                            Row {
                                IconButton(onClick = { editRateTarget = curr }) {
                                    Icon(Icons.Default.Edit, contentDescription = "تعديل السعر")
                                }
                                TextButton(onClick = { viewModel.setBaseCurrency(curr.id) }) {
                                    Text("تعيين كأساسية")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var symbol by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة عملة جديدة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("رمز العملة (مثال: EUR)") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم بالعربية") }, singleLine = true)
                    OutlinedTextField(value = symbol, onValueChange = { symbol = it }, label = { Text("الاختصار (€)") }, singleLine = true)
                    OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("سعر الصرف مقابل العملة الأساسية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val r = rate.toDoubleOrNull() ?: return@Button
                    if (code.isNotBlank() && name.isNotBlank() && r > 0) {
                        viewModel.addOrUpdateCurrency(code, name, symbol.ifBlank { code }, r)
                        showAddDialog = false
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } }
        )
    }

    editRateTarget?.let { curr ->
        var newRate by remember { mutableStateOf(FormatUtils.formatQty(curr.exchangeRateToBase)) }
        AlertDialog(
            onDismissRequest = { editRateTarget = null },
            title = { Text("تعديل سعر صرف ${curr.nameAr}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newRate,
                    onValueChange = { newRate = it },
                    label = { Text("السعر الجديد مقابل الأساسية") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    newRate.toDoubleOrNull()?.let { viewModel.updateExchangeRate(curr.id, it) }
                    editRateTarget = null
                }) { Text("تحديث") }
            },
            dismissButton = { TextButton(onClick = { editRateTarget = null }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsBackupViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scaleConfigs by viewModel.scaleConfigs.collectAsStateWithLifecycle()
    val message by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var storeName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var ownerName by remember(settings.ownerName) { mutableStateOf(settings.ownerName) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }
    var logoUri by remember(settings.logoUri) { mutableStateOf(settings.logoUri) }

    var headerNote by remember(settings.invoiceHeaderNote) { mutableStateOf(settings.invoiceHeaderNote) }
    var footerNote by remember(settings.invoiceFooterNote) { mutableStateOf(settings.invoiceFooterNote) }
    var showLogo by remember(settings.showLogoOnInvoice) { mutableStateOf(settings.showLogoOnInvoice) }
    var paperFormat by remember(settings.printerPaperFormat) { mutableStateOf(settings.printerPaperFormat) }
    var connType by remember(settings.printerConnectionType) { mutableStateOf(settings.printerConnectionType) }
    var btAddress by remember(settings.bluetoothPrinterAddress) { mutableStateOf(settings.bluetoothPrinterAddress) }

    var lowStockAlert by remember(settings.lowStockAlertEnabled) { mutableStateOf(settings.lowStockAlertEnabled) }
    var expiryDays by remember(settings.expiryAlertDays) { mutableStateOf(settings.expiryAlertDays.toString()) }
    var themeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
    var languageCode by remember(settings.languageCode) { mutableStateOf(settings.languageCode) }

    var barcodeSoundEnabled by remember(settings.barcodeSoundEnabled) { mutableStateOf(settings.barcodeSoundEnabled) }
    var barcodeVibrationEnabled by remember(settings.barcodeVibrationEnabled) { mutableStateOf(settings.barcodeVibrationEnabled) }
    var defaultCountryCode by remember(settings.defaultCountryCode) { mutableStateOf(settings.defaultCountryCode) }
    var scaleBarcodeEnabled by remember(settings.scaleBarcodeEnabled) { mutableStateOf(settings.scaleBarcodeEnabled) }
    var showAddScaleRuleDialog by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val dir = File(context.filesDir, "product_images").apply { if (!exists()) mkdirs() }
            val dest = File(dir, "store_logo.jpg")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                logoUri = dest.absolutePath
            }
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات العامة والطباعة", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("بيانات المتجر والشعار", fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اختيار شعار المحل")
                            }
                            if (!logoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = logoUri,
                                    contentDescription = "شعار المحل",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                        OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("اسم المحل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("اسم صاحب المحل") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { viewModel.saveStoreProfile(storeName, ownerName, phone, address, logoUri) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("حفظ بيانات المتجر") }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("إعدادات الباركود والواتساب والميزان الإلكتروني", fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = barcodeSoundEnabled,
                                onCheckedChange = { barcodeSoundEnabled = it },
                                modifier = Modifier.testTag("settings_barcode_sound_checkbox")
                            )
                            Text("صوت تنبيه فوري عند مسح الباركود")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = barcodeVibrationEnabled,
                                onCheckedChange = { barcodeVibrationEnabled = it },
                                modifier = Modifier.testTag("settings_barcode_vibrate_checkbox")
                            )
                            Text("اهتزاز خفيف عند نجاح المسح")
                        }
                        OutlinedTextField(
                            value = defaultCountryCode,
                            onValueChange = { defaultCountryCode = it },
                            label = { Text("رمز الدولة الافتراضي لواتساب (مثال: +963)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_country_code_input")
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = scaleBarcodeEnabled,
                                onCheckedChange = { scaleBarcodeEnabled = it },
                                modifier = Modifier.testTag("settings_scale_barcode_checkbox")
                            )
                            Text("تفعيل قراءة باركود الميزان الإلكتروني")
                        }
                        Button(
                            onClick = {
                                viewModel.saveScannerAndWhatsAppSettings(
                                    barcodeSoundEnabled = barcodeSoundEnabled,
                                    barcodeVibrationEnabled = barcodeVibrationEnabled,
                                    defaultCountryCode = defaultCountryCode,
                                    scaleBarcodeEnabled = scaleBarcodeEnabled
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_scanner_whatsapp_button")
                        ) { Text("حفظ إعدادات الماسح والواتساب") }

                        if (scaleBarcodeEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Scale, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text("قواعد الميزان الإلكتروني (${scaleConfigs.size})", fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    onClick = { showAddScaleRuleDialog = true },
                                    modifier = Modifier.testTag("add_scale_rule_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إضافة قاعدة")
                                }
                            }
                            if (scaleConfigs.isEmpty()) {
                                Text(
                                    "تُستخدم القواعد الافتراضية (بادئة 20 للوزن بالغرام، بادئة 21 للسعر الإجمالي) ما لم تضف قواعد مخصصة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    scaleConfigs.forEach { cfg ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${cfg.name} (بادئة: ${cfg.prefix})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    "طول ${cfg.totalLength} • PLU [${cfg.itemCodeStart}+${cfg.itemCodeLength}] • ${cfg.valueType.labelAr} ÷ ${cfg.valueDivisor}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { viewModel.deleteScaleConfig(cfg.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف القاعدة", tint = AlertRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("إعدادات الفاتورة والطباعة", fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = headerNote, onValueChange = { headerNote = it }, label = { Text("ترويسة الفاتورة") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = footerNote, onValueChange = { footerNote = it }, label = { Text("تذييل الفاتورة") }, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = showLogo, onCheckedChange = { showLogo = it })
                            Text("إظهار شعار المحل في الفاتورة")
                        }
                        Text("مقاس الورق:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PrinterPaperFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = paperFormat == fmt,
                                    onClick = { paperFormat = fmt },
                                    label = { Text("${fmt.widthMm}mm") }
                                )
                            }
                        }
                        Text("طريقة الطباعة:", style = MaterialTheme.typography.labelMedium)
                        Column {
                            PrinterConnectionType.entries.forEach { c ->
                                FilterChip(
                                    selected = connType == c,
                                    onClick = { connType = c },
                                    label = { Text(c.labelAr) }
                                )
                            }
                        }
                        if (connType == PrinterConnectionType.BLUETOOTH) {
                            OutlinedTextField(
                                value = btAddress,
                                onValueChange = { btAddress = it },
                                label = { Text("عنوان MAC لطابعة البلوتوث (XX:XX:XX:XX:XX:XX)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                viewModel.saveInvoiceAndPrinter(headerNote, footerNote, showLogo, paperFormat, connType, btAddress, "")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("حفظ إعدادات الطباعة") }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("المظهر واللغة والتنبيهات", fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = lowStockAlert, onCheckedChange = { lowStockAlert = it })
                            Text("تفعيل تنبيهات نقص المخزون")
                        }
                        OutlinedTextField(
                            value = expiryDays,
                            onValueChange = { expiryDays = it },
                            label = { Text("التنبيه قبل انتهاء الصلاحية (بالأيام)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("المظهر:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = themeMode == ThemeMode.SYSTEM, onClick = { themeMode = ThemeMode.SYSTEM }, label = { Text("تلقائي") })
                            FilterChip(selected = themeMode == ThemeMode.LIGHT, onClick = { themeMode = ThemeMode.LIGHT }, label = { Text("فاتح") })
                            FilterChip(selected = themeMode == ThemeMode.DARK, onClick = { themeMode = ThemeMode.DARK }, label = { Text("داكن") })
                        }
                        Text("اللغة:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = languageCode == "ar", onClick = { languageCode = "ar" }, label = { Text("العربية (RTL)") })
                            FilterChip(selected = languageCode == "en", onClick = { languageCode = "en" }, label = { Text("English") })
                        }
                        Button(
                            onClick = {
                                viewModel.saveAlertsAndAppearance(lowStockAlert, expiryDays.toIntOrNull() ?: 14, languageCode, themeMode)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("حفظ المظهر والتنبيهات") }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("بيانات تجريبية اختيارية", fontWeight = FontWeight.Bold)
                        Text("يمكنك إضافة 6 منتجات ودفعات صلاحية وزبائن وموردين للتجربة السريعة أو حذفها في أي وقت.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.seedDemoData() },
                                modifier = Modifier.weight(1f).testTag("seed_demo_button")
                            ) { Text("إضافة بيانات تجريبية") }
                            OutlinedButton(
                                onClick = { viewModel.clearDemoData() },
                                modifier = Modifier.weight(1f).testTag("clear_demo_button"),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertRed)
                            ) { Text("حذف التجريبية") }
                        }
                    }
                }
            }
        }
    }

    if (showAddScaleRuleDialog) {
        var name by remember { mutableStateOf("ميزان إلكتروني مخصص") }
        var prefix by remember { mutableStateOf("22") }
        var totalLen by remember { mutableStateOf("13") }
        var codeStart by remember { mutableStateOf("2") }
        var codeLen by remember { mutableStateOf("5") }
        var valStart by remember { mutableStateOf("7") }
        var valLen by remember { mutableStateOf("5") }
        var divisor by remember { mutableStateOf("1") }
        var valueType by remember { mutableStateOf(ScaleValueType.WEIGHT_GRAMS) }

        AlertDialog(
            onDismissRequest = { showAddScaleRuleDialog = false },
            title = { Text("إضافة قاعدة باركود ميزان", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم القاعدة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("البادئة") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = totalLen, onValueChange = { totalLen = it }, label = { Text("الطول الكلي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = codeStart, onValueChange = { codeStart = it }, label = { Text("بداية PLU") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = codeLen, onValueChange = { codeLen = it }, label = { Text("طول PLU") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = valStart, onValueChange = { valStart = it }, label = { Text("بداية القيمة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = valLen, onValueChange = { valLen = it }, label = { Text("طول القيمة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = divisor, onValueChange = { divisor = it }, label = { Text("المقسوم عليه (مثال 1 للغرام، 100 للقروش)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScaleValueType.entries.forEach { t ->
                            FilterChip(
                                selected = valueType == t,
                                onClick = { valueType = t },
                                label = { Text(t.labelAr) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tLen = totalLen.toIntOrNull() ?: 13
                    val cStart = codeStart.toIntOrNull() ?: 2
                    val cLen = codeLen.toIntOrNull() ?: 5
                    val vStart = valStart.toIntOrNull() ?: 7
                    val vLen = valLen.toIntOrNull() ?: 5
                    val div = (divisor.toIntOrNull() ?: 1).coerceAtLeast(1)
                    if (name.isNotBlank() && prefix.isNotBlank()) {
                        viewModel.saveScaleConfig(
                            ScaleBarcodeConfigEntity(
                                id = newUuid(),
                                name = name.trim(),
                                prefix = prefix.trim(),
                                totalLength = tLen,
                                itemCodeStart = cStart,
                                itemCodeLength = cLen,
                                valueType = valueType,
                                valueStart = vStart,
                                valueLength = vLen,
                                valueDivisor = div,
                                isActive = true
                            )
                        )
                        showAddScaleRuleDialog = false
                    }
                }) { Text("حفظ القاعدة") }
            },
            dismissButton = { TextButton(onClick = { showAddScaleRuleDialog = false }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    viewModel: SettingsBackupViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusMsg by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val lastFile by viewModel.lastExportedBackup.collectAsStateWithLifecycle()
    val pendingValidation by viewModel.pendingValidation.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val tempFile = File(context.cacheDir, "import_candidate.zip")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }
                viewModel.validateBackupForRestore(tempFile)
            }.onFailure {
                Toast.makeText(context, "تعذر قراءة الملف المحدد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("النسخ الاحتياطي والاستعادة", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("تصدير نسخة احتياطية كاملة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "يتم تصدير جميع المنتجات، الفواتير، المشتريات، الديون، الصندوق، العملات، والصور في ملف ZIP موثق ببصمة SHA-256.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val dir = File(context.filesDir, "backups")
                            viewModel.exportBackup(dir)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_backup_button")
                    ) { Text("إنشاء نسخة احتياطية الآن") }

                    lastFile?.let { file ->
                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "حفظ / مشاركة النسخة الاحتياطية"))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة / حفظ ملف النسخة (${file.name})")
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("استعادة من نسخة احتياطية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "يتم التحقق من سلامة الملف وتطابق البصمة الرقمية بالكامل قبل المساس بالبيانات الحالية لمنع أي فقدان أو استعادة جزئية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { importPicker.launch(arrayOf("application/zip", "*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("import_backup_button")
                    ) { Text("اختيار ملف نسخة احتياطية (.zip)") }
                }
            }

            statusMsg?.let { msg ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                        Text(msg, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    pendingValidation?.let { (_, res) ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelRestore() },
            title = { Text("تأكيد استعادة النسخة الاحتياطية", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(res.summaryMessage, color = EmeraldSuccess, fontWeight = FontWeight.Bold)
                    Text("تاريخ النسخة: ${FormatUtils.formatDateTime(res.createdAt)}")
                    Text("المنتجات: ${res.productCount} • الفواتير: ${res.invoiceCount}")
                    Text("الزبائن: ${res.customerCount} • الموردون: ${res.supplierCount}")
                    Text("سيتم استبدال البيانات الحالية بهذه النسخة الموثقة.", color = AlertRed)
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmRestore() }) { Text("تأكيد الاستعادة") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelRestore() }) { Text("إلغاء") }
            }
        )
    }
}
