package com.example.planer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object AlarmScheduler {

    fun scheduleNext(context: Context, task: Task) {
        val trigger = nextTriggerMillis(task) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).putExtra("taskId", task.id)
        val pi = PendingIntent.getBroadcast(
            context, task.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    fun cancel(context: Context, taskId: Int) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context, taskId, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            context.getSystemService(AlarmManager::class.java)?.cancel(pi)
        }
    }

    fun rescheduleAll(context: Context) {
        TaskStore.load(context).forEach { task ->
            if (task.repeatMode != RepeatMode.ONCE || task.dateTime > System.currentTimeMillis()) {
                scheduleNext(context, task)
            }
        }
    }

    fun nextTriggerMillis(task: Task): Long? {
        val zone = ZoneId.systemDefault()
        if (task.repeatMode == RepeatMode.ONCE) {
            return if (task.dateTime > System.currentTimeMillis()) task.dateTime else null
        }
        val time = Instant.ofEpochMilli(task.dateTime).atZone(zone).toLocalTime()
        var candidate = ZonedDateTime.now(zone).with(time)
        if (!candidate.isAfter(ZonedDateTime.now(zone))) candidate = candidate.plusDays(1)
        repeat(8) {
            val ok = when (task.repeatMode) {
                RepeatMode.DAILY -> true
                RepeatMode.WEEKDAYS ->
                    candidate.dayOfWeek != DayOfWeek.SATURDAY && candidate.dayOfWeek != DayOfWeek.SUNDAY
                RepeatMode.WEEKENDS ->
                    candidate.dayOfWeek == DayOfWeek.SATURDAY || candidate.dayOfWeek == DayOfWeek.SUNDAY
                RepeatMode.ONCE -> false
            }
            if (ok) return candidate.toInstant().toEpochMilli()
            candidate = candidate.plusDays(1)
        }
        return null
    }
}
