package com.diggeysoft.moneytor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diggeysoft.moneytor.core.designsystem.MoneytorTheme
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.gateway.PlatformDependencies
import com.diggeysoft.moneytor.domain.gateway.stubPlatformDependencies
import com.diggeysoft.moneytor.feature.analytics.AnalyticsScreen
import com.diggeysoft.moneytor.feature.auth.AuthScreen
import com.diggeysoft.moneytor.feature.dashboard.DashboardScreen
import com.diggeysoft.moneytor.feature.onboarding.OnboardingScreen
import com.diggeysoft.moneytor.feature.settings.BudgetEditorSheet
import com.diggeysoft.moneytor.feature.settings.CategoryManagerSheet
import com.diggeysoft.moneytor.feature.settings.SettingsScreen
import com.diggeysoft.moneytor.feature.transactions.HistoryScreen
import com.diggeysoft.moneytor.feature.transactions.QuickAddTransactionSheet
import com.diggeysoft.moneytor.presentation.IntervalBudgetPrompt
import com.diggeysoft.moneytor.presentation.MainTab
import com.diggeysoft.moneytor.presentation.MoneytorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Preview
fun App(
    dependencies: PlatformDependencies = remember { stubPlatformDependencies() },
) {
    val vm: MoneytorViewModel = viewModel { MoneytorViewModel(dependencies) }
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.consumeSnackbar()
    }

    MoneytorTheme(themeMode = state.themeMode) {
        when {
            !state.isAuthReady -> {
                FullScreenLoader("Memeriksa sesi login...")
            }

            state.authUser == null -> {
                AuthScreen(
                    isBusy = state.authBusy,
                    errorMessage = state.authError,
                    supportsGoogleSignIn = state.supportsGoogleSignIn,
                    onSignInEmail = vm::signInWithEmail,
                    onRegisterEmail = vm::registerWithEmail,
                    onGoogleSignIn = vm::signInWithGoogle,
                    onClearError = vm::clearAuthError,
                )
            }

            !state.isProfileLoaded -> {
                FullScreenLoader("Memuat data Moneytor...")
            }

            state.userProfile == null || !state.userProfile!!.onboardingCompleted -> {
                OnboardingScreen(
                    displayName = state.authUser?.displayName.orEmpty(),
                    onComplete = vm::completeOnboarding,
                )
            }

            else -> {
                val summary = state.activePeriodSummary
                val isCurrentPeriod = state.periodOffset == 0

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = when (state.selectedTab) {
                                        MainTab.DASHBOARD -> "Moneytor"
                                        MainTab.HISTORY -> "Riwayat Transaksi"
                                        MainTab.ANALYTICS -> "Analitik"
                                        MainTab.SETTINGS -> "Pengaturan"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                        )
                    },
                    floatingActionButton = {
                        if (state.selectedTab != MainTab.SETTINGS) {
                            FloatingActionButton(
                                onClick = vm::openQuickAdd,
                                shape = RoundedCornerShape(16.dp),
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah transaksi")
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar {
                            MainTab.entries.forEach { tab ->
                                val icon = when (tab) {
                                    MainTab.DASHBOARD -> Icons.Rounded.Dashboard
                                    MainTab.HISTORY -> Icons.Rounded.ReceiptLong
                                    MainTab.ANALYTICS -> Icons.Rounded.BarChart
                                    MainTab.SETTINGS -> Icons.Rounded.Settings
                                }
                                NavigationBarItem(
                                    selected = state.selectedTab == tab,
                                    onClick = { vm.selectTab(tab) },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        when (state.selectedTab) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                summary = summary,
                                isCurrentPeriod = isCurrentPeriod,
                                categories = state.effectiveCategories,
                                rates = state.exchangeRates,
                                onPrevPeriod = { vm.shiftPeriod(-1) },
                                onNextPeriod = { vm.shiftPeriod(1) },
                                onResetPeriod = vm::resetPeriodToCurrent,
                                onOpenBudgetEditor = vm::openBudgetEditor,
                                onOpenAllHistory = { vm.selectTab(MainTab.HISTORY) },
                                onEditTransaction = vm::openEditTransaction,
                            )

                            MainTab.HISTORY -> HistoryScreen(
                                window = summary.window,
                                isCurrentPeriod = isCurrentPeriod,
                                transactions = state.filteredHistoryTransactions,
                                categories = state.effectiveCategories,
                                activeCurrency = state.activeCurrency,
                                rates = state.exchangeRates,
                                searchQuery = state.historySearchQuery,
                                typeFilter = state.historyTypeFilter,
                                categoryFilterId = state.historyCategoryFilterId,
                                onPrevPeriod = { vm.shiftPeriod(-1) },
                                onNextPeriod = { vm.shiftPeriod(1) },
                                onResetPeriod = vm::resetPeriodToCurrent,
                                onSearchChange = vm::updateHistorySearch,
                                onTypeFilterChange = vm::setHistoryTypeFilter,
                                onCategoryFilterChange = vm::setHistoryCategoryFilter,
                                onEditTransaction = vm::openEditTransaction,
                            )

                            MainTab.ANALYTICS -> AnalyticsScreen(
                                summary = summary,
                                trends = state.analyticsTrends,
                                isCurrentPeriod = isCurrentPeriod,
                                onPrevPeriod = { vm.shiftPeriod(-1) },
                                onNextPeriod = { vm.shiftPeriod(1) },
                                onResetPeriod = vm::resetPeriodToCurrent,
                            )

                            MainTab.SETTINGS -> SettingsScreen(
                                profile = state.userProfile,
                                activeCurrency = state.activeCurrency,
                                activeInterval = state.activeInterval,
                                exchangeRates = state.exchangeRates,
                                isRefreshingRates = state.isRefreshingRates,
                                themeMode = state.themeMode,
                                activePeriodLabel = summary.window.label,
                                autoCaptureSupported = state.autoCaptureSupported,
                                autoCapturePermissionGranted = state.autoCapturePermissionGranted,
                                autoCaptureEnabled = state.autoCaptureEnabled,
                                autoCaptureLastSummary = state.autoCaptureLastSummary,
                                onSelectInterval = vm::requestChangeInterval,
                                onSelectCurrency = vm::changeActiveCurrency,
                                onRefreshRates = { vm.loadAndRefreshExchangeRates(force = true) },
                                onToggleAutoCapture = vm::setAutoCaptureEnabled,
                                onOpenNotificationAccess = vm::requestNotificationAccessDialog,
                                onOpenBudgetEditor = vm::openBudgetEditor,
                                onOpenCategoryManager = vm::openCategoryManager,
                                onExportPeriodCsv = { vm.exportCsv(allTransactions = false) },
                                onExportAllCsv = { vm.exportCsv(allTransactions = true) },
                                onSelectTheme = vm::setThemeMode,
                                onSignOut = vm::signOut,
                            )
                        }
                    }
                }

                if (state.showQuickAddSheet) {
                    QuickAddTransactionSheet(
                        activeCurrency = state.activeCurrency,
                        categories = state.effectiveCategories,
                        editing = state.editingTransaction,
                        onDismiss = vm::dismissQuickAdd,
                        onSave = vm::saveTransaction,
                        onDelete = vm::deleteTransaction,
                    )
                }

                if (state.showBudgetEditor) {
                    BudgetEditorSheet(
                        window = summary.window,
                        isPastPeriod = state.periodOffset < 0,
                        activeCurrency = state.activeCurrency,
                        effectiveBudget = summary.effectiveBudget,
                        categories = state.effectiveCategories,
                        onDismiss = vm::dismissBudgetEditor,
                        onSave = vm::saveBudgetsForActivePeriod,
                    )
                }

                if (state.showCategoryManager) {
                    CategoryManagerSheet(
                        categories = state.effectiveCategories,
                        onDismiss = vm::dismissCategoryManager,
                        onSaveCategory = vm::saveCategory,
                        onArchiveCategory = vm::archiveCategory,
                    )
                }

                state.pendingIntervalPrompt?.let { prompt ->
                    IntervalBudgetPromptDialog(
                        prompt = prompt,
                        onDismiss = vm::dismissIntervalPrompt,
                        onConfirm = { amountMinor ->
                            vm.confirmIntervalChangeWithBudget(prompt.targetInterval, amountMinor)
                        },
                    )
                }

                if (state.showAutoCaptureDialog && !state.autoCapturePermissionGranted) {
                    NotificationAccessRequestDialog(
                        onOpenNotificationSettings = vm::openNotificationAccessSettings,
                        onOpenAppDetails = vm::openAppDetailsSettings,
                        onDismiss = vm::dismissNotificationAccessDialog,
                    )
                }
            }
        }
    }
}

@Composable
private fun FullScreenLoader(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun IntervalBudgetPromptDialog(
    prompt: IntervalBudgetPrompt,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val currency = prompt.currencyCode
    var input by remember(prompt) {
        mutableStateOf(
            if (prompt.suggestedOverallMinor > 0L) {
                CurrencyFormatter.minorToEditableString(prompt.suggestedOverallMinor, currency)
            } else {
                ""
            },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Budget untuk ${prompt.targetInterval.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Kamu belum mengatur budget untuk interval ${prompt.targetInterval.label}. " +
                        if (prompt.suggestedOverallMinor > 0L) {
                            "Kami menyarankan nominal prorata berikut (bisa kamu ubah atau kosongkan):"
                        } else {
                            "Masukkan nominal budget awal (atau lewati):"
                        },
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        input = raw.filter {
                            it.isDigit() || (currency.fractionDigits > 0 && (it == '.' || it == ','))
                        }
                    },
                    label = { Text("Budget ${prompt.targetInterval.label} (${currency.code})") },
                    prefix = { Text("${currency.symbol} ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency.fractionDigits > 0) {
                            KeyboardType.Decimal
                        } else {
                            KeyboardType.Number
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = CurrencyFormatter.parseToMinor(input, currency) ?: 0L
                onConfirm(parsed)
            }) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun NotificationAccessRequestDialog(
    onOpenNotificationSettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Aktifkan Auto-Catat Transaksi?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Moneytor bisa otomatis mencatat pemasukan & pengeluaran dari notifikasi transfer/transaksi berhasil (BCA mobile, myBCA, blu, Mandiri, Gojek, GoPay, Shopee, ShopeePay, OVO, DANA).",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Cara mengaktifkan:",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = "1. Ketuk \"Buka Pengaturan\" di bawah.\n" +
                                "2. Pilih Moneytor lalu aktifkan Izinkan akses notifikasi.\n" +
                                "3. Jika tombol terkunci (Android 13+), ketuk \"Info Aplikasi\" → ikon ⋮ kanan atas → Izinkan pengaturan terbatas.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenAppDetails,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Buka Info Aplikasi (jika terkunci)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenNotificationSettings,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Buka Pengaturan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Nanti Saja")
            }
        },
    )
}
