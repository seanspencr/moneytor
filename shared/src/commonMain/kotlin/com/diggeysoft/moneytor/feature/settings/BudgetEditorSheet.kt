package com.diggeysoft.moneytor.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.designsystem.tabular
import com.diggeysoft.moneytor.core.ui.CategoryBadge
import com.diggeysoft.moneytor.domain.analytics.EffectiveBudget
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.time.PeriodWindow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetEditorSheet(
    window: PeriodWindow,
    isPastPeriod: Boolean,
    activeCurrency: CurrencyCode,
    effectiveBudget: EffectiveBudget,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (overallLimitMinor: Long, categoryLimits: Map<String, Long>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = MoneytorThemeTokens.colors

    var overallInput by remember(effectiveBudget, activeCurrency) {
        mutableStateOf(
            CurrencyFormatter.minorToEditableString(
                effectiveBudget.overallLimitMinor,
                activeCurrency,
            ),
        )
    }

    val expenseCategories = remember(categories) {
        categories.filter { !it.isArchived && it.type == TransactionType.EXPENSE }
            .sortedBy { it.sortOrder }
    }

    val categoryInputs = remember(effectiveBudget, activeCurrency, expenseCategories) {
        mutableStateMapOf<String, String>().apply {
            expenseCategories.forEach { cat ->
                val existing = effectiveBudget.categoryLimits[cat.id] ?: 0L
                put(cat.id, CurrencyFormatter.minorToEditableString(existing, activeCurrency))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Atur Budget (${window.label})",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = if (isPastPeriod) {
                    "Perubahan ini hanya mengubah snapshot periode lalu tanpa memengaruhi budget periode sekarang."
                } else {
                    "Disimpan sebagai snapshot periode ini sekaligus acuan default untuk interval ${window.interval.label}."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.mutedText,
            )

            OutlinedTextField(
                value = overallInput,
                onValueChange = { raw ->
                    overallInput = raw.filter {
                        it.isDigit() || (activeCurrency.fractionDigits > 0 && (it == '.' || it == ','))
                    }
                },
                label = { Text("Budget Total ${window.interval.label} (${activeCurrency.code})") },
                prefix = { Text("${activeCurrency.symbol} ") },
                textStyle = MaterialTheme.typography.titleLarge.tabular(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (activeCurrency.fractionDigits > 0) {
                        KeyboardType.Decimal
                    } else {
                        KeyboardType.Number
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Batas Per Kategori (Opsional)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Kosongkan kategori yang tidak perlu dibatasi khusus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.mutedText,
                )
            }

            expenseCategories.forEach { cat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryBadge(
                        iconKey = cat.iconKey,
                        colorHex = cat.colorHex,
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = categoryInputs[cat.id].orEmpty(),
                        onValueChange = { raw ->
                            categoryInputs[cat.id] = raw.filter {
                                it.isDigit() || (activeCurrency.fractionDigits > 0 && (it == '.' || it == ','))
                            }
                        },
                        label = { Text(cat.name) },
                        prefix = { Text("${activeCurrency.symbol} ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (activeCurrency.fractionDigits > 0) {
                                KeyboardType.Decimal
                            } else {
                                KeyboardType.Number
                            },
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    val overallMinor = CurrencyFormatter.parseToMinor(overallInput, activeCurrency) ?: 0L
                    val catLimits = buildMap {
                        for ((catId, raw) in categoryInputs) {
                            val parsed = CurrencyFormatter.parseToMinor(raw, activeCurrency) ?: 0L
                            if (parsed > 0L) put(catId, parsed)
                        }
                    }
                    onSave(overallMinor, catLimits)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Simpan Budget", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
