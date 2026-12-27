package com.diggeysoft.moneytor.domain.currency

import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import kotlin.math.abs
import kotlin.math.roundToLong

object CurrencyConverter {
    fun convertMinor(
        amountMinor: Long,
        from: CurrencyCode,
        to: CurrencyCode,
        rates: ExchangeRates,
    ): Long {
        if (from == to || amountMinor == 0L) return amountMinor
        val fromPerUsd = rates.ratesPerUsd[from] ?: from.defaultPerUsd
        val toPerUsd = rates.ratesPerUsd[to] ?: to.defaultPerUsd
        if (fromPerUsd <= 0.0 || toPerUsd <= 0.0) return amountMinor

        val majorFrom = amountMinor.toDouble() / from.minorUnitScale.toDouble()
        val usdValue = majorFrom / fromPerUsd
        val majorTo = usdValue * toPerUsd
        return (majorTo * to.minorUnitScale.toDouble()).roundToLong()
    }

    fun exchangeRate(
        from: CurrencyCode,
        to: CurrencyCode,
        rates: ExchangeRates,
    ): Double {
        if (from == to) return 1.0
        val fromPerUsd = rates.ratesPerUsd[from] ?: from.defaultPerUsd
        val toPerUsd = rates.ratesPerUsd[to] ?: to.defaultPerUsd
        if (fromPerUsd <= 0.0) return 1.0
        return toPerUsd / fromPerUsd
    }
}

object CurrencyFormatter {
    fun format(
        amountMinor: Long,
        currency: CurrencyCode,
        showPlusSign: Boolean = false,
    ): String {
        val isNegative = amountMinor < 0L
        val absMinor = abs(amountMinor)
        val sign = when {
            isNegative -> "-"
            showPlusSign && amountMinor > 0L -> "+"
            else -> ""
        }
        val useDotGrouping = currency == CurrencyCode.IDR
        val groupSep = if (useDotGrouping) '.' else ','
        val decSep = if (useDotGrouping) ',' else '.'

        val numberPart = if (currency.fractionDigits == 2) {
            val whole = absMinor / 100L
            val fraction = (absMinor % 100L).toString().padStart(2, '0')
            "${formatWithGrouping(whole, groupSep)}$decSep$fraction"
        } else {
            formatWithGrouping(absMinor, groupSep)
        }

        val space = if (currency == CurrencyCode.IDR) " " else ""
        return "$sign${currency.symbol}$space$numberPart"
    }

    fun formatCompact(
        amountMinor: Long,
        currency: CurrencyCode,
    ): String {
        val absMajor = abs(amountMinor).toDouble() / currency.minorUnitScale.toDouble()
        val sign = if (amountMinor < 0L) "-" else ""
        return when {
            currency == CurrencyCode.IDR && absMajor >= 1_000_000.0 -> {
                val valJt = (absMajor / 100_000.0).roundToLong() / 10.0
                "${sign}${stripTrailingZero(valJt)}jt"
            }
            currency == CurrencyCode.IDR && absMajor >= 1_000.0 -> {
                val valRb = (absMajor / 1_000.0).roundToLong()
                "${sign}${valRb}rb"
            }
            absMajor >= 1_000_000.0 -> {
                val valM = (absMajor / 100_000.0).roundToLong() / 10.0
                "${sign}${currency.symbol}${stripTrailingZero(valM)}M"
            }
            absMajor >= 1_000.0 -> {
                val valK = (absMajor / 100.0).roundToLong() / 10.0
                "${sign}${currency.symbol}${stripTrailingZero(valK)}k"
            }
            else -> format(amountMinor, currency)
        }
    }

    fun formatPlainDecimal(
        amountMinor: Long,
        currency: CurrencyCode,
    ): String {
        val isNegative = amountMinor < 0L
        val absMinor = abs(amountMinor)
        val sign = if (isNegative) "-" else ""
        return if (currency.fractionDigits == 2) {
            val whole = absMinor / 100L
            val fraction = (absMinor % 100L).toString().padStart(2, '0')
            "$sign$whole.$fraction"
        } else {
            "$sign$absMinor"
        }
    }

    /**
     * Parses user-entered numeric string (e.g. "150000" or "12.50") into minor units.
     */
    fun parseToMinor(
        rawInput: String,
        currency: CurrencyCode,
    ): Long? {
        val cleaned = rawInput.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0.0) return null
        return (value * currency.minorUnitScale.toDouble()).roundToLong()
    }

    fun minorToEditableString(
        amountMinor: Long,
        currency: CurrencyCode,
    ): String {
        if (amountMinor <= 0L) return ""
        return if (currency.fractionDigits == 2) {
            val whole = amountMinor / 100L
            val frac = amountMinor % 100L
            if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
        } else {
            amountMinor.toString()
        }
    }

    private fun formatWithGrouping(value: Long, sep: Char): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val sb = StringBuilder()
        val firstGroup = str.length % 3
        if (firstGroup > 0) {
            sb.append(str.substring(0, firstGroup))
            if (str.length > firstGroup) sb.append(sep)
        }
        var idx = firstGroup
        while (idx < str.length) {
            sb.append(str.substring(idx, idx + 3))
            idx += 3
            if (idx < str.length) sb.append(sep)
        }
        return sb.toString()
    }

    private fun stripTrailingZero(v: Double): String {
        val asLong = v.toLong()
        return if (v == asLong.toDouble()) asLong.toString() else v.toString()
    }
}
