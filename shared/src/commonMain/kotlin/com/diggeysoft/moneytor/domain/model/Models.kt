package com.diggeysoft.moneytor.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class CurrencyCode(
    val code: String,
    val symbol: String,
    val displayName: String,
    val fractionDigits: Int,
    val defaultPerUsd: Double,
) {
    IDR(
        code = "IDR",
        symbol = "Rp",
        displayName = "Indonesian Rupiah",
        fractionDigits = 0,
        defaultPerUsd = 16200.0,
    ),
    USD(
        code = "USD",
        symbol = "$",
        displayName = "US Dollar",
        fractionDigits = 2,
        defaultPerUsd = 1.0,
    ),
    JPY(
        code = "JPY",
        symbol = "¥",
        displayName = "Japanese Yen",
        fractionDigits = 0,
        defaultPerUsd = 155.0,
    ),
    TWD(
        code = "TWD",
        symbol = "NT$",
        displayName = "New Taiwan Dollar",
        fractionDigits = 0,
        defaultPerUsd = 32.5,
    );

    val minorUnitScale: Long
        get() = if (fractionDigits == 2) 100L else 1L

    companion object {
        fun fromCode(code: String?): CurrencyCode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: IDR
    }
}

@Serializable
enum class TrackingInterval(val key: String, val label: String) {
    WEEKLY("WEEKLY", "Weekly"),
    MONTHLY("MONTHLY", "Monthly"),
    YEARLY("YEARLY", "Yearly");

    companion object {
        fun fromKey(key: String?): TrackingInterval =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MONTHLY
    }
}

@Serializable
enum class TransactionType(val key: String, val label: String) {
    EXPENSE("EXPENSE", "Expense"),
    INCOME("INCOME", "Income");

    companion object {
        fun fromKey(key: String?): TransactionType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: EXPENSE
    }
}

@Serializable
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String,
)

data class UserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val activeCurrency: CurrencyCode = CurrencyCode.IDR,
    val activeInterval: TrackingInterval = TrackingInterval.MONTHLY,
    val onboardingCompleted: Boolean = false,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

data class Category(
    val id: String,
    val name: String,
    val type: TransactionType,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

data class TransactionRecord(
    val id: String,
    val type: TransactionType,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val categoryId: String,
    val note: String,
    val occurredAtEpochMs: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

data class BudgetConfig(
    val interval: TrackingInterval,
    val overallLimitMinor: Long,
    val currencyCode: CurrencyCode,
    val categoryLimits: Map<String, Long> = emptyMap(),
    val updatedAtEpochMs: Long,
)

data class BudgetSnapshot(
    val periodKey: String,
    val interval: TrackingInterval,
    val overallLimitMinor: Long,
    val currencyCode: CurrencyCode,
    val categoryLimits: Map<String, Long> = emptyMap(),
    val updatedAtEpochMs: Long,
)

@Serializable
data class ExchangeRates(
    val ratesPerUsd: Map<CurrencyCode, Double>,
    val lastUpdatedDate: String,
    val fetchedAtEpochMs: Long,
    val isFallback: Boolean = false,
) {
    companion object {
        const val CACHE_TTL_MS: Long = 24L * 60L * 60L * 1000L

        fun fallback(nowEpochMs: Long = 0L): ExchangeRates = ExchangeRates(
            ratesPerUsd = CurrencyCode.entries.associateWith { it.defaultPerUsd },
            lastUpdatedDate = "Offline default",
            fetchedAtEpochMs = nowEpochMs,
            isFallback = true,
        )
    }
}
