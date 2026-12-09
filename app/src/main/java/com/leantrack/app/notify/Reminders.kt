package com.leantrack.app.notify

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.leantrack.app.MainActivity
import com.leantrack.app.R
import com.leantrack.app.data.AppDatabase
import com.leantrack.app.data.Reminder
import com.leantrack.app.data.Settings
import com.leantrack.app.data.SettingsStore
import com.leantrack.app.domain.Sched
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class Kind(val id: Int, val titleRes: Int, val textRes: Int) {
    WEIGHT(1, R.string.notif_weight_title, R.string.notif_weight_text),
    LUNCH(2, R.string.notif_lunch_title, R.string.notif_lunch_text),
    WORKOUT(3, R.string.notif_workout_title, R.string.notif_workout_text),
    HABITS(4, R.string.notif_habits_title, R.string.notif_habits_text)
}

object Reminders {
    const val CHANNEL = "leantrack_reminders"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.channel_name), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun reminderFor(s: Settings, k: Kind): Reminder = when (k) {
        Kind.WEIGHT -> s.rWeight
        Kind.LUNCH -> s.rLunch
        Kind.WORKOUT -> s.rWorkout
        Kind.HABITS -> s.rHabits
    }

    private fun pi(ctx: Context, k: Kind): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, k.id,
            Intent(ctx, ReminderReceiver::class.java).putExtra("kind", k.name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    fun scheduleAll(ctx: Context, s: Settings) {
        Kind.values().forEach { k ->
            val r = reminderFor(s, k)
            if (r.enabled) schedule(ctx, k, r.minutes) else cancel(ctx, k)
        }
    }

    /** Inexact-but-prompt alarm (no exact-alarm permission needed). Re-armed each time it fires. */
    fun schedule(ctx: Context, k: Kind, minutes: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        var t = now.toLocalDate().atTime(minutes / 60, minutes % 60).atZone(now.zone)
        if (!t.isAfter(now)) t = t.plusDays(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.toInstant().toEpochMilli(), pi(ctx, k))
    }

    fun cancel(ctx: Context, k: Kind) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, k))
    }
}

class ReminderReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(ctx: Context, intent: Intent) {
        val kind = runCatching { Kind.valueOf(intent.getStringExtra("kind") ?: "") }.getOrNull() ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val set = SettingsStore(ctx).current()
                val dao = AppDatabase.get(ctx).dao()
                val r = Reminders.reminderFor(set, kind)
                if (!r.enabled) return@launch
                val today = LocalDate.now()
                val key = today.toString()
                val show = when (kind) {
                    Kind.WORKOUT -> {
                        val o = dao.overrideOn(key)
                        val t = Sched.forDate(today, if (o != null) mapOf(key to o) else emptyMap(), set.event)
                        Sched.isTraining(t) // never remind on rest / recovery days
                    }
                    Kind.WEIGHT -> {
                        val z = ZoneId.systemDefault()
                        val from = today.atStartOfDay(z).toInstant().toEpochMilli()
                        val to = today.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli() - 1
                        dao.weightCount(from, to) == 0
                    }
                    Kind.LUNCH -> dao.lunchCount(key) == 0
                    Kind.HABITS -> true
                }
                if (show && NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
                    val open = PendingIntent.getActivity(
                        ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
                    )
                    val n = NotificationCompat.Builder(ctx, Reminders.CHANNEL)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(ctx.getString(kind.titleRes))
                        .setContentText(ctx.getString(kind.textRes))
                        .setStyle(NotificationCompat.BigTextStyle().bigText(ctx.getString(kind.textRes)))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build()
                    try { NotificationManagerCompat.from(ctx).notify(kind.id, n) } catch (_: SecurityException) {}
                }
                Reminders.schedule(ctx, kind, r.minutes) // next day
            } finally {
                pending.finish()
            }
        }
    }
}

/** Re-arms reminders after reboot, app update, clock change or timezone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Reminders.createChannel(ctx)
                Reminders.scheduleAll(ctx, SettingsStore(ctx).current())
            } finally {
                pending.finish()
            }
        }
    }
}
