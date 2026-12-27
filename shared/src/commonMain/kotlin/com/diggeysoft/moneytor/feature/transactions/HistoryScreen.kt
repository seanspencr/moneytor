package com.diggeysoft.moneytor.feature.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.designsystem.tabular
import com.diggeysoft.moneytor.core.ui.PeriodNavigatorBar
import com.diggeysoft.moneytor.core.ui.TransactionRowCard
import com.diggeysoft.moneytor.domain.currency.CurrencyConverter
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.time.PeriodCalculator
import com.diggeysoft.moneytor.domain.time.PeriodWindow

@Composable
fun HistoryScreen(
    window: PeriodWindow,
    isCurrentPeriod: Boolean,
    transactions: List<TransactionRecord>,
    categories: List<Category>,
    activeCurrency: CurrencyCode,
    rates: ExchangeRates,
    searchQuery: String,
    typeFilter: TransactionType?,
    categoryFilterId: String?,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onResetPeriod: () -> Unit,
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MoneytorThemeTokens.colors
    val catMap = remember(categories) { categories.associateBy { it.id } }
    val visibleCategories = remember(categories, typeFilter) {
        categories
            .filter { !it.isArchived && (typeFilter == null || it.type == typeFilter) }
            .sortedBy { it.sortOrder }
    }

    val groupedByDay = remember(transactions) {
        transactions
            .sortedByDescending { it.occurredAtEpochMs }
            .groupBy { PeriodCalculator.formatIsoDate(it.occurredAtEpochMs) }
            .entries
            .toList()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            PeriodNavigatorBar(
                label = window.label,
                intervalLabel = window.interval.label,
                isCurrentPeriod = isCurrentPeriod,
                onPrevious = onPrevPeriod,
                onNext = onNextPeriod,
                onResetCurrent = onResetPeriod,
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari catatan atau kategori...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Type & Category filter chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = typeFilter == null,
                        onClick = { onTypeFilterChange(null) },
                        label = { Text("Semua") },
                    )
                    FilterChip(
                        selected = typeFilter == TransactionType.EXPENSE,
                        onClick = {
                            onTypeFilterChange(if (typeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE)
                        },
                        label = { Text("Pengeluaran") },
                    )
                    FilterChip(
                        selected = typeFilter == TransactionType.INCOME,
                        onClick = {
                            onTypeFilterChange(if (typeFilter == TransactionType.INCOME) null else TransactionType.INCOME)
                        },
                        label = { Text("Pemasukan") },
                    )
                }

                if (visibleCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = categoryFilterId == null,
                            onClick = { onCategoryFilterChange(null) },
                            label = { Text("Semua Kategori") },
                        )
                        visibleCategories.forEach { cat ->
                            FilterChip(
                                selected = categoryFilterId == cat.id,
                                onClick = {
                                    onCategoryFilterChange(if (categoryFilterId == cat.id) null else cat.id)
                                },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                }
            }
        }

        if (groupedByDay.isEmpty()) {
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
                        Text("Tidak ada transaksi cocok", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Coba ubah filter atau geser periode untuk melihat riwayat lainnya.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.mutedText,
                        )
                    }
                }
            }
        } else {
            groupedByDay.forEach { (_, dayTxs) ->
                val dayEpoch = dayTxs.first().occurredAtEpochMs
                val dayNet = dayTxs.sumOf { tx ->
                    val conv = CurrencyConverter.convertMinor(
                        tx.amountMinor,
                        tx.currencyCode,
                        activeCurrency,
                        rates,
                    )
                    if (tx.type == TransactionType.EXPENSE) -conv else conv
                }
                item(key = "header_${PeriodCalculator.formatIsoDate(dayEpoch)}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = PeriodCalculator.formatDateLabel(dayEpoch),
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.mutedText,
                        )
                        Text(
                            text = CurrencyFormatter.format(dayNet, activeCurrency, showPlusSign = true),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = if (dayNet >= 0L) semantic.income else semantic.expense,
                        )
                    }
                }
                items(dayTxs, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        category = catMap[tx.categoryId],
                        activeCurrency = activeCurrency,
                        rates = rates,
                        onClick = { onEditTransaction(tx) },
                    )
                }
            }
        }
    }
}
