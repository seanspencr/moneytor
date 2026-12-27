package com.diggeysoft.moneytor.platform

import com.diggeysoft.moneytor.domain.gateway.ExchangeRateGateway
import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.ExchangeRates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

class AndroidExchangeRateGateway : ExchangeRateGateway {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun fetchLatestUsdRates(): Result<ExchangeRates> = withContext(Dispatchers.IO) {
        val urls = listOf(PRIMARY_URL, FALLBACK_URL)
        var lastError: Throwable? = null
        for (endpoint in urls) {
            val attempt = runCatching { fetchFrom(endpoint) }
            if (attempt.isSuccess) {
                return@withContext attempt
            }
            lastError = attempt.exceptionOrNull()
        }
        Result.failure(lastError ?: IllegalStateException("Gagal mengambil kurs mata uang."))
    }

    private fun fetchFrom(endpoint: String): ExchangeRates {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code saat mengambil kurs.")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(body).jsonObject
            val date = root["date"]?.jsonPrimitive?.content ?: "Terbaru"
            val usdObj = root["usd"]?.jsonObject ?: error("Format respons kurs tidak valid.")

            val rates = mapOf(
                CurrencyCode.USD to 1.0,
                CurrencyCode.IDR to (usdObj["idr"]?.jsonPrimitive?.doubleOrNull
                    ?: CurrencyCode.IDR.defaultPerUsd),
                CurrencyCode.JPY to (usdObj["jpy"]?.jsonPrimitive?.doubleOrNull
                    ?: CurrencyCode.JPY.defaultPerUsd),
                CurrencyCode.TWD to (usdObj["twd"]?.jsonPrimitive?.doubleOrNull
                    ?: CurrencyCode.TWD.defaultPerUsd),
            )
            return ExchangeRates(
                ratesPerUsd = rates,
                lastUpdatedDate = date,
                fetchedAtEpochMs = System.currentTimeMillis(),
                isFallback = false,
            )
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val PRIMARY_URL =
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.min.json"
        private const val FALLBACK_URL =
            "https://latest.currency-api.pages.dev/v1/currencies/usd.min.json"
    }
}
