package com.diggeysoft.moneytor.platform

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.diggeysoft.moneytor.MoneytorApplication
import com.diggeysoft.moneytor.domain.currency.CurrencyFormatter
import com.diggeysoft.moneytor.domain.model.TransactionRecord
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.notification.BankNotificationParser
import com.diggeysoft.moneytor.domain.notification.TrackedFinanceApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.random.Random

class FinanceNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "Notification listener connected for Moneytor")
        (application as? MoneytorApplication)?.autoCaptureGateway?.refreshPermissionStatus()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val body = listOfNotNull(bigText?.takeIf { it.isNotBlank() } ?: text, subText)
            .filter { it.isNotBlank() }
            .joinToString(" ")

        if (pkg !in TrackedFinanceApp.allPackageNames) {
            return
        }

        Log.i(TAG, "Tracked notif pkg=$pkg title=${title.orEmpty()} body=$body")

        if (sbn.isOngoing || (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            Log.i(TAG, "Skip ongoing/group-summary notif from $pkg")
            return
        }

        val app = application as? MoneytorApplication ?: return
        if (!app.autoCaptureGateway.isCaptureActiveNow()) {
            Log.i(TAG, "Skip notif from $pkg: auto-capture disabled or permission missing")
            return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            Log.i(TAG, "Skip notif from $pkg: no logged-in Firebase user")
            return
        }

        val occurredAt = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val parsed = BankNotificationParser.parse(
            packageName = pkg,
            title = title,
            body = body,
            occurredAtEpochMs = occurredAt,
        )
        if (parsed == null) {
            Log.i(TAG, "Ignored non-transaction notif from $pkg: title=$title | body=$body")
            return
        }

        if (app.autoCaptureGateway.isDuplicateAndMark(parsed.dedupeKey)) {
            Log.i(TAG, "Skip duplicate notif: ${parsed.dedupeKey}")
            return
        }

        val now = System.currentTimeMillis()
        val tx = TransactionRecord(
            id = "auto_${now.toString(36)}_${Random.nextInt(100_000, 999_999).toString(36)}",
            type = parsed.type,
            amountMinor = parsed.amountMinor,
            currencyCode = parsed.currencyCode,
            categoryId = parsed.suggestedCategoryId,
            note = parsed.note,
            occurredAtEpochMs = occurredAt,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )

        serviceScope.launch {
            app.dependencies.financeGateway.addTransaction(uid, tx)
                .onSuccess {
                    val sign = if (tx.type == TransactionType.EXPENSE) "-" else "+"
                    val formatted = CurrencyFormatter.format(tx.amountMinor, tx.currencyCode)
                    val summary = "Terakhir tercatat: [${parsed.app.displayName}] $sign$formatted"
                    app.autoCaptureGateway.recordLastCapturedSummary(summary)
                    Log.i(TAG, "Auto-recorded transaction: $summary (${tx.id})")
                }
                .onFailure { err ->
                    Log.w(TAG, "Failed to auto-record notification transaction: ${err.message}", err)
                }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "MoneytorNotif"
    }
}
