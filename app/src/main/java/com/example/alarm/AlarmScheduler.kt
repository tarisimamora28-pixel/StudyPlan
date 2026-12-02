package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.model.AcademicTask
import com.example.data.model.CalendarEventItem
import com.example.data.model.TaskType
import java.util.Calendar

object AlarmScheduler {

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_SUBTITLE = "extra_subtitle"
    const val EXTRA_IS_LOUD = "extra_is_loud"
    const val EXTRA_IS_URGENT_EXAM = "extra_is_urgent_exam"
    const val EXTRA_IS_DAILY_STUDY = "extra_is_daily_study"
    const val EXTRA_ALARM_ID = "extra_alarm_id"

    private const val DAILY_STUDY_REQUEST_CODE = 90001
    private const val TEST_ALARM_REQUEST_CODE = 90002

    fun scheduleTaskAlarms(context: Context, tasks: List<AcademicTask>) {
        NotificationHelper.ensureChannels(context)
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            val baseCode = task.id.hashCode().and(0x0FFFFFFF)
            val preAlertCode = baseCode + 1
            val urgentH3Code = baseCode + 2

            if (task.completed || task.dueAtMillis <= now) {
                cancelAlarm(context, preAlertCode)
                cancelAlarm(context, urgentH3Code)
                return@forEach
            }

            // 1. Offset reminder (H-3 hari .. H-3 jam)
            val offsetMillis = task.reminderOffsetHours.coerceIn(3L, 72L) * 3_600_000L
            val triggerAt = task.dueAtMillis - offsetMillis
            val isExam = task.taskType == TaskType.UJIAN.name
            val labelOffset = if (task.reminderOffsetHours >= 24L) {
                "H-${task.reminderOffsetHours / 24} Hari"
            } else {
                "H-${task.reminderOffsetHours} Jam"
            }
            if (triggerAt > now) {
                scheduleSingle(
                    context = context,
                    requestCode = preAlertCode,
                    triggerAtMillis = triggerAt,
                    title = if (isExam) "Ujian Mendatang ($labelOffset): ${task.title}" else "Pengingat Tugas ($labelOffset): ${task.title}",
                    subtitle = "${task.courseName.ifBlank { "Kuliah" }} — Segera selesaikan sebelum tenggat!",
                    isLoud = task.loudAlarmEnabled && task.reminderOffsetHours <= 6L,
                    isUrgentExam = isExam || task.reminderOffsetHours <= 12L,
                    isDailyStudy = false
                )
            }

            // 2. Final H-3 jam loud alarm if enabled
            val h3Trigger = task.dueAtMillis - 3L * 3_600_000L
            if (task.loudAlarmEnabled && h3Trigger > now) {
                scheduleSingle(
                    context = context,
                    requestCode = urgentH3Code,
                    triggerAtMillis = h3Trigger,
                    title = "ALARM DEADLINE H-3 JAM: ${task.title}",
                    subtitle = "${task.courseName.ifBlank { "Mata Kuliah" }} akan berakhir dalam 3 jam!",
                    isLoud = true,
                    isUrgentExam = true,
                    isDailyStudy = false
                )
            }
        }
    }

    fun scheduleEventAlarms(context: Context, events: List<CalendarEventItem>) {
        val now = System.currentTimeMillis()
        events.forEach { ev ->
            val code = ("ev_" + ev.id).hashCode().and(0x0FFFFFFF)
            val triggerAt = ev.startMillis - 1_800_000L // 30 mins before event
            if (triggerAt > now) {
                val isExam = ev.category == "UJIAN"
                scheduleSingle(
                    context = context,
                    requestCode = code,
                    triggerAtMillis = triggerAt,
                    title = if (isExam) "Ujian Sebentar Lagi: ${ev.title}" else "Jadwal Mendatang: ${ev.title}",
                    subtitle = "Mulai 30 menit lagi${if (ev.location.isNotBlank()) " di ${ev.location}" else ""}",
                    isLoud = isExam,
                    isUrgentExam = isExam,
                    isDailyStudy = false
                )
            }
        }
    }

    fun scheduleDailyStudyReminder(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int
    ) {
        if (!enabled) {
            cancelAlarm(context, DAILY_STUDY_REQUEST_CODE)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        scheduleSingle(
            context = context,
            requestCode = DAILY_STUDY_REQUEST_CODE,
            triggerAtMillis = cal.timeInMillis,
            title = "Waktunya Konsisten Belajar!",
            subtitle = "Luangkan 25 menit untuk mencatat progres belajar dan menjaga streak harianmu.",
            isLoud = false,
            isUrgentExam = false,
            isDailyStudy = true
        )
    }

    fun triggerTestLoudAlarm(context: Context, title: String = "Uji Alarm Keras StudyPlan", subtitle: String = "Contoh alarm jadwal kuliah & tenggat waktu H-3 jam berbunyi keras.") {
        NotificationHelper.ensureChannels(context)
        val serviceIntent = Intent(context, AlarmRingtoneService::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_ALARM_ID, TEST_ALARM_REQUEST_CODE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
        val activityIntent = Intent(context, LoudAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_ALARM_ID, TEST_ALARM_REQUEST_CODE)
        }
        context.startActivity(activityIntent)
    }

    fun scheduleSnooze(context: Context, title: String, subtitle: String, minutes: Int = 10) {
        val trigger = System.currentTimeMillis() + minutes * 60_000L
        scheduleSingle(
            context = context,
            requestCode = TEST_ALARM_REQUEST_CODE + 5,
            triggerAtMillis = trigger,
            title = "Snooze Alarm: $title",
            subtitle = subtitle,
            isLoud = true,
            isUrgentExam = true,
            isDailyStudy = false
        )
    }

    private fun scheduleSingle(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        title: String,
        subtitle: String,
        isLoud: Boolean,
        isUrgentExam: Boolean,
        isDailyStudy: Boolean
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_IS_LOUD, isLoud)
            putExtra(EXTRA_IS_URGENT_EXAM, isUrgentExam)
            putExtra(EXTRA_IS_DAILY_STUDY, isDailyStudy)
            putExtra(EXTRA_ALARM_ID, requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true

        if (canExact) {
            runCatching {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }.onFailure {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    fun cancelAlarm(context: Context, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }
}
