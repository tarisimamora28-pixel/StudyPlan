package com.example.calendar

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.AcademicTask
import com.example.data.model.CalendarEventItem
import com.example.data.model.Course
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DeviceCalendarAccount(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val accountType: String
)

object CalendarSyncHelper {

    fun hasCalendarPermission(context: Context): Boolean {
        val read = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        return read && write
    }

    fun queryDeviceCalendars(context: Context): List<DeviceCalendarAccount> {
        if (!hasCalendarPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE
        )
        val result = mutableListOf<DeviceCalendarAccount>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val displayName = cursor.getString(1) ?: "Kalender HP"
                    val accountName = cursor.getString(2) ?: ""
                    val accountType = cursor.getString(3) ?: ""
                    result.add(DeviceCalendarAccount(id, displayName, accountName, accountType))
                }
            }
        }
        return result
    }

    fun detectProviderLabel(account: DeviceCalendarAccount?): String {
        if (account == null) return "Kalender HP"
        val combined = "${account.accountType} ${account.accountName} ${account.displayName}".lowercase()
        return when {
            "google" in combined || "gmail" in combined -> "Google Calendar"
            "outlook" in combined || "exchange" in combined || "office" in combined || "microsoft" in combined -> "Outlook Calendar"
            else -> "Kalender HP"
        }
    }

    fun insertIntoDeviceCalendar(
        context: Context,
        calendarId: Long,
        title: String,
        description: String,
        location: String,
        startMillis: Long,
        endMillis: Long,
        reminderMinutesBefore: Int = 60
    ): Result<Long> {
        if (!hasCalendarPermission(context)) {
            return Result.failure(SecurityException("Izin kalender belum diberikan"))
        }
        return try {
            val values = ContentValues().apply {
                put(CalendarContract.Events.DTSTART, startMillis)
                put(CalendarContract.Events.DTEND, endMillis.coerceAtLeast(startMillis + 1_800_000L))
                put(CalendarContract.Events.TITLE, title)
                put(CalendarContract.Events.DESCRIPTION, description)
                put(CalendarContract.Events.EVENT_LOCATION, location)
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: return Result.failure(IllegalStateException("Gagal menambahkan acara ke kalender"))
            val eventId = uri.lastPathSegment?.toLongOrNull() ?: 0L
            if (eventId > 0L) {
                val reminderValues = ContentValues().apply {
                    put(CalendarContract.Reminders.MINUTES, reminderMinutesBefore)
                    put(CalendarContract.Reminders.EVENT_ID, eventId)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                }
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminderValues)
            }
            Result.success(eventId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openSystemCalendarIntent(
        context: Context,
        title: String,
        description: String,
        location: String,
        startMillis: Long,
        endMillis: Long
    ) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis.coerceAtLeast(startMillis + 1_800_000L))
        }
        runCatching { context.startActivity(intent) }
    }

    fun nextOccurrenceMillisForCourse(course: Course): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val targetCalendarDay = when (course.dayOfWeek.toInt()) {
            1 -> Calendar.MONDAY
            2 -> Calendar.TUESDAY
            3 -> Calendar.WEDNESDAY
            4 -> Calendar.THURSDAY
            5 -> Calendar.FRIDAY
            6 -> Calendar.SATURDAY
            else -> Calendar.SUNDAY
        }
        while (cal.get(Calendar.DAY_OF_WEEK) != targetCalendarDay) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        cal.set(Calendar.HOUR_OF_DAY, (course.startTimeMinutes / 60).toInt())
        cal.set(Calendar.MINUTE, (course.startTimeMinutes % 60).toInt())
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        val durationMin = (course.endTimeMinutes - course.startTimeMinutes).coerceAtLeast(45L)
        return start to (start + durationMin * 60_000L)
    }

    fun shareIcsSchedule(
        context: Context,
        courses: List<Course>,
        tasks: List<AcademicTask>,
        events: List<CalendarEventItem>
    ): Result<Unit> {
        return try {
            val utcFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val sb = StringBuilder()
            sb.appendLine("BEGIN:VCALENDAR")
            sb.appendLine("VERSION:2.0")
            sb.appendLine("PRODID:-//StudyPlan//Jadwal Kuliah//ID")

            courses.forEachIndexed { idx, course ->
                val (start, end) = nextOccurrenceMillisForCourse(course)
                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:course-$idx-${course.code}@studyplan")
                sb.appendLine("DTSTAMP:${utcFmt.format(Date())}")
                sb.appendLine("DTSTART:${utcFmt.format(Date(start))}")
                sb.appendLine("DTEND:${utcFmt.format(Date(end))}")
                sb.appendLine("RRULE:FREQ=WEEKLY;COUNT=16")
                sb.appendLine("SUMMARY:${course.code} - ${course.name}")
                sb.appendLine("LOCATION:${course.room} ${course.building}".trim())
                sb.appendLine("DESCRIPTION:Dosen: ${course.lecturer}")
                sb.appendLine("END:VEVENT")
            }

            tasks.filter { !it.completed }.forEachIndexed { idx, task ->
                val start = task.dueAtMillis - 3_600_000L
                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:task-$idx-${task.id}@studyplan")
                sb.appendLine("DTSTAMP:${utcFmt.format(Date())}")
                sb.appendLine("DTSTART:${utcFmt.format(Date(start))}")
                sb.appendLine("DTEND:${utcFmt.format(Date(task.dueAtMillis))}")
                sb.appendLine("SUMMARY:[${task.taskType}] ${task.title}")
                sb.appendLine("DESCRIPTION:${task.courseName} - ${task.description}")
                sb.appendLine("END:VEVENT")
            }

            events.forEachIndexed { idx, ev ->
                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:event-$idx-${ev.id}@studyplan")
                sb.appendLine("DTSTAMP:${utcFmt.format(Date())}")
                sb.appendLine("DTSTART:${utcFmt.format(Date(ev.startMillis))}")
                sb.appendLine("DTEND:${utcFmt.format(Date(ev.endMillis))}")
                sb.appendLine("SUMMARY:${ev.title}")
                sb.appendLine("LOCATION:${ev.location}")
                sb.appendLine("DESCRIPTION:${ev.notes}")
                sb.appendLine("END:VEVENT")
            }

            sb.appendLine("END:VCALENDAR")

            val dir = File(context.cacheDir, "calendar").apply { mkdirs() }
            val file = File(dir, "StudyPlan_Jadwal.ics")
            file.writeText(sb.toString())

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Jadwal Kuliah & Tugas StudyPlan (.ics)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Sinkronkan ke Google / Outlook / Kalender"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
