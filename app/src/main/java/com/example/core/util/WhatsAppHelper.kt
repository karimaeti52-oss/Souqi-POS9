package com.example.core.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.core.datastore.StoreSettings
import com.example.data.local.entities.CustomerEntity
import com.example.data.local.entities.CustomerTransactionEntity
import com.example.data.local.entities.CustomerTransactionType
import com.example.data.local.entities.PriceMode
import com.example.data.local.entities.SaleInvoiceEntity
import com.example.data.local.entities.SaleInvoiceItemEntity

/**
 * WhatsApp sharing & Arabic invoice / debt ledger formatter.
 * Privacy-safe: does NOT request READ_CONTACTS and never auto-sends silently;
 * opens WhatsApp chat with prefilled message or falls back to Android Share Sheet.
 */
object WhatsAppHelper {

    fun normalizePhoneNumber(rawPhone: String, defaultCountryCode: String = "+963"): String {
        val ascii = convertArabicDigitsToLatin(rawPhone).trim()
        val hasPlus = ascii.startsWith("+")
        val digitsOnly = ascii.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return ""

        val countryDigits = convertArabicDigitsToLatin(defaultCountryCode)
            .filter { it.isDigit() }
            .ifBlank { "963" }

        return when {
            hasPlus -> digitsOnly
            digitsOnly.startsWith("00") -> digitsOnly.drop(2)
            digitsOnly.startsWith(countryDigits) && digitsOnly.length >= countryDigits.length + 7 -> digitsOnly
            digitsOnly.startsWith("0") -> countryDigits + digitsOnly.drop(1)
            digitsOnly.length in 7..10 -> countryDigits + digitsOnly
            else -> digitsOnly
        }
    }

    fun isValidWhatsAppNumber(normalizedDigits: String): Boolean =
        normalizedDigits.length in 9..15 && normalizedDigits.all { it.isDigit() }

    fun formatInvoiceWhatsAppMessage(
        invoice: SaleInvoiceEntity,
        items: List<SaleInvoiceItemEntity>,
        settings: StoreSettings,
        currencySymbol: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("🧾 *فاتورة مبيعات - ${settings.storeName}*")
        sb.appendLine("رقم الفاتورة: #${invoice.invoiceNumber}")
        sb.appendLine("التاريخ: ${FormatUtils.formatDateTime(invoice.createdAt)}")
        if (invoice.priceMode == PriceMode.WHOLESALE) {
            sb.appendLine("التسعيرة: جملة")
        }
        if (!invoice.customerNameSnapshot.isNullOrBlank()) {
            sb.appendLine("الزبون: ${invoice.customerNameSnapshot}")
        }
        sb.appendLine("━━━━━━━━━━━━━━")
        items.forEach { item ->
            val qtyStr = if (item.isWeighted && item.weightGrams > 0L) {
                FormatUtils.formatWeightDisplay(item.weightGrams)
            } else {
                "${FormatUtils.formatQty(item.quantitySold)} ${item.unitNameSnapshot}"
            }
            sb.appendLine(
                "• ${item.productNameSnapshot} ($qtyStr × ${FormatUtils.formatMoney(item.unitSalePrice, currencySymbol)}) = ${
                    FormatUtils.formatMoney(item.lineTotal, currencySymbol)
                }"
            )
        }
        sb.appendLine("━━━━━━━━━━━━━━")
        if (invoice.discountAmount > 0.0) {
            sb.appendLine("المجموع الفرعي: ${FormatUtils.formatMoney(invoice.subtotal, currencySymbol)}")
            sb.appendLine("الخصم: ${FormatUtils.formatMoney(invoice.discountAmount, currencySymbol)}")
        }
        sb.appendLine("*الإجمالي: ${FormatUtils.formatMoney(invoice.totalAmount, currencySymbol)}*")
        sb.appendLine("المدفوع: ${FormatUtils.formatMoney(invoice.paidAmount, currencySymbol)}")
        if (invoice.remainingDebt > 0.005) {
            sb.appendLine("المتبقي (آجل): ${FormatUtils.formatMoney(invoice.remainingDebt, currencySymbol)}")
        }
        if (settings.invoiceFooterNote.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(settings.invoiceFooterNote)
        }
        return sb.toString().trim()
    }

    fun formatDebtStatementWhatsAppMessage(
        customer: CustomerEntity,
        transactions: List<CustomerTransactionEntity>,
        settings: StoreSettings,
        currencySymbol: String
    ): String {
        val activeTxs = transactions.filter { !it.isVoided }.sortedByDescending { it.createdAt }.take(15)
        val sb = StringBuilder()
        sb.appendLine("📒 *كشف حساب - ${settings.storeName}*")
        sb.appendLine("الزبون: ${customer.name}")
        sb.appendLine("التاريخ: ${FormatUtils.formatDateTime(System.currentTimeMillis())}")
        sb.appendLine("━━━━━━━━━━━━━━")
        sb.appendLine("*الرصيد المستحق الحالي: ${FormatUtils.formatMoney(customer.currentDebt, currencySymbol)}*")
        if (activeTxs.isNotEmpty()) {
            sb.appendLine("━━━━━━━━━━━━━━")
            sb.appendLine("آخر الحركات:")
            activeTxs.forEach { tx ->
                val date = FormatUtils.formatDate(tx.createdAt)
                val label = when (tx.type) {
                    CustomerTransactionType.INVOICE_DEBT -> "دين"
                    CustomerTransactionType.PAYMENT_RECEIVED -> "دفعة"
                    CustomerTransactionType.RETURN_CREDIT -> "مرتجع"
                    CustomerTransactionType.OPENING_BALANCE -> "رصيد افتتاحي"
                }
                val detail = if (tx.itemsSummary.isNotBlank()) " (${tx.itemsSummary})" else ""
                sb.appendLine("• $date | $label: ${FormatUtils.formatMoney(tx.amount, currencySymbol)}$detail -> الرصيد: ${FormatUtils.formatMoney(tx.balanceAfter, currencySymbol)}")
            }
        }
        sb.appendLine("━━━━━━━━━━━━━━")
        sb.appendLine("شكراً لتعاملكم مع ${settings.storeName}")
        return sb.toString().trim()
    }

    fun formatDebtReminderWhatsAppMessage(
        customer: CustomerEntity,
        settings: StoreSettings,
        currencySymbol: String
    ): String {
        return buildString {
            appendLine("السلام عليكم ${customer.name}،")
            appendLine("نود تذكيركم بلطف برصيد حسابكم المستحق لدى *${settings.storeName}* وقدره:")
            appendLine("*${FormatUtils.formatMoney(customer.currentDebt, currencySymbol)}*")
            appendLine("شاكرين لكم حسن تعاونكم.")
        }.trim()
    }

    /**
     * Opens WhatsApp chat with prefilled message (never auto-sends), or falls back cleanly to Share Sheet.
     * Returns true if opened via WhatsApp / handler, false if fallback Share Sheet was launched.
     */
    fun openWhatsAppOrShareFallback(
        context: Context,
        rawPhone: String,
        defaultCountryCode: String,
        message: String
    ): Boolean {
        val normalized = normalizePhoneNumber(rawPhone, defaultCountryCode)
        if (isValidWhatsAppNumber(normalized)) {
            val uri = Uri.parse("https://wa.me/$normalized?text=${Uri.encode(message)}")
            val waPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
            val installedPkg = waPackages.firstOrNull { isPackageInstalled(context, it) }

            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (installedPkg != null) setPackage(installedPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return true
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(shareIntent, "إرسال الفاتورة").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return false
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    private fun convertArabicDigitsToLatin(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}
