package com.diggeysoft.moneytor.feature.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.designsystem.tabular
import com.diggeysoft.moneytor.core.ui.BudgetProgressBar
import com.diggeysoft.moneytor.core.ui.CategoryBadge
import com.diggeysoft.moneytor.core.ui.PeriodNavigatorBar
import com.diggeysoft.moneytor.core.ui.SectionHeader
import com.diggeysoft.moneytor.core.ui.TransactionRowCard
import com.diggeysoft.moneytor.core.ui.healthColor
import com.diggeysoft.moneytor.domain.analytics.BudgetHealth
import com.diggeysoft.moneytor.domain.analytics.CategoryBreakdownItem
import com.diggeysoft.moneytor.domain.analytics.PeriodSummary
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    summary: PeriodSummary,
    isCurrentPeriod: Boolean,
    categories: List<Category>,
    rates: ExchangeRates,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetPeriod: () -> Unit,
    onOpenBudgetEditor: () -> Unit,
    onOpenAllHistory: () -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MoneytorThemeTokens.colors
    val catMap = categories.associateBy { it.id }
    val recentTxs = summary.periodTransactions.take(5)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PeriodNavigatorBar(
                label = summary.window.label,
                intervalLabel = summary.window.interval.label,
                isCurrentPeriod = isCurrentPeriod,
                onPrevious = onPrevPeriod,
                onNext = onNextPeriod,
                onResetCurrent = onResetPeriod,
            )
        }

        // Hero Budget Progress Card
        item {
            BudgetHeroCard(
                summary = summary,
                onEditBudget = onOpenBudgetEditor,
            )
        }

        // Income / Expense / Net Cashflow row (no Total Saldo)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CashflowStatCard(
                    title = "Pemasukan",
                    value = CurrencyFormatter.formatCompact(summary.totalIncomeMinor, summary.activeCurrency),
                    valueColor = semantic.income,
                    modifier = Modifier.weight(1f),
                )
                CashflowStatCard(
                    title = "Pengeluaran",
                    value = CurrencyFormatter.formatCompact(summary.totalExpenseMinor, summary.activeCurrency),
                    valueColor = semantic.expense,
                    modifier = Modifier.weight(1f),
                )
                CashflowStatCard(
                    title = "Selisih",
                    value = CurrencyFormatter.formatCompact(summary.netCashflowMinor, summary.activeCurrency),
                    valueColor = if (summary.netCashflowMinor >= 0L) semantic.income else semantic.expense,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Per-Category Budgets (if configured)
        if (summary.categoryBudgets.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Budget Per Kategori",
                    actionLabel = "Atur",
                    onAction = onOpenBudgetEditor,
                )
            }
            items(summary.categoryBudgets, key = { "cat_budget_${it.category.id}" }) { item ->
                CategoryBudgetCard(
                    item = item,
                    currency = summary.activeCurrency,
                )
            }
        }

        // Recent transactions
        item {
            SectionHeader(
                title = "Transaksi Terbaru",
                actionLabel = if (summary.periodTransactions.isNotEmpty()) "Lihat semua" else null,
                onAction = onOpenAllHistory,
            )
        }

        if (recentTxs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Belum ada transaksi",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Tekan tombol + di kanan bawah untuk mencatat pengeluaran atau pemasukan pertamamu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.mutedText,
                        )
                    }
                }
            }
        } else {
            items(recentTxs, key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    category = catMap[tx.categoryId],
                    activeCurrency = summary.activeCurrency,
                    rates = rates,
                    onClick = { onEditTransaction(tx) },
                )
            }
        }
    }
}

@Composable
private fun BudgetHeroCard(
    summary: PeriodSummary,
    onEditBudget: () -> Unit,
) {
    val semantic = MoneytorThemeTokens.colors
    val limit = summary.effectiveBudget.overallLimitMinor
    val currency = summary.activeCurrency
    val statusColor = healthColor(summary.budgetHealth)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (limit > 0L) {
                            if (summary.budgetRemainingMinor >= 0L) {
                                "Sisa Budget ${summary.window.interval.label}"
                            } else {
                                "Melebihi Budget"
                            }
                        } else {
                            "Budget ${summary.window.interval.label} Belum Diatur"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.mutedText,
                    )
                    Spacer(Modifier.height(2.dp))
                    if (limit > 0L) {
                        Text(
                            text = CurrencyFormatter.format(
                                amountMinor = abs(summary.budgetRemainingMinor),
                                currency = currency,
                            ),
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = if (summary.budgetRemainingMinor >= 0L) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                semantic.budgetOver
                            },
                        )
                    } else {
                        Text(
                            text = CurrencyFormatter.format(summary.totalExpenseMinor, currency),
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                TextButton(onClick = onEditBudget) {
                    Text(if (limit > 0L) "Edit Budget" else "Atur Budget")
                }
            }

            if (limit > 0L) {
                BudgetProgressBar(
                    progress = summary.budgetProgress,
                    health = summary.budgetHealth,
                    height = 10.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Terpakai ${CurrencyFormatter.format(summary.totalExpenseMinor, currency)} / ${CurrencyFormatter.format(limit, currency)}",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = semantic.mutedText,
                    )
                    val pct = (summary.budgetProgress * 100f).roundToInt()
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onEditBudget,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Tentukan target budget ${summary.window.interval.label.lowercase()}")
                }
            }
        }
    }
}

@Composable
private fun CashflowStatCard(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val semantic = MoneytorThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    item: CategoryBreakdownItem,
    currency: CurrencyCode,
) {
    val semantic = MoneytorThemeTokens.colors
    val limit = item.limitMinor ?: return
    val progress = item.limitProgress ?: 0f
    val pct = (progress * 100f).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryBadge(
                    iconKey = item.category.iconKey,
                    colorHex = item.category.colorHex,
                    size = 34.dp,
                    iconSize = 18.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${CurrencyFormatter.format(item.spentMinor, currency)} / ${CurrencyFormatter.format(limit, currency)}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = semantic.mutedText,
                    )
                }
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = healthColor(item.health),
                )
            }
            BudgetProgressBar(progress = progress, health = item.health, height = 7.dp)
        }
    }
}
