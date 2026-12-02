package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AcademicTask
import com.example.data.model.AttendanceRecord
import com.example.data.model.CalendarCategory
import com.example.data.model.CalendarEventItem
import com.example.data.model.Course
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.LectureNote
import com.example.data.model.LinkCategory
import com.example.data.model.SavedLink
import com.example.data.model.StudyLog
import com.example.data.model.SyncedProvider
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.data.model.normalizeSafeHttpUrl
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KuliahKuRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(createConfiguredFirestore(context))

    companion object {
        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            runCatching {
                val settings = firestoreSettings {
                    setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder().build()
                    )
                }
                instance.firestoreSettings = settings
            }
            return instance
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun <T> safeSnapshotFlow(
        userId: String,
        path: String,
        upstream: Flow<T>
    ): Flow<T> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sesi pengguna berubah." }
        emitAll(
            upstream.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId",
        upstream = db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
    )

    fun observeCourses(userId: String): Flow<List<Course>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/courses",
        upstream = db.collection("users").document(userId).collection("courses")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy({ it.dayOfWeek }, { it.startTimeMinutes }))
            }
    )

    fun observeTasks(userId: String): Flow<List<AcademicTask>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/tasks",
        upstream = db.collection("users").document(userId).collection("tasks")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AcademicTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<AcademicTask> { it.completed }.thenBy { it.dueAtMillis })
            }
    )

    fun observeNotes(userId: String): Flow<List<LectureNote>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/notes",
        upstream = db.collection("users").document(userId).collection("notes")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(LectureNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
    )

    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/attendance",
        upstream = db.collection("users").document(userId).collection("attendance")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.scannedAtMillis }
            }
    )

    fun observeStudyLogs(userId: String): Flow<List<StudyLog>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/study_logs",
        upstream = db.collection("users").document(userId).collection("study_logs")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StudyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    )

    fun observeCalendarEvents(userId: String): Flow<List<CalendarEventItem>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/calendar_events",
        upstream = db.collection("users").document(userId).collection("calendar_events")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CalendarEventItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.startMillis }
            }
    )

    fun observeLinks(userId: String): Flow<List<SavedLink>> = safeSnapshotFlow(
        userId = userId,
        path = "users/$userId/links",
        upstream = db.collection("users").document(userId).collection("links")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavedLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
    )

    fun observeForumPosts(userId: String): Flow<List<ForumPost>> = safeSnapshotFlow(
        userId = userId,
        path = "forum_posts",
        upstream = db.collection("forum_posts")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ForumPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    )

    fun observeForumReplies(userId: String, postId: String): Flow<List<ForumReply>> = safeSnapshotFlow(
        userId = userId,
        path = "forum_posts/$postId/replies",
        upstream = db.collection("forum_posts").document(postId).collection("replies")
            .whereEqualTo("postId", postId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ForumReply::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
    )

    suspend fun ensureUserProfile(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum masuk"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Mahasiswa" }.take(80)
                val greeting = "Hallo, $safeName! Siap belajar hari ini?".take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "greetingText" to greeting,
                    "xpPoints" to 10L,
                    "streakDays" to 1L,
                    "unlockedBadges" to emptyList<String>(),
                    "dailyReminderEnabled" to true,
                    "dailyReminderHour" to 19L,
                    "dailyReminderMinute" to 0L,
                    "darkModeEnabled" to false,
                    "offlineModeEnabled" to false,
                    "connectedLink" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGreeting(userId: String, greetingText: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val clean = greetingText.trim().take(100)
            require(clean.isNotEmpty()) { "Sapaan tidak boleh kosong" }
            db.collection("users").document(uid).update(
                mapOf(
                    "greetingText" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConnectedLink(userId: String, rawUrl: String): Result<String> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val normalized = normalizeSafeHttpUrl(rawUrl)
                ?: throw IllegalArgumentException("Format link tidak valid, gunakan https://...")
            db.collection("users").document(uid).update(
                mapOf(
                    "connectedLink" to normalized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        userId: String,
        darkModeEnabled: Boolean? = null,
        offlineModeEnabled: Boolean? = null,
        dailyReminderEnabled: Boolean? = null,
        dailyReminderHour: Int? = null,
        dailyReminderMinute: Int? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            darkModeEnabled?.let { updates["darkModeEnabled"] = it }
            offlineModeEnabled?.let { updates["offlineModeEnabled"] = it }
            dailyReminderEnabled?.let { updates["dailyReminderEnabled"] = it }
            dailyReminderHour?.let { updates["dailyReminderHour"] = it.coerceIn(0, 23).toLong() }
            dailyReminderMinute?.let { updates["dailyReminderMinute"] = it.coerceIn(0, 59).toLong() }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun awardXpAndUnlockBadges(
        userId: String,
        xpDelta: Long,
        badgesToUnlock: List<String> = emptyList(),
        incrementStreak: Boolean = false
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val updates = mutableMapOf<String, Any>(
                "xpPoints" to FieldValue.increment(xpDelta),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (badgesToUnlock.isNotEmpty()) {
                updates["unlockedBadges"] = FieldValue.arrayUnion(*badgesToUnlock.toTypedArray())
            }
            if (incrementStreak) {
                updates["streakDays"] = FieldValue.increment(1L)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCourse(userId: String, course: Course): Result<String> {
        val path = "users/$userId/courses"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("courses").document()
            val payload = mapOf(
                "userId" to uid,
                "code" to course.code.trim().ifBlank { "MK" }.take(20),
                "name" to course.name.trim().take(100),
                "lecturer" to course.lecturer.trim().take(80),
                "room" to course.room.trim().ifBlank { "Ruang Kelas" }.take(60),
                "building" to course.building.trim().take(60),
                "dayOfWeek" to course.dayOfWeek.coerceIn(1L, 7L),
                "startTimeMinutes" to course.startTimeMinutes.coerceIn(0L, 1439L),
                "endTimeMinutes" to course.endTimeMinutes.coerceIn(course.startTimeMinutes, 1439L),
                "latitude" to course.latitude,
                "longitude" to course.longitude,
                "colorHex" to course.colorHex.take(12),
                "credits" to course.credits.coerceIn(1L, 10L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            require(course.name.trim().isNotEmpty()) { "Nama mata kuliah wajib diisi" }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCoursesBatch(userId: String, courses: List<Course>): Result<Int> {
        val path = "users/$userId/courses"
        if (courses.isEmpty()) return Result.success(0)
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val validCourses = courses.filter { it.name.trim().isNotEmpty() }
            require(validCourses.isNotEmpty()) { "Tidak ada mata kuliah valid untuk disimpan" }
            val collection = db.collection("users").document(uid).collection("courses")
            validCourses.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { course ->
                    val docRef = collection.document()
                    val startMin = course.startTimeMinutes.coerceIn(0L, 1439L)
                    val endMin = course.endTimeMinutes.coerceIn(startMin, 1439L)
                    val payload = mapOf(
                        "userId" to uid,
                        "code" to course.code.trim().ifBlank { "MK" }.take(20),
                        "name" to course.name.trim().take(100),
                        "lecturer" to course.lecturer.trim().take(80),
                        "room" to course.room.trim().ifBlank { "Ruang Kelas" }.take(60),
                        "building" to course.building.trim().take(60),
                        "dayOfWeek" to course.dayOfWeek.coerceIn(1L, 7L),
                        "startTimeMinutes" to startMin,
                        "endTimeMinutes" to endMin,
                        "latitude" to course.latitude,
                        "longitude" to course.longitude,
                        "colorHex" to course.colorHex.ifBlank { "#5B8DEF" }.take(12),
                        "credits" to course.credits.coerceIn(1L, 10L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    batch.set(docRef, payload)
                }
                batch.commit().await()
            }
            awardXpAndUnlockBadges(uid, 30L)
            Result.success(validCourses.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCourse(userId: String, courseId: String): Result<Unit> {
        val path = "users/$userId/courses/$courseId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(courseId.isNotBlank())
            db.collection("users").document(uid).collection("courses").document(courseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addTask(userId: String, task: AcademicTask): Result<String> {
        val path = "users/$userId/tasks"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val title = task.title.trim().take(120)
            require(title.isNotEmpty()) { "Judul tugas wajib diisi" }
            val link = normalizeSafeHttpUrl(task.submissionLink)
                ?: throw IllegalArgumentException("Link tugas harus berformat URL valid (contoh: https://...)")
            val docRef = db.collection("users").document(uid).collection("tasks").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title,
                "description" to task.description.trim().take(1000),
                "courseId" to task.courseId.take(128),
                "courseName" to task.courseName.trim().take(100),
                "taskType" to TaskType.safeValueOf(task.taskType).name,
                "dueAtMillis" to task.dueAtMillis.coerceAtLeast(1L),
                "reminderOffsetHours" to task.reminderOffsetHours.coerceIn(3L, 72L),
                "loudAlarmEnabled" to task.loudAlarmEnabled,
                "completed" to false,
                "submissionLink" to link,
                "syncedToCalendar" to task.syncedToCalendar,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(
        userId: String,
        taskId: String,
        completed: Boolean,
        totalCompletedBefore: Int
    ): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(taskId.isNotBlank())
            val updates = mutableMapOf<String, Any>(
                "completed" to completed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (completed) {
                updates["completedAtMillis"] = System.currentTimeMillis()
            }
            db.collection("users").document(uid).collection("tasks").document(taskId)
                .update(updates).await()
            if (completed) {
                val badges = buildList {
                    add("first_task")
                    if (totalCompletedBefore + 1 >= 5) add("five_tasks")
                }
                awardXpAndUnlockBadges(uid, 25L, badges)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markTaskCalendarSynced(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("tasks").document(taskId)
                .update(mapOf("syncedToCalendar" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            awardXpAndUnlockBadges(uid, 10L, listOf("calendar_pro"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNote(userId: String, note: LectureNote): Result<String> {
        val isNew = note.id.isBlank()
        val path = if (isNew) "users/$userId/notes" else "users/$userId/notes/${note.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val title = note.title.trim().take(120)
            require(title.isNotEmpty()) { "Judul catatan wajib diisi" }
            val url = normalizeSafeHttpUrl(note.materialUrl)
                ?: throw IllegalArgumentException("Link materi harus berformat URL valid (contoh: https://...)")
            if (isNew) {
                val docRef = db.collection("users").document(uid).collection("notes").document()
                val payload = mapOf(
                    "userId" to uid,
                    "title" to title,
                    "courseName" to note.courseName.trim().take(100),
                    "content" to note.content.trim().take(10000),
                    "offlineCached" to note.offlineCached,
                    "materialUrl" to url,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                awardXpAndUnlockBadges(uid, 15L, listOf("cloud_writer"))
                Result.success(docRef.id)
            } else {
                db.collection("users").document(uid).collection("notes").document(note.id)
                    .update(
                        mapOf(
                            "title" to title,
                            "courseName" to note.courseName.trim().take(100),
                            "content" to note.content.trim().take(10000),
                            "offlineCached" to note.offlineCached,
                            "materialUrl" to url,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                Result.success(note.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAttendance(userId: String, record: AttendanceRecord): Result<Unit> {
        val path = "users/$userId/attendance"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docRef = db.collection("users").document(uid).collection("attendance").document()
            val payload = mapOf(
                "userId" to uid,
                "courseId" to record.courseId.take(128),
                "courseName" to record.courseName.trim().ifBlank { "Kehadiran Kuliah" }.take(100),
                "qrPayload" to record.qrPayload.trim().ifBlank { "QR_HADIR" }.take(300),
                "roomLabel" to record.roomLabel.trim().take(80),
                "locationVerified" to record.locationVerified,
                "distanceMeters" to record.distanceMeters.coerceIn(0L, 1_000_000L),
                "scannedAtMillis" to record.scannedAtMillis.coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            awardXpAndUnlockBadges(uid, 20L, listOf("qr_regular"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addStudyLog(
        userId: String,
        courseName: String,
        topic: String,
        durationMinutes: Long,
        focusScore: Long
    ): Result<Unit> {
        val path = "users/$userId/study_logs"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanCourse = courseName.trim().ifBlank { "Belajar Mandiri" }.take(100)
            val cleanTopic = topic.trim().ifBlank { "Sesi Fokus" }.take(150)
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val docRef = db.collection("users").document(uid).collection("study_logs").document()
            val payload = mapOf(
                "userId" to uid,
                "courseName" to cleanCourse,
                "topic" to cleanTopic,
                "durationMinutes" to durationMinutes.coerceIn(1L, 720L),
                "focusScore" to focusScore.coerceIn(1L, 5L),
                "dateKey" to dateKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            awardXpAndUnlockBadges(uid, 15L + (durationMinutes / 15L), listOf("study_starter"), incrementStreak = true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCalendarEvent(userId: String, event: CalendarEventItem): Result<String> {
        val path = "users/$userId/calendar_events"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val title = event.title.trim().take(120)
            require(title.isNotEmpty()) { "Judul agenda wajib diisi" }
            val start = event.startMillis.coerceAtLeast(1L)
            val end = event.endMillis.coerceAtLeast(start)
            val docRef = db.collection("users").document(uid).collection("calendar_events").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title,
                "category" to CalendarCategory.safeValueOf(event.category).name,
                "startMillis" to start,
                "endMillis" to end,
                "location" to event.location.trim().take(100),
                "notes" to event.notes.trim().take(500),
                "syncedProvider" to SyncedProvider.safeValueOf(event.syncedProvider).name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            if (event.syncedProvider != SyncedProvider.NONE.name) {
                awardXpAndUnlockBadges(uid, 15L, listOf("calendar_pro"))
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCalendarEvent(userId: String, eventId: String): Result<Unit> {
        val path = "users/$userId/calendar_events/$eventId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("calendar_events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addSavedLink(userId: String, link: SavedLink): Result<String> {
        val path = "users/$userId/links"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val title = link.title.trim().take(100)
            require(title.isNotEmpty()) { "Nama tautan wajib diisi" }
            val normalizedUrl = normalizeSafeHttpUrl(link.url)?.takeIf { it.length in 10..500 }
                ?: throw IllegalArgumentException("URL tautan tidak valid, gunakan format domain atau https://...")
            val docRef = db.collection("users").document(uid).collection("links").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title,
                "url" to normalizedUrl,
                "category" to LinkCategory.safeValueOf(link.category).name,
                "courseName" to link.courseName.trim().take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedLink(userId: String, linkId: String): Result<Unit> {
        val path = "users/$userId/links/$linkId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(linkId.isNotBlank())
            db.collection("users").document(uid).collection("links").document(linkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createForumPost(
        authorName: String,
        courseTag: String,
        title: String,
        body: String
    ): Result<Unit> {
        val path = "forum_posts"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(2000)
            require(cleanTitle.isNotEmpty() && cleanBody.isNotEmpty()) { "Judul dan isi diskusi wajib diisi" }
            val docRef = db.collection("forum_posts").document()
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Mahasiswa" }.take(60),
                "visibility" to "PUBLIC",
                "courseTag" to courseTag.trim().ifBlank { "Umum" }.take(60),
                "title" to cleanTitle,
                "body" to cleanBody,
                "upvotes" to 0L,
                "replyCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            awardXpAndUnlockBadges(uid, 20L, listOf("community_helper"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upvoteForumPost(postId: String): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            requireUserId()
            db.collection("forum_posts").document(postId)
                .update(
                    mapOf(
                        "upvotes" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addForumReply(postId: String, authorName: String, body: String): Result<Unit> {
        val path = "forum_posts/$postId/replies"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(1000)
            require(cleanBody.isNotEmpty()) { "Balasan tidak boleh kosong" }
            val postRef = db.collection("forum_posts").document(postId)
            val replyRef = postRef.collection("replies").document()
            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Mahasiswa" }.take(60),
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "replyCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            awardXpAndUnlockBadges(uid, 10L, listOf("community_helper"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteForumPost(postId: String): Result<Unit> {
        val path = "forum_posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            db.collection("forum_posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteForumReply(postId: String, replyId: String): Result<Unit> {
        val path = "forum_posts/$postId/replies/$replyId"
        return try {
            requireUserId()
            require(postId.isNotBlank() && replyId.isNotBlank())
            db.collection("forum_posts")
                .document(postId)
                .collection("replies")
                .document(replyId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
