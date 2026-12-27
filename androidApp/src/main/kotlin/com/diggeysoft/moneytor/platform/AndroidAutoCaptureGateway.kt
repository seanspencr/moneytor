package com.diggeysoft.moneytor.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.service.notification.NotificationListenerService
import com.diggeysoft.moneytor.domain.gateway.AutoCaptureGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidAutoCaptureGateway(
    private val context: Context,
) : AutoCaptureGateway {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val isSupported: Boolean = true

    private val _isPermissionGranted = MutableStateFlow(checkNotificationListenerPermission())
    override val isPermissionGranted: StateFlow<Boolean> = _isPermissionGranted.asStateFlow()

    private val _isEnabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    override val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _lastCapturedSummary = MutableStateFlow(prefs.getString(KEY_LAST_SUMMARY, null))
    override val lastCapturedSummary: StateFlow<String?> = _lastCapturedSummary.asStateFlow()

    private val _hasDismissedPrompt = MutableStateFlow(prefs.getBoolean(KEY_PROMPT_DISMISSED, false))
    override val hasDismissedPrompt: StateFlow<Boolean> = _hasDismissedPrompt.asStateFlow()

    override fun refreshPermissionStatus() {
        val granted = checkNotificationListenerPermission()
        _isPermissionGranted.value = granted
        _isEnabled.value = prefs.getBoolean(KEY_ENABLED, true)
        _lastCapturedSummary.value = prefs.getString(KEY_LAST_SUMMARY, null)
        _hasDismissedPrompt.value = prefs.getBoolean(KEY_PROMPT_DISMISSED, false)
        if (granted) {
            runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(context, FinanceNotificationListenerService::class.java),
                )
            }
        }
    }

    override fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    override fun openAppDetailsSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    override suspend fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _isEnabled.value = enabled
    }

    override suspend fun markPromptDismissed() {
        prefs.edit().putBoolean(KEY_PROMPT_DISMISSED, true).apply()
        _hasDismissedPrompt.value = true
    }

    fun isCaptureActiveNow(): Boolean =
        prefs.getBoolean(KEY_ENABLED, true) && checkNotificationListenerPermission()

    fun isDuplicateAndMark(dedupeKey: String): Boolean {
        synchronized(this) {
            val existing = prefs.getStringSet(KEY_DEDUPE_KEYS, emptySet())?.toMutableList()
                ?: mutableListOf()
            if (dedupeKey in existing) return true
            existing.add(dedupeKey)
            val trimmed = if (existing.size > MAX_DEDUPE_HISTORY) {
                existing.takeLast(MAX_DEDUPE_HISTORY)
            } else {
                existing
            }
            prefs.edit().putStringSet(KEY_DEDUPE_KEYS, trimmed.toSet()).apply()
            return false
        }
    }

    fun recordLastCapturedSummary(summary: String) {
        prefs.edit().putString(KEY_LAST_SUMMARY, summary).apply()
        _lastCapturedSummary.value = summary
    }

    private fun checkNotificationListenerPermission(): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        val expectedComponent = ComponentName(context, FinanceNotificationListenerService::class.java)
        return flat.split(":").any { entry ->
            val cn = ComponentName.unflattenFromString(entry)
            cn == expectedComponent ||
                (cn != null &&
                    cn.packageName == context.packageName &&
                    cn.className == expectedComponent.className)
        }
    }

    companion object {
        private const val PREFS_NAME = "moneytor_auto_capture_prefs"
        private const val KEY_ENABLED = "auto_capture_enabled"
        private const val KEY_LAST_SUMMARY = "last_captured_summary"
        private const val KEY_PROMPT_DISMISSED = "notification_prompt_dismissed"
        private const val KEY_DEDUPE_KEYS = "recent_dedupe_keys"
        private const val MAX_DEDUPE_HISTORY = 80
    }
}
