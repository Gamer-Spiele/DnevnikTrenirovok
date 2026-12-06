package com.example.dnevniktrenirovok.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Отправка готового файла отчёта через системное меню «Поделиться»:
 * без интернета и без разрешений.
 */
object ExportShare {

    private const val DOCX_MIME =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

    private const val XLSX_MIME =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    fun shareCsv(context: Context, subject: String, fileName: String, csv: String): Boolean =
        runCatching {
            // BOM нужен, чтобы Excel открыл кириллицу в UTF-8 без «кракозябр».
            val uri = cacheFile(context, fileName) { it.writeText("\uFEFF$csv", Charsets.UTF_8) }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Отправить CSV"))
            true
        }.getOrDefault(false)

    /** Документ Word: тот же путь, что и CSV, но со своим MIME-типом. */
    fun shareDocx(context: Context, subject: String, fileName: String, docx: ByteArray): Boolean =
        runCatching {
            val uri = cacheFile(context, fileName) { it.writeBytes(docx) }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = DOCX_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Отправить документ Word"))
            true
        }.getOrDefault(false)

    /** Книга Excel: ширины колонок подобраны по содержимому. */
    fun shareXlsx(context: Context, subject: String, fileName: String, xlsx: ByteArray): Boolean =
        runCatching {
            val uri = cacheFile(context, fileName) { it.writeBytes(xlsx) }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = XLSX_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Отправить книгу Excel"))
            true
        }.getOrDefault(false)

    /** Кладёт файл в cache/exports и отдаёт на него content:// для другого приложения. */
    private fun cacheFile(context: Context, fileName: String, writer: (File) -> Unit): Uri {
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(directory, fileName)
        writer(file)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
