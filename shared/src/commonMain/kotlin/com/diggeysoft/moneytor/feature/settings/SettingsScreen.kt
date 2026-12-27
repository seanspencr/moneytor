package com.diggeysoft.moneytor.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.diggeysoft.moneytor.core.designsystem.MoneytorThemeTokens
import com.diggeysoft.moneytor.core.designsystem.tabular
import com.diggeysoft.moneytor.domain.currency.CurrencyConverter
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.ThemeMode
import com.diggeysoft.moneytor.domain.model.TrackingInterval
import com.diggeysoft.moneytor.domain.model.UserProfile
import com.diggeysoft.moneytor.domain.notification.TrackedFinanceApp
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: UserProfile?,
    activeCurrency: CurrencyCode,
    activeInterval: TrackingInterval,
    exchangeRates: ExchangeRates,
    isRefreshingRates: Boolean,
    themeMode: ThemeMode,
    activePeriodLabel: String,
    autoCaptureSupported: Boolean,
    autoCapturePermissionGranted: Boolean,
    autoCaptureEnabled: Boolean,
    autoCaptureLastSummary: String?,
    onSelectInterval: (TrackingInterval) -> Unit,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onRefreshRates: () -> Unit,
    onToggleAutoCapture: (Boolean) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenBudgetEditor: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onExportPeriodCsv: () -> Unit,
    onExportAllCsv: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = MoneytorThemeTokens.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Account card
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank { "Pengguna Moneytor" } ?: "Pengguna Moneytor",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.mutedText,
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.expense),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Keluar")
                    }
                }
            }
        }

        // Tracking interval
        item {
            SettingsCard {
                Text("Interval Tracking", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Mengubah siklus budget & tampilan Analytics. Budget tiap interval disimpan terpisah.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.mutedText,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TrackingInterval.entries.forEachIndexed { idx, interval ->
                        SegmentedButton(
                            selected = activeInterval == interval,
                            onClick = { onSelectInterval(interval) },
                            shape = SegmentedButtonDefaults.itemShape(idx, TrackingInterval.entries.size),
                            label = { Text(interval.label) },
                        )
                    }
                }
            }
        }

        // Active currency & exchange rates
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mata Uang Aktif", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Kurs (${exchangeRates.lastUpdatedDate})${if (exchangeRates.isFallback) " • offline" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText,
                        )
                    }
                    IconButton(onClick = onRefreshRates, enabled = !isRefreshingRates) {
                        if (isRefreshingRates) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Perbarui kurs")
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    CurrencyCode.entries.forEachIndexed { idx, currency ->
                        SegmentedButton(
                            selected = activeCurrency == currency,
                            onClick = { onSelectCurrency(currency) },
                            shape = SegmentedButtonDefaults.itemShape(idx, CurrencyCode.entries.size),
                            label = { Text(currency.code) },
                        )
                    }
                }

                val ratePreview = CurrencyCode.entries
                    .filter { it != activeCurrency }
                    .joinToString("  •  ") { other ->
                        val rate = CurrencyConverter.exchangeRate(other, activeCurrency, exchangeRates)
                        val formatted = if (rate >= 10.0) {
                            rate.roundToInt().toString()
                        } else {
                            ((rate * 100.0).roundToInt() / 100.0).toString()
                        }
                        "1 ${other.code} ≈ $formatted ${activeCurrency.code}"
                    }
                Text(
                    text = ratePreview,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = semantic.mutedText,
                )
            }
        }

        // Auto-capture from bank & e-wallet notifications (Android)
        if (autoCaptureSupported) {
            item {
                val statusText = when {
                    !autoCapturePermissionGranted -> "Izin Belum Aktif"
                    autoCaptureEnabled -> "Aktif"
                    else -> "Nonaktif"
                }
                val statusColor = when {
                    !autoCapturePermissionGranted -> semantic.budgetWarning
                    autoCaptureEnabled -> semantic.budgetSafe
                    else -> semantic.mutedText
                }
                SettingsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Auto-Catat Notifikasi",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = statusColor.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        Switch(
                            checked = autoCaptureEnabled && autoCapturePermissionGranted,
                            onCheckedChange = onToggleAutoCapture,
                        )
                    }

                    Text(
                        text = "Otomatis mencatat pengeluaran & pemasukan saat notifikasi transfer/transaksi berhasil masuk dari aplikasi bank & e-wallet:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.mutedText,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TrackedFinanceApp.entries.forEach { app ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    if (!autoCapturePermissionGranted) {
                        OutlinedButton(
                            onClick = onOpenNotificationAccess,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Aktifkan Akses Notifikasi Android")
                        }
                    }

                    if (!autoCaptureLastSummary.isNullOrBlank()) {
                        Text(
                            text = autoCaptureLastSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.income,
                        )
                    }
                }
            }
        }

        // Budget & Categories management
        item {
            SettingsCard(padding = 0.dp) {
                SettingsActionRow(
                    icon = Icons.Rounded.Savings,
                    title = "Atur Budget ($activePeriodLabel)",
                    subtitle = "Ubah budget total & batas per kategori",
                    onClick = onOpenBudgetEditor,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Category,
                    title = "Kelola Kategori",
                    subtitle = "Tambah, edit, atau arsipkan kategori custom",
                    onClick = onOpenCategoryManager,
                )
            }
        }

        // Export CSV
        item {
            SettingsCard(padding = 0.dp) {
                SettingsActionRow(
                    icon = Icons.Rounded.Download,
                    title = "Ekspor CSV — Periode Aktif",
                    subtitle = "Unduh transaksi $activePeriodLabel",
                    onClick = onExportPeriodCsv,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsActionRow(
                    icon = Icons.Rounded.Download,
                    title = "Ekspor CSV — Semua Transaksi",
                    subtitle = "Unduh seluruh riwayat transaksi akunmu",
                    onClick = onExportAllCsv,
                )
            }
        }

        // Theme selector
        item {
            SettingsCard {
                Text("Tampilan", style = MaterialTheme.typography.titleMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                            label = { Text(mode.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    padding: androidx.compose.ui.unit.Dp = 16.dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MoneytorThemeTokens.colors.cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = if (padding > 0.dp) Arrangement.spacedBy(10.dp) else Arrangement.Top,
            content = content,
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val semantic = MoneytorThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = semantic.mutedText)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = semantic.mutedText,
        )
    }
}
