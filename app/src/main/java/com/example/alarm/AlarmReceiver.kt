package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Pengingat StudyPlan"
        val subtitle = intent.getStringExtra(AlarmScheduler.EXTRA_SUBTITLE) ?: "Cek jadwal dan tugas Anda."
        val isLoud = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_LOUD, false)
        val isUrgentExam = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_URGENT_EXAM, false)
        val isDailyStudy = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_DAILY_STUDY, false)
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, 1001)

        if (isLoud) {
            val serviceIntent = Intent(context, AlarmRingtoneService::class.java).apply {
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_SUBTITLE, subtitle)
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } else {
            val channel = when {
                isUrgentExam -> NotificationHelper.CHANNEL_EXAM_URGENT
                isDailyStudy -> NotificationHelper.CHANNEL_DAILY_STUDY
                else -> NotificationHelper.CHANNEL_TASK_REMINDER
            }
            NotificationHelper.showReminderNotification(
                context = context,
                notificationId = alarmId,
                channelId = channel,
                title = title,
                message = subtitle
            )
        }
    }
}
