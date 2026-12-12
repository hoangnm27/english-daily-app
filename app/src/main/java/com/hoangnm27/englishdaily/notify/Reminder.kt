package com.hoangnm27.englishdaily.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hoangnm27.englishdaily.EnglishDailyApp
import com.hoangnm27.englishdaily.MainActivity
import com.hoangnm27.englishdaily.R
import com.hoangnm27.englishdaily.data.today
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as EnglishDailyApp
        val log = app.container.db.dao().day(today())
        if ((log?.xp ?: 0) >= 20) return Result.success() // already studied today
        val streak = app.container.db.dao().allDaysDesc().let { days ->
            var s = 0; var d = today() - 1
            val active = days.filter { it.xp >= 20 }.map { it.day }.toSet()
            while (active.contains(d)) { s++; d-- }
            s
        }
        val text = if (streak > 0) "Giữ chuỗi $streak ngày nhé - 30 phút hôm nay đang chờ." else "Đến giờ luyện tiếng Anh 30 phút rồi."
        Reminder.show(applicationContext, "BiKid's English", text)
        return Result.success()
    }
}

object Reminder {
    private const val CHANNEL = "daily"
    private const val WORK = "daily-reminder"

    /** Never throws: a bad stored time must not take the app down at every start; the failure goes to crash.log. */
    fun schedule(context: Context, hour: Int, minute: Int, on: Boolean) {
        runCatching { scheduleUnsafe(context, hour, minute, on) }.onFailure {
            com.hoangnm27.englishdaily.core.CrashLog.caught(context, com.hoangnm27.englishdaily.BuildConfig.VERSION_NAME, "reminder", it)
        }
    }

    private fun scheduleUnsafe(context: Context, hour: Int, minute: Int, on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!on) { wm.cancelUniqueWork(WORK); return }
        val now = LocalDateTime.now()
        var next = now.withHour(hour).withMinute(minute).withSecond(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes()
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun show(context: Context, title: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, "Nhắc học hằng ngày", NotificationManager.IMPORTANCE_DEFAULT))
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val pi = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1, n)
    }
}
