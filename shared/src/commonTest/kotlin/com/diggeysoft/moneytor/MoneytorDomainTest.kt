package com.diggeysoft.moneytor

import com.diggeysoft.moneytor.domain.analytics.BudgetHealth
import com.diggeysoft.moneytor.domain.analytics.BudgetSummaryCalculator
import com.diggeysoft.moneytor.domain.csv.CsvBuilder
import com.diggeysoft.moneytor.domain.currency.CurrencyConverter
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.BudgetConfig
import com.diggeysoft.moneytor.domain.model.BudgetSnapshot
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.DefaultCategories
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.TrackingInterval
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.time.PeriodCalculator
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MoneytorDomainTest {

    private val utc = TimeZone.UTC

    private val testRates = ExchangeRates(
        ratesPerUsd = mapOf(
            CurrencyCode.USD to 1.0,
            CurrencyCode.IDR to 16_000.0,
            CurrencyCode.JPY to 150.0,
            CurrencyCode.TWD to 32.0,
        ),
        lastUpdatedDate = "2026-12-27",
        fetchedAtEpochMs = 1_798_300_000_000L,
        isFallback = false,
    )

    @Test
    fun periodCalculatorHandlesWeeklyMonthlyYearlyBoundaries() {
        val date = LocalDate(2026, 12, 27) // Sunday
        val weekly = PeriodCalculator.periodForDate(TrackingInterval.WEEKLY, date, utc)
        assertEquals(LocalDate(2026, 12, 21), weekly.startDate)
        assertEquals(LocalDate(2026, 12, 27), weekly.endInclusiveDate)
        assertEquals("2026-W52", weekly.periodKey)

        val monthly = PeriodCalculator.periodForDate(TrackingInterval.MONTHLY, date, utc)
        assertEquals(LocalDate(2026, 12, 1), monthly.startDate)
        assertEquals(LocalDate(2026, 12, 31), monthly.endInclusiveDate)
        assertEquals("2026-12", monthly.periodKey)

        val yearly = PeriodCalculator.periodForDate(TrackingInterval.YEARLY, date, utc)
        assertEquals(LocalDate(2026, 1, 1), yearly.startDate)
        assertEquals(LocalDate(2026, 12, 31), yearly.endInclusiveDate)
        assertEquals("2026", yearly.periodKey)

        val prevMonth = PeriodCalculator.shift(monthly, -1, utc)
        assertEquals("2026-11", prevMonth.periodKey)
        assertEquals(LocalDate(2026, 11, 30), prevMonth.endInclusiveDate)
    }

    @Test
    fun currencyConversionAcrossIdrUsdJpyTwdIsAccurate() {
        // 10 USD (1000 cents) -> 160,000 IDR
        assertEquals(
            160_000L,
            CurrencyConverter.convertMinor(10_00L, CurrencyCode.USD, CurrencyCode.IDR, testRates),
        )
        // 320 TWD (= 10 USD) -> 1,500 JPY
        assertEquals(
            1_500L,
            CurrencyConverter.convertMinor(320L, CurrencyCode.TWD, CurrencyCode.JPY, testRates),
        )
        // 160,000 IDR -> 10.00 USD (1000 minor)
        assertEquals(
            10_00L,
            CurrencyConverter.convertMinor(160_000L, CurrencyCode.IDR, CurrencyCode.USD, testRates),
        )
        // Formatting checks
        assertEquals("Rp 150.000", CurrencyFormatter.format(150_000L, CurrencyCode.IDR))
        assertEquals("$12.50", CurrencyFormatter.format(12_50L, CurrencyCode.USD))
        assertEquals("¥1,200", CurrencyFormatter.format(1_200L, CurrencyCode.JPY))
        assertEquals("NT$350", CurrencyFormatter.format(350L, CurrencyCode.TWD))
    }

    @Test
    fun budgetSummaryUsesSnapshotBeforeConfigAndConvertsMixedCurrencies() {
        val window = PeriodCalculator.periodForDate(
            TrackingInterval.MONTHLY,
            LocalDate(2026, 12, 15),
            utc,
        )
        val inPeriodMs = window.startEpochMs + 1000L

        val txs = listOf(
            // 1,600,000 IDR expense in food
            TransactionRecord(
                id = "tx1",
                type = TransactionType.EXPENSE,
                amountMinor = 1_600_000L,
                currencyCode = CurrencyCode.IDR,
                categoryId = "exp_food",
                note = "Makan",
                occurredAtEpochMs = inPeriodMs,
                createdAtEpochMs = inPeriodMs,
                updatedAtEpochMs = inPeriodMs,
            ),
            // 100 TWD (= 50,000 IDR at 32 TWD = 16,000 IDR) expense in transport
            TransactionRecord(
                id = "tx2",
                type = TransactionType.EXPENSE,
                amountMinor = 100L,
                currencyCode = CurrencyCode.TWD,
                categoryId = "exp_transport",
                note = "MRT Taipei",
                occurredAtEpochMs = inPeriodMs + 5000L,
                createdAtEpochMs = inPeriodMs + 5000L,
                updatedAtEpochMs = inPeriodMs + 5000L,
            ),
            // 5,000,000 IDR income
            TransactionRecord(
                id = "tx3",
                type = TransactionType.INCOME,
                amountMinor = 5_000_000L,
                currencyCode = CurrencyCode.IDR,
                categoryId = "inc_salary",
                note = "Gaji",
                occurredAtEpochMs = inPeriodMs + 10_000L,
                createdAtEpochMs = inPeriodMs + 10_000L,
                updatedAtEpochMs = inPeriodMs + 10_000L,
            ),
        )

        val configs = mapOf(
            TrackingInterval.MONTHLY to BudgetConfig(
                interval = TrackingInterval.MONTHLY,
                overallLimitMinor = 4_000_000L,
                currencyCode = CurrencyCode.IDR,
                updatedAtEpochMs = inPeriodMs,
            ),
        )
        val snapshots = mapOf(
            "2026-12" to BudgetSnapshot(
                periodKey = "2026-12",
                interval = TrackingInterval.MONTHLY,
                overallLimitMinor = 2_000_000L,
                currencyCode = CurrencyCode.IDR,
                categoryLimits = mapOf("exp_food" to 1_500_000L),
                updatedAtEpochMs = inPeriodMs,
            ),
        )

        val summary = BudgetSummaryCalculator.computePeriodSummary(
            window = window,
            activeCurrency = CurrencyCode.IDR,
            allTransactions = txs,
            categories = DefaultCategories.all,
            configs = configs,
            snapshots = snapshots,
            rates = testRates,
        )

        assertTrue(summary.effectiveBudget.isFromSnapshot)
        assertEquals(2_000_000L, summary.effectiveBudget.overallLimitMinor)
        assertEquals(1_650_000L, summary.totalExpenseMinor)
        assertEquals(5_000_000L, summary.totalIncomeMinor)
        assertEquals(3_350_000L, summary.netCashflowMinor)
        assertEquals(350_000L, summary.budgetRemainingMinor)
        assertEquals(BudgetHealth.WARNING, summary.budgetHealth) // 1.65M / 2.0M = 82.5%

        val foodBudget = summary.categoryBudgets.first { it.category.id == "exp_food" }
        assertEquals(BudgetHealth.OVER, foodBudget.health) // 1.6M / 1.5M > 100%
    }

    @Test
    fun csvBuilderEscapesCommasAndQuotesProperly() {
        val window = PeriodCalculator.periodForDate(
            TrackingInterval.MONTHLY,
            LocalDate(2026, 12, 27),
            utc,
        )
        val tx = TransactionRecord(
            id = "tx_csv",
            type = TransactionType.EXPENSE,
            amountMinor = 100L,
            currencyCode = CurrencyCode.TWD,
            categoryId = "exp_food",
            note = "Boba, \"Extra\" Pearl",
            occurredAtEpochMs = window.startEpochMs,
            createdAtEpochMs = window.startEpochMs,
            updatedAtEpochMs = window.startEpochMs,
        )
        val csv = CsvBuilder.buildTransactionsCsv(
            transactions = listOf(tx),
            categories = DefaultCategories.all,
            activeCurrency = CurrencyCode.IDR,
            rates = testRates,
            timeZone = utc,
        )
        assertTrue(csv.contains("\"Boba, \"\"Extra\"\" Pearl\""))
        assertTrue(csv.contains(",100,TWD,50000,IDR,"))
    }
}
