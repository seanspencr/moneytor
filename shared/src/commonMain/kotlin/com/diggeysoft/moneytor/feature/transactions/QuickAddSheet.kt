package com.diggeysoft.moneytor.feature.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.CategoryIcons
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.designsystem.tabular
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.time.PeriodCalculator
import kotlin.time.Clock

private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddTransactionSheet(
    activeCurrency: CurrencyCode,
    categories: List<Category>,
    editing: TransactionRecord?,
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        amountMinor: Long,
        categoryId: String,
        note: String,
        occurredAtEpochMs: Long,
    ) -> Unit,
    onDelete: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveCurrency = editing?.currencyCode ?: activeCurrency
    val semantic = MoneytorThemeTokens.colors

    var selectedType by remember(editing) {
        mutableStateOf(editing?.type ?: TransactionType.EXPENSE)
    }
    var amountInput by remember(editing) {
        mutableStateOf(
            editing?.let { CurrencyFormatter.minorToEditableString(it.amountMinor, it.currencyCode) }
                ?: "",
        )
    }
    var occurredAtMs by remember(editing) {
        mutableStateOf(editing?.occurredAtEpochMs ?: Clock.System.now().toEpochMilliseconds())
    }
    var note by remember(editing) {
        mutableStateOf(editing?.note.orEmpty())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val availableCategories = remember(categories, selectedType, editing) {
        val visible = categories.filter { !it.isArchived && it.type == selectedType }
        val editingCat = editing?.categoryId?.let { id -> categories.firstOrNull { it.id == id } }
        if (editingCat != null && editingCat.type == selectedType && visible.none { it.id == editingCat.id }) {
            listOf(editingCat) + visible
        } else {
            visible
        }
    }

    var selectedCategoryId by remember(editing, selectedType, availableCategories) {
        val initial = when {
            editing != null && availableCategories.any { it.id == editing.categoryId } -> editing.categoryId
            else -> availableCategories.firstOrNull()?.id.orEmpty()
        }
        mutableStateOf(initial)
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (editing == null) "Catat Transaksi" else "Edit Transaksi",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (editing != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus transaksi",
                            tint = semantic.expense,
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                        label = {
                            Text(if (type == TransactionType.EXPENSE) "Pengeluaran" else "Pemasukan")
                        },
                    )
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { raw ->
                    amountInput = raw.filter {
                        it.isDigit() || (effectiveCurrency.fractionDigits > 0 && (it == '.' || it == ','))
                    }
                },
                label = { Text("Nominal (${effectiveCurrency.code})") },
                prefix = {
                    Text(
                        text = "${effectiveCurrency.symbol} ",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                    )
                },
                textStyle = MaterialTheme.typography.headlineSmall.tabular(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (effectiveCurrency.fractionDigits > 0) {
                        KeyboardType.Decimal
                    } else {
                        KeyboardType.Number
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Quick amount add chips
            val quickSteps = quickAmountSteps(effectiveCurrency)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                quickSteps.forEach { stepMinor ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val current = CurrencyFormatter.parseToMinor(amountInput, effectiveCurrency) ?: 0L
                            amountInput = CurrencyFormatter.minorToEditableString(
                                current + stepMinor,
                                effectiveCurrency,
                            )
                        },
                        label = { Text("+${CurrencyFormatter.formatCompact(stepMinor, effectiveCurrency)}") },
                    )
                }
            }

            // Category picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kategori", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableCategories.forEach { cat ->
                        val selected = cat.id == selectedCategoryId
                        val tint = CategoryIcons.colorFromHex(cat.colorHex)
                        Surface(
                            modifier = Modifier.clickable { selectedCategoryId = cat.id },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) tint else semantic.cardBorder,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = CategoryIcons.iconFor(cat.iconKey),
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Date selector
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { occurredAtMs -= ONE_DAY_MS }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "-1 hari")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = PeriodCalculator.formatDateLabel(occurredAtMs),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = PeriodCalculator.formatTimeLabel(occurredAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { occurredAtMs = Clock.System.now().toEpochMilliseconds() }) {
                            Text("Hari ini")
                        }
                        IconButton(onClick = { occurredAtMs += ONE_DAY_MS }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "+1 hari")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("Catatan (opsional)") },
                placeholder = { Text("Misal: Makan siang bareng teman") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            val parsedAmount = CurrencyFormatter.parseToMinor(amountInput, effectiveCurrency) ?: 0L
            Button(
                onClick = {
                    if (parsedAmount > 0L && selectedCategoryId.isNotBlank()) {
                        onSave(selectedType, parsedAmount, selectedCategoryId, note, occurredAtMs)
                    }
                },
                enabled = parsedAmount > 0L && selectedCategoryId.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    text = if (editing == null) "Simpan Transaksi" else "Simpan Perubahan",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (showDeleteConfirm && editing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Transaksi ini akan dihapus permanen dari catatanmu.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editing.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = semantic.expense),
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

private fun quickAmountSteps(currency: CurrencyCode): List<Long> = when (currency) {
    CurrencyCode.IDR -> listOf(10_000L, 25_000L, 50_000L, 100_000L)
    CurrencyCode.USD -> listOf(5_00L, 10_00L, 25_00L, 50_00L)
    CurrencyCode.JPY -> listOf(500L, 1_000L, 3_000L, 5_000L)
    CurrencyCode.TWD -> listOf(50L, 100L, 300L, 500L)
}
