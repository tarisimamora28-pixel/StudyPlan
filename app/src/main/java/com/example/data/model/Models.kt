package com.example.data.model

import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TaskType(val label: String) {
    TUGAS("Tugas"),
    UJIAN("Ujian"),
    KUIS("Kuis"),
    PROYEK("Proyek"),
    BELAJAR("Belajar");

    companion object {
        fun safeValueOf(raw: String?): TaskType =
            entries.firstOrNull { it.name == raw } ?: TUGAS
    }
}

enum class CalendarCategory(val label: String) {
    AKADEMIK("Kalender Akademik"),
    UJIAN("Jadwal Ujian"),
    BELAJAR_PRIBADI("Belajar Pribadi");

    companion object {
        fun safeValueOf(raw: String?): CalendarCategory =
            entries.firstOrNull { it.name == raw } ?: AKADEMIK
    }
}

enum class SyncedProvider(val label: String) {
    NONE("Belum Tersinkron"),
    DEVICE("Kalender HP"),
    GOOGLE("Google Calendar"),
    OUTLOOK("Outlook Calendar");

    companion object {
        fun safeValueOf(raw: String?): SyncedProvider =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class LinkCategory(val label: String) {
    TUGAS("Tugas"),
    LMS("LMS / Kuliah"),
    KELAS_ONLINE("Kelas Online"),
    MATERI("Materi & PDF"),
    PORTAL("Portal Kampus");

    companion object {
        fun safeValueOf(raw: String?): LinkCategory =
            entries.firstOrNull { it.name == raw } ?: LMS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Mahasiswa",
    val greetingText: String = "Hallo, Mahasiswa! Siap belajar hari ini?",
    val xpPoints: Long = 0L,
    val streakDays: Long = 1L,
    val unlockedBadges: List<String> = emptyList(),
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Long = 19L,
    val dailyReminderMinute: Long = 0L,
    val darkModeEnabled: Boolean = false,
    val offlineModeEnabled: Boolean = false,
    val connectedLink: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val name: String = "",
    val lecturer: String = "",
    val room: String = "",
    val building: String = "",
    val dayOfWeek: Long = 1L, // 1 = Senin .. 7 = Minggu
    val startTimeMinutes: Long = 480L,
    val endTimeMinutes: Long = 580L,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val colorHex: String = "#286B65",
    val credits: Long = 3L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AcademicTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val courseId: String = "",
    val courseName: String = "",
    val taskType: String = TaskType.TUGAS.name,
    val dueAtMillis: Long = System.currentTimeMillis() + 86_400_000L,
    val reminderOffsetHours: Long = 24L, // 3 (H-3 jam) .. 72 (H-3 hari)
    val loudAlarmEnabled: Boolean = true,
    val completed: Boolean = false,
    val completedAtMillis: Long? = null,
    val submissionLink: String = "",
    val syncedToCalendar: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LectureNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val courseName: String = "",
    val content: String = "",
    val offlineCached: Boolean = true,
    val materialUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseName: String = "",
    val qrPayload: String = "",
    val roomLabel: String = "",
    val locationVerified: Boolean = false,
    val distanceMeters: Long = 0L,
    val scannedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseName: String = "",
    val topic: String = "",
    val durationMinutes: Long = 30L,
    val focusScore: Long = 4L,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalendarEventItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = CalendarCategory.AKADEMIK.name,
    val startMillis: Long = System.currentTimeMillis(),
    val endMillis: Long = System.currentTimeMillis() + 3_600_000L,
    val location: String = "",
    val notes: String = "",
    val syncedProvider: String = SyncedProvider.NONE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedLink(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val url: String = "",
    val category: String = LinkCategory.LMS.name,
    val courseName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ForumPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val visibility: String = "PUBLIC",
    val courseTag: String = "",
    val title: String = "",
    val body: String = "",
    val upvotes: Long = 0L,
    val replyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ForumReply(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class BadgeDefinition(
    val id: String,
    val title: String,
    val description: String,
    val xpReward: Long,
    val iconKey: String
)

object BadgeCatalog {
    val all: List<BadgeDefinition> = listOf(
        BadgeDefinition("first_task", "Penuntas Pertama", "Menyelesaikan tugas kuliah pertamamu", 30L, "check"),
        BadgeDefinition("five_tasks", "Pejuang Deadline", "Menyelesaikan 5 tugas sebelum tenggat", 75L, "bolt"),
        BadgeDefinition("qr_regular", "Hadir Disiplin", "Melakukan absensi QR kelas pertama", 25L, "qr"),
        BadgeDefinition("study_starter", "Fokus Konsisten", "Mencatat sesi progres belajar", 25L, "timer"),
        BadgeDefinition("cloud_writer", "Pencatat Cloud", "Menyimpan catatan kuliah di cloud", 20L, "note"),
        BadgeDefinition("community_helper", "Sahabat Kampus", "Berbagi diskusi di forum komunitas", 30L, "forum"),
        BadgeDefinition("calendar_pro", "Perencana Rapi", "Menyambungkan jadwal ke kalender HP", 20L, "calendar")
    )

    fun levelTitle(xp: Long): String = when {
        xp >= 500 -> "Maestro Kampus"
        xp >= 250 -> "Cum Laude"
        xp >= 100 -> "Mahasiswa Tekun"
        xp >= 30 -> "Penjelajah Ilmu"
        else -> "Mahasiswa Baru"
    }

    fun nextLevelXp(xp: Long): Long = when {
        xp >= 500 -> 1000L
        xp >= 250 -> 500L
        xp >= 100 -> 250L
        xp >= 30 -> 100L
        else -> 30L
    }
}

fun normalizeSafeHttpUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val lower = trimmed.lowercase()
    val candidate = when {
        lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
        trimmed.contains("://") -> return null
        trimmed.substringBefore('/').substringBefore('?').substringBefore('#').contains(':') -> return null
        else -> "https://$trimmed"
    }
    val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
    val scheme = parsed.scheme?.lowercase()
    val host = parsed.host?.trim().orEmpty()
    if ((scheme != "http" && scheme != "https") || host.isEmpty() || !host.contains('.')) {
        return null
    }
    return candidate.take(500)
}

fun isSafeHttpUrl(raw: String): Boolean {
    return normalizeSafeHttpUrl(raw) != null
}
