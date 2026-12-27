package com.diggeysoft.moneytor

import android.app.Application
import com.diggeysoft.moneytor.domain.gateway.PlatformDependencies
import com.diggeysoft.moneytor.platform.AndroidAuthGateway
import com.diggeysoft.moneytor.platform.AndroidAutoCaptureGateway
import com.diggeysoft.moneytor.platform.AndroidCsvExporter
import com.diggeysoft.moneytor.platform.AndroidExchangeRateGateway
import com.diggeysoft.moneytor.platform.AndroidFinanceGateway
import com.diggeysoft.moneytor.platform.AndroidLocalPreferencesGateway

class MoneytorApplication : Application() {
    lateinit var authGateway: AndroidAuthGateway
        private set

    lateinit var autoCaptureGateway: AndroidAutoCaptureGateway
        private set

    lateinit var dependencies: PlatformDependencies
        private set

    override fun onCreate() {
        super.onCreate()
        authGateway = AndroidAuthGateway(applicationContext)
        autoCaptureGateway = AndroidAutoCaptureGateway(applicationContext)
        dependencies = PlatformDependencies(
            authGateway = authGateway,
            financeGateway = AndroidFinanceGateway(),
            exchangeRateGateway = AndroidExchangeRateGateway(),
            localPreferences = AndroidLocalPreferencesGateway(applicationContext),
            csvExporter = AndroidCsvExporter(applicationContext),
            autoCaptureGateway = autoCaptureGateway,
        )
    }
}
