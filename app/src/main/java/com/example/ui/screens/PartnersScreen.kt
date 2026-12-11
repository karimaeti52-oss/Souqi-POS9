package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.FormatUtils
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.ProductEntity
import com.example.data.local.entities.PurchaseInvoiceEntity
import com.example.data.local.entities.PurchaseInvoiceItemEntity
import com.example.data.local.entities.PurchasePriceHistoryEntity
import com.example.data.local.entities.SupplierEntity
import com.example.data.local.entities.SupplierTransactionType
import com.example.data.local.entities.UnitEntity
import com.example.domain.model.PurchaseItemDraft
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.PartnersViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnersScreen(
    viewModel: PartnersViewModel,
    onOpenDebtLedger: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val priceHistory by viewModel.purchasePriceHistory.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()
    val customerTxs by viewModel.selectedCustomerTransactions.collectAsStateWithLifecycle()
    val customerInvoices by viewModel.selectedCustomerInvoices.collectAsStateWithLifecycle()
    val selectedSupplierId by viewModel.selectedSupplierId.collectAsStateWithLifecycle()
    val supplierTxs by viewModel.selectedSupplierTransactions.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tabIndex by remember { mutableIntStateOf(0) }

    var showCustomerDialog by remember { mutableStateOf(false) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var showPriceComparisonDialog by remember { mutableStateOf(false) }
    var payCustomerTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var paySupplierTarget by remember { mutableStateOf<SupplierEntity?>(null) }
    var purchaseReturnTarget by remember {
        mutableStateOf<Pair<PurchaseInvoiceEntity, List<PurchaseInvoiceItemEntity>>?>(null)
    }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (tabIndex) {
                        0 -> showCustomerDialog = true
                        1 -> showSupplierDialog = true
                        2 -> showPurchaseDialog = true
                    }
                },
                modifier = Modifier.testTag("partners_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryTabRow(
                selectedTabIndex = tabIndex,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("الزبائن والديون") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("الموردون") })
                Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("المشتريات") })
            }

            when (tabIndex) {
                0 -> CustomersTab(
                    customers = customers,
                    onOpenDebtLedger = onOpenDebtLedger,
                    onSelectCustomer = { viewModel.selectCustomer(it.id) },
                    onRecordPayment = { payCustomerTarget = it }
                )
                1 -> SuppliersTab(
                    suppliers = suppliers,
                    onOpenPriceComparison = { showPriceComparisonDialog = true },
                    onSelectSupplier = { viewModel.selectSupplier(it.id) },
                    onRecordPayment = { paySupplierTarget = it }
                )
                2 -> PurchasesTab(
                    purchases = purchases,
                    onOpenReturn = { p ->
                        scope.launch {
                            purchaseReturnTarget = viewModel.loadPurchaseItems(p.id)
                        }
                    }
                )
            }
        }
    }

    if (showCustomerDialog) {
        PartnerCreateDialog(
            title = "إضافة زبون جديد",
            onDismiss = { showCustomerDialog = false },
            onSave = { name, phone, address, notes ->
                viewModel.saveCustomer(null, name, phone, address, notes)
                showCustomerDialog = false
            }
        )
    }

    if (showSupplierDialog) {
        PartnerCreateDialog(
            title = "إضافة مورد جديد",
            onDismiss = { showSupplierDialog = false },
            onSave = { name, phone, address, notes ->
                viewModel.saveSupplier(null, name, phone, address, notes)
                showSupplierDialog = false
            }
        )
    }

    payCustomerTarget?.let { cust ->
        PaymentEntryDialog(
            title = "استلام دفعة من: ${cust.name}",
            currentDebt = cust.currentDebt,
            showDrawerToggle = false,
            onDismiss = { payCustomerTarget = null },
            onConfirm = { amount, _, notes ->
                viewModel.recordCustomerPayment(cust.id, amount, notes)
                payCustomerTarget = null
            }
        )
    }

    paySupplierTarget?.let { sup ->
        PaymentEntryDialog(
            title = "سداد دفعة للمورد: ${sup.name}",
            currentDebt = sup.currentBalance,
            showDrawerToggle = true,
            onDismiss = { paySupplierTarget = null },
            onConfirm = { amount, fromDrawer, notes ->
                viewModel.recordSupplierPayment(sup.id, amount, fromDrawer, notes)
                paySupplierTarget = null
            }
        )
    }

    selectedCustomerId?.let { cid ->
        val customer = customers.firstOrNull { it.id == cid }
        if (customer != null) {
            AlertDialog(
                onDismissRequest = { viewModel.selectCustomer(null) },
                title = { Text("ملخص حساب: ${customer.name}", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            Text("إجمالي المشتريات: ${FormatUtils.formatMoney(customer.totalPurchases)}")
                            Text(
                                "الدين الحالي: ${FormatUtils.formatMoney(customer.currentDebt)}",
                                color = if (customer.currentDebt > 0) AlertRed else EmeraldSuccess,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    onOpenDebtLedger()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إدارة الحساب في دفتر الديون الكامل")
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text("حركات الحساب (${customerTxs.size})", fontWeight = FontWeight.Bold)
                        }
                        items(customerTxs.filter { !it.isVoided }, key = { it.id }) { tx ->
                            val typeAr = when (tx.type) {
                                CustomerTransactionType.INVOICE_DEBT -> "دين فاتورة"
                                CustomerTransactionType.PAYMENT_RECEIVED -> "دفعة مستلمة"
                                CustomerTransactionType.RETURN_CREDIT -> "خصم مرتجع"
                                CustomerTransactionType.OPENING_BALANCE -> "رصيد افتتاحي"
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(typeAr, fontWeight = FontWeight.SemiBold)
                                        Text(FormatUtils.formatMoney(tx.amount), fontWeight = FontWeight.Bold)
                                    }
                                    if (tx.itemsSummary.isNotBlank()) {
                                        Text(tx.itemsSummary, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("${FormatUtils.formatDateTime(tx.createdAt)} • الرصيد بعد: ${FormatUtils.formatMoney(tx.balanceAfter)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        item {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text("الفواتير (${customerInvoices.size})", fontWeight = FontWeight.Bold)
                        }
                        items(customerInvoices, key = { it.id }) { inv ->
                            Text("فاتورة #${inv.invoiceNumber} — ${FormatUtils.formatMoney(inv.totalAmount)} (${FormatUtils.formatDate(inv.createdAt)})")
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.selectCustomer(null)
                        payCustomerTarget = customer
                    }) { Text("تسجيل دفعة") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.selectCustomer(null) }) { Text("إغلاق") }
                }
            )
        }
    }

    selectedSupplierId?.let { sid ->
        val supplier = suppliers.firstOrNull { it.id == sid }
        if (supplier != null) {
            AlertDialog(
                onDismissRequest = { viewModel.selectSupplier(null) },
                title = { Text("كشف حساب المورد: ${supplier.name}", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            Text(
                                "الرصيد المستحق للمورد: ${FormatUtils.formatMoney(supplier.currentBalance)}",
                                color = if (supplier.currentBalance > 0) AlertRed else EmeraldSuccess,
                                fontWeight = FontWeight.Bold
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                        items(supplierTxs, key = { it.id }) { tx ->
                            val typeAr = when (tx.type) {
                                SupplierTransactionType.PURCHASE_DEBT -> "فاتورة شراء"
                                SupplierTransactionType.PAYMENT_MADE -> "دفعة مسددة"
                                SupplierTransactionType.PURCHASE_RETURN -> "مرتجع شراء"
                                SupplierTransactionType.OPENING_BALANCE -> "رصيد افتتاحي"
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(typeAr, fontWeight = FontWeight.SemiBold)
                                        Text(FormatUtils.formatMoney(tx.amount), fontWeight = FontWeight.Bold)
                                    }
                                    Text("${FormatUtils.formatDateTime(tx.createdAt)} • الرصيد: ${FormatUtils.formatMoney(tx.balanceAfter)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        viewModel.selectSupplier(null)
                        paySupplierTarget = supplier
                    }) { Text("سداد دفعة") }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.selectSupplier(null) }) { Text("إغلاق") }
                }
            )
        }
    }

    if (showPriceComparisonDialog) {
        SupplierPriceComparisonDialog(
            products = products,
            priceHistory = priceHistory,
            onDismiss = { showPriceComparisonDialog = false }
        )
    }

    if (showPurchaseDialog) {
        val baseCurrency = currencies.firstOrNull { it.isBase }
        CreatePurchaseDialog(
            suppliers = suppliers,
            products = products,
            units = units,
            currencyCode = baseCurrency?.code ?: "SYP",
            onDismiss = { showPurchaseDialog = false },
            onComplete = { supId, items, disc, paid, fromDrawer, notes ->
                viewModel.completePurchase(
                    supplierId = supId,
                    items = items,
                    discount = disc,
                    paidAmount = paid,
                    payFromDrawer = fromDrawer,
                    currencyCode = baseCurrency?.code ?: "SYP",
                    exchangeRate = baseCurrency?.exchangeRateToBase ?: 1.0,
                    notes = notes
                )
                showPurchaseDialog = false
            }
        )
    }

    purchaseReturnTarget?.let { (purchase, items) ->
        PurchaseReturnDialog(
            purchase = purchase,
            items = items,
            onDismiss = { purchaseReturnTarget = null },
            onConfirm = { qtyMap, notes ->
                viewModel.returnPurchaseItems(purchase.id, qtyMap, notes)
                purchaseReturnTarget = null
            }
        )
    }
}

@Composable
private fun CustomersTab(
    customers: List<CustomerEntity>,
    onOpenDebtLedger: () -> Unit,
    onSelectCustomer: (CustomerEntity) -> Unit,
    onRecordPayment: (CustomerEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        item {
            Card(
                onClick = onOpenDebtLedger,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.testTag("partners_open_debt_ledger_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("فتح دفتر الديون الكامل", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("إضافة دين بالتفصيل، تعديل وإلغاء مع سجل تدقيق، كشف وتذكير واتساب", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        if (customers.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.People,
                    title = "لا يوجد زبائن مسجلون",
                    subtitle = "أضف زبائنك لتتبع الديون والدفعات وكشف الحساب."
                )
            }
        } else {
            items(customers, key = { it.id }) { cust ->
                Card(
                    onClick = { onSelectCustomer(cust) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(cust.name, fontWeight = FontWeight.Bold)
                            Text("${cust.phone} • المشتريات: ${FormatUtils.formatMoney(cust.totalPurchases)}", style = MaterialTheme.typography.bodySmall)
                            StatusPill(
                                text = "الدين: ${FormatUtils.formatMoney(cust.currentDebt)}",
                                color = if (cust.currentDebt > 0) AlertRed else EmeraldSuccess
                            )
                        }
                        IconButton(onClick = { onRecordPayment(cust) }) {
                            Icon(Icons.Default.Payments, contentDescription = "تسجيل دفعة", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuppliersTab(
    suppliers: List<SupplierEntity>,
    onOpenPriceComparison: () -> Unit,
    onSelectSupplier: (SupplierEntity) -> Unit,
    onRecordPayment: (SupplierEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onOpenPriceComparison,
                modifier = Modifier.fillMaxWidth().testTag("suppliers_price_comparison_button")
            ) {
                Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("مقارنة أسعار الموردين وتغيّر التكلفة")
            }
        }

        if (suppliers.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.LocalShipping,
                    title = "لا يوجد موردون مسجلون",
                    subtitle = "أضف الموردين لإدارة فواتير الشراء والذمم المستحقة."
                )
            }
        } else {
            items(suppliers, key = { it.id }) { sup ->
                Card(
                    onClick = { onSelectSupplier(sup) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(sup.name, fontWeight = FontWeight.Bold)
                            Text("${sup.phone} • ${sup.address}", style = MaterialTheme.typography.bodySmall)
                            StatusPill(
                                text = "المستحق: ${FormatUtils.formatMoney(sup.currentBalance)}",
                                color = if (sup.currentBalance > 0) AlertRed else EmeraldSuccess
                            )
                        }
                        IconButton(onClick = { onRecordPayment(sup) }) {
                            Icon(Icons.Default.Payments, contentDescription = "سداد للمورد", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplierPriceComparisonDialog(
    products: List<ProductEntity>,
    priceHistory: List<PurchasePriceHistoryEntity>,
    onDismiss: () -> Unit
) {
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var menuExpanded by remember { mutableStateOf(false) }

    val prodHistory = remember(selectedProduct, priceHistory) {
        val pid = selectedProduct?.id
        if (pid == null) emptyList() else priceHistory.filter { it.productId == pid }
    }
    val supplierStats = remember(prodHistory) {
        prodHistory
            .filter { !it.supplierNameSnapshot.isNullOrBlank() }
            .groupBy { it.supplierNameSnapshot!! }
            .map { (supName, list) ->
                val latest = list.maxByOrNull { it.createdAt }!!
                val minPrice = list.minOf { it.newPurchasePrice }
                Triple(supName, latest.newPurchasePrice, minPrice)
            }
            .sortedBy { it.second }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مقارنة أسعار الشراء والموردين", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box {
                    OutlinedButton(onClick = { menuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("المنتج: ${selectedProduct?.name ?: "لا توجد منتجات"}")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                selectedProduct = p
                                menuExpanded = false
                            })
                        }
                    }
                }

                if (supplierStats.isEmpty() && prodHistory.isEmpty()) {
                    Text("لا يوجد سجل تغيّر أسعار شراء لهذا المنتج بعد.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (supplierStats.isNotEmpty()) {
                            item {
                                Text("أحدث الأسعار حسب المورد (الأرخص أولاً):", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                            }
                            items(supplierStats) { (supName, latestPrice, minPrice) ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                    Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(supName, fontWeight = FontWeight.Bold)
                                        Text("الأحدث: ${FormatUtils.formatMoney(latestPrice)} (أقل: ${FormatUtils.formatMoney(minPrice)})")
                                    }
                                }
                            }
                        }
                        item {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text("سجل التغيرات:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                        items(prodHistory, key = { it.id }) { h ->
                            Text(
                                "• ${FormatUtils.formatDate(h.createdAt)} | ${h.supplierNameSnapshot ?: "تعديل مباشر"}: ${FormatUtils.formatMoney(h.oldPurchasePrice)} -> ${FormatUtils.formatMoney(h.newPurchasePrice)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun PurchasesTab(
    purchases: List<PurchaseInvoiceEntity>,
    onOpenReturn: (PurchaseInvoiceEntity) -> Unit
) {
    if (purchases.isEmpty()) {
        EmptyStatePanel(
            icon = Icons.Default.Receipt,
            title = "لا توجد فواتير شراء",
            subtitle = "اضغط على زر (+) لإنشاء فاتورة شراء وتغذية المخزون والدفعات."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(purchases, key = { it.id }) { p ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("فاتورة شراء #${p.invoiceNumber}", fontWeight = FontWeight.Bold)
                            Text("${p.supplierNameSnapshot ?: "مورد عام"} • ${FormatUtils.formatDateTime(p.createdAt)}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "الإجمالي: ${FormatUtils.formatMoney(p.totalAmount)} • المتبقي: ${FormatUtils.formatMoney(p.remainingBalance)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        IconButton(onClick = { onOpenReturn(p) }) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "مرتجع شراء", tint = AlertRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerCreateDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name, phone, address, notes) }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun PaymentEntryDialog(
    title: String,
    currentDebt: Double,
    showDrawerToggle: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, payFromDrawer: Boolean, notes: String) -> Unit
) {
    var amountText by remember { mutableStateOf(FormatUtils.formatQty(currentDebt)) }
    var notes by remember { mutableStateOf("") }
    var payFromDrawer by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الرصيد الحالي: ${FormatUtils.formatMoney(currentDebt)}")
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (showDrawerToggle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = payFromDrawer, onCheckedChange = { payFromDrawer = it })
                        Text("خصم المبلغ من رصيد الصندوق")
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull() ?: return@Button
                if (amt > 0.0) onConfirm(amt, payFromDrawer, notes)
            }) { Text("تسجيل الدفعة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun CreatePurchaseDialog(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    units: List<UnitEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onComplete: (supplierId: String?, items: List<PurchaseItemDraft>, discount: Double, paid: Double, fromDrawer: Boolean, notes: String) -> Unit
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    var supMenu by remember { mutableStateOf(false) }

    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var prodMenu by remember { mutableStateOf(false) }
    var qtyInput by remember { mutableStateOf("1") }
    var costInput by remember { mutableStateOf(selectedProduct?.purchasePrice?.let { FormatUtils.formatQty(it) } ?: "") }
    var expInput by remember { mutableStateOf("") }

    val items = remember { mutableStateListOf<PurchaseItemDraft>() }
    var discountInput by remember { mutableStateOf("0") }
    var paidInput by remember { mutableStateOf("0") }
    var fromDrawer by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    val subtotal = items.sumOf { it.lineTotal }
    val total = (subtotal - (discountInput.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("فاتورة شراء جديدة ($currencyCode)", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.height(420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Box {
                        OutlinedButton(onClick = { supMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("المورد: ${selectedSupplier?.name ?: "بدون مورد"}")
                        }
                        DropdownMenu(expanded = supMenu, onDismissRequest = { supMenu = false }) {
                            suppliers.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSupplier = s; supMenu = false })
                            }
                        }
                    }
                }
                item {
                    Box {
                        OutlinedButton(onClick = { prodMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("المنتج: ${selectedProduct?.name ?: "اختر منتجاً"}")
                        }
                        DropdownMenu(expanded = prodMenu, onDismissRequest = { prodMenu = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                    selectedProduct = p
                                    costInput = FormatUtils.formatQty(p.purchasePrice)
                                    prodMenu = false
                                })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = qtyInput, onValueChange = { qtyInput = it }, label = { Text("الكمية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costInput, onValueChange = { costInput = it }, label = { Text("سعر التكلفة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = expInput, onValueChange = { expInput = it }, label = { Text("تاريخ انتهاء الصلاحية YYYY-MM-DD (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = {
                        val p = selectedProduct ?: return@OutlinedButton
                        val q = qtyInput.toDoubleOrNull() ?: return@OutlinedButton
                        val c = costInput.toDoubleOrNull() ?: p.purchasePrice
                        val uName = units.firstOrNull { it.id == p.baseUnitId }?.name ?: "قطعة"
                        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        val exp = expInput.trim().takeIf { it.isNotEmpty() }?.let { runCatching { sdf.parse(it)?.time }.getOrNull() }
                        items.add(
                            PurchaseItemDraft(
                                productId = p.id,
                                productName = p.name,
                                unitId = p.baseUnitId,
                                unitName = uName,
                                conversionFactor = 1.0,
                                quantity = q,
                                unitCost = c,
                                expiryDate = exp
                            )
                        )
                    }) { Text("+ إضافة الصنف للفاتورة") }
                }
                items(items) { draft ->
                    Text("• ${draft.productName}: ${FormatUtils.formatQty(draft.quantity)} × ${FormatUtils.formatMoney(draft.unitCost)} = ${FormatUtils.formatMoney(draft.lineTotal)}")
                }
                item {
                    HorizontalDivider()
                    Text("الإجمالي الصافي: ${FormatUtils.formatMoney(total)}", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = discountInput, onValueChange = { discountInput = it }, label = { Text("الخصم") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = paidInput, onValueChange = { paidInput = it }, label = { Text("المدفوع") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = fromDrawer, onCheckedChange = { fromDrawer = it })
                        Text("الدفع من الصندوق")
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                enabled = items.isNotEmpty(),
                onClick = {
                    onComplete(
                        selectedSupplier?.id,
                        items.toList(),
                        discountInput.toDoubleOrNull() ?: 0.0,
                        paidInput.toDoubleOrNull() ?: 0.0,
                        fromDrawer,
                        notes
                    )
                }
            ) { Text("حفظ الشراء") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun PurchaseReturnDialog(
    purchase: PurchaseInvoiceEntity,
    items: List<PurchaseInvoiceItemEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Map<String, Double>, String) -> Unit
) {
    val returnMap = remember { mutableStateMapOf<String, String>() }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مرتجع شراء #${purchase.invoiceNumber}", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { item ->
                    val maxRet = (item.quantityPurchased - item.returnedQuantity).coerceAtLeast(0.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productNameSnapshot, fontWeight = FontWeight.SemiBold)
                            Text("المتاح للإرجاع: ${FormatUtils.formatQty(maxRet)}", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedTextField(
                            value = returnMap[item.id] ?: "",
                            onValueChange = { returnMap[item.id] = it },
                            label = { Text("إرجاع") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(0.35f)
                        )
                    }
                }
                item {
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("سبب المرتجع") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = returnMap.mapValues { it.value.toDoubleOrNull() ?: 0.0 }.filterValues { it > 0.0 }
                if (parsed.isNotEmpty()) onConfirm(parsed, notes)
            }) { Text("تأكيد المرتجع") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
