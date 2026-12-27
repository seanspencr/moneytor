package com.diggeysoft.moneytor.domain.gateway

import com.diggeysoft.moneytor.domain.model.AuthUser
import com.diggeysoft.moneytor.domain.model.BudgetConfig
import com.diggeysoft.moneytor.domain.model.BudgetSnapshot
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.ThemeMode
import com.diggeysoft.moneytor.domain.model.TrackingInterval
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf

interface AuthGateway {
    val currentUser: StateFlow<AuthUser?>
    val isAuthReady: StateFlow<Boolean>
    val supportsGoogleSignIn: Boolean

    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser>
    suspend fun registerWithEmail(displayName: String, email: String, password: String): Result<AuthUser>
    suspend fun signInWithGoogle(): Result<AuthUser>
    suspend fun signOut()
}

interface FinanceGateway {
    fun observeUserProfile(uid: String): Flow<UserProfile?>
    suspend fun saveUserProfile(profile: UserProfile): Result<Unit>

    fun observeCategories(uid: String): Flow<List<Category>>
    suspend fun seedDefaultCategoriesIfEmpty(uid: String, defaults: List<Category>): Result<Unit>
    suspend fun upsertCategory(uid: String, category: Category): Result<Unit>

    fun observeBudgetConfigs(uid: String): Flow<Map<TrackingInterval, BudgetConfig>>
    suspend fun saveBudgetConfig(uid: String, config: BudgetConfig): Result<Unit>

    fun observeBudgetSnapshots(uid: String): Flow<Map<String, BudgetSnapshot>>
    suspend fun saveBudgetSnapshot(uid: String, snapshot: BudgetSnapshot): Result<Unit>

    fun observeTransactions(uid: String): Flow<List<TransactionRecord>>
    suspend fun addTransaction(uid: String, transaction: TransactionRecord): Result<Unit>
    suspend fun updateTransaction(uid: String, transaction: TransactionRecord): Result<Unit>
    suspend fun deleteTransaction(uid: String, transactionId: String): Result<Unit>
}

interface ExchangeRateGateway {
    suspend fun fetchLatestUsdRates(): Result<ExchangeRates>
}

interface LocalPreferencesGateway {
    val themeMode: StateFlow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun loadCachedExchangeRates(): ExchangeRates?
    suspend fun saveCachedExchangeRates(rates: ExchangeRates)
}

interface CsvExporter {
    suspend fun exportCsv(fileName: String, csvContent: String): Result<String>
}

interface AutoCaptureGateway {
    val isSupported: Boolean
    val isPermissionGranted: StateFlow<Boolean>
    val isEnabled: StateFlow<Boolean>
    val lastCapturedSummary: StateFlow<String?>
    val hasDismissedPrompt: StateFlow<Boolean>

    fun refreshPermissionStatus()
    fun openNotificationAccessSettings()
    fun openAppDetailsSettings()
    suspend fun setEnabled(enabled: Boolean)
    suspend fun markPromptDismissed()
}

data class PlatformDependencies(
    val authGateway: AuthGateway,
    val financeGateway: FinanceGateway,
    val exchangeRateGateway: ExchangeRateGateway,
    val localPreferences: LocalPreferencesGateway,
    val csvExporter: CsvExporter,
    val autoCaptureGateway: AutoCaptureGateway = StubAutoCaptureGateway(),
)

/**
 * Lightweight stub dependencies for previews and not-yet-wired targets (Web / iOS).
 */
fun stubPlatformDependencies(): PlatformDependencies = PlatformDependencies(
    authGateway = StubAuthGateway(),
    financeGateway = StubFinanceGateway(),
    exchangeRateGateway = StubExchangeRateGateway(),
    localPreferences = StubLocalPreferencesGateway(),
    csvExporter = StubCsvExporter(),
    autoCaptureGateway = StubAutoCaptureGateway(),
)

private class StubAuthGateway : AuthGateway {
    private val _currentUser = MutableStateFlow<AuthUser?>(null)
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()
    override val isAuthReady: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
    override val supportsGoogleSignIn: Boolean = false

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> =
        Result.failure(IllegalStateException("Firebase Auth belum diintegrasikan pada platform ini."))

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
    ): Result<AuthUser> =
        Result.failure(IllegalStateException("Firebase Auth belum diintegrasikan pada platform ini."))

    override suspend fun signInWithGoogle(): Result<AuthUser> =
        Result.failure(IllegalStateException("Google Sign-In belum diintegrasikan pada platform ini."))

    override suspend fun signOut() {
        _currentUser.value = null
    }
}

private class StubFinanceGateway : FinanceGateway {
    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flowOf(null)
    override suspend fun saveUserProfile(profile: UserProfile): Result<Unit> = Result.success(Unit)
    override fun observeCategories(uid: String): Flow<List<Category>> = flowOf(emptyList())
    override suspend fun seedDefaultCategoriesIfEmpty(uid: String, defaults: List<Category>): Result<Unit> = Result.success(Unit)
    override suspend fun upsertCategory(uid: String, category: Category): Result<Unit> = Result.success(Unit)
    override fun observeBudgetConfigs(uid: String): Flow<Map<TrackingInterval, BudgetConfig>> = flowOf(emptyMap())
    override suspend fun saveBudgetConfig(uid: String, config: BudgetConfig): Result<Unit> = Result.success(Unit)
    override fun observeBudgetSnapshots(uid: String): Flow<Map<String, BudgetSnapshot>> = flowOf(emptyMap())
    override suspend fun saveBudgetSnapshot(uid: String, snapshot: BudgetSnapshot): Result<Unit> = Result.success(Unit)
    override fun observeTransactions(uid: String): Flow<List<TransactionRecord>> = flowOf(emptyList())
    override suspend fun addTransaction(uid: String, transaction: TransactionRecord): Result<Unit> = Result.success(Unit)
    override suspend fun updateTransaction(uid: String, transaction: TransactionRecord): Result<Unit> = Result.success(Unit)
    override suspend fun deleteTransaction(uid: String, transactionId: String): Result<Unit> = Result.success(Unit)
}

private class StubExchangeRateGateway : ExchangeRateGateway {
    override suspend fun fetchLatestUsdRates(): Result<ExchangeRates> =
        Result.success(ExchangeRates.fallback())
}

private class StubLocalPreferencesGateway : LocalPreferencesGateway {
    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    private var cached: ExchangeRates? = null

    override suspend fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    override suspend fun loadCachedExchangeRates(): ExchangeRates? = cached
    override suspend fun saveCachedExchangeRates(rates: ExchangeRates) {
        cached = rates
    }
}

private class StubCsvExporter : CsvExporter {
    override suspend fun exportCsv(fileName: String, csvContent: String): Result<String> =
        Result.failure(IllegalStateException("Export CSV belum diintegrasikan pada platform ini."))
}

class StubAutoCaptureGateway : AutoCaptureGateway {
    override val isSupported: Boolean = false
    override val isPermissionGranted: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val isEnabled: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val lastCapturedSummary: StateFlow<String?> = MutableStateFlow(null).asStateFlow()
    override val hasDismissedPrompt: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
    override fun refreshPermissionStatus() = Unit
    override fun openNotificationAccessSettings() = Unit
    override fun openAppDetailsSettings() = Unit
    override suspend fun setEnabled(enabled: Boolean) = Unit
    override suspend fun markPromptDismissed() = Unit
}
