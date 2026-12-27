package com.diggeysoft.moneytor.domain.notification

import com.diggeysoft.moneytor.domain.model.CurrencyCode
import com.diggeysoft.moneytor.domain.model.TransactionType

enum class TrackedFinanceApp(
    val displayName: String,
    val packageNames: Set<String>,
    val isEWallet: Boolean,
) {
    BCA_MOBILE("BCA mobile", setOf("com.bca"), isEWallet = false),
    MY_BCA("myBCA", setOf("com.bca.mybca.omni.android", "com.bca.mybca"), isEWallet = false),
    BLU_BCA("blu by BCA", setOf("com.bcadigital.blu"), isEWallet = false),
    MANDIRI(
        "Mandiri",
        setOf("id.bmri.livin", "id.co.bankmandiri.livin", "com.bankmandiri.mandirionline"),
        isEWallet = false,
    ),
    GOJEK("Gojek", setOf("com.gojek.app"), isEWallet = true),
    GOPAY("GoPay", setOf("com.gojek.gopay"), isEWallet = true),
    SHOPEE("Shopee", setOf("com.shopee.id"), isEWallet = true),
    SHOPEEPAY("ShopeePay", setOf("com.shopeepay.id", "com.beeasy.airpay"), isEWallet = true),
    OVO("OVO", setOf("ovo.id"), isEWallet = true),
    DANA("DANA", setOf("id.dana"), isEWallet = true);

    companion object {
        val allPackageNames: Set<String> = entries.flatMap { it.packageNames }.toSet()

        fun fromPackage(packageName: String): TrackedFinanceApp? =
            entries.firstOrNull { packageName in it.packageNames }
    }
}

data class ParsedNotificationTransaction(
    val app: TrackedFinanceApp,
    val type: TransactionType,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val suggestedCategoryId: String,
    val note: String,
    val dedupeKey: String,
)

object BankNotificationParser {
    private val rejectKeywords = listOf(
        // Security / OTP
        "otp", "kode verifikasi", "verification code", "kode rahasia", "jangan berikan",
        "kode aktivasi", "login baru", "masuk dari perangkat", "ganti pin", "ubah password",
        // Failed / pending / cancelled
        "gagal", "ditolak", "dibatalkan", "dibatalkan oleh", "kedaluwarsa", "expired",
        "tidak berhasil", "belum berhasil", "menunggu pembayaran", "belum dibayar",
        "selesaikan pembayaran", "segera bayar", "batas waktu pembayaran", "pending",
        "saldo tidak cukup", "insufficient", "declined", "failed", "unsuccessful",
        "tagihan akan jatuh tempo", "pengingat tagihan", "jatuh tempo",
        // Promo / marketing / ads
        "promo", "diskon", "voucher", "kupon", "gratis ongkir", "flash sale",
        "cashback hingga", "cashback s.d", "cashback sampai", "hemat hingga",
        "hemat s.d", "bonus hingga", "dapatkan hingga", "menangkan", "undian",
        "klaim sekarang", "cek sekarang", "yuk transaksi", "penawaran spesial",
        "spesial untukmu", "khusus untukmu", "ajukan sekarang", "limit hingga",
        "cicilan 0%", "pinjaman", "paylater limit",
    )

    private val incomeKeywords = listOf(
        "terima transfer", "menerima transfer", "transfer masuk", "dana masuk",
        "uang masuk", "saldo masuk", "kamu menerima", "anda menerima", "telah menerima",
        "berhasil diterima", "diterima dari", "masuk ke rekening", "masuk sebesar",
        "kredit sebesar", "dikreditkan", "terkredit", "kirim uang kepadamu",
        "mengirimkanmu", "mengirim kamu", "transfer dari", "kiriman dana",
        "incoming transfer", "you received", "received ", "money received",
        "transfer from", "credited", "deposited", "refund berhasil", "refunded",
        "pengembalian dana", "cashback masuk", "cashback received", "gaji masuk",
        "pembayaran diterima", "dana telah masuk", "saldo bertambah",
    )

    private val eWalletTopUpIncomeKeywords = listOf(
        "top up berhasil", "topup berhasil", "top-up berhasil", "isi saldo berhasil",
        "berhasil top up", "berhasil isi saldo", "top up successful", "top-up successful",
    )

    private val expenseKeywords = listOf(
        "transfer berhasil", "berhasil transfer", "transfer keluar", "transfer ke",
        "transfer sebesar", "m-transfer", "transaksi berhasil", "transaksi keluar",
        "pembayaran berhasil", "pembayaran ke", "berhasil bayar", "berhasil dibayar",
        "berhasil dibayarkan", "bayar berhasil", "pembelian berhasil", "pembelian di",
        "pembelian sebesar", "berhasil membeli", "kamu bayar", "anda bayar",
        "kamu telah membayar", "dibayar sebesar", "pembayaran sebesar",
        "transaksi sebesar", "debit sebesar", "terdebit", "didebit",
        "uang keluar", "dana keluar", "saldo berkurang",
        "berhasil mengirim", "berhasil dikirim", "kirim uang berhasil", "kirim saldo berhasil",
        "pembayaran qris", "transaksi qris", "qris berhasil", "bayar qris",
        "pesanan dibayar", "checkout berhasil", "tarik tunai berhasil",
        "top up berhasil", "topup berhasil", "isi saldo berhasil",
        "berhasil membayar", "payment successful", "purchase successful",
        "transaction successful", "transfer successful",
        "you spent", "spent", "you paid", "paid", "payment of", "purchase of",
        "account transfer", "transfer to", "transferred", "debited", "sent", "withdrawal",
    )

    private val successOrSettledSignals = listOf(
        "berhasil", "sukses", "selesai", "diterima", "terdebit", "didebit",
        "terkredit", "dikreditkan", "masuk", "keluar", "berkurang", "dibayar",
        "dibayarkan", "dikirim", "successful", "completed", "received", "credited",
        "debited", "paid", "spent", "account transfer", "transferred", "sent",
        "purchase", "withdrawal", "m-transfer",
    )

    // Matches IDR/Rp amounts like: Rp 50.000, Rp50.000,00, Rp. 1.250.000, IDR 250,000.00
    private val idrAmountRegex = Regex(
        pattern = """(?i)\b(?:rp\.?|idr)\s*([0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)(?:([.,])([0-9]{2}))?(?![0-9])""",
    )

    private val balanceCutoffRegex = Regex(
        pattern = """(?i)\b(?:sisa\s+saldo|saldo\s+anda|saldo\s+akhir|saldo\s+sekarang|saldo\s+tersedia|balance)\b""",
    )

    fun parse(
        packageName: String,
        title: String?,
        body: String?,
        occurredAtEpochMs: Long,
    ): ParsedNotificationTransaction? {
        val app = TrackedFinanceApp.fromPackage(packageName) ?: return null
        val cleanTitle = title.orEmpty().trim()
        val cleanBody = body.orEmpty().trim()
        val combined = listOf(cleanTitle, cleanBody)
            .filter { it.isNotBlank() }
            .joinToString(" — ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (combined.length < 6) return null
        val lower = combined.lowercase()

        if (rejectKeywords.any { lower.contains(it) }) return null

        val type = detectTransactionType(app, lower) ?: return null
        val amountMinor = extractPrimaryIdrAmount(combined) ?: return null
        if (amountMinor <= 0L || amountMinor > 10_000_000_000_000L) return null

        val categoryId = suggestCategoryId(app, type, lower)
        val note = buildNote(app, cleanTitle, cleanBody)

        // Bucket timestamp into 2-minute windows so repeated updates of the same notification dedupe cleanly.
        val timeBucket = occurredAtEpochMs / 120_000L
        val normalizedKeyText = lower.filter { it.isLetterOrDigit() }.take(48)
        val dedupeKey = "${app.name}|${type.key}|$amountMinor|$timeBucket|$normalizedKeyText"

        return ParsedNotificationTransaction(
            app = app,
            type = type,
            amountMinor = amountMinor,
            currencyCode = CurrencyCode.IDR,
            suggestedCategoryId = categoryId,
            note = note,
            dedupeKey = dedupeKey,
        )
    }

    private fun detectTransactionType(app: TrackedFinanceApp, lower: String): TransactionType? {
        if (incomeKeywords.any { lower.contains(it) }) {
            return TransactionType.INCOME
        }
        if (app.isEWallet && eWalletTopUpIncomeKeywords.any { lower.contains(it) }) {
            return TransactionType.INCOME
        }
        if (expenseKeywords.any { lower.contains(it) }) {
            // Ensure notifications mentioning "transfer ke" or "qris" also look completed (not just info)
            if (successOrSettledSignals.any { lower.contains(it) }) {
                return TransactionType.EXPENSE
            }
        }
        return null
    }

    internal fun extractPrimaryIdrAmount(text: String): Long? {
        val balanceMatch = balanceCutoffRegex.find(text)
        val candidateText = if (balanceMatch != null && balanceMatch.range.first > 0) {
            text.substring(0, balanceMatch.range.first)
        } else {
            text
        }
        val match = idrAmountRegex.find(candidateText) ?: idrAmountRegex.find(text) ?: return null
        val integerPartRaw = match.groupValues[1]
        val digitsOnly = integerPartRaw.filter { it.isDigit() }
        return digitsOnly.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun suggestCategoryId(
        app: TrackedFinanceApp,
        type: TransactionType,
        lower: String,
    ): String {
        if (type == TransactionType.INCOME) {
            return when {
                lower.contains("gaji") || lower.contains("payroll") -> "inc_salary"
                lower.contains("bonus") || lower.contains("cashback") -> "inc_bonus"
                else -> "inc_other"
            }
        }
        return when {
            listOf(
                "gofood", "shopeefood", "kopi", "coffee", "cafe", "resto",
                "makan", "starbucks", "mcd", "kfc", "hokben", "boba", "warung",
            ).any { lower.contains(it) } -> "exp_food"

            listOf(
                "goride", "gocar", "parkir", "tol", "bensin", "pertamina",
                "shell", "kai", "mrt", "transjakarta", "bluebird",
            ).any { lower.contains(it) } -> "exp_transport"

            listOf(
                "pln", "listrik", "pdam", "telkom", "indihome", "pulsa",
                "paket data", "bpjs", "tagihan", "internet", "pascabayar",
            ).any { lower.contains(it) } -> "exp_bills"

            app == TrackedFinanceApp.SHOPEE || listOf(
                "shopee", "tokopedia", "lazada", "blibli", "belanja",
                "indomaret", "alfamart", "uniqlo",
            ).any { lower.contains(it) } -> "exp_shopping"

            else -> "exp_other"
        }
    }

    private fun buildNote(
        app: TrackedFinanceApp,
        title: String,
        body: String,
    ): String {
        val summary = when {
            body.isNotBlank() -> body
            title.isNotBlank() -> title
            else -> "Transaksi otomatis"
        }.replace(Regex("\\s+"), " ").trim()

        val prefix = "[${app.displayName}] "
        val maxBodyLen = (200 - prefix.length).coerceAtLeast(20)
        val clipped = if (summary.length > maxBodyLen) {
            summary.take(maxBodyLen - 1) + "…"
        } else {
            summary
        }
        return "$prefix$clipped"
    }
}
