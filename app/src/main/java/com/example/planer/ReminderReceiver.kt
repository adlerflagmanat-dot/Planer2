package com.example.planer

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("taskId", -1)
        if (id == -1) return
        val task = TaskStore.load(context).firstOrNull { it.id == id } ?: return
        if (task.done) return
        showNotification(context, task)
        if (task.repeatMode != RepeatMode.ONCE) {
            AlarmScheduler.scheduleNext(context, task)
        }
    }

    private fun showNotification(context: Context, task: Task) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Напоминания", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val time = DateTimeFormatter.ofPattern("HH:mm")
            .format(Instant.ofEpochMilli(task.dateTime).atZone(ZoneId.systemDefault()))
        val text = when (task.repeatMode) {
            RepeatMode.ONCE -> "Напоминание"
            RepeatMode.DAILY -> "Каждый день, $time"
            RepeatMode.WEEKDAYS -> "По будням, $time"
            RepeatMode.WEEKENDS -> "По выходным, $time"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        nm.notify(task.id, notification)
    }

    companion object {
        const val CHANNEL = "reminders"
    }
}
