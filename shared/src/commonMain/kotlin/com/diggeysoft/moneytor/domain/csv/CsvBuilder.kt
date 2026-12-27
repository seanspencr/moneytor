package com.diggeysoft.moneytor.domain.csv

import com.diggeysoft.moneytor.domain.currency.CurrencyConverter
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.time.PeriodCalculator
import kotlinx.datetime.TimeZone

object CsvBuilder {
    fun buildTransactionsCsv(
        transactions: List<TransactionRecord>,
        categories: List<Category>,
        activeCurrency: CurrencyCode,
        rates: ExchangeRates,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): String {
        val catMap = categories.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine(
            "Date,Time,Type,Category,Original Amount,Original Currency,Converted Amount,Active Currency,Note",
        )
        for (tx in transactions.sortedByDescending { it.occurredAtEpochMs }) {
            val date = PeriodCalculator.formatIsoDate(tx.occurredAtEpochMs, timeZone)
            val time = PeriodCalculator.formatTimeLabel(tx.occurredAtEpochMs, timeZone)
            val catName = catMap[tx.categoryId]?.name ?: "Lainnya"
            val originalPlain = CurrencyFormatter.formatPlainDecimal(tx.amountMinor, tx.currencyCode)
            val convertedMinor = CurrencyConverter.convertMinor(
                tx.amountMinor,
                tx.currencyCode,
                activeCurrency,
                rates,
            )
            val convertedPlain = CurrencyFormatter.formatPlainDecimal(convertedMinor, activeCurrency)

            val row = listOf(
                date,
                time,
                tx.type.key,
                catName,
                originalPlain,
                tx.currencyCode.code,
                convertedPlain,
                activeCurrency.code,
                tx.note,
            ).joinToString(",") { escapeCsvField(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    private fun escapeCsvField(raw: String): String {
        val needsQuoting = raw.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuoting) return raw
        return "\"${raw.replace("\"", "\"\"")}\""
    }
}
