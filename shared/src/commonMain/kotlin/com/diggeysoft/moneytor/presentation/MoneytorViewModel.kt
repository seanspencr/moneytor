package com.diggeysoft.moneytor.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diggeysoft.moneytor.domain.analytics.BudgetSummaryCalculator
import com.diggeysoft.moneytor.domain.analytics.PeriodSummary
import com.diggeysoft.moneytor.domain.analytics.PeriodTrendPoint
import com.diggeysoft.moneytor.domain.csv.CsvBuilder
import com.diggeysoft.moneytor.domain.currency.CurrencyConverter
import com.diggeysoft.moneytor.domain.gateway.PlatformDependencies
import com.diggeysoft.moneytor.domain.model.AuthUser
import com.diggeysoft.moneytor.domain.model.BudgetConfig
import com.diggeysoft.moneytor.domain.model.BudgetSnapshot
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.DefaultCategories
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.ThemeMode
import com.diggeysoft.moneytor.domain.model.TrackingInterval
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.model.UserProfile
import com.diggeysoft.moneytor.domain.time.PeriodCalculator
import com.diggeysoft.moneytor.domain.time.PeriodWindow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.time.Clock

enum class MainTab(val label: String) {
    DASHBOARD("Dashboard"),
    HISTORY("History"),
    ANALYTICS("Analytics"),
    SETTINGS("Settings"),
}

data class IntervalBudgetPrompt(
    val targetInterval: TrackingInterval,
    val suggestedOverallMinor: Long,
    val currencyCode: CurrencyCode,
)

data class MoneytorUiState(
    val isAuthReady: Boolean = false,
    val isProfileLoaded: Boolean = false,
    val authUser: AuthUser? = null,
    val supportsGoogleSignIn: Boolean = true,
    val authBusy: Boolean = false,
    val authError: String? = null,
    val userProfile: UserProfile? = null,
    val categories: List<Category> = emptyList(),
    val budgetConfigs: Map<TrackingInterval, BudgetConfig> = emptyMap(),
    val budgetSnapshots: Map<String, BudgetSnapshot> = emptyMap(),
    val transactions: List<TransactionRecord> = emptyList(),
    val exchangeRates: ExchangeRates = ExchangeRates.fallback(),
    val isRefreshingRates: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val selectedTab: MainTab = MainTab.DASHBOARD,
    val periodOffset: Int = 0,
    val historySearchQuery: String = "",
    val historyTypeFilter: TransactionType? = null,
    val historyCategoryFilterId: String? = null,
    val showQuickAddSheet: Boolean = false,
    val editingTransaction: TransactionRecord? = null,
    val showBudgetEditor: Boolean = false,
    val showCategoryManager: Boolean = false,
    val pendingIntervalPrompt: IntervalBudgetPrompt? = null,
    val autoCaptureSupported: Boolean = false,
    val autoCapturePermissionGranted: Boolean = false,
    val autoCaptureEnabled: Boolean = false,
    val autoCaptureLastSummary: String? = null,
    val autoCapturePromptDismissed: Boolean = false,
    val showAutoCaptureDialog: Boolean = false,
    val snackbarMessage: String? = null,
) {
    val activeCurrency: CurrencyCode
        get() = userProfile?.activeCurrency ?: CurrencyCode.IDR

    val activeInterval: TrackingInterval
        get() = userProfile?.activeInterval ?: TrackingInterval.MONTHLY

    val activeWindow: PeriodWindow
        get() {
            val base = PeriodCalculator.periodForEpoch(
                interval = activeInterval,
                epochMs = Clock.System.now().toEpochMilliseconds(),
            )
            return PeriodCalculator.shift(base, periodOffset)
        }

    val effectiveCategories: List<Category>
        get() = categories.ifEmpty { DefaultCategories.all }

    val activePeriodSummary: PeriodSummary
        get() = BudgetSummaryCalculator.computePeriodSummary(
            window = activeWindow,
            activeCurrency = activeCurrency,
            allTransactions = transactions,
            categories = effectiveCategories,
            configs = budgetConfigs,
            snapshots = budgetSnapshots,
            rates = exchangeRates,
        )

    val analyticsTrends: List<PeriodTrendPoint>
        get() = BudgetSummaryCalculator.computeTrends(
            anchorWindow = activeWindow,
            activeCurrency = activeCurrency,
            allTransactions = transactions,
            rates = exchangeRates,
        )

    val visibleCategories: List<Category>
        get() = effectiveCategories.filter { !it.isArchived }.sortedBy { it.sortOrder }

    val filteredHistoryTransactions: List<TransactionRecord>
        get() {
            val query = historySearchQuery.trim()
            val catMap = effectiveCategories.associateBy { it.id }
            return activePeriodSummary.periodTransactions.filter { tx ->
                val matchesType = historyTypeFilter == null || tx.type == historyTypeFilter
                val matchesCat = historyCategoryFilterId == null || tx.categoryId == historyCategoryFilterId
                val matchesQuery = query.isEmpty() ||
                    tx.note.contains(query, ignoreCase = true) ||
                    (catMap[tx.categoryId]?.name?.contains(query, ignoreCase = true) == true)
                matchesType && matchesCat && matchesQuery
            }
        }
}

class MoneytorViewModel(
    private val deps: PlatformDependencies,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MoneytorUiState(
            supportsGoogleSignIn = deps.authGateway.supportsGoogleSignIn,
            autoCaptureSupported = deps.autoCaptureGateway.isSupported,
        ),
    )
    val uiState: StateFlow<MoneytorUiState> = _uiState.asStateFlow()

    private var userDataJob: Job? = null
    private var autoSeededUid: String? = null

    init {
        observeTheme()
        observeAutoCapture()
        loadAndRefreshExchangeRates(force = false)
        observeAuth()
    }

    private fun observeAutoCapture() {
        viewModelScope.launch {
            combine(
                deps.autoCaptureGateway.isPermissionGranted,
                deps.autoCaptureGateway.isEnabled,
                deps.autoCaptureGateway.lastCapturedSummary,
                deps.autoCaptureGateway.hasDismissedPrompt,
            ) { granted, enabled, lastSummary, dismissed ->
                AutoCaptureStateBundle(granted, enabled, lastSummary, dismissed)
            }.collect { bundle ->
                _uiState.update { current ->
                    val shouldAutoShow = current.autoCaptureSupported &&
                        !bundle.granted &&
                        !bundle.dismissed &&
                        current.userProfile?.onboardingCompleted == true
                    current.copy(
                        autoCapturePermissionGranted = bundle.granted,
                        autoCaptureEnabled = bundle.enabled,
                        autoCaptureLastSummary = bundle.lastSummary,
                        autoCapturePromptDismissed = bundle.dismissed,
                        showAutoCaptureDialog = if (bundle.granted) {
                            false
                        } else {
                            current.showAutoCaptureDialog || shouldAutoShow
                        },
                    )
                }
            }
        }
    }

    private data class AutoCaptureStateBundle(
        val granted: Boolean,
        val enabled: Boolean,
        val lastSummary: String?,
        val dismissed: Boolean,
    )

    private fun observeTheme() {
        viewModelScope.launch {
            deps.localPreferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
    }

    private fun observeAuth() {
        viewModelScope.launch {
            combine(
                deps.authGateway.isAuthReady,
                deps.authGateway.currentUser,
            ) { ready, user -> ready to user }.collect { (ready, user) ->
                val previousUid = _uiState.value.authUser?.uid
                _uiState.update {
                    it.copy(
                        isAuthReady = ready,
                        authUser = user,
                        authError = if (user != null) null else it.authError,
                    )
                }
                if (user == null) {
                    userDataJob?.cancel()
                    userDataJob = null
                    _uiState.update {
                        it.copy(
                            isProfileLoaded = false,
                            userProfile = null,
                            categories = emptyList(),
                            budgetConfigs = emptyMap(),
                            budgetSnapshots = emptyMap(),
                            transactions = emptyList(),
                            periodOffset = 0,
                            showQuickAddSheet = false,
                            editingTransaction = null,
                            showBudgetEditor = false,
                            showCategoryManager = false,
                            pendingIntervalPrompt = null,
                        )
                    }
                } else if (user.uid != previousUid) {
                    subscribeUserData(user)
                }
            }
        }
    }

    private fun subscribeUserData(user: AuthUser) {
        userDataJob?.cancel()
        _uiState.update { it.copy(isProfileLoaded = false) }
        userDataJob = viewModelScope.launch {
            combine(
                deps.financeGateway.observeUserProfile(user.uid),
                deps.financeGateway.observeCategories(user.uid).onStart { emit(emptyList()) },
                deps.financeGateway.observeBudgetConfigs(user.uid).onStart { emit(emptyMap()) },
                deps.financeGateway.observeBudgetSnapshots(user.uid).onStart { emit(emptyMap()) },
                deps.financeGateway.observeTransactions(user.uid).onStart { emit(emptyList()) },
            ) { profile, categories, configs, snapshots, txs ->
                UserDataBundle(profile, categories, configs, snapshots, txs)
            }.collect { bundle ->
                _uiState.update { current ->
                    val shouldPromptNotif = current.autoCaptureSupported &&
                        !current.autoCapturePermissionGranted &&
                        !current.autoCapturePromptDismissed &&
                        bundle.profile?.onboardingCompleted == true
                    current.copy(
                        isProfileLoaded = true,
                        userProfile = bundle.profile,
                        categories = bundle.categories,
                        budgetConfigs = bundle.configs,
                        budgetSnapshots = bundle.snapshots,
                        transactions = bundle.transactions,
                        showAutoCaptureDialog = current.showAutoCaptureDialog || shouldPromptNotif,
                    )
                }
                if (bundle.profile?.onboardingCompleted == true &&
                    bundle.categories.isEmpty() &&
                    autoSeededUid != user.uid
                ) {
                    autoSeededUid = user.uid
                    launch {
                        deps.financeGateway.seedDefaultCategoriesIfEmpty(
                            user.uid,
                            DefaultCategories.all,
                        )
                    }
                }
            }
        }
    }

    private data class UserDataBundle(
        val profile: UserProfile?,
        val categories: List<Category>,
        val configs: Map<TrackingInterval, BudgetConfig>,
        val snapshots: Map<String, BudgetSnapshot>,
        val transactions: List<TransactionRecord>,
    )

    // --- Auth actions ---

    fun signInWithEmail(email: String, password: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.length < 6) {
            _uiState.update { it.copy(authError = "Masukkan email valid dan password minimal 6 karakter.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            val result = deps.authGateway.signInWithEmail(cleanEmail, password)
            _uiState.update {
                it.copy(
                    authBusy = false,
                    authError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun registerWithEmail(displayName: String, email: String, password: String) {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim()
        if (cleanName.isBlank()) {
            _uiState.update { it.copy(authError = "Nama tampilan wajib diisi.") }
            return
        }
        if (cleanEmail.isBlank() || password.length < 6) {
            _uiState.update { it.copy(authError = "Masukkan email valid dan password minimal 6 karakter.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            val result = deps.authGateway.registerWithEmail(cleanName, cleanEmail, password)
            _uiState.update {
                it.copy(
                    authBusy = false,
                    authError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            val result = deps.authGateway.signInWithGoogle()
            _uiState.update {
                it.copy(
                    authBusy = false,
                    authError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            deps.authGateway.signOut()
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    // --- Onboarding ---

    fun completeOnboarding(
        currency: CurrencyCode,
        interval: TrackingInterval,
        initialBudgetMinor: Long,
    ) {
        val user = _uiState.value.authUser ?: return
        viewModelScope.launch {
            val now = nowMs()
            val profile = UserProfile(
                uid = user.uid,
                displayName = user.displayName.ifBlank { user.email.substringBefore("@") },
                email = user.email,
                activeCurrency = currency,
                activeInterval = interval,
                onboardingCompleted = true,
                createdAtEpochMs = _uiState.value.userProfile?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
            )
            deps.financeGateway.saveUserProfile(profile).onFailure {
                showSnackbar("Gagal menyimpan profil: ${it.message}")
                return@launch
            }
            deps.financeGateway.seedDefaultCategoriesIfEmpty(user.uid, DefaultCategories.all)

            if (initialBudgetMinor > 0L) {
                val config = BudgetConfig(
                    interval = interval,
                    overallLimitMinor = initialBudgetMinor,
                    currencyCode = currency,
                    categoryLimits = emptyMap(),
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetConfig(user.uid, config)

                val period = PeriodCalculator.periodForEpoch(interval, now)
                val snapshot = BudgetSnapshot(
                    periodKey = period.periodKey,
                    interval = interval,
                    overallLimitMinor = initialBudgetMinor,
                    currencyCode = currency,
                    categoryLimits = emptyMap(),
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetSnapshot(user.uid, snapshot)
            }
        }
    }

    // --- Navigation & Filters ---

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun shiftPeriod(delta: Int) {
        _uiState.update { it.copy(periodOffset = it.periodOffset + delta) }
    }

    fun resetPeriodToCurrent() {
        _uiState.update { it.copy(periodOffset = 0) }
    }

    fun updateHistorySearch(query: String) {
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun setHistoryTypeFilter(type: TransactionType?) {
        _uiState.update { it.copy(historyTypeFilter = type) }
    }

    fun setHistoryCategoryFilter(categoryId: String?) {
        _uiState.update { it.copy(historyCategoryFilterId = categoryId) }
    }

    // --- Quick Add / Edit Transaction ---

    fun openQuickAdd() {
        _uiState.update { it.copy(showQuickAddSheet = true, editingTransaction = null) }
    }

    fun openEditTransaction(tx: TransactionRecord) {
        _uiState.update { it.copy(showQuickAddSheet = true, editingTransaction = tx) }
    }

    fun dismissQuickAdd() {
        _uiState.update { it.copy(showQuickAddSheet = false, editingTransaction = null) }
    }

    fun saveTransaction(
        type: TransactionType,
        amountMinor: Long,
        categoryId: String,
        note: String,
        occurredAtEpochMs: Long,
    ) {
        val state = _uiState.value
        val uid = state.authUser?.uid ?: return
        if (amountMinor <= 0L) {
            showSnackbar("Nominal harus lebih besar dari 0.")
            return
        }
        val cleanNote = note.trim().take(200)
        val now = nowMs()
        val editing = state.editingTransaction

        viewModelScope.launch {
            val result = if (editing == null) {
                val tx = TransactionRecord(
                    id = generateId("tx"),
                    type = type,
                    amountMinor = amountMinor,
                    currencyCode = state.activeCurrency,
                    categoryId = categoryId,
                    note = cleanNote,
                    occurredAtEpochMs = occurredAtEpochMs,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.addTransaction(uid, tx)
            } else {
                val updated = editing.copy(
                    type = type,
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    note = cleanNote,
                    occurredAtEpochMs = occurredAtEpochMs,
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.updateTransaction(uid, updated)
            }

            result.onSuccess {
                _uiState.update { it.copy(showQuickAddSheet = false, editingTransaction = null) }
                showSnackbar(if (editing == null) "Transaksi dicatat" else "Transaksi diperbarui")
            }.onFailure { err ->
                showSnackbar("Gagal menyimpan transaksi: ${err.message}")
            }
        }
    }

    fun deleteTransaction(txId: String) {
        val uid = _uiState.value.authUser?.uid ?: return
        viewModelScope.launch {
            deps.financeGateway.deleteTransaction(uid, txId).onSuccess {
                _uiState.update { it.copy(showQuickAddSheet = false, editingTransaction = null) }
                showSnackbar("Transaksi dihapus")
            }.onFailure { err ->
                showSnackbar("Gagal menghapus transaksi: ${err.message}")
            }
        }
    }

    // --- Budgets & Interval Switching ---

    fun openBudgetEditor() {
        _uiState.update { it.copy(showBudgetEditor = true) }
    }

    fun dismissBudgetEditor() {
        _uiState.update { it.copy(showBudgetEditor = false) }
    }

    fun saveBudgetsForActivePeriod(
        overallLimitMinor: Long,
        categoryLimits: Map<String, Long>,
    ) {
        val state = _uiState.value
        val uid = state.authUser?.uid ?: return
        val now = nowMs()
        val activeInterval = state.activeInterval
        val activeCurrency = state.activeCurrency
        val sanitizedCategoryLimits = categoryLimits.filterValues { it > 0L }
        val activeWindow = state.activeWindow

        viewModelScope.launch {
            val snapshot = BudgetSnapshot(
                periodKey = activeWindow.periodKey,
                interval = activeInterval,
                overallLimitMinor = overallLimitMinor.coerceAtLeast(0L),
                currencyCode = activeCurrency,
                categoryLimits = sanitizedCategoryLimits,
                updatedAtEpochMs = now,
            )
            val snapRes = deps.financeGateway.saveBudgetSnapshot(uid, snapshot)

            // When editing the current or future period, also update the default interval template.
            if (state.periodOffset >= 0) {
                val config = BudgetConfig(
                    interval = activeInterval,
                    overallLimitMinor = overallLimitMinor.coerceAtLeast(0L),
                    currencyCode = activeCurrency,
                    categoryLimits = sanitizedCategoryLimits,
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetConfig(uid, config)
            }

            snapRes.onSuccess {
                _uiState.update { it.copy(showBudgetEditor = false) }
                showSnackbar("Budget ${activeWindow.label} disimpan")
            }.onFailure {
                showSnackbar("Gagal menyimpan budget: ${it.message}")
            }
        }
    }

    fun requestChangeInterval(targetInterval: TrackingInterval) {
        val state = _uiState.value
        val profile = state.userProfile ?: return
        if (profile.activeInterval == targetInterval) return

        val existingConfig = state.budgetConfigs[targetInterval]
        if (existingConfig == null || existingConfig.overallLimitMinor <= 0L) {
            val currentBudget = state.activePeriodSummary.effectiveBudget.overallLimitMinor
            val suggested = PeriodCalculator.prorateBudget(
                amountMinor = currentBudget,
                from = profile.activeInterval,
                to = targetInterval,
            )
            _uiState.update {
                it.copy(
                    pendingIntervalPrompt = IntervalBudgetPrompt(
                        targetInterval = targetInterval,
                        suggestedOverallMinor = suggested,
                        currencyCode = state.activeCurrency,
                    ),
                )
            }
        } else {
            applyIntervalChange(targetInterval, newOverallMinor = null)
        }
    }

    fun dismissIntervalPrompt() {
        _uiState.update { it.copy(pendingIntervalPrompt = null) }
    }

    fun confirmIntervalChangeWithBudget(targetInterval: TrackingInterval, overallLimitMinor: Long) {
        applyIntervalChange(targetInterval, newOverallMinor = overallLimitMinor)
    }

    private fun applyIntervalChange(targetInterval: TrackingInterval, newOverallMinor: Long?) {
        val state = _uiState.value
        val profile = state.userProfile ?: return
        val uid = state.authUser?.uid ?: return
        val now = nowMs()

        viewModelScope.launch {
            val updatedProfile = profile.copy(
                activeInterval = targetInterval,
                updatedAtEpochMs = now,
            )
            deps.financeGateway.saveUserProfile(updatedProfile).onFailure {
                showSnackbar("Gagal mengubah interval: ${it.message}")
                return@launch
            }

            if (newOverallMinor != null && newOverallMinor > 0L) {
                val config = BudgetConfig(
                    interval = targetInterval,
                    overallLimitMinor = newOverallMinor,
                    currencyCode = state.activeCurrency,
                    categoryLimits = emptyMap(),
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetConfig(uid, config)

                val period = PeriodCalculator.periodForEpoch(targetInterval, now)
                val snapshot = BudgetSnapshot(
                    periodKey = period.periodKey,
                    interval = targetInterval,
                    overallLimitMinor = newOverallMinor,
                    currencyCode = state.activeCurrency,
                    categoryLimits = emptyMap(),
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetSnapshot(uid, snapshot)
            }

            _uiState.update {
                it.copy(
                    periodOffset = 0,
                    pendingIntervalPrompt = null,
                )
            }
            showSnackbar("Interval diubah ke ${targetInterval.label}")
        }
    }

    // --- Currency Switching & Exchange Rates ---

    fun changeActiveCurrency(newCurrency: CurrencyCode) {
        val state = _uiState.value
        val profile = state.userProfile ?: return
        val uid = state.authUser?.uid ?: return
        if (profile.activeCurrency == newCurrency) return
        val now = nowMs()
        val rates = state.exchangeRates

        viewModelScope.launch {
            val updatedProfile = profile.copy(
                activeCurrency = newCurrency,
                updatedAtEpochMs = now,
            )
            deps.financeGateway.saveUserProfile(updatedProfile).onFailure {
                showSnackbar("Gagal mengubah mata uang: ${it.message}")
                return@launch
            }

            // Convert stored budget configs to the new active currency so user sees & edits in new currency.
            for ((_, config) in state.budgetConfigs) {
                val convertedConfig = config.copy(
                    overallLimitMinor = CurrencyConverter.convertMinor(
                        config.overallLimitMinor,
                        config.currencyCode,
                        newCurrency,
                        rates,
                    ),
                    categoryLimits = config.categoryLimits.mapValues { (_, v) ->
                        CurrencyConverter.convertMinor(v, config.currencyCode, newCurrency, rates)
                    },
                    currencyCode = newCurrency,
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetConfig(uid, convertedConfig)
            }

            // Also convert current active period snapshot if present.
            val currentWindow = state.activeWindow
            val currentSnap = state.budgetSnapshots[currentWindow.periodKey]
            if (currentSnap != null) {
                val convertedSnap = currentSnap.copy(
                    overallLimitMinor = CurrencyConverter.convertMinor(
                        currentSnap.overallLimitMinor,
                        currentSnap.currencyCode,
                        newCurrency,
                        rates,
                    ),
                    categoryLimits = currentSnap.categoryLimits.mapValues { (_, v) ->
                        CurrencyConverter.convertMinor(v, currentSnap.currencyCode, newCurrency, rates)
                    },
                    currencyCode = newCurrency,
                    updatedAtEpochMs = now,
                )
                deps.financeGateway.saveBudgetSnapshot(uid, convertedSnap)
            }

            showSnackbar("Mata uang diubah ke ${newCurrency.code} (${newCurrency.symbol})")
        }
    }

    fun loadAndRefreshExchangeRates(force: Boolean) {
        viewModelScope.launch {
            val now = nowMs()
            val cached = deps.localPreferences.loadCachedExchangeRates()
            if (cached != null) {
                _uiState.update { it.copy(exchangeRates = cached) }
                val isFresh = (now - cached.fetchedAtEpochMs) < ExchangeRates.CACHE_TTL_MS
                if (!force && isFresh && !cached.isFallback) {
                    return@launch
                }
            }

            _uiState.update { it.copy(isRefreshingRates = true) }
            deps.exchangeRateGateway.fetchLatestUsdRates()
                .onSuccess { latest ->
                    deps.localPreferences.saveCachedExchangeRates(latest)
                    _uiState.update { it.copy(exchangeRates = latest, isRefreshingRates = false) }
                    if (force) {
                        showSnackbar("Kurs diperbarui (${latest.lastUpdatedDate})")
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isRefreshingRates = false) }
                    if (force) {
                        showSnackbar("Gagal memperbarui kurs, memakai cache lokal")
                    }
                }
        }
    }

    // --- Categories CRUD (Soft-Delete) ---

    fun openCategoryManager() {
        _uiState.update { it.copy(showCategoryManager = true) }
    }

    fun dismissCategoryManager() {
        _uiState.update { it.copy(showCategoryManager = false) }
    }

    fun saveCategory(
        existingId: String?,
        name: String,
        type: TransactionType,
        iconKey: String,
        colorHex: Long,
    ) {
        val state = _uiState.value
        val uid = state.authUser?.uid ?: return
        val cleanName = name.trim().take(50)
        if (cleanName.isBlank()) {
            showSnackbar("Nama kategori tidak boleh kosong.")
            return
        }
        val existing = existingId?.let { id -> state.categories.firstOrNull { it.id == id } }
        val nextSortOrder = (state.categories.maxOfOrNull { it.sortOrder } ?: 0) + 1
        val category = Category(
            id = existing?.id ?: generateId("cat"),
            name = cleanName,
            type = existing?.type ?: type,
            iconKey = iconKey,
            colorHex = colorHex,
            isDefault = existing?.isDefault ?: false,
            isArchived = false,
            sortOrder = existing?.sortOrder ?: nextSortOrder,
        )
        viewModelScope.launch {
            deps.financeGateway.upsertCategory(uid, category)
                .onSuccess { showSnackbar("Kategori \"$cleanName\" disimpan") }
                .onFailure { showSnackbar("Gagal menyimpan kategori: ${it.message}") }
        }
    }

    fun archiveCategory(category: Category) {
        val uid = _uiState.value.authUser?.uid ?: return
        viewModelScope.launch {
            val archived = category.copy(isArchived = true)
            deps.financeGateway.upsertCategory(uid, archived)
                .onSuccess { showSnackbar("Kategori \"${category.name}\" diarsipkan") }
                .onFailure { showSnackbar("Gagal mengarsipkan kategori: ${it.message}") }
        }
    }

    // --- Auto-Capture Notifications ---

    fun requestNotificationAccessDialog() {
        _uiState.update { it.copy(showAutoCaptureDialog = true) }
    }

    fun dismissNotificationAccessDialog() {
        viewModelScope.launch {
            deps.autoCaptureGateway.markPromptDismissed()
            _uiState.update { it.copy(showAutoCaptureDialog = false, autoCapturePromptDismissed = true) }
        }
    }

    fun openNotificationAccessSettings() {
        deps.autoCaptureGateway.openNotificationAccessSettings()
    }

    fun openAppDetailsSettings() {
        deps.autoCaptureGateway.openAppDetailsSettings()
    }

    fun setAutoCaptureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            deps.autoCaptureGateway.setEnabled(enabled)
            if (enabled && !_uiState.value.autoCapturePermissionGranted) {
                _uiState.update { it.copy(showAutoCaptureDialog = true) }
            }
        }
    }

    // --- Theme & Export CSV ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            deps.localPreferences.setThemeMode(mode)
        }
    }

    fun exportCsv(allTransactions: Boolean) {
        val state = _uiState.value
        val list = if (allTransactions) {
            state.transactions
        } else {
            state.activePeriodSummary.periodTransactions
        }
        if (list.isEmpty()) {
            showSnackbar("Tidak ada transaksi untuk diekspor.")
            return
        }
        val fileName = if (allTransactions) {
            "moneytor_all_${state.activeCurrency.code.lowercase()}.csv"
        } else {
            "moneytor_${state.activeWindow.periodKey}_${state.activeCurrency.code.lowercase()}.csv"
        }
        val csv = CsvBuilder.buildTransactionsCsv(
            transactions = list,
            categories = state.categories,
            activeCurrency = state.activeCurrency,
            rates = state.exchangeRates,
        )
        viewModelScope.launch {
            deps.csvExporter.exportCsv(fileName, csv)
                .onSuccess { message -> showSnackbar(message) }
                .onFailure { err -> showSnackbar("Gagal ekspor CSV: ${err.message}") }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    private fun generateId(prefix: String): String {
        val ts = nowMs().toString(36)
        val rand = Random.nextInt(100_000, 999_999).toString(36)
        return "${prefix}_${ts}_$rand"
    }
}
