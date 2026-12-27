package com.diggeysoft.moneytor.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.CategoryIcons
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.ui.CategoryBadge
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.TransactionType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryManagerSheet(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSaveCategory: (
        existingId: String?,
        name: String,
        type: TransactionType,
        iconKey: String,
        colorHex: Long,
    ) -> Unit,
    onArchiveCategory: (Category) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = MoneytorThemeTokens.colors

    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCreateEditor by remember { mutableStateOf(false) }
    var archiveTarget by remember { mutableStateOf<Category?>(null) }

    val activeList = categories
        .filter { !it.isArchived && it.type == selectedType }
        .sortedBy { it.sortOrder }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Kelola Kategori", style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = {
                        editingCategory = null
                        showCreateEditor = true
                    },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                        label = { Text(if (type == TransactionType.EXPENSE) "Pengeluaran" else "Pemasukan") },
                    )
                }
            }

            activeList.forEach { cat ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryBadge(iconKey = cat.iconKey, colorHex = cat.colorHex, size = 36.dp, iconSize = 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium)
                            if (cat.isDefault) {
                                Text("Bawaan", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            }
                        }
                        IconButton(onClick = {
                            editingCategory = cat
                            showCreateEditor = true
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit kategori")
                        }
                        if (activeList.size > 1) {
                            IconButton(onClick = { archiveTarget = cat }) {
                                Icon(
                                    Icons.Rounded.Archive,
                                    contentDescription = "Arsipkan kategori",
                                    tint = semantic.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateEditor) {
        CategoryEditDialog(
            initial = editingCategory,
            defaultType = selectedType,
            onDismiss = {
                showCreateEditor = false
                editingCategory = null
            },
            onSave = { name, iconKey, colorHex ->
                onSaveCategory(
                    editingCategory?.id,
                    name,
                    editingCategory?.type ?: selectedType,
                    iconKey,
                    colorHex,
                )
                showCreateEditor = false
                editingCategory = null
            },
        )
    }

    archiveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { archiveTarget = null },
            title = { Text("Arsipkan \"${target.name}\"?") },
            text = {
                Text(
                    "Kategori akan disembunyikan dari daftar tambah transaksi baru, " +
                        "tetapi seluruh riwayat transaksi & laporan lama tetap terjaga.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onArchiveCategory(target)
                    archiveTarget = null
                }) {
                    Text("Arsipkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { archiveTarget = null }) {
                    Text("Batal")
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditDialog(
    initial: Category?,
    defaultType: TransactionType,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorHex: Long) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var iconKey by remember(initial) { mutableStateOf(initial?.iconKey ?: "other") }
    var colorHex by remember(initial) {
        mutableStateOf(initial?.colorHex ?: CategoryIcons.colorPalette.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) {
                    "Tambah Kategori (${if (defaultType == TransactionType.EXPENSE) "Pengeluaran" else "Pemasukan"})"
                } else {
                    "Edit Kategori"
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it },
                    label = { Text("Nama kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Warna", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryIcons.colorPalette.forEach { hex ->
                        val color = CategoryIcons.colorFromHex(hex)
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                Text("Ikon", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryIcons.options.forEach { option ->
                        val selected = option.key == iconKey
                        val tint = CategoryIcons.colorFromHex(colorHex)
                        Surface(
                            modifier = Modifier.clickable { iconKey = option.key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) tint.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, tint) else null,
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = option.label,
                                tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp).size(20.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, iconKey, colorHex) },
                enabled = name.trim().isNotEmpty(),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
