package com.diggeysoft.moneytor.platform

import android.util.Log
import com.diggeysoft.moneytor.domain.gateway.FinanceGateway
import com.diggeysoft.moneytor.domain.model.BudgetConfig
import com.diggeysoft.moneytor.domain.model.BudgetSnapshot
import com.diggeysoft.moneytor.domain.model.Category
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.TrackingInterval
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.model.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AndroidFinanceGateway : FinanceGateway {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        runCatching {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
        }
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun categoriesCol(uid: String) = userDoc(uid).collection("categories")
    private fun budgetConfigsCol(uid: String) = userDoc(uid).collection("budgetConfigs")
    private fun budgetSnapshotsCol(uid: String) = userDoc(uid).collection("budgetSnapshots")
    private fun transactionsCol(uid: String) = userDoc(uid).collection("transactions")

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val reg = userDoc(uid).addSnapshotListener { snap, error ->
            if (error != null) {
                Log.w(TAG, "observeUserProfile failed: ${error.message}", error)
                trySend(null)
                return@addSnapshotListener
            }
            val profile = if (snap != null && snap.exists()) snap.toUserProfile(uid) else null
            trySend(profile)
        }
        awaitClose { reg.remove() }
    }

    override suspend fun saveUserProfile(profile: UserProfile): Result<Unit> = runCatching {
        val payload = mapOf(
            "displayName" to profile.displayName.take(100),
            "email" to profile.email.take(200),
            "activeCurrency" to profile.activeCurrency.code,
            "activeInterval" to profile.activeInterval.key,
            "onboardingCompleted" to profile.onboardingCompleted,
            "createdAtEpochMs" to profile.createdAtEpochMs,
            "updatedAtEpochMs" to profile.updatedAtEpochMs,
        )
        userDoc(profile.uid).set(payload).await()
    }

    override fun observeCategories(uid: String): Flow<List<Category>> = callbackFlow {
        val reg = categoriesCol(uid)
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeCategories failed: ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { it.toCategory() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun seedDefaultCategoriesIfEmpty(
        uid: String,
        defaults: List<Category>,
    ): Result<Unit> = runCatching {
        val existing = runCatching { categoriesCol(uid).limit(1).get().await() }.getOrNull()
        if (existing != null && !existing.isEmpty) return@runCatching
        val batch = db.batch()
        for (cat in defaults) {
            batch.set(categoriesCol(uid).document(cat.id), cat.toFirestoreMap())
        }
        batch.commit().await()
    }

    override suspend fun upsertCategory(uid: String, category: Category): Result<Unit> = runCatching {
        categoriesCol(uid).document(category.id).set(category.toFirestoreMap()).await()
    }

    override fun observeBudgetConfigs(uid: String): Flow<Map<TrackingInterval, BudgetConfig>> =
        callbackFlow {
            val reg = budgetConfigsCol(uid).addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeBudgetConfigs failed: ${error.message}", error)
                    trySend(emptyMap())
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val map = snap.documents.mapNotNull { it.toBudgetConfig() }
                    .associateBy { it.interval }
                trySend(map)
            }
            awaitClose { reg.remove() }
        }

    override suspend fun saveBudgetConfig(uid: String, config: BudgetConfig): Result<Unit> =
        runCatching {
            val payload = mapOf(
                "interval" to config.interval.key,
                "overallLimitMinor" to config.overallLimitMinor.coerceIn(0L, MAX_MINOR_VALUE),
                "currencyCode" to config.currencyCode.code,
                "categoryLimits" to config.categoryLimits
                    .filterValues { it >= 0L }
                    .entries
                    .take(100)
                    .associate { it.key to it.value.coerceIn(0L, MAX_MINOR_VALUE) },
                "updatedAtEpochMs" to config.updatedAtEpochMs,
            )
            budgetConfigsCol(uid).document(config.interval.key).set(payload).await()
        }

    override fun observeBudgetSnapshots(uid: String): Flow<Map<String, BudgetSnapshot>> =
        callbackFlow {
            val reg = budgetSnapshotsCol(uid).addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeBudgetSnapshots failed: ${error.message}", error)
                    trySend(emptyMap())
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val map = snap.documents.mapNotNull { it.toBudgetSnapshot() }
                    .associateBy { it.periodKey }
                trySend(map)
            }
            awaitClose { reg.remove() }
        }

    override suspend fun saveBudgetSnapshot(uid: String, snapshot: BudgetSnapshot): Result<Unit> =
        runCatching {
            val payload = mapOf(
                "periodKey" to snapshot.periodKey,
                "interval" to snapshot.interval.key,
                "overallLimitMinor" to snapshot.overallLimitMinor.coerceIn(0L, MAX_MINOR_VALUE),
                "currencyCode" to snapshot.currencyCode.code,
                "categoryLimits" to snapshot.categoryLimits
                    .filterValues { it >= 0L }
                    .entries
                    .take(100)
                    .associate { it.key to it.value.coerceIn(0L, MAX_MINOR_VALUE) },
                "updatedAtEpochMs" to snapshot.updatedAtEpochMs,
            )
            budgetSnapshotsCol(uid).document(snapshot.periodKey).set(payload).await()
        }

    override fun observeTransactions(uid: String): Flow<List<TransactionRecord>> = callbackFlow {
        val reg = transactionsCol(uid)
            .orderBy("occurredAtEpochMs", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(TAG, "observeTransactions failed: ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { it.toTransactionRecord() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun addTransaction(uid: String, transaction: TransactionRecord): Result<Unit> =
        runCatching {
            transactionsCol(uid).document(transaction.id).set(transaction.toFirestoreMap()).await()
        }

    override suspend fun updateTransaction(
        uid: String,
        transaction: TransactionRecord,
    ): Result<Unit> = runCatching {
        transactionsCol(uid).document(transaction.id).set(transaction.toFirestoreMap()).await()
    }

    override suspend fun deleteTransaction(uid: String, transactionId: String): Result<Unit> =
        runCatching {
            transactionsCol(uid).document(transactionId).delete().await()
        }

    private fun Category.toFirestoreMap(): Map<String, Any> = mapOf(
        "name" to name.take(50),
        "type" to type.key,
        "iconKey" to iconKey.take(40),
        "colorHex" to colorHex,
        "isDefault" to isDefault,
        "isArchived" to isArchived,
        "sortOrder" to sortOrder.coerceIn(0, 10_000).toLong(),
    )

    private fun TransactionRecord.toFirestoreMap(): Map<String, Any> = mapOf(
        "type" to type.key,
        "amountMinor" to amountMinor.coerceIn(1L, MAX_MINOR_VALUE),
        "currencyCode" to currencyCode.code,
        "categoryId" to categoryId.take(80),
        "note" to note.take(200),
        "occurredAtEpochMs" to occurredAtEpochMs,
        "createdAtEpochMs" to createdAtEpochMs,
        "updatedAtEpochMs" to updatedAtEpochMs,
    )

    private fun DocumentSnapshot.toUserProfile(uid: String): UserProfile = UserProfile(
        uid = uid,
        displayName = getString("displayName").orEmpty(),
        email = getString("email").orEmpty(),
        activeCurrency = CurrencyCode.fromCode(getString("activeCurrency")),
        activeInterval = TrackingInterval.fromKey(getString("activeInterval")),
        onboardingCompleted = getBoolean("onboardingCompleted") ?: false,
        createdAtEpochMs = getLong("createdAtEpochMs") ?: 1L,
        updatedAtEpochMs = getLong("updatedAtEpochMs") ?: 1L,
    )

    private fun DocumentSnapshot.toCategory(): Category? {
        val name = getString("name") ?: return null
        return Category(
            id = id,
            name = name,
            type = TransactionType.fromKey(getString("type")),
            iconKey = getString("iconKey") ?: "other",
            colorHex = getLong("colorHex") ?: 0xFF64748B,
            isDefault = getBoolean("isDefault") ?: false,
            isArchived = getBoolean("isArchived") ?: false,
            sortOrder = (getLong("sortOrder") ?: 0L).toInt(),
        )
    }

    private fun DocumentSnapshot.toBudgetConfig(): BudgetConfig? {
        val intervalStr = getString("interval") ?: id
        val interval = TrackingInterval.fromKey(intervalStr)
        return BudgetConfig(
            interval = interval,
            overallLimitMinor = getLong("overallLimitMinor") ?: 0L,
            currencyCode = CurrencyCode.fromCode(getString("currencyCode")),
            categoryLimits = readLongMap("categoryLimits"),
            updatedAtEpochMs = getLong("updatedAtEpochMs") ?: 1L,
        )
    }

    private fun DocumentSnapshot.toBudgetSnapshot(): BudgetSnapshot? {
        val periodKey = getString("periodKey") ?: id
        return BudgetSnapshot(
            periodKey = periodKey,
            interval = TrackingInterval.fromKey(getString("interval")),
            overallLimitMinor = getLong("overallLimitMinor") ?: 0L,
            currencyCode = CurrencyCode.fromCode(getString("currencyCode")),
            categoryLimits = readLongMap("categoryLimits"),
            updatedAtEpochMs = getLong("updatedAtEpochMs") ?: 1L,
        )
    }

    private fun DocumentSnapshot.toTransactionRecord(): TransactionRecord? {
        val amount = getLong("amountMinor") ?: return null
        val categoryId = getString("categoryId") ?: return null
        return TransactionRecord(
            id = id,
            type = TransactionType.fromKey(getString("type")),
            amountMinor = amount,
            currencyCode = CurrencyCode.fromCode(getString("currencyCode")),
            categoryId = categoryId,
            note = getString("note").orEmpty(),
            occurredAtEpochMs = getLong("occurredAtEpochMs") ?: 1L,
            createdAtEpochMs = getLong("createdAtEpochMs") ?: 1L,
            updatedAtEpochMs = getLong("updatedAtEpochMs") ?: 1L,
        )
    }

    private fun DocumentSnapshot.readLongMap(field: String): Map<String, Long> {
        val raw = get(field) as? Map<*, *> ?: return emptyMap()
        val out = mutableMapOf<String, Long>()
        for ((k, v) in raw) {
            val key = k as? String ?: continue
            val value = (v as? Number)?.toLong() ?: continue
            out[key] = value
        }
        return out
    }

    companion object {
        private const val TAG = "MoneytorFirestore"
        private const val MAX_MINOR_VALUE = 10_000_000_000_000L
    }
}
