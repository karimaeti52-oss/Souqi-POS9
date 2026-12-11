package com.example.core.util

import java.math.BigDecimal
import java.math.RoundingMode

enum class ScaleValueType(val labelAr: String) {
    WEIGHT_GRAMS("وزن بالغرام"),
    TOTAL_PRICE("السعر الإجمالي")
}

data class ScaleBarcodeRule(
    val id: String,
    val name: String,
    val prefix: String,
    val totalLength: Int = 13,
    val itemCodeStart: Int = 2,
    val itemCodeLength: Int = 5,
    val valueType: ScaleValueType = ScaleValueType.WEIGHT_GRAMS,
    val valueStart: Int = 7,
    val valueLength: Int = 5,
    val valueDivisor: Int = 1,
    val isActive: Boolean = true
)

data class ParsedScaleBarcode(
    val rule: ScaleBarcodeRule,
    val rawBarcode: String,
    val itemPluCode: String,
    val weightGrams: Long? = null,
    val embeddedTotalPrice: BigDecimal? = null
)

/**
 * Flexible parser for Electronic Weighing Scale barcodes (EAN-13 / custom prefixes).
 * Does NOT assume a single fixed scale format; evaluates user-configured rules ordered by priority.
 */
object ScaleBarcodeParser {

    fun parse(rawBarcode: String, rules: List<ScaleBarcodeRule>): ParsedScaleBarcode? {
        val clean = rawBarcode.trim()
        if (clean.isEmpty() || !clean.all { it.isDigit() }) return null

        val activeRules = rules.filter { it.isActive }
        for (rule in activeRules) {
            if (clean.length != rule.totalLength) continue
            if (!clean.startsWith(rule.prefix)) continue

            val codeEnd = rule.itemCodeStart + rule.itemCodeLength
            val valEnd = rule.valueStart + rule.valueLength
            if (codeEnd > clean.length || valEnd > clean.length) continue

            val plu = clean.substring(rule.itemCodeStart, codeEnd)
            val valStr = clean.substring(rule.valueStart, valEnd)
            val rawVal = valStr.toLongOrNull() ?: continue
            if (rawVal <= 0L) continue

            val divisor = rule.valueDivisor.coerceAtLeast(1)
            return when (rule.valueType) {
                ScaleValueType.WEIGHT_GRAMS -> {
                    // If divisor == 1 -> rawVal is directly grams (e.g. 00660 -> 660g).
                    // If scale encodes kg*1000 with divisor 1 -> 660g. If scale encodes 10g units with divisor 1 -> adjust accordingly.
                    val grams = (rawVal * 1L) / divisor
                    ParsedScaleBarcode(
                        rule = rule,
                        rawBarcode = clean,
                        itemPluCode = plu,
                        weightGrams = grams.coerceAtLeast(1L)
                    )
                }
                ScaleValueType.TOTAL_PRICE -> {
                    val price = BigDecimal.valueOf(rawVal)
                        .divide(BigDecimal.valueOf(divisor.toLong()), 2, RoundingMode.HALF_UP)
                    ParsedScaleBarcode(
                        rule = rule,
                        rawBarcode = clean,
                        itemPluCode = plu,
                        embeddedTotalPrice = price
                    )
                }
            }
        }
        return null
    }
}
