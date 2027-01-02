package com.brusk.ehliyet.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import com.brusk.ehliyet.MainActivity
import com.brusk.ehliyet.R
import com.brusk.ehliyet.data.QuestionBank
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

object Notifications {
    const val CHANNEL = "gunluk_soru"
    private const val WORK = "gunluk_soru_is"
    const val PREF = "ehliyet"
    const val PREF_KEY = "daily_notif"

    fun ensureChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL, "Günlük Soru",
            NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Her gün rastgele bir ehliyet sorusu hatırlatması"
        }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Günlük (yaklaşık saat 20:00) tekrarlı bildirimi planlar. */
    fun enable(ctx: Context) {
        ensureChannel(ctx)
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_MONTH, 1)
        }
        val delay = next.timeInMillis - now.timeInMillis
        val req = PeriodicWorkRequestBuilder<DailyWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(ctx)
            .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun disable(ctx: Context) {
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
    }

    fun isEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(PREF_KEY, false)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(PREF_KEY, on).apply()
        if (on) enable(ctx) else disable(ctx)
    }
}

/** Rastgele bir soru seçip bildirim gösterir. */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val stem = runCatching { randomStem(ctx) }.getOrNull()
            ?: "Bugün birkaç ehliyet sorusu çözmeye ne dersin? 🚗"
        val open = PendingIntent.getActivity(ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notif = NotificationCompat.Builder(ctx, Notifications.CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Günün Sorusu 🚦")
            .setContentText(stem)
            .setStyle(NotificationCompat.BigTextStyle().bigText(stem))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching {
            if (NotificationManagerCompat.from(ctx).areNotificationsEnabled())
                NotificationManagerCompat.from(ctx).notify(1001, notif)
        }
        return Result.success()
    }

    private fun randomStem(ctx: Context): String {
        val json = Json { ignoreUnknownKeys = true }
        val cache = File(ctx.filesDir, "questions_cache.json")
        val text = if (cache.exists()) cache.readText()
        else ctx.assets.open("questions.json").bufferedReader().use { it.readText() }
        val bank = json.decodeFromString<QuestionBank>(text)
        val q = bank.questions.filter { it.stem.isNotBlank() }.random()
        return q.stem.take(140)
    }
}
