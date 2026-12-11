package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.FormatUtils
import com.example.core.util.WhatsAppHelper
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.DebtAuditLogEntity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SouqiStatCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WhatsAppGreenDark
import com.example.ui.viewmodel.PartnersViewModel

private enum class DebtLedgerFilter(val labelAr: String) {
    ALL("جميع الزبائن"),
    DEBTORS_ONLY("عليهم ديون"),
    PAYMENTS_LOG("سجل الدفعات الكامل")
}

private enum class LedgerDateRange(val labelAr: String) {
    ALL("الكل"),
    TODAY("اليوم"),
    WEEK("7 أيام"),
    MONTH("30 يوماً")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtLedgerScreen(
    viewModel: PartnersViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val allTransactions by viewModel.allCustomerTransactions.collectAsStateWithLifecycle()
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()
    val customerTxs by viewModel.selectedCustomerTransactions.collectAsStateWithLifecycle()
    val auditLogs by viewModel.selectedCustomerAuditLogs.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val sym = currencies.firstOrNull { it.isBase }?.symbol ?: "ل.س"

    var searchQuery by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(DebtLedgerFilter.DEBTORS_ONLY) }
    var dateRange by remember { mutableStateOf(LedgerDateRange.ALL) }

    var showNewCustomerDialog by remember { mutableStateOf(false) }
    var addDebtForCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var paymentForCustomer by remember { mutableStateOf<Pair<CustomerEntity, Boolean>?>(null) } // customer to isFull
    var editTxTarget by remember { mutableStateOf<CustomerTransactionEntity?>(null) }
    var voidTxTarget by remember { mutableStateOf<CustomerTransactionEntity?>(null) }
    var showAuditLogDialog by remember { mutableStateOf(false) }

    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId }

    BackHandler(enabled = selectedCustomer != null) {
        viewModel.selectCustomer(null)
    }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    val totalDue = customers.sumOf { it.currentDebt }
    val debtorsCount = customers.count { it.currentDebt > 0.005 }
    val totalCollected = allTransactions
        .filter { !it.isVoided && it.type == CustomerTransactionType.PAYMENT_RECEIVED }
        .sumOf { it.amount } +
        allTransactions
            .filter { !it.isVoided && it.type == CustomerTransactionType.INVOICE_DEBT }
            .sumOf { it.paidAmount }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = {
                    Text(
                        text = selectedCustomer?.let { "حساب: ${it.name}" } ?: "دفتر الديون",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedCustomer != null) {
                            viewModel.selectCustomer(null)
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (selectedCustomer != null) {
                        IconButton(onClick = { showAuditLogDialog = true }) {
                            Icon(Icons.Default.History, contentDescription = "سجل التدقيق")
                        }
                    } else {
                        IconButton(onClick = { showNewCustomerDialog = true }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "إضافة زبون")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedCustomer != null) {
                FloatingActionButton(
                    onClick = { addDebtForCustomer = selectedCustomer },
                    modifier = Modifier.testTag("debt_ledger_add_debt_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة دين")
                }
            }
        }
    ) { innerPadding ->
        if (selectedCustomer == null) {
            // Customers & Payments Overview
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SouqiStatCard(
                        title = "إجمالي الديون المستحقة",
                        value = FormatUtils.formatMoney(totalDue, sym),
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        accentColor = if (totalDue > 0) AlertRed else EmeraldSuccess,
                        subtitle = "$debtorsCount زبائن مدينين",
                        modifier = Modifier.weight(1f)
                    )
                    SouqiStatCard(
                        title = "إجمالي المحصّل",
                        value = FormatUtils.formatMoney(totalCollected, sym),
                        icon = Icons.Default.Payments,
                        accentColor = EmeraldSuccess,
                        subtitle = "دفعات مسددة",
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث باسم الزبون أو رقم الهاتف...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_ledger_search_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtLedgerFilter.entries.forEach { tab ->
                        FilterChip(
                            selected = filterTab == tab,
                            onClick = { filterTab = tab },
                            label = { Text(tab.labelAr) }
                        )
                    }
                }

                when (filterTab) {
                    DebtLedgerFilter.PAYMENTS_LOG -> {
                        val paymentTxs = allTransactions.filter {
                            !it.isVoided && (it.type == CustomerTransactionType.PAYMENT_RECEIVED || it.paidAmount > 0.0)
                        }
                        if (paymentTxs.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Default.Payments,
                                title = "لا توجد دفعات مسجلة",
                                subtitle = "ستظهر هنا كل الدفعات الكاملة والجزئية المسددة من الزبائن."
                            )
                        } else {
                            val custMap = customers.associateBy { it.id }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(paymentTxs, key = { it.id }) { tx ->
                                    val cName = custMap[tx.customerId]?.name ?: "زبون"
                                    val paidAmt = if (tx.type == CustomerTransactionType.PAYMENT_RECEIVED) tx.amount else tx.paidAmount
                                    Card(
                                        onClick = { viewModel.selectCustomer(tx.customerId) },
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(cName, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${FormatUtils.formatDateTime(tx.createdAt)} • ${tx.notes.ifBlank { "دفعة حساب" }}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                text = "+${FormatUtils.formatMoney(paidAmt, sym)}",
                                                color = EmeraldSuccess
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val q = searchQuery.trim().lowercase()
                        val filteredCustomers = customers.filter { c ->
                            val matchQuery = q.isEmpty() ||
                                c.name.lowercase().contains(q) ||
                                c.phone.lowercase().contains(q)
                            val matchFilter = filterTab == DebtLedgerFilter.ALL || c.currentDebt > 0.005
                            matchQuery && matchFilter
                        }.sortedByDescending { it.currentDebt }

                        if (filteredCustomers.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                title = "لا توجد حسابات مطابقة",
                                subtitle = "أضف زبوناً جديداً أو بدّل التصفية لعرض جميع الزبائن."
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filteredCustomers, key = { it.id }) { cust ->
                                    Card(
                                        onClick = { viewModel.selectCustomer(cust.id) },
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.testTag("debt_customer_card_${cust.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(cust.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = cust.phone.ifBlank { "بدون رقم هاتف" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                StatusPill(
                                                    text = FormatUtils.formatMoney(cust.currentDebt, sym),
                                                    color = if (cust.currentDebt > 0.005) AlertRed else EmeraldSuccess
                                                )
                                                Text(
                                                    "عرض الدفتر",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Selected Customer Detailed Debt Ledger
            val now = System.currentTimeMillis()
            val minTimestamp = when (dateRange) {
                LedgerDateRange.ALL -> 0L
                LedgerDateRange.TODAY -> FormatUtils.startOfTodayMillis(now)
                LedgerDateRange.WEEK -> FormatUtils.startOfDaysAgoMillis(6, now)
                LedgerDateRange.MONTH -> FormatUtils.startOfDaysAgoMillis(29, now)
            }
            val visibleTxs = customerTxs.filter { it.createdAt >= minTimestamp }
            val activeTxs = customerTxs.filter { !it.isVoided }
            val custDebits = activeTxs
                .filter { it.type == CustomerTransactionType.INVOICE_DEBT || it.type == CustomerTransactionType.OPENING_BALANCE }
                .sumOf { it.amount }
            val custPaid = activeTxs
                .filter { it.type == CustomerTransactionType.PAYMENT_RECEIVED }
                .sumOf { it.amount } +
                activeTxs
                    .filter { it.type == CustomerTransactionType.INVOICE_DEBT }
                    .sumOf { it.paidAmount }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(14.dp, 14.dp, 14.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(selectedCustomer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    if (selectedCustomer.phone.isNotBlank()) {
                                        Text(selectedCustomer.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("المتبقي المستحق", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        FormatUtils.formatMoney(selectedCustomer.currentDebt, sym),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedCustomer.currentDebt > 0.005) AlertRed else EmeraldSuccess
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي الديون: ${FormatUtils.formatMoney(custDebits, sym)}", style = MaterialTheme.typography.labelMedium)
                                Text("إجمالي الدفعات: ${FormatUtils.formatMoney(custPaid, sym)}", style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
                            }

                            HorizontalDivider()

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { paymentForCustomer = selectedCustomer to true },
                                    enabled = selectedCustomer.currentDebt > 0.005,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("debt_full_settle_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تسديد كامل")
                                }
                                OutlinedButton(
                                    onClick = { paymentForCustomer = selectedCustomer to false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("debt_partial_pay_button")
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("دفعة جزئية")
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val msg = WhatsAppHelper.formatDebtStatementWhatsAppMessage(
                                            customer = selectedCustomer,
                                            transactions = customerTxs,
                                            settings = settings,
                                            currencySymbol = sym
                                        )
                                        WhatsAppHelper.openWhatsAppOrShareFallback(
                                            context = context,
                                            rawPhone = selectedCustomer.phone,
                                            defaultCountryCode = settings.defaultCountryCode,
                                            message = msg
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreenDark, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("كشف واتساب")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val msg = WhatsAppHelper.formatDebtReminderWhatsAppMessage(
                                            customer = selectedCustomer,
                                            settings = settings,
                                            currencySymbol = sym
                                        )
                                        WhatsAppHelper.openWhatsAppOrShareFallback(
                                            context = context,
                                            rawPhone = selectedCustomer.phone,
                                            defaultCountryCode = settings.defaultCountryCode,
                                            message = msg
                                        )
                                    },
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تذكير لطيف")
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LedgerDateRange.entries) { r ->
                            FilterChip(
                                selected = dateRange == r,
                                onClick = { dateRange = r },
                                label = { Text(r.labelAr) }
                            )
                        }
                    }
                }

                if (visibleTxs.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "لا توجد حركات في هذه الفترة",
                            subtitle = "اضغط على زر (+) لإضافة دين جديد بالتفصيل أو سجّل دفعة جديدة."
                        )
                    }
                } else {
                    items(visibleTxs, key = { it.id }) { tx ->
                        val typeLabel = when (tx.type) {
                            CustomerTransactionType.INVOICE_DEBT -> "دين / فاتورة"
                            CustomerTransactionType.PAYMENT_RECEIVED -> "دفعة مستلمة"
                            CustomerTransactionType.RETURN_CREDIT -> "خصم مرتجع"
                            CustomerTransactionType.OPENING_BALANCE -> "رصيد افتتاحي"
                        }
                        val typeColor = when (tx.type) {
                            CustomerTransactionType.PAYMENT_RECEIVED, CustomerTransactionType.RETURN_CREDIT -> EmeraldSuccess
                            else -> AlertRed
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (tx.isVoided) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(text = typeLabel, color = if (tx.isVoided) MaterialTheme.colorScheme.onSurfaceVariant else typeColor)
                                        if (tx.isEdited && !tx.isVoided) {
                                            StatusPill(text = "معدّل", color = WarningAmber)
                                        }
                                        if (tx.isVoided) {
                                            StatusPill(text = "ملغى", color = AlertRed)
                                        }
                                    }
                                    Text(
                                        text = FormatUtils.formatMoney(tx.amount, sym),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (tx.isVoided) TextDecoration.LineThrough else null,
                                        color = if (tx.isVoided) MaterialTheme.colorScheme.onSurfaceVariant else typeColor
                                    )
                                }

                                if (tx.itemsSummary.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = tx.itemsSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                                        )
                                    }
                                }

                                if (tx.paidAmount > 0.005 && tx.type == CustomerTransactionType.INVOICE_DEBT) {
                                    Text(
                                        "مدفوع مقدماً: ${FormatUtils.formatMoney(tx.paidAmount, sym)} • الصافي للدين: ${FormatUtils.formatMoney(tx.remainingAmount, sym)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (tx.notes.isNotBlank()) {
                                    Text(tx.notes, style = MaterialTheme.typography.bodySmall)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${FormatUtils.formatDateTime(tx.createdAt)} • الرصيد بعد: ${FormatUtils.formatMoney(tx.balanceAfter, sym)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!tx.isVoided) {
                                        Row {
                                            IconButton(
                                                onClick = { editTxTarget = tx },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "تعديل الحركة", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { voidTxTarget = tx },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Default.Block, contentDescription = "إلغاء الحركة", tint = AlertRed, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCustomerDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCustomerDialog = false },
            title = { Text("إضافة زبون لدفتر الديون", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.saveCustomer(null, name, phone, address, notes)
                        showNewCustomerDialog = false
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showNewCustomerDialog = false }) { Text("إلغاء") } }
        )
    }

    addDebtForCustomer?.let { cust ->
        AddManualDebtDialog(
            customerName = cust.name,
            currencySymbol = sym,
            onDismiss = { addDebtForCustomer = null },
            onConfirm = { total, paidNow, itemsSummary, notes, toDrawer ->
                viewModel.addManualCustomerDebt(cust.id, total, paidNow, itemsSummary, notes, toDrawer)
                addDebtForCustomer = null
            }
        )
    }

    paymentForCustomer?.let { (cust, isFull) ->
        var amountText by remember(cust.id, isFull) {
            mutableStateOf(if (isFull) FormatUtils.formatRawNumber(cust.currentDebt) else "")
        }
        var notes by remember { mutableStateOf(if (isFull) "تسديد كامل الرصيد" else "دفعة جزئية") }
        AlertDialog(
            onDismissRequest = { paymentForCustomer = null },
            title = { Text(if (isFull) "تسديد كامل: ${cust.name}" else "دفعة جزئية: ${cust.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الرصيد المستحق: ${FormatUtils.formatMoney(cust.currentDebt, sym)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("المبلغ المدفوع ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("debt_payment_amount_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull() ?: return@Button
                    if (amt > 0.0) {
                        viewModel.recordCustomerPayment(cust.id, amt, notes)
                        paymentForCustomer = null
                    }
                }, modifier = Modifier.testTag("confirm_debt_payment_button")) { Text("تسجيل الدفعة") }
            },
            dismissButton = { TextButton(onClick = { paymentForCustomer = null }) { Text("إلغاء") } }
        )
    }

    editTxTarget?.let { tx ->
        var amtText by remember(tx.id) { mutableStateOf(FormatUtils.formatRawNumber(tx.amount)) }
        var paidText by remember(tx.id) { mutableStateOf(FormatUtils.formatRawNumber(tx.paidAmount)) }
        var itemsText by remember(tx.id) { mutableStateOf(tx.itemsSummary) }
        var notesText by remember(tx.id) { mutableStateOf(tx.notes) }
        var reasonText by remember(tx.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { editTxTarget = null },
            title = { Text("تعديل الحركة المالية", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amtText,
                        onValueChange = { amtText = it },
                        label = { Text("المبلغ الإجمالي ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    if (tx.type == CustomerTransactionType.INVOICE_DEBT) {
                        OutlinedTextField(
                            value = paidText,
                            onValueChange = { paidText = it },
                            label = { Text("المدفوع ($sym)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = itemsText,
                        onValueChange = { itemsText = it },
                        label = { Text("تفاصيل الأصناف") },
                        singleLine = false
                    )
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("ملاحظات") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("سبب التعديل (إلزامي للتدقيق) *") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reasonText.isNotBlank() && (amtText.toDoubleOrNull() ?: 0.0) > 0.0,
                    onClick = {
                        val a = amtText.toDoubleOrNull() ?: return@Button
                        val p = paidText.toDoubleOrNull() ?: 0.0
                        viewModel.editCustomerTransaction(tx.id, a, p, itemsText, notesText, reasonText)
                        editTxTarget = null
                    }
                ) { Text("حفظ التعديل") }
            },
            dismissButton = { TextButton(onClick = { editTxTarget = null }) { Text("إلغاء") } }
        )
    }

    voidTxTarget?.let { tx ->
        var reasonText by remember(tx.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { voidTxTarget = null },
            title = { Text("إلغاء الحركة وإعادة الاحتساب", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("سيتم تعليم هذه الحركة كملغاة وإعادة احتساب رصيد الزبون مع حفظ سجل التدقيق.")
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("سبب الإلغاء *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reasonText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = Color.White),
                    onClick = {
                        viewModel.voidCustomerTransaction(tx.id, reasonText)
                        voidTxTarget = null
                    }
                ) { Text("تأكيد الإلغاء") }
            },
            dismissButton = { TextButton(onClick = { voidTxTarget = null }) { Text("تراجع") } }
        )
    }

    if (showAuditLogDialog) {
        DebtAuditLogDialog(
            logs = auditLogs,
            currencySymbol = sym,
            onDismiss = { showAuditLogDialog = false }
        )
    }
}

@Composable
private fun AddManualDebtDialog(
    customerName: String,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (totalAmount: Double, paidNow: Double, itemsSummary: String, notes: String, addPaidToDrawer: Boolean) -> Unit
) {
    val lines = remember { mutableStateListOf<Pair<String, Double>>() }
    var itemName by remember { mutableStateOf("") }
    var itemPrice by remember { mutableStateOf("") }
    var manualTotal by remember { mutableStateOf("") }
    var paidNowText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var addPaidToDrawer by remember { mutableStateOf(true) }

    val linesTotal = lines.sumOf { it.second }
    val effectiveTotal = if (lines.isNotEmpty()) linesTotal else (manualTotal.toDoubleOrNull() ?: 0.0)
    val previewSummary = remember(lines.size, effectiveTotal) {
        if (lines.isNotEmpty()) {
            lines.joinToString(" • ") { "${it.first} ${FormatUtils.formatRawNumber(it.second)}" } +
                " = ${FormatUtils.formatRawNumber(effectiveTotal)}"
        } else {
            ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة دين: $customerName", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("بنود الدين (مثال: حليب 400 • شاي 600)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = itemName,
                            onValueChange = { itemName = it },
                            label = { Text("الصنف") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = itemPrice,
                            onValueChange = { itemPrice = it },
                            label = { Text("السعر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val p = itemPrice.toDoubleOrNull() ?: 0.0
                            if (itemName.isNotBlank() && p > 0.0) {
                                lines.add(itemName.trim() to p)
                                itemName = ""
                                itemPrice = ""
                            }
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "إضافة بند")
                        }
                    }
                }
                items(lines) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("• ${pair.first}: ${FormatUtils.formatMoney(pair.second, currencySymbol)}")
                        IconButton(onClick = { lines.remove(pair) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = AlertRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                item {
                    if (lines.isEmpty()) {
                        OutlinedTextField(
                            value = manualTotal,
                            onValueChange = { manualTotal = it },
                            label = { Text("المبلغ الإجمالي للدين ($currencySymbol) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            "الإجمالي المحسوب: ${FormatUtils.formatMoney(effectiveTotal, currencySymbol)}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = paidNowText,
                        onValueChange = { paidNowText = it },
                        label = { Text("مدفوع نقداً الآن ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = addPaidToDrawer, onCheckedChange = { addPaidToDrawer = it })
                        Text("ترحيل المبلغ المدفوع للصندوق")
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = effectiveTotal > 0.0,
                onClick = {
                    val paid = paidNowText.toDoubleOrNull() ?: 0.0
                    onConfirm(effectiveTotal, paid, previewSummary, notes, addPaidToDrawer)
                },
                modifier = Modifier.testTag("confirm_manual_debt_button")
            ) { Text("حفظ الدين") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun DebtAuditLogDialog(
    logs: List<DebtAuditLogEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سجل التدقيق للتعديلات والإلغاء", fontWeight = FontWeight.Bold) },
        text = {
            if (logs.isEmpty()) {
                Text("لم يتم تعديل أو إلغاء أي حركة لهذا الزبون.")
            } else {
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(logs, key = { it.id }) { log ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(log.actionType.labelAr, fontWeight = FontWeight.Bold)
                                Text(
                                    "من ${FormatUtils.formatMoney(log.oldAmount, currencySymbol)} إلى ${FormatUtils.formatMoney(log.newAmount, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (log.reason.isNotBlank()) {
                                    Text("السبب: ${log.reason}", style = MaterialTheme.typography.labelSmall, color = AlertRed)
                                }
                                Text(FormatUtils.formatDateTime(log.createdAt), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}
