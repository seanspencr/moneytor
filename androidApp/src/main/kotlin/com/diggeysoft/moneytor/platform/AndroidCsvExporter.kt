package com.diggeysoft.moneytor.platform

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.diggeysoft.moneytor.domain.gateway.CsvExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AndroidCsvExporter(
    private val context: Context,
) : CsvExporter {

    override suspend fun exportCsv(fileName: String, csvContent: String): Result<String> =
        runCatching {
            val file = withContext(Dispatchers.IO) {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                File(exportDir, safeName).apply {
                    // UTF-8 BOM so spreadsheets preserve currency symbols cleanly.
                    writeText("\uFEFF$csvContent", Charsets.UTF_8)
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Simpan atau Bagikan CSV").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            "CSV siap dibagikan (${file.name})"
        }
}
