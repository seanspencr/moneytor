package com.diggeysoft.moneytor

import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.TransactionType
import com.diggeysoft.moneytor.domain.notification.BankNotificationParser
import com.diggeysoft.moneytor.domain.notification.TrackedFinanceApp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BankNotificationParserTest {

    private val ts = 1_798_300_000_000L

    @Test
    fun parsesBcaMobileMyBcaBluAndMandiriExpenseAndIncome() {
        val bcaTransfer = BankNotificationParser.parse(
            packageName = "com.bca",
            title = "BCA mobile",
            body = "m-Transfer BERHASIL ke BUDI SANTOSO Rp 150.000,00. Sisa saldo Rp 5.000.000,00",
            occurredAtEpochMs = ts,
        )
        assertNotNull(bcaTransfer)
        assertEquals(TrackedFinanceApp.BCA_MOBILE, bcaTransfer.app)
        assertEquals(TransactionType.EXPENSE, bcaTransfer.type)
        assertEquals(150_000L, bcaTransfer.amountMinor)
        assertEquals(CurrencyCode.IDR, bcaTransfer.currencyCode)

        val myBcaIncoming = BankNotificationParser.parse(
            packageName = "com.bca.mybca.omni.android",
            title = "myBCA",
            body = "Dana masuk sebesar IDR 2,500,000.00 dari PT MAJU JAYA",
            occurredAtEpochMs = ts,
        )
        assertNotNull(myBcaIncoming)
        assertEquals(TrackedFinanceApp.MY_BCA, myBcaIncoming.app)
        assertEquals(TransactionType.INCOME, myBcaIncoming.type)
        assertEquals(2_500_000L, myBcaIncoming.amountMinor)

        val myBcaFinancialDiary = BankNotificationParser.parse(
            packageName = "com.bca.mybca.omni.android",
            title = "Financial Diary",
            body = "You spent IDR 1.00 at Account Transfer.",
            occurredAtEpochMs = ts,
        )
        assertNotNull(myBcaFinancialDiary)
        assertEquals(TrackedFinanceApp.MY_BCA, myBcaFinancialDiary.app)
        assertEquals(TransactionType.EXPENSE, myBcaFinancialDiary.type)
        assertEquals(1L, myBcaFinancialDiary.amountMinor)

        val myBcaFinancialDiaryReceive = BankNotificationParser.parse(
            packageName = "com.bca.mybca.omni.android",
            title = "Financial Diary",
            body = "You received IDR 250,000.00 from Account Transfer.",
            occurredAtEpochMs = ts,
        )
        assertNotNull(myBcaFinancialDiaryReceive)
        assertEquals(TransactionType.INCOME, myBcaFinancialDiaryReceive.type)
        assertEquals(250_000L, myBcaFinancialDiaryReceive.amountMinor)

        val bluExpense = BankNotificationParser.parse(
            packageName = "com.bcadigital.blu",
            title = "Transaksi QRIS Berhasil",
            body = "Kamu bayar Rp 45.000 di Kopi Kenangan",
            occurredAtEpochMs = ts,
        )
        assertNotNull(bluExpense)
        assertEquals(TrackedFinanceApp.BLU_BCA, bluExpense.app)
        assertEquals(TransactionType.EXPENSE, bluExpense.type)
        assertEquals(45_000L, bluExpense.amountMinor)
        assertEquals("exp_food", bluExpense.suggestedCategoryId)

        val mandiriIncome = BankNotificationParser.parse(
            packageName = "id.bmri.livin",
            title = "Livin' by Mandiri",
            body = "Transfer masuk Rp 5.000.000 berhasil diterima. Gaji bulanan.",
            occurredAtEpochMs = ts,
        )
        assertNotNull(mandiriIncome)
        assertEquals(TrackedFinanceApp.MANDIRI, mandiriIncome.app)
        assertEquals(TransactionType.INCOME, mandiriIncome.type)
        assertEquals(5_000_000L, mandiriIncome.amountMinor)
        assertEquals("inc_salary", mandiriIncome.suggestedCategoryId)
    }

    @Test
    fun parsesGojekGopayShopeeShopeepayOvoAndDana() {
        val gojekFood = BankNotificationParser.parse(
            packageName = "com.gojek.app",
            title = "Pembayaran GoFood berhasil",
            body = "Transaksi sebesar Rp68.500 berhasil dibayar",
            occurredAtEpochMs = ts,
        )
        assertNotNull(gojekFood)
        assertEquals(TransactionType.EXPENSE, gojekFood.type)
        assertEquals(68_500L, gojekFood.amountMinor)
        assertEquals("exp_food", gojekFood.suggestedCategoryId)

        val gopayReceive = BankNotificationParser.parse(
            packageName = "com.gojek.gopay",
            title = "Terima transfer",
            body = "Kamu menerima Rp 100.000 dari Andi",
            occurredAtEpochMs = ts,
        )
        assertNotNull(gopayReceive)
        assertEquals(TransactionType.INCOME, gopayReceive.type)
        assertEquals(100_000L, gopayReceive.amountMinor)

        val shopeeOrder = BankNotificationParser.parse(
            packageName = "com.shopee.id",
            title = "Pesanan Dibayar",
            body = "Pembayaran berhasil sebesar Rp 125.000",
            occurredAtEpochMs = ts,
        )
        assertNotNull(shopeeOrder)
        assertEquals(TransactionType.EXPENSE, shopeeOrder.type)
        assertEquals(125_000L, shopeeOrder.amountMinor)
        assertEquals("exp_shopping", shopeeOrder.suggestedCategoryId)

        val shopeePayIn = BankNotificationParser.parse(
            packageName = "com.shopeepay.id",
            title = "ShopeePay",
            body = "Terima transfer Rp 75.000 berhasil diterima",
            occurredAtEpochMs = ts,
        )
        assertNotNull(shopeePayIn)
        assertEquals(TransactionType.INCOME, shopeePayIn.type)
        assertEquals(75_000L, shopeePayIn.amountMinor)

        val ovoQris = BankNotificationParser.parse(
            packageName = "ovo.id",
            title = "Pembayaran Berhasil",
            body = "Transaksi QRIS sebesar Rp 32.000 berhasil",
            occurredAtEpochMs = ts,
        )
        assertNotNull(ovoQris)
        assertEquals(TransactionType.EXPENSE, ovoQris.type)
        assertEquals(32_000L, ovoQris.amountMinor)

        val danaReceive = BankNotificationParser.parse(
            packageName = "id.dana",
            title = "DANA",
            body = "Kamu menerima Rp 80.000 dari Rina",
            occurredAtEpochMs = ts,
        )
        assertNotNull(danaReceive)
        assertEquals(TransactionType.INCOME, danaReceive.type)
        assertEquals(80_000L, danaReceive.amountMinor)
    }

    @Test
    fun ignoresPromosOtpsFailedAndPendingNotifications() {
        // Promo / voucher
        assertNull(
            BankNotificationParser.parse(
                packageName = "com.gojek.gopay",
                title = "Cashback hingga Rp 50.000!",
                body = "Yuk transaksi QRIS hari ini dapat promo diskon menarik",
                occurredAtEpochMs = ts,
            ),
        )
        // OTP
        assertNull(
            BankNotificationParser.parse(
                packageName = "com.bca",
                title = "Kode OTP",
                body = "Jangan berikan kode verifikasi 123456 untuk transaksi Rp 500.000",
                occurredAtEpochMs = ts,
            ),
        )
        // Failed
        assertNull(
            BankNotificationParser.parse(
                packageName = "id.bmri.livin",
                title = "Transfer Gagal",
                body = "Transfer Rp 200.000 gagal diproses karena saldo tidak cukup",
                occurredAtEpochMs = ts,
            ),
        )
        // Pending payment
        assertNull(
            BankNotificationParser.parse(
                packageName = "com.shopee.id",
                title = "Menunggu Pembayaran",
                body = "Selesaikan pembayaran Rp 150.000 sebelum jam 23:59",
                occurredAtEpochMs = ts,
            ),
        )
        // Unrelated app
        assertNull(
            BankNotificationParser.parse(
                packageName = "com.whatsapp",
                title = "Budi",
                body = "Transfer berhasil Rp 100.000",
                occurredAtEpochMs = ts,
            ),
        )
    }
}
