package com.diggeysoft.moneytor.platform

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diggeysoft.moneytor.domain.gateway.LocalPreferencesGateway
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import com.diggeysoft.moneytor.domain.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val Context.moneytorDataStore by preferencesDataStore(name = "moneytor_prefs")

class AndroidLocalPreferencesGateway(
    private val context: Context,
) : LocalPreferencesGateway {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    override val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    init {
        scope.launch {
            context.moneytorDataStore.data
                .map { prefs -> ThemeMode.fromKey(prefs[KEY_THEME_MODE]) }
                .collect { mode -> _themeMode.value = mode }
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        context.moneytorDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.key
        }
    }

    override suspend fun loadCachedExchangeRates(): ExchangeRates? = runCatching {
        val raw = context.moneytorDataStore.data
            .map { it[KEY_EXCHANGE_RATES] }
            .first()
        if (raw.isNullOrBlank()) null else json.decodeFromString<ExchangeRates>(raw)
    }.getOrNull()

    override suspend fun saveCachedExchangeRates(rates: ExchangeRates) {
        runCatching {
            val encoded = json.encodeToString(rates)
            context.moneytorDataStore.edit { prefs ->
                prefs[KEY_EXCHANGE_RATES] = encoded
            }
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_EXCHANGE_RATES = stringPreferencesKey("cached_exchange_rates_v1")
    }
}
