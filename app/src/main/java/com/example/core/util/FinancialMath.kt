package com.example.core.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Exact decimal and integer-unit financial math for POS, weighted items, and inventory.
 * Avoids floating-point drift (e.g. 0.1 + 0.2) by computing in BigDecimal with HALF_UP rounding.
 */
object FinancialMath {

    private val ONE_THOUSAND = BigDecimal(1000)

    fun bd(value: Double): BigDecimal = BigDecimal.valueOf(value)

    fun roundMoney(value: BigDecimal, scale: Int = 2): BigDecimal =
        value.setScale(scale, RoundingMode.HALF_UP)

    fun roundMoneyDouble(value: Double, scale: Int = 2): Double =
        roundMoney(bd(value), scale).toDouble()

    /**
     * Formula: السعر = سعر الوحدة القياسية (كيلو أو لتر) × الكمية بالوحدة الصغرى (غرام أو مل) ÷ 1000
     * Example: 500 × 660 ÷ 1000 = 330.00
     */
    fun calculateWeightedTotal(
        pricePerReferenceUnit: BigDecimal,
        subUnits: Long,
        referenceSubUnits: Long = 1000L,
        scale: Int = 2
    ): BigDecimal {
        require(subUnits >= 0L) { "الوزن لا يمكن أن يكون سالباً" }
        require(referenceSubUnits > 0L) { "معامل الوحدة المرجعية يجب أن يكون موجباً" }
        if (subUnits == 0L) return BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP)
        return pricePerReferenceUnit
            .multiply(BigDecimal.valueOf(subUnits))
            .divide(BigDecimal.valueOf(referenceSubUnits), scale, RoundingMode.HALF_UP)
    }

    fun calculateWeightedTotalDouble(
        pricePerKgOrLiter: Double,
        gramsOrMl: Long,
        referenceSubUnits: Long = 1000L
    ): Double {
        return calculateWeightedTotal(
            pricePerReferenceUnit = bd(pricePerKgOrLiter),
            subUnits = gramsOrMl,
            referenceSubUnits = referenceSubUnits
        ).toDouble()
    }

    fun calculateLineTotal(
        unitPrice: Double,
        quantity: Double,
        itemDiscount: Double = 0.0
    ): Double {
        val gross = bd(unitPrice).multiply(bd(quantity))
        val net = gross.subtract(bd(itemDiscount)).max(BigDecimal.ZERO)
        return roundMoney(net).toDouble()
    }

    fun calculateLineCost(
        unitCost: Double,
        quantity: Double
    ): Double {
        val cost = bd(unitCost).multiply(bd(quantity)).max(BigDecimal.ZERO)
        return roundMoney(cost, 4).toDouble()
    }

    fun subtractMoney(a: Double, b: Double): Double {
        return roundMoney(bd(a).subtract(bd(b))).toDouble()
    }

    fun addMoney(a: Double, b: Double): Double {
        return roundMoney(bd(a).add(bd(b))).toDouble()
    }

    fun multiplyMoney(a: Double, b: Double): Double {
        return roundMoney(bd(a).multiply(bd(b))).toDouble()
    }

    fun divideMoney(numerator: Double, denominator: Double, scale: Int = 4): Double {
        if (denominator == 0.0) return 0.0
        return bd(numerator).divide(bd(denominator), scale, RoundingMode.HALF_UP).toDouble()
    }

    fun kgToGrams(kg: Double): Long {
        if (kg <= 0.0) return 0L
        return bd(kg).multiply(ONE_THOUSAND).setScale(0, RoundingMode.HALF_UP).toLong()
    }

    fun gramsToKg(grams: Long): Double {
        return BigDecimal.valueOf(grams)
            .divide(ONE_THOUSAND, 3, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun formatWeightDisplay(grams: Long, isLiquid: Boolean = false): String {
        val bigUnit = if (isLiquid) "لتر" else "كغ"
        val smallUnit = if (isLiquid) "مل" else "غ"
        return if (grams >= 1000L) {
            val kg = BigDecimal.valueOf(grams).divide(ONE_THOUSAND, 3, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString()
            "$kg $bigUnit"
        } else {
            "$grams $smallUnit"
        }
    }
}
