package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ScheduleImportService
import com.example.data.local.LocalAppPreferences
import com.example.data.local.LocalPreferencesAndOfflineStore
import com.example.data.model.AcademicTask
import com.example.data.model.AttendanceRecord
import com.example.data.model.CalendarEventItem
import com.example.data.model.Course
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.LectureNote
import com.example.data.model.SavedLink
import com.example.data.model.StudyLog
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.normalizeSafeHttpUrl
import com.example.data.repository.KuliahKuRepository
import com.example.location.CampusLocationSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ScheduleImportUiState {
    data object Idle : ScheduleImportUiState
    data class Loading(val label: String) : ScheduleImportUiState
    data class Preview(val sourceLabel: String, val courses: List<Course>) : ScheduleImportUiState
    data class Error(val message: String) : ScheduleImportUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class KuliahKuViewModel(
    private val repository: KuliahKuRepository,
    private val localStore: LocalPreferencesAndOfflineStore,
    private val scheduleImportService: ScheduleImportService,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _scheduleImportState = MutableStateFlow<ScheduleImportUiState>(ScheduleImportUiState.Idle)
    val scheduleImportState: StateFlow<ScheduleImportUiState> = _scheduleImportState.asStateFlow()

    private val _campusLocation = MutableStateFlow<CampusLocationSnapshot?>(null)
    val campusLocation: StateFlow<CampusLocationSnapshot?> = _campusLocation.asStateFlow()

    private val _offlineFallbackNotes = MutableStateFlow<List<LectureNote>>(emptyList())
    val offlineFallbackNotes: StateFlow<List<LectureNote>> = _offlineFallbackNotes.asStateFlow()

    private val _selectedPostId = MutableStateFlow<String?>(null)

    private val _activeBrowserTarget = MutableStateFlow<Pair<String, String>?>(null)
    val activeBrowserTarget: StateFlow<Pair<String, String>?> = _activeBrowserTarget.asStateFlow()

    val localPrefs: StateFlow<LocalAppPreferences> = localStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalAppPreferences())

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .onEach { prof ->
            val cloudLink = prof?.connectedLink.orEmpty()
            if (cloudLink.isNotBlank() && localPrefs.value.connectedLink != cloudLink) {
                localStore.setConnectedLink(cloudLink)
            }
        }
        .toUiState("profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val coursesState: StateFlow<UiState<List<Course>>> = repository.observeCourses(currentUserId)
        .toUiState("courses")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tasksState: StateFlow<UiState<List<AcademicTask>>> = repository.observeTasks(currentUserId)
        .toUiState("tasks")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notesState: StateFlow<UiState<List<LectureNote>>> = repository.observeNotes(currentUserId)
        .onEach { notes ->
            localStore.syncOfflineMaterials(notes)
            _offlineFallbackNotes.value = notes.filter { it.offlineCached }
        }
        .toUiState("notes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> = repository.observeAttendance(currentUserId)
        .toUiState("attendance")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val studyLogsState: StateFlow<UiState<List<StudyLog>>> = repository.observeStudyLogs(currentUserId)
        .toUiState("studyLogs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val calendarEventsState: StateFlow<UiState<List<CalendarEventItem>>> = repository.observeCalendarEvents(currentUserId)
        .toUiState("calendarEvents")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val linksState: StateFlow<UiState<List<SavedLink>>> = repository.observeLinks(currentUserId)
        .toUiState("links")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val forumPostsState: StateFlow<UiState<List<ForumPost>>> = repository.observeForumPosts(currentUserId)
        .toUiState("forumPosts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val selectedPostRepliesState: StateFlow<UiState<List<ForumReply>>> = _selectedPostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeForumReplies(currentUserId, postId).toUiState("forumReplies")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    init {
        viewModelScope.launch {
            _offlineFallbackNotes.value = localStore.readOfflineMaterials()
            repository.ensureUserProfile(initialDisplayName)
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("KuliahKuVM", "Error observing $label", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat $label"))
            }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun updateCampusLocation(snapshot: CampusLocationSnapshot?) {
        _campusLocation.value = snapshot
    }

    fun updateGreeting(greeting: String) {
        viewModelScope.launch {
            localStore.setGreetingOverride(greeting)
            val res = repository.updateGreeting(currentUserId, greeting)
            _snackbarMessage.value = if (res.isSuccess) "Sapaan depan diperbarui!" else res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan sapaan"
        }
    }

    fun saveConnectedLink(rawUrl: String, showToast: Boolean = false): String? {
        val normalized = normalizeSafeHttpUrl(rawUrl)
        if (normalized.isNullOrBlank()) {
            if (showToast) {
                _snackbarMessage.value = "Link tidak valid, gunakan format domain atau https://..."
            }
            return null
        }
        viewModelScope.launch {
            localStore.setConnectedLink(normalized)
            val res = repository.updateConnectedLink(currentUserId, normalized)
            if (showToast) {
                _snackbarMessage.value = if (res.isSuccess) {
                    "Link otomatis tersimpan permanen"
                } else {
                    "Link tersimpan di perangkat (sinkronisasi cloud tertunda)"
                }
            }
        }
        return normalized
    }

    fun clearConnectedLink() {
        viewModelScope.launch {
            localStore.setConnectedLink("")
            repository.updateConnectedLink(currentUserId, "")
            _snackbarMessage.value = "Kolom link dikosongkan"
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            localStore.setDarkMode(enabled)
            repository.updatePreferences(currentUserId, darkModeEnabled = enabled)
        }
    }

    fun toggleOfflineMode(enabled: Boolean) {
        viewModelScope.launch {
            localStore.setOfflineMode(enabled)
            repository.updatePreferences(currentUserId, offlineModeEnabled = enabled)
            _snackbarMessage.value = if (enabled) {
                "Mode Offline aktif — materi tersimpan siap diakses tanpa internet"
            } else {
                "Mode Online aktif — sinkronisasi cloud real-time berjalan"
            }
        }
    }

    fun updateDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            localStore.setDailyReminder(enabled, hour, minute)
            val res = repository.updatePreferences(
                currentUserId,
                dailyReminderEnabled = enabled,
                dailyReminderHour = hour,
                dailyReminderMinute = minute
            )
            _snackbarMessage.value = if (res.isSuccess) {
                if (enabled) "Pengingat harian disetel pukul ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
                else "Pengingat harian dimatikan"
            } else {
                "Gagal memperbarui pengingat harian"
            }
        }
    }

    fun addCourse(course: Course) {
        viewModelScope.launch {
            val res = repository.addCourse(currentUserId, course)
            _snackbarMessage.value = if (res.isSuccess) "Mata kuliah ditambahkan ke jadwal" else res.exceptionOrNull()?.localizedMessage ?: "Gagal menambah mata kuliah"
        }
    }

    fun deleteCourse(courseId: String) {
        viewModelScope.launch {
            val res = repository.deleteCourse(currentUserId, courseId)
            _snackbarMessage.value = if (res.isSuccess) "Mata kuliah dihapus" else "Gagal menghapus mata kuliah"
        }
    }

    fun addTask(task: AcademicTask) {
        viewModelScope.launch {
            val res = repository.addTask(currentUserId, task)
            _snackbarMessage.value = if (res.isSuccess) "Tugas & alarm pengingat disimpan" else res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan tugas"
        }
    }

    fun toggleTaskCompleted(task: AcademicTask, completed: Boolean, totalCompletedBefore: Int) {
        viewModelScope.launch {
            val res = repository.toggleTaskCompleted(currentUserId, task.id, completed, totalCompletedBefore)
            if (res.isSuccess && completed) {
                _snackbarMessage.value = "Tugas selesai! +25 XP diperoleh"
            } else if (res.isFailure) {
                _snackbarMessage.value = "Gagal memperbarui status tugas"
            }
        }
    }

    fun markTaskCalendarSynced(taskId: String) {
        viewModelScope.launch {
            repository.markTaskCalendarSynced(currentUserId, taskId)
            _snackbarMessage.value = "Jadwal tersambung ke kalender HP (+10 XP)"
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val res = repository.deleteTask(currentUserId, taskId)
            if (res.isFailure) _snackbarMessage.value = "Gagal menghapus tugas"
        }
    }

    fun saveNote(note: LectureNote) {
        viewModelScope.launch {
            val res = repository.saveNote(currentUserId, note)
            _snackbarMessage.value = if (res.isSuccess) {
                if (note.offlineCached) "Catatan tersimpan ke cloud & mode offline" else "Catatan tersimpan ke cloud"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan catatan"
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteNote(currentUserId, noteId)
            if (res.isFailure) _snackbarMessage.value = "Gagal menghapus catatan"
        }
    }

    fun recordAttendance(record: AttendanceRecord) {
        viewModelScope.launch {
            val res = repository.recordAttendance(currentUserId, record)
            _snackbarMessage.value = if (res.isSuccess) {
                "Kehadiran ${record.courseName} tercatat! +20 XP"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mencatat kehadiran"
            }
        }
    }

    fun addStudyLog(courseName: String, topic: String, durationMinutes: Long, focusScore: Long) {
        viewModelScope.launch {
            val res = repository.addStudyLog(currentUserId, courseName, topic, durationMinutes, focusScore)
            _snackbarMessage.value = if (res.isSuccess) {
                "Progres belajar ${durationMinutes}m tercatat! +${15 + durationMinutes / 15} XP"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal mencatat progres belajar"
            }
        }
    }

    fun addCalendarEvent(event: CalendarEventItem) {
        viewModelScope.launch {
            val res = repository.addCalendarEvent(currentUserId, event)
            _snackbarMessage.value = if (res.isSuccess) "Agenda kalender disimpan" else res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan agenda"
        }
    }

    fun deleteCalendarEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteCalendarEvent(currentUserId, eventId)
        }
    }

    fun openInAppLink(title: String, rawUrl: String): Boolean {
        val normalized = normalizeSafeHttpUrl(rawUrl)
        if (normalized.isNullOrBlank()) {
            _snackbarMessage.value = "Link tidak valid, gunakan format https://..."
            return false
        }
        _activeBrowserTarget.value = title.trim().ifBlank { "Tautan Kuliah" } to normalized
        return true
    }

    fun closeInAppLink() {
        _activeBrowserTarget.value = null
    }

    fun addSavedLink(link: SavedLink) {
        viewModelScope.launch {
            val res = repository.addSavedLink(currentUserId, link)
            _snackbarMessage.value = if (res.isSuccess) {
                "Tautan tersambung ke StudyPlan"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan tautan"
            }
        }
    }

    fun deleteSavedLink(linkId: String) {
        viewModelScope.launch {
            val res = repository.deleteSavedLink(currentUserId, linkId)
            _snackbarMessage.value = if (res.isSuccess) "Tautan dihapus" else "Gagal menghapus tautan"
        }
    }

    fun selectForumPost(postId: String?) {
        _selectedPostId.value = postId
    }

    fun createForumPost(authorName: String, courseTag: String, title: String, body: String) {
        viewModelScope.launch {
            val res = repository.createForumPost(authorName, courseTag, title, body)
            _snackbarMessage.value = if (res.isSuccess) "Diskusi dipublikasikan (+20 XP)" else res.exceptionOrNull()?.localizedMessage ?: "Gagal mempublikasikan diskusi"
        }
    }

    fun upvoteForumPost(postId: String) {
        viewModelScope.launch {
            repository.upvoteForumPost(postId)
        }
    }

    fun addForumReply(postId: String, authorName: String, body: String) {
        viewModelScope.launch {
            val res = repository.addForumReply(postId, authorName, body)
            _snackbarMessage.value = if (res.isSuccess) "Balasan terkirim (+10 XP)" else res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim balasan"
        }
    }

    fun deleteForumPost(postId: String) {
        viewModelScope.launch {
            val res = repository.deleteForumPost(postId)
            if (res.isSuccess) {
                if (_selectedPostId.value == postId) {
                    _selectedPostId.value = null
                }
                _snackbarMessage.value = "Diskusi dihapus"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus diskusi"
            }
        }
    }

    fun deleteForumReply(postId: String, replyId: String) {
        viewModelScope.launch {
            val res = repository.deleteForumReply(postId, replyId)
            _snackbarMessage.value = if (res.isSuccess) "Balasan dihapus" else res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus balasan"
        }
    }

    fun importScheduleFromUri(uri: Uri) {
        viewModelScope.launch {
            _scheduleImportState.value = ScheduleImportUiState.Loading("Membaca file jadwal dengan StudyPlan AI...")
            val res = scheduleImportService.extractScheduleFromUri(uri)
            res.onSuccess { (fileName, extracted) ->
                _scheduleImportState.value = ScheduleImportUiState.Preview(fileName, extracted)
            }.onFailure { err ->
                _scheduleImportState.value = ScheduleImportUiState.Error(
                    err.localizedMessage ?: "Gagal membaca file jadwal."
                )
            }
        }
    }

    fun importScheduleFromText(rawText: String) {
        viewModelScope.launch {
            _scheduleImportState.value = ScheduleImportUiState.Loading("Menganalisis teks jadwal kuliah...")
            val res = scheduleImportService.extractScheduleFromText(rawText)
            res.onSuccess { extracted ->
                _scheduleImportState.value = ScheduleImportUiState.Preview("Teks Jadwal", extracted)
            }.onFailure { err ->
                _scheduleImportState.value = ScheduleImportUiState.Error(
                    err.localizedMessage ?: "Gagal menganalisis teks jadwal."
                )
            }
        }
    }

    fun removeImportedPreviewCourse(index: Int) {
        val current = _scheduleImportState.value as? ScheduleImportUiState.Preview ?: return
        val updated = current.courses.filterIndexed { idx, _ -> idx != index }
        _scheduleImportState.value = if (updated.isEmpty()) {
            ScheduleImportUiState.Idle
        } else {
            current.copy(courses = updated)
        }
    }

    fun confirmImportedCourses(coursesToSave: List<Course>) {
        if (coursesToSave.isEmpty()) return
        viewModelScope.launch {
            _scheduleImportState.value = ScheduleImportUiState.Loading("Menyimpan ${coursesToSave.size} mata kuliah ke jadwal...")
            val res = repository.addCoursesBatch(currentUserId, coursesToSave)
            if (res.isSuccess) {
                val count = res.getOrDefault(coursesToSave.size)
                _scheduleImportState.value = ScheduleImportUiState.Idle
                _snackbarMessage.value = "$count mata kuliah otomatis ditambahkan ke jadwal (+30 XP)!"
            } else {
                _scheduleImportState.value = ScheduleImportUiState.Error(
                    res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan jadwal impor."
                )
            }
        }
    }

    fun resetScheduleImportState() {
        _scheduleImportState.value = ScheduleImportUiState.Idle
    }
}
