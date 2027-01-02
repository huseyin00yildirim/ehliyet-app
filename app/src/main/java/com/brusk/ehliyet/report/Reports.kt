package com.brusk.ehliyet.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.brusk.ehliyet.data.Question
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Soru hata bildirimi. Backend yok; iki yol:
 *  1) ENDPOINT doluysa → Google Apps Script web app'ine POST (sessiz). Script, raporu
 *     e-postaya düşürür ve aynı soru 3 rapora ulaşınca bildirim gönderir (bkz. tools/apps-script-rapor.gs).
 *  2) ENDPOINT boşsa → kullanıcının e-posta uygulaması REPORT_EMAIL adresine hazır mesajla açılır.
 */
object Reports {

    // TODO(Brusk): Apps Script web app URL'ini buraya yapıştır (https://script.google.com/macros/s/.../exec)
    const val ENDPOINT = ""

    // TODO(Brusk): ENDPOINT boşsa raporların düşeceği e-posta (herkese açık app için özel bir gmail öner)
    const val REPORT_EMAIL = ""

    val REASONS = listOf(
        "Yanlış cevap",
        "Yazım / ifade hatası",
        "Soru belirsiz veya hatalı",
        "Diğer",
    )

    /** Raporu gönderir; ENDPOINT boş veya POST başarısızsa e-posta uygulamasına düşer. */
    suspend fun submit(ctx: Context, q: Question, reason: String, note: String) {
        val sent = if (ENDPOINT.isNotBlank()) postJson(q, reason, note) else false
        withContext(Dispatchers.Main) {
            if (sent) {
                Toast.makeText(ctx, "Teşekkürler, bildirim gönderildi.", Toast.LENGTH_SHORT).show()
            } else {
                emailIntent(ctx, q, reason, note)
            }
        }
    }

    private suspend fun postJson(q: Question, reason: String, note: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().apply {
                    put("id", q.id)
                    put("reason", reason)
                    put("note", note)
                    put("stem", q.stem)
                    put("correct", q.options.getOrElse(q.correctIndex) { "" })
                    put("examDate", q.examDate)
                    put("section", q.section)
                }.toString()
                val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 12000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use { it.write(body.toByteArray()) }
                val ok = conn.responseCode in 200..299
                conn.disconnect()
                ok
            } catch (e: Exception) {
                false
            }
        }

    private fun emailIntent(ctx: Context, q: Question, reason: String, note: String) {
        val subject = "Ehliyet app — soru bildirimi (${q.id})"
        val bodyText = buildString {
            appendLine("Sebep: $reason")
            if (note.isNotBlank()) appendLine("Not: $note")
            appendLine()
            appendLine("Soru: ${q.stem}")
            appendLine("Doğru (app): ${q.options.getOrElse(q.correctIndex) { "" }}")
            if (q.examDate.isNotBlank()) appendLine("Tarih: ${q.examDate}")
            appendLine("Konu: ${q.section} · id: ${q.id}")
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (REPORT_EMAIL.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(REPORT_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
        }
        try {
            ctx.startActivity(Intent.createChooser(intent, "Bildirimi gönder"))
        } catch (e: Exception) {
            Toast.makeText(ctx, "E-posta uygulaması bulunamadı.", Toast.LENGTH_SHORT).show()
        }
    }
}
