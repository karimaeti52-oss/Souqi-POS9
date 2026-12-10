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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.FormatUtils
import com.example.data.local.entities.CashMovementType
import com.example.data.local.entities.CashShiftStatus
import com.example.ui.components.StatusPill
import com.example.ui.theme.AlertRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.CashReportViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashDrawerScreen(
    viewModel: CashReportViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val openShift by viewModel.openShift.collectAsStateWithLifecycle()
    val shifts by viewModel.allShifts.collectAsStateWithLifecycle()
    val movements by viewModel.cashMovements.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showOpenShiftDialog by remember { mutableStateOf(false) }
    var showCloseShiftDialog by remember { mutableStateOf(false) }
    var movementDialogType by remember { mutableStateOf<CashMovementType?>(null) }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("الصندوق والورديات والمصاريف", fontWeight = FontWeight.Bold) },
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
                val activeShift = openShift
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("حالة الوردية الحالية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            StatusPill(
                                text = if (activeShift != null) "مفتوحة" else "مغلقة",
                                color = if (activeShift != null) EmeraldSuccess else AlertRed
                            )
                        }

                        if (activeShift != null) {
                            Text("الرصيد الافتتاحي: ${FormatUtils.formatMoney(activeShift.openingBalance)}")
                            Text(
                                "النقد المتوقع في الصندوق: ${FormatUtils.formatMoney(activeShift.expectedCashBalance)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("وقت الفتح: ${FormatUtils.formatDateTime(activeShift.openedAt)}", style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = { showCloseShiftDialog = true },
                                modifier = Modifier.fillMaxWidth().testTag("close_shift_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إغلاق الوردية وجرد الصندوق")
                            }
                        } else {
                            Text("لا توجد وردية مفتوحة حالياً. افتح وردية لبدء تتبع النقدية الفعلية.")
                            Button(
                                onClick = { showOpenShiftDialog = true },
                                modifier = Modifier.fillMaxWidth().testTag("open_shift_button")
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فتح وردية جديدة")
                            }
                        }
                    }
                }
            }

            item {
                Text("حركة سريعة على الصندوق", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { movementDialogType = CashMovementType.CASH_IN },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = EmeraldSuccess)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إدخال")
                    }
                    OutlinedButton(
                        onClick = { movementDialogType = CashMovementType.CASH_OUT },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.RemoveCircleOutline, contentDescription = null, tint = AlertRed)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("سحب")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { movementDialogType = CashMovementType.EXPENSE },
                        modifier = Modifier.weight(1f).testTag("record_expense_button")
                    ) {
                        Icon(Icons.Default.MoneyOff, contentDescription = null, tint = WarningAmber)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مصروف")
                    }
                    OutlinedButton(
                        onClick = { movementDialogType = CashMovementType.OTHER_INCOME },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إيراد")
                    }
                }
            }

            item {
                Text("سجل الحركات النقدية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(movements.take(50), key = { it.id }) { m ->
                val isIn = m.type in setOf(
                    CashMovementType.CASH_IN,
                    CashMovementType.OTHER_INCOME,
                    CashMovementType.SALE_CASH_RECEIPT,
                    CashMovementType.CUSTOMER_DEBT_PAYMENT
                )
                val typeLabel = when (m.type) {
                    CashMovementType.CASH_IN -> "إدخال نقدي"
                    CashMovementType.CASH_OUT -> "سحب نقدي"
                    CashMovementType.EXPENSE -> "مصروف: ${m.category}"
                    CashMovementType.OTHER_INCOME -> "إيراد: ${m.category}"
                    CashMovementType.SALE_CASH_RECEIPT -> "مقبوضات بيع نقدي"
                    CashMovementType.CUSTOMER_DEBT_PAYMENT -> "دفعة زبون"
                    CashMovementType.SUPPLIER_PAYMENT -> "دفعة مورد"
                    CashMovementType.SALE_REFUND -> "رد نقدي لمرتجع"
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(typeLabel, fontWeight = FontWeight.Bold)
                            if (m.description.isNotBlank()) {
                                Text(m.description, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(FormatUtils.formatDateTime(m.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill(
                            text = "${if (isIn) "+" else "-"}${FormatUtils.formatMoney(m.amount)}",
                            color = if (isIn) EmeraldSuccess else AlertRed
                        )
                    }
                }
            }

            if (shifts.any { it.status == CashShiftStatus.CLOSED }) {
                item {
                    Text("الورديات المغلقة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(shifts.filter { it.status == CashShiftStatus.CLOSED }.take(15), key = { it.id }) { s ->
                    val diff = s.discrepancy ?: 0.0
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("وردية ${FormatUtils.formatDateTime(s.openedAt)}", fontWeight = FontWeight.Bold)
                            Text("المتوقع: ${FormatUtils.formatMoney(s.expectedCashBalance)} • الفعلي: ${FormatUtils.formatMoney(s.actualCashCounted ?: 0.0)}")
                            StatusPill(
                                text = when {
                                    kotlin.math.abs(diff) < 0.01 -> "مطابق"
                                    diff > 0 -> "زيادة: ${FormatUtils.formatMoney(diff)}"
                                    else -> "عجز: ${FormatUtils.formatMoney(-diff)}"
                                },
                                color = if (diff < -0.01) AlertRed else EmeraldSuccess
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOpenShiftDialog) {
        var balText by remember { mutableStateOf("0") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOpenShiftDialog = false },
            title = { Text("فتح وردية جديدة", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = balText, onValueChange = { balText = it }, label = { Text("الرصيد الافتتاحي بالصندوق") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.openShift(balText.toDoubleOrNull() ?: 0.0, notes)
                    showOpenShiftDialog = false
                }) { Text("فتح الوردية") }
            },
            dismissButton = { TextButton(onClick = { showOpenShiftDialog = false }) { Text("إلغاء") } }
        )
    }

    val activeShift = openShift
    if (showCloseShiftDialog && activeShift != null) {
        var countedText by remember { mutableStateOf(FormatUtils.formatQty(activeShift.expectedCashBalance)) }
        var notes by remember { mutableStateOf("") }
        val counted = countedText.toDoubleOrNull() ?: 0.0
        val diff = counted - activeShift.expectedCashBalance

        AlertDialog(
            onDismissRequest = { showCloseShiftDialog = false },
            title = { Text("إغلاق الوردية", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("النقد المتوقع: ${FormatUtils.formatMoney(activeShift.expectedCashBalance)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = countedText, onValueChange = { countedText = it }, label = { Text("النقدية الفعلية المعدودة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Text(
                        text = when {
                            kotlin.math.abs(diff) < 0.01 -> "النتيجة: مطابق تماماً"
                            diff > 0 -> "الزيادة: +${FormatUtils.formatMoney(diff)}"
                            else -> "العجز: -${FormatUtils.formatMoney(-diff)}"
                        },
                        color = if (diff < -0.01) AlertRed else EmeraldSuccess,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات الإغلاق") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.closeShift(activeShift.id, counted, notes)
                    showCloseShiftDialog = false
                }) { Text("تأكيد الإغلاق") }
            },
            dismissButton = { TextButton(onClick = { showCloseShiftDialog = false }) { Text("إلغاء") } }
        )
    }

    movementDialogType?.let { type ->
        var amountText by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(if (type == CashMovementType.EXPENSE) "كهرباء / إيجار" else "") }
        var desc by remember { mutableStateOf("") }
        val title = when (type) {
            CashMovementType.CASH_IN -> "إدخال نقدية للصندوق"
            CashMovementType.CASH_OUT -> "سحب نقدية من الصندوق"
            CashMovementType.EXPENSE -> "تسجيل مصروف"
            CashMovementType.OTHER_INCOME -> "تسجيل إيراد إضافي"
            else -> "حركة مالية"
        }
        AlertDialog(
            onDismissRequest = { movementDialogType = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("المبلغ *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("التصنيف / البند") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("الوصف") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull() ?: return@Button
                    if (amt > 0.0) {
                        viewModel.recordCashMovement(type, amt, category, desc)
                        movementDialogType = null
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { movementDialogType = null }) { Text("إلغاء") } }
        )
    }
}
