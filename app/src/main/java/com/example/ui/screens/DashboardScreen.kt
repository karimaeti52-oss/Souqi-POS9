package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.util.FormatUtils
import com.example.data.local.entities.PaymentMethod
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SalesBarChart
import com.example.ui.components.SouqiStatCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.ChartPeriod
import com.example.ui.viewmodel.DashboardViewModel

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenPos: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenPartners: () -> Unit,
    onOpenDebtLedger: () -> Unit,
    onOpenCashDrawer: () -> Unit,
    onOpenInvoicesHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val chartPeriod by viewModel.selectedChartPeriod.collectAsStateWithLifecycle()
    val currSymbol = summary.baseCurrency?.symbol ?: "ل.س"

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clean Commercial Store Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_store_placeholder_1796878065823),
                                contentDescription = "شعار المتجر",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Column {
                                Text(
                                    text = settings.storeName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "سوقي POS — كل متجرك",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        StatusPill(
                            text = if (summary.openShift != null) "الوردية مفتوحة" else "الوردية مغلقة",
                            color = if (summary.openShift != null) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenPos,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("dashboard_open_pos_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("الكاشير POS", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenDebtLedger,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_open_debt_ledger_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("دفتر الديون")
                        }
                        OutlinedButton(
                            onClick = onOpenCashDrawer,
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("dashboard_open_cash_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("الصندوق")
                        }
                    }
                }
            }
        }

        // Primary Sales & Profit KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SouqiStatCard(
                    title = "مبيعات اليوم",
                    value = FormatUtils.formatMoney(summary.todaySales, currSymbol),
                    icon = Icons.Default.AttachMoney,
                    accentColor = MaterialTheme.colorScheme.primary,
                    subtitle = "${summary.todayInvoiceCount} فاتورة",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInvoicesHistory
                )
                SouqiStatCard(
                    title = "صافي الربح اليومي",
                    value = FormatUtils.formatMoney(summary.todayNetProfit, currSymbol),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = if (summary.todayNetProfit >= 0) EmeraldSuccess else AlertRed,
                    subtitle = "بعد التكلفة والمصاريف",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Operations & Inventory KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SouqiStatCard(
                    title = "فواتير اليوم",
                    value = summary.todayInvoiceCount.toString(),
                    icon = Icons.Default.Receipt,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInvoicesHistory
                )
                SouqiStatCard(
                    title = "المنتجات",
                    value = summary.totalProductCount.toString(),
                    icon = Icons.Default.Inventory2,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInventory
                )
                SouqiStatCard(
                    title = "المصاريف",
                    value = FormatUtils.formatMoney(summary.todayExpenses, currSymbol),
                    icon = Icons.Default.MoneyOff,
                    accentColor = WarningAmber,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCashDrawer
                )
            }
        }

        // Alerts & Debts Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SouqiStatCard(
                    title = "نقص المخزون",
                    value = "${summary.lowStockCount} صنف",
                    icon = Icons.Default.WarningAmber,
                    accentColor = if (summary.lowStockCount > 0) AlertRed else EmeraldSuccess,
                    subtitle = if (summary.lowStockCount > 0) "بحاجة للتزويد" else "المخزون جيد",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInventory
                )
                SouqiStatCard(
                    title = "الصلاحية",
                    value = "${summary.expiredOrExpiringCount} صنف",
                    icon = Icons.Default.EventBusy,
                    accentColor = if (summary.expiredOrExpiringCount > 0) AlertRed else EmeraldSuccess,
                    subtitle = "منتهي أو قريب الانتهاء",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenInventory
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SouqiStatCard(
                    title = "ديون الزبائن",
                    value = FormatUtils.formatMoney(summary.totalCustomerDebt, currSymbol),
                    icon = Icons.Default.People,
                    accentColor = MaterialTheme.colorScheme.primary,
                    subtitle = "فتح دفتر الديون",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDebtLedger
                )
                SouqiStatCard(
                    title = "ديون الموردين",
                    value = FormatUtils.formatMoney(summary.totalSupplierDebt, currSymbol),
                    icon = Icons.Default.LocalShipping,
                    accentColor = if (summary.totalSupplierDebt > 0) AlertRed else EmeraldSuccess,
                    subtitle = "مستحقات للموردين",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPartners
                )
            }
        }

        // Sales & Profit Chart Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تحليل المبيعات والأرباح",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ChartPeriod.entries.forEach { period ->
                                FilterChip(
                                    selected = chartPeriod == period,
                                    onClick = { viewModel.selectChartPeriod(period) },
                                    label = { Text(period.labelAr, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    val chartPoints = when (chartPeriod) {
                        ChartPeriod.DAILY -> summary.dailyChart
                        ChartPeriod.WEEKLY -> summary.weeklyChart
                        ChartPeriod.MONTHLY -> summary.monthlyChart
                    }
                    SalesBarChart(points = chartPoints, currencySymbol = currSymbol)
                }
            }
        }

        // Recent Sales Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "آخر عمليات البيع",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = onOpenInvoicesHistory,
                    modifier = Modifier.testTag("dashboard_view_all_sales_button")
                ) {
                    Text("عرض السجل")
                }
            }
        }

        if (summary.recentSales.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = "لا توجد عمليات بيع مسجلة بعد",
                        subtitle = "ابدأ أول عملية بيع من شاشة الكاشير POS لتظهر الإحصائيات والفواتير هنا مباشرة."
                    )
                }
            }
        } else {
            items(summary.recentSales, key = { it.id }) { sale ->
                Card(
                    onClick = onOpenInvoicesHistory,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "فاتورة #${sale.invoiceNumber}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val (pillText, pillColor) = when (sale.paymentMethod) {
                                    PaymentMethod.CASH -> "نقدي" to EmeraldSuccess
                                    PaymentMethod.PARTIAL -> "جزئي" to WarningAmber
                                    PaymentMethod.CREDIT -> "آجل" to AlertRed
                                }
                                StatusPill(text = pillText, color = pillColor)
                            }
                            Text(
                                text = "${sale.customerNameSnapshot ?: "زبون نقدي"} • ${FormatUtils.formatDateTime(sale.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FormatUtils.formatMoney(sale.totalAmount, currSymbol),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (sale.remainingDebt > 0.0) {
                                Text(
                                    text = "متبقي: ${FormatUtils.formatMoney(sale.remainingDebt, currSymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AlertRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
