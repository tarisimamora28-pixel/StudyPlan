package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_TASK_REMINDER = "kuliahku_task_reminder"
    const val CHANNEL_EXAM_URGENT = "kuliahku_exam_urgent"
    const val CHANNEL_DAILY_STUDY = "kuliahku_daily_study"
    const val CHANNEL_LOUD_ALARM = "kuliahku_loud_alarm"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val taskChannel = NotificationChannel(
            CHANNEL_TASK_REMINDER,
            "Pengingat Tugas Mingguan",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifikasi otomatis pengingat tugas kuliah H-3 hari hingga H-3 jam"
            enableVibration(true)
        }

        val examChannel = NotificationChannel(
            CHANNEL_EXAM_URGENT,
            "Ujian & Tenggat Mendesak",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifikasi khusus ujian mendatang dan deadline mendesak"
            enableVibration(true)
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .build()
            )
        }

        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY_STUDY,
            "Pengingat Belajar Harian",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pengingat harian konsistensi belajar yang dapat disesuaikan"
            enableVibration(true)
        }

        val loudAlarmChannel = NotificationChannel(
            CHANNEL_LOUD_ALARM,
            "Alarm Keras Jadwal & Deadline",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alarm berbunyi keras saat jadwal kuliah atau tenggat waktu tugas sudah dekat"
            enableVibration(true)
            setBypassDnd(true)
        }

        nm.createNotificationChannels(listOf(taskChannel, examChannel, dailyChannel, loudAlarmChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        message: String
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
