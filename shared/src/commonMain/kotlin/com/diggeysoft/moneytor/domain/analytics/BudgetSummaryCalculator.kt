package com.diggeysoft.moneytor.domain.analytics

import com.diggeysoft.moneytor.domain.currency.CurrencyConverter
import com.diggeysoft.moneytor.domain.model.BudgetConfig
import com.diggeysoft.moneytor.domain.model.BudgetSnapshot
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.TrackingInterval
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.time.PeriodCalculator
import com.diggeysoft.moneytor.domain.time.PeriodWindow
import kotlinx.datetime.TimeZone

enum class BudgetHealth {
    UNSET,
    SAFE,
    WARNING,
    OVER,
}

data class EffectiveBudget(
    val overallLimitMinor: Long,
    val categoryLimits: Map<String, Long>,
    val isFromSnapshot: Boolean,
)

data class CategoryBreakdownItem(
    val category: Category,
    val spentMinor: Long,
    val shareFraction: Float,
    val limitMinor: Long?,
    val limitProgress: Float?,
    val health: BudgetHealth,
)

data class PeriodSummary(
    val window: PeriodWindow,
    val activeCurrency: CurrencyCode,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val netCashflowMinor: Long,
    val effectiveBudget: EffectiveBudget,
    val budgetRemainingMinor: Long,
    val budgetProgress: Float,
    val budgetHealth: BudgetHealth,
    val expenseBreakdown: List<CategoryBreakdownItem>,
    val categoryBudgets: List<CategoryBreakdownItem>,
    val periodTransactions: List<TransactionRecord>,
)

data class PeriodTrendPoint(
    val window: PeriodWindow,
    val incomeMinor: Long,
    val expenseMinor: Long,
)

object BudgetSummaryCalculator {
    fun resolveEffectiveBudget(
        window: PeriodWindow,
        activeCurrency: CurrencyCode,
        configs: Map<TrackingInterval, BudgetConfig>,
        snapshots: Map<String, BudgetSnapshot>,
        rates: ExchangeRates,
    ): EffectiveBudget {
        val snapshot = snapshots[window.periodKey]
        if (snapshot != null) {
            return EffectiveBudget(
                overallLimitMinor = CurrencyConverter.convertMinor(
                    snapshot.overallLimitMinor,
                    snapshot.currencyCode,
                    activeCurrency,
                    rates,
                ),
                categoryLimits = snapshot.categoryLimits.mapValues { (_, limit) ->
                    CurrencyConverter.convertMinor(limit, snapshot.currencyCode, activeCurrency, rates)
                },
                isFromSnapshot = true,
            )
        }
        val config = configs[window.interval]
        if (config != null) {
            return EffectiveBudget(
                overallLimitMinor = CurrencyConverter.convertMinor(
                    config.overallLimitMinor,
                    config.currencyCode,
                    activeCurrency,
                    rates,
                ),
                categoryLimits = config.categoryLimits.mapValues { (_, limit) ->
                    CurrencyConverter.convertMinor(limit, config.currencyCode, activeCurrency, rates)
                },
                isFromSnapshot = false,
            )
        }
        return EffectiveBudget(
            overallLimitMinor = 0L,
            categoryLimits = emptyMap(),
            isFromSnapshot = false,
        )
    }

    fun computePeriodSummary(
        window: PeriodWindow,
        activeCurrency: CurrencyCode,
        allTransactions: List<TransactionRecord>,
        categories: List<Category>,
        configs: Map<TrackingInterval, BudgetConfig>,
        snapshots: Map<String, BudgetSnapshot>,
        rates: ExchangeRates,
    ): PeriodSummary {
        val periodTxs = allTransactions
            .filter { window.contains(it.occurredAtEpochMs) }
            .sortedByDescending { it.occurredAtEpochMs }

        var totalIncome = 0L
        var totalExpense = 0L
        val expenseByCategory = mutableMapOf<String, Long>()

        for (tx in periodTxs) {
            val converted = CurrencyConverter.convertMinor(
                amountMinor = tx.amountMinor,
                from = tx.currencyCode,
                to = activeCurrency,
                rates = rates,
            )
            when (tx.type) {
                TransactionType.INCOME -> totalIncome += converted
                TransactionType.EXPENSE -> {
                    totalExpense += converted
                    expenseByCategory[tx.categoryId] =
                        (expenseByCategory[tx.categoryId] ?: 0L) + converted
                }
            }
        }

        val effectiveBudget = resolveEffectiveBudget(
            window = window,
            activeCurrency = activeCurrency,
            configs = configs,
            snapshots = snapshots,
            rates = rates,
        )

        val overallLimit = effectiveBudget.overallLimitMinor
        val budgetProgress = if (overallLimit > 0L) {
            totalExpense.toFloat() / overallLimit.toFloat()
        } else {
            0f
        }
        val budgetHealth = healthFor(totalExpense, overallLimit)
        val remaining = if (overallLimit > 0L) overallLimit - totalExpense else 0L

        val catById = categories.associateBy { it.id }

        val breakdown = expenseByCategory.entries
            .sortedByDescending { it.value }
            .map { (catId, spent) ->
                val cat = catById[catId] ?: fallbackUnknownCategory(catId)
                val limit = effectiveBudget.categoryLimits[catId]?.takeIf { it > 0L }
                CategoryBreakdownItem(
                    category = cat,
                    spentMinor = spent,
                    shareFraction = if (totalExpense > 0L) spent.toFloat() / totalExpense.toFloat() else 0f,
                    limitMinor = limit,
                    limitProgress = limit?.let { spent.toFloat() / it.toFloat() },
                    health = limit?.let { healthFor(spent, it) } ?: BudgetHealth.UNSET,
                )
            }

        val categoryBudgets = effectiveBudget.categoryLimits.entries
            .filter { it.value > 0L }
            .mapNotNull { (catId, limit) ->
                val cat = catById[catId] ?: return@mapNotNull null
                val spent = expenseByCategory[catId] ?: 0L
                CategoryBreakdownItem(
                    category = cat,
                    spentMinor = spent,
                    shareFraction = if (totalExpense > 0L) spent.toFloat() / totalExpense.toFloat() else 0f,
                    limitMinor = limit,
                    limitProgress = spent.toFloat() / limit.toFloat(),
                    health = healthFor(spent, limit),
                )
            }
            .sortedByDescending { it.limitProgress ?: 0f }

        return PeriodSummary(
            window = window,
            activeCurrency = activeCurrency,
            totalIncomeMinor = totalIncome,
            totalExpenseMinor = totalExpense,
            netCashflowMinor = totalIncome - totalExpense,
            effectiveBudget = effectiveBudget,
            budgetRemainingMinor = remaining,
            budgetProgress = budgetProgress,
            budgetHealth = budgetHealth,
            expenseBreakdown = breakdown,
            categoryBudgets = categoryBudgets,
            periodTransactions = periodTxs,
        )
    }

    fun computeTrends(
        anchorWindow: PeriodWindow,
        activeCurrency: CurrencyCode,
        allTransactions: List<TransactionRecord>,
        rates: ExchangeRates,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<PeriodTrendPoint> {
        val windows = PeriodCalculator.recentPeriods(anchorWindow, timeZone = timeZone)
        return windows.map { window ->
            var income = 0L
            var expense = 0L
            for (tx in allTransactions) {
                if (window.contains(tx.occurredAtEpochMs)) {
                    val converted = CurrencyConverter.convertMinor(
                        tx.amountMinor,
                        tx.currencyCode,
                        activeCurrency,
                        rates,
                    )
                    when (tx.type) {
                        TransactionType.INCOME -> income += converted
                        TransactionType.EXPENSE -> expense += converted
                    }
                }
            }
            PeriodTrendPoint(
                window = window,
                incomeMinor = income,
                expenseMinor = expense,
            )
        }
    }

    fun healthFor(spentMinor: Long, limitMinor: Long): BudgetHealth {
        if (limitMinor <= 0L) return BudgetHealth.UNSET
        val ratio = spentMinor.toDouble() / limitMinor.toDouble()
        return when {
            ratio >= 1.0 -> BudgetHealth.OVER
            ratio >= 0.8 -> BudgetHealth.WARNING
            else -> BudgetHealth.SAFE
        }
    }

    private fun fallbackUnknownCategory(catId: String): Category = Category(
        id = catId,
        name = "Lainnya",
        type = TransactionType.EXPENSE,
        iconKey = "other",
        colorHex = 0xFF64748B,
        isDefault = false,
        isArchived = true,
        sortOrder = 999,
    )
}
