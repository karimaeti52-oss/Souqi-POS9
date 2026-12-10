package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.datastore.PrinterConnectionType
import com.example.core.datastore.StoreSettings
import com.example.core.printing.InvoicePrintAdapter
import com.example.core.printing.PdfInvoiceGenerator
import com.example.core.util.FormatUtils
import com.example.data.local.entities.InvoiceStatus
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.CashReportViewModel
import com.example.ui.viewmodel.ReportRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: CashReportViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report by viewModel.businessReport.collectAsStateWithLifecycle()
    val range by viewModel.selectedRange.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val sym = currencies.firstOrNull { it.isBase }?.symbol ?: "ل.س"

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("التقارير والأرباح", fontWeight = FontWeight.Bold) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReportRange.entries) { r ->
                        FilterChip(
                            selected = range == r,
                            onClick = { viewModel.selectReportRange(r) },
                            label = { Text(r.labelAr) }
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ملخص المبيعات حسب الفترة", fontWeight = FontWeight.Bold)
                        ReportRow("مبيعات اليوم", FormatUtils.formatMoney(report.todaySales, sym))
                        ReportRow("مبيعات الأسبوع", FormatUtils.formatMoney(report.weekSales, sym))
                        ReportRow("مبيعات الشهر", FormatUtils.formatMoney(report.monthSales, sym))
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("قائمة الدخل والأرباح (${range.labelAr})", fontWeight = FontWeight.Bold)
                        ReportRow("تكلفة البضاعة المباعة (COGS)", FormatUtils.formatMoney(report.costOfGoodsSold, sym))
                        ReportRow("إجمالي الربح (Gross Profit)", FormatUtils.formatMoney(report.grossProfit, sym), EmeraldSuccess)
                        ReportRow("المصاريف", FormatUtils.formatMoney(report.totalExpenses, sym), AlertRed)
                        ReportRow("إيرادات أخرى", FormatUtils.formatMoney(report.otherIncome, sym))
                        HorizontalDivider()
                        ReportRow(
                            "صافي الربح (Net Profit)",
                            FormatUtils.formatMoney(report.netProfit, sym),
                            if (report.netProfit >= 0) EmeraldSuccess else AlertRed
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("المشتريات والذمم والصندوق", fontWeight = FontWeight.Bold)
                        ReportRow("إجمالي المشتريات", FormatUtils.formatMoney(report.totalPurchases, sym))
                        ReportRow("ديون الزبائن", FormatUtils.formatMoney(report.totalCustomerDebt, sym))
                        ReportRow("ديون الموردين", FormatUtils.formatMoney(report.totalSupplierDebt, sym), AlertRed)
                        ReportRow("الرصيد المتوقع بالصندوق", FormatUtils.formatMoney(report.currentDrawerCash, sym), MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Text("أكثر المنتجات مبيعاً", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (report.topSellingProducts.isEmpty()) {
                item { Text("لا توجد مبيعات في هذه الفترة", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(report.topSellingProducts, key = { it.productId }) { stat ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stat.productName, fontWeight = FontWeight.Bold)
                                Text("الكمية المباعة: ${FormatUtils.formatQty(stat.totalQuantitySold)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(FormatUtils.formatMoney(stat.totalRevenue, sym), fontWeight = FontWeight.Bold)
                                Text("ربح: ${FormatUtils.formatMoney(stat.totalProfit, sym)}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                            }
                        }
                    }
                }
            }

            item {
                Text("المنتجات الراكدة (لم تُبع خلال 30 يوم)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (report.stagnantProducts.isEmpty()) {
                item { Text("لا توجد منتجات راكدة حالياً", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(report.stagnantProducts, key = { it.id }) { prod ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(prod.name, fontWeight = FontWeight.SemiBold)
                            Text("المخزون: ${FormatUtils.formatQty(prod.currentStock)}", color = WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicesHistoryScreen(
    viewModel: CashReportViewModel,
    settings: StoreSettings,
    systemPrintAdapter: InvoicePrintAdapter,
    bluetoothPrintAdapter: InvoicePrintAdapter,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val invoices by viewModel.saleInvoices.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedDetail by remember { mutableStateOf<Pair<SaleInvoiceEntity, List<SaleInvoiceItemEntity>>?>(null) }
    var returnTarget by remember { mutableStateOf<Pair<SaleInvoiceEntity, List<SaleInvoiceItemEntity>>?>(null) }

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
                title = { Text("سجل الفواتير والمرتجعات", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (invoices.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = "لا توجد فواتير مبيعات",
                subtitle = "ستظهر هنا كل الفواتير المكتملة فور إتمامها من الكاشير.",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(invoices, key = { it.id }) { inv ->
                    val statusColor = when (inv.status) {
                        InvoiceStatus.COMPLETED -> EmeraldSuccess
                        InvoiceStatus.PARTIAL_RETURN -> WarningAmber
                        InvoiceStatus.RETURNED -> AlertRed
                    }
                    val statusLabel = when (inv.status) {
                        InvoiceStatus.COMPLETED -> "مكتملة"
                        InvoiceStatus.PARTIAL_RETURN -> "مرتجع جزئي"
                        InvoiceStatus.RETURNED -> "مرتجعة بالكامل"
                    }
                    Card(
                        onClick = {
                            scope.launch {
                                selectedDetail = viewModel.getSaleWithItems(inv.id)
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("فاتورة #${inv.invoiceNumber}", fontWeight = FontWeight.Bold)
                                    StatusPill(text = statusLabel, color = statusColor)
                                }
                                Text("${inv.customerNameSnapshot ?: "زبون نقدي"} • ${FormatUtils.formatDateTime(inv.createdAt)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(FormatUtils.formatMoney(inv.totalAmount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                if (inv.remainingDebt > 0) {
                                    Text("متبقي: ${FormatUtils.formatMoney(inv.remainingDebt)}", style = MaterialTheme.typography.labelSmall, color = AlertRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedDetail?.let { (inv, items) ->
        val rate = if (inv.exchangeRateAtSale > 0) inv.exchangeRateAtSale else 1.0
        AlertDialog(
            onDismissRequest = { selectedDetail = null },
            title = { Text("تفاصيل فاتورة #${inv.invoiceNumber}", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text("التاريخ: ${FormatUtils.formatDateTime(inv.createdAt)}")
                        Text("العملة: ${inv.currencyCode} (سعر الصرف: ${FormatUtils.formatMoney(rate)})")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    }
                    items(items, key = { it.id }) { item ->
                        Text("${item.productNameSnapshot}: ${FormatUtils.formatQty(item.quantitySold)} ${item.unitNameSnapshot} = ${FormatUtils.formatMoney(item.lineTotal / rate, inv.currencyCode)}")
                        if (item.returnedQuantity > 0) {
                            Text("   مرتجع: ${FormatUtils.formatQty(item.returnedQuantity)}", color = AlertRed, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    item {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Text("الإجمالي: ${FormatUtils.formatMoney(inv.totalAmount / rate, inv.currencyCode)}", fontWeight = FontWeight.Bold)
                        Text("المدفوع: ${FormatUtils.formatMoney(inv.paidAmount / rate, inv.currencyCode)}")
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (inv.status != InvoiceStatus.RETURNED) {
                        OutlinedButton(onClick = {
                            val pair = inv to items
                            selectedDetail = null
                            returnTarget = pair
                        }) {
                            Icon(Icons.Default.Undo, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مرتجع")
                        }
                    }
                    Button(onClick = {
                        scope.launch {
                            val adapter = if (settings.printerConnectionType == PrinterConnectionType.BLUETOOTH) {
                                bluetoothPrintAdapter
                            } else systemPrintAdapter
                            adapter.printInvoice(context, inv, items, settings)
                        }
                    }) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("طباعة")
                    }
                }
            },
            dismissButton = {
                Row {
                    IconButton(onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfInvoiceGenerator.generatePdf(context, inv, items, settings)
                            }
                            PdfInvoiceGenerator.sharePdf(context, file)
                        }
                    }) { Icon(Icons.Default.Share, contentDescription = "مشاركة PDF") }
                    TextButton(onClick = { selectedDetail = null }) { Text("إغلاق") }
                }
            }
        )
    }

    returnTarget?.let { (inv, items) ->
        val qtyMap = remember { mutableStateMapOf<String, String>() }
        var refundCash by remember { mutableStateOf(true) }
        var reason by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { returnTarget = null },
            title = { Text("مرتجع فاتورة #${inv.invoiceNumber}", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.id }) { item ->
                        val maxRet = (item.quantitySold - item.returnedQuantity).coerceAtLeast(0.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.productNameSnapshot, fontWeight = FontWeight.SemiBold)
                                Text("متاح للإرجاع: ${FormatUtils.formatQty(maxRet)} ${item.unitNameSnapshot}", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedTextField(
                                value = qtyMap[item.id] ?: "",
                                onValueChange = { qtyMap[item.id] = it },
                                label = { Text("الكمية") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(0.35f)
                            )
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = refundCash, onCheckedChange = { refundCash = it })
                            Text("رد المبلغ نقداً من الصندوق (إن وجد مدفوع)")
                        }
                        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("سبب المرتجع") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = qtyMap.mapValues { it.value.toDoubleOrNull() ?: 0.0 }.filterValues { it > 0.0 }
                    if (parsed.isNotEmpty()) {
                        viewModel.processSaleReturn(inv.id, parsed, refundCash, reason)
                        returnTarget = null
                    }
                }) { Text("تأكيد المرتجع") }
            },
            dismissButton = { TextButton(onClick = { returnTarget = null }) { Text("إلغاء") } }
        )
    }
}
