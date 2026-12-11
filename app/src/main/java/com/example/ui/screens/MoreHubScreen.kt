package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.SettingsBackupViewModel

private data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun MoreHubScreen(
    settingsViewModel: SettingsBackupViewModel,
    onOpenDebtLedger: () -> Unit,
    onOpenCashDrawer: () -> Unit,
    onOpenInvoices: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenCurrencies: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pendingChanges by settingsViewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    val menuItems = listOf(
        MoreMenuItem("دفتر الديون المستقل", "الذمم المالية، الدفعات، كشف الحساب، التعديل وسجل التدقيق", Icons.Default.MenuBook, "more_debt_ledger", onOpenDebtLedger),
        MoreMenuItem("الصندوق والورديات والمصاريف", "فتح وإغلاق الوردية، العجز والزيادة، المصروفات", Icons.Default.AccountBalanceWallet, "more_cash_drawer", onOpenCashDrawer),
        MoreMenuItem("سجل الفواتير والمرتجعات", "عرض الفواتير السابقة، إرسال واتساب، الطباعة والمرتجعات", Icons.AutoMirrored.Filled.ReceiptLong, "more_invoices", onOpenInvoices),
        MoreMenuItem("التقارير والأرباح", "المبيعات، تكلفة البضاعة، صافي الربح، الأكثر مبيعاً", Icons.Default.Analytics, "more_reports", onOpenReports),
        MoreMenuItem("العملات وأسعار الصرف", "الليرة السورية، الدولار، عملات مخصصة", Icons.Default.CurrencyExchange, "more_currencies", onOpenCurrencies),
        MoreMenuItem("النسخ الاحتياطي والاستعادة", "تصدير واستيراد نسخة محلية محققة بالبصمة", Icons.Default.Backup, "more_backup", onOpenBackup),
        MoreMenuItem("الإعدادات والطباعة والماسح", "بيانات المتجر، صوت الباركود، الميزان الإلكتروني، واتساب", Icons.Default.Settings, "more_settings", onOpenSettings),
        MoreMenuItem("الترخيص والاشتراك", "كل الميزات متاحة بالكامل — خطط التفعيل المستقبلية", Icons.Default.VerifiedUser, "more_license", onOpenLicense)
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "أدوات الإدارة والتقارير",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(menuItems, key = { it.testTag }) { item ->
            Card(
                onClick = item.onClick,
                modifier = Modifier.testTag(item.testTag),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("حالة العمل دون إنترنت", fontWeight = FontWeight.Bold)
                            StatusPill(text = "Offline First", color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "الإصدار يعمل محلياً بالكامل على هذا الجهاز (${settings.deviceId.take(8)}...). تم تسجيل $pendingChanges تغيير في سجل التغييرات للاستعداد للمزامنة مستقبلاً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
