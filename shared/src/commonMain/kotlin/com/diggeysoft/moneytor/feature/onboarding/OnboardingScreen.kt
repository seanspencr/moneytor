package com.diggeysoft.moneytor.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.TrackingInterval

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    displayName: String,
    onComplete: (CurrencyCode, TrackingInterval, Long) -> Unit,
) {
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.IDR) }
    var selectedInterval by remember { mutableStateOf(TrackingInterval.MONTHLY) }
    var budgetInput by remember { mutableStateOf("") }

    val semantic = MoneytorThemeTokens.colors
    val presets = presetBudgetsFor(selectedCurrency, selectedInterval)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Selamat datang${if (displayName.isNotBlank()) ", $displayName" else ""}!",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Atur mata uang utama, interval tracking, dan budget awalmu. Semua bisa diubah kapan saja di Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.mutedText,
            )
        }

        // 1. Currency selection
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("1. Mata Uang Aktif", style = MaterialTheme.typography.titleMedium)
                val rows = CurrencyCode.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { currency ->
                            val selected = currency == selectedCurrency
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        selectedCurrency = currency
                                        budgetInput = ""
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        semantic.cardBorder
                                    },
                                ),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${currency.symbol} ${currency.code}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Text(
                                        text = currency.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Interval selection
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("2. Interval Tracking", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TrackingInterval.entries.forEachIndexed { idx, interval ->
                        SegmentedButton(
                            selected = selectedInterval == interval,
                            onClick = { selectedInterval = interval },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = TrackingInterval.entries.size,
                            ),
                            label = { Text(interval.label) },
                        )
                    }
                }
                Text(
                    text = when (selectedInterval) {
                        TrackingInterval.WEEKLY -> "Siklus Senin – Minggu (kalender standar)"
                        TrackingInterval.MONTHLY -> "Siklus tanggal 1 – akhir bulan"
                        TrackingInterval.YEARLY -> "Siklus 1 Januari – 31 Desember"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.mutedText,
                )
            }
        }

        // 3. Initial Budget
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "3. Budget ${selectedInterval.label} (Opsional)",
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedTextField(
                    value = budgetInput,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || (selectedCurrency.fractionDigits > 0 && (it == '.' || it == ',')) }
                        budgetInput = filtered
                    },
                    label = { Text("Batas pengeluaran (${selectedCurrency.code})") },
                    prefix = { Text("${selectedCurrency.symbol} ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (selectedCurrency.fractionDigits > 0) {
                            KeyboardType.Decimal
                        } else {
                            KeyboardType.Number
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { presetMinor ->
                        AssistChip(
                            onClick = {
                                budgetInput = CurrencyFormatter.minorToEditableString(
                                    presetMinor,
                                    selectedCurrency,
                                )
                            },
                            label = { Text(CurrencyFormatter.format(presetMinor, selectedCurrency)) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = {
                val minor = CurrencyFormatter.parseToMinor(budgetInput, selectedCurrency) ?: 0L
                onComplete(selectedCurrency, selectedInterval, minor)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("Mulai Tracking", fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun presetBudgetsFor(
    currency: CurrencyCode,
    interval: TrackingInterval,
): List<Long> {
    val monthly = when (currency) {
        CurrencyCode.IDR -> listOf(2_000_000L, 4_000_000L, 7_500_000L)
        CurrencyCode.USD -> listOf(500_00L, 1_500_00L, 3_000_00L)
        CurrencyCode.JPY -> listOf(80_000L, 150_000L, 250_000L)
        CurrencyCode.TWD -> listOf(12_000L, 25_000L, 40_000L)
    }
    return when (interval) {
        TrackingInterval.WEEKLY -> monthly.map { (it / 4L).coerceAtLeast(1L) }
        TrackingInterval.MONTHLY -> monthly
        TrackingInterval.YEARLY -> monthly.map { it * 12L }
    }
}
