package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.licensing.ActivationResult
import com.example.core.licensing.SubscriptionPlanCode
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.SettingsBackupViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseScreen(
    viewModel: SettingsBackupViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val licenseSnapshot by viewModel.licenseSnapshot.collectAsStateWithLifecycle()
    val localLicense by viewModel.localLicenseState.collectAsStateWithLifecycle()
    val activationResult by viewModel.activationResult.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var activationCodeInput by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("الاشتراك والترخيص", fontWeight = FontWeight.Bold) },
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
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldSuccess)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("حالة الترخيص الحالية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        StatusPill(
                            text = licenseSnapshot?.status?.labelAr ?: "نسخة مفتوحة (الإصدار الأول)",
                            color = EmeraldSuccess
                        )
                        Text(
                            "الإصدار الأول يعمل بدون قيود أو اشتراك إجباري أو إيقاف لأي ميزة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "المتجر: ${settings.storeName}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "معرّف الجهاز (Device ID): ${settings.deviceId.ifBlank { licenseSnapshot?.deviceId ?: "-" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "عمليات البيع المسجلة محلياً: ${localLicense?.freeSalesCount ?: 0}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            item {
                Text("الباقات المخططة للمراحل القادمة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(SubscriptionPlanCode.entries) { plan ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(plan.titleAr, fontWeight = FontWeight.Bold)
                            val desc = when (plan) {
                                SubscriptionPlanCode.FREE_TRIAL_40 -> "تفعيل مبدئي حتى 40 عملية بيع لكل متجر"
                                SubscriptionPlanCode.MONTHLY_4_USD -> "تفعيل شهري — 30 يوم — التحقق عبر شام كاش"
                                SubscriptionPlanCode.ANNUAL_40_USD -> "تفعيل سنوي — 365 يوم — التحقق عبر شام كاش"
                            }
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = if (plan.priceUsd == 0.0) "مجاني" else "$${plan.priceUsd.toInt()}",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = WarningAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تفعيل كود اشتراك (جاهز للربط المستقبلي)", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "الأكواد تُصدر لمرة واحدة وترتبط بمعرّف المتجر والجهاز عبر الخادم بعد التحقق اليدوي من حوالة ShamCash.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = activationCodeInput,
                            onValueChange = { activationCodeInput = it },
                            label = { Text("كود التفعيل") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("license_activation_code_input")
                        )
                        Button(
                            onClick = { viewModel.submitActivationCode(activationCodeInput) },
                            modifier = Modifier.fillMaxWidth().testTag("license_activate_button")
                        ) {
                            Text("إرسال للتحقق والتفعيل")
                        }

                        activationResult?.let { res ->
                            val msg = when (res) {
                                is ActivationResult.Activated -> "تم التفعيل بنجاح!"
                                is ActivationResult.PendingRemoteBackend -> res.messageAr
                                is ActivationResult.Rejected -> res.reasonAr
                            }
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
