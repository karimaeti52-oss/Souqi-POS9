package com.example.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val latinSymbols = DecimalFormatSymbols(Locale.US)
    private val moneyFormatter = DecimalFormat("#,##0.##", latinSymbols)
    private val rawNumberFormatter = DecimalFormat("0.##", latinSymbols)
    private val qtyFormatter = DecimalFormat("#,##0.###", latinSymbols)

    fun formatMoney(amount: Double, symbol: String = ""): String {
        val clean = if (kotlin.math.abs(amount) < 0.005) 0.0 else amount
        val formatted = moneyFormatter.format(clean)
        return if (symbol.isBlank()) formatted else "$formatted $symbol"
    }

    fun formatRawNumber(value: Double): String {
        val clean = if (kotlin.math.abs(value) < 0.005) 0.0 else value
        return rawNumberFormatter.format(clean)
    }

    fun formatQty(qty: Double): String {
        val clean = if (kotlin.math.abs(qty) < 0.0005) 0.0 else qty
        return qtyFormatter.format(clean)
    }

    fun formatWeightDisplay(grams: Long, isLiquid: Boolean = false): String {
        return FinancialMath.formatWeightDisplay(grams, isLiquid)
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatTime(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun startOfTodayMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfDaysAgoMillis(days: Int, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfTodayMillis(now)
            add(Calendar.DAY_OF_YEAR, -days)
        }
        return cal.timeInMillis
    }
}
