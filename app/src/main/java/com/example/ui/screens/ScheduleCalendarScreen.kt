package com.example.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.calendar.CalendarSyncHelper
import com.example.calendar.DeviceCalendarAccount
import com.example.data.model.AcademicTask
import com.example.data.model.CalendarCategory
import com.example.data.model.CalendarEventItem
import com.example.data.model.Course
import com.example.data.model.SyncedProvider
import com.example.location.CampusLocationHelper
import com.example.location.CampusLocationSnapshot
import com.example.ui.ScheduleImportUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.dayOfWeekIndonesian
import com.example.ui.components.formatDateTimeShort
import com.example.ui.components.formatMinutesRange
import com.example.ui.theme.LocalStudyPlanDarkTheme
import com.example.ui.theme.StudyPastels
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun ScheduleCalendarScreen(
    courses: List<Course>,
    tasks: List<AcademicTask>,
    events: List<CalendarEventItem>,
    campusLocation: CampusLocationSnapshot?,
    scheduleImportState: ScheduleImportUiState,
    openImportDialogInitially: Boolean = false,
    onConsumeOpenImportDialog: () -> Unit = {},
    onLocationUpdated: (CampusLocationSnapshot?) -> Unit,
    onAddCourse: (Course) -> Unit,
    onDeleteCourse: (String) -> Unit,
    onAddEvent: (CalendarEventItem) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onImportScheduleFromUri: (Uri) -> Unit,
    onImportScheduleFromText: (String) -> Unit,
    onRemoveImportedPreviewCourse: (Int) -> Unit,
    onConfirmImportedCourses: (List<Course>) -> Unit,
    onResetScheduleImport: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = LocalStudyPlanDarkTheme.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Jadwal & Lokasi, 1=Kalender Akademik & Pribadi
    var selectedDayFilter by remember { mutableLongStateOf(0L) } // 0 = Semua
    var showAddCourseDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var deviceCalendars by remember { mutableStateOf<List<DeviceCalendarAccount>>(emptyList()) }
    var showCalendarPickerDialog by remember { mutableStateOf(false) }
    var pendingSyncPayload by remember { mutableStateOf<Triple<String, String, Pair<Long, Long>>?>(null) }
    var pendingSyncLocation by remember { mutableStateOf("") }

    LaunchedEffect(openImportDialogInitially) {
        if (openImportDialogInitially) {
            selectedTab = 0
            showImportDialog = true
            onConsumeOpenImportDialog()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        if (granted) {
            scope.launch {
                val snap = CampusLocationHelper.fetchCurrentLocation(context)
                onLocationUpdated(snap)
                onMessage(if (snap != null) "Lokasi kelas real-time diperbarui" else "GPS aktif, menunggu sinyal lokasi")
            }
        } else {
            onMessage("Izin lokasi ditolak — jarak ruang kelas tidak dapat diukur")
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            deviceCalendars = CalendarSyncHelper.queryDeviceCalendars(context)
            if (deviceCalendars.isNotEmpty()) {
                showCalendarPickerDialog = true
            } else {
                pendingSyncPayload?.let { (title, desc, range) ->
                    CalendarSyncHelper.openSystemCalendarIntent(context, title, desc, pendingSyncLocation, range.first, range.second)
                }
            }
        } else {
            // Zero-permission fallback via ACTION_INSERT
            pendingSyncPayload?.let { (title, desc, range) ->
                CalendarSyncHelper.openSystemCalendarIntent(context, title, desc, pendingSyncLocation, range.first, range.second)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (CampusLocationHelper.hasLocationPermission(context)) {
            onLocationUpdated(CampusLocationHelper.fetchCurrentLocation(context))
        }
        if (CalendarSyncHelper.hasCalendarPermission(context)) {
            deviceCalendars = CalendarSyncHelper.queryDeviceCalendars(context)
        }
    }

    fun triggerCalendarSync(title: String, desc: String, location: String, startMillis: Long, endMillis: Long) {
        pendingSyncPayload = Triple(title, desc, startMillis to endMillis)
        pendingSyncLocation = location
        if (CalendarSyncHelper.hasCalendarPermission(context)) {
            deviceCalendars = CalendarSyncHelper.queryDeviceCalendars(context)
            if (deviceCalendars.isNotEmpty()) {
                showCalendarPickerDialog = true
            } else {
                CalendarSyncHelper.openSystemCalendarIntent(context, title, desc, location, startMillis, endMillis)
            }
        } else {
            calendarPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Mata Kuliah & Lokasi") },
                    modifier = Modifier.testTag("tab_courses_location")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Kalender & Belajar") },
                    modifier = Modifier.testTag("tab_academic_calendar")
                )
            }
        }

        // Sync Banner (Google / Outlook / HP / .ics)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Sinkronisasi Kalender HP, Google & Outlook",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(
                        text = if (deviceCalendars.isNotEmpty()) {
                            "Terdeteksi ${deviceCalendars.size} kalender di perangkat (${deviceCalendars.take(2).joinToString { CalendarSyncHelper.detectProviderLabel(it) }})."
                        } else {
                            "Sambungkan jadwal kuliah, ujian, dan rencana belajar ke Google Calendar, Outlook, atau kalender bawaan HP."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (courses.isNotEmpty()) {
                                    val c = courses.first()
                                    val (s, e) = CalendarSyncHelper.nextOccurrenceMillisForCourse(c)
                                    triggerCalendarSync("${c.code} - ${c.name}", "Dosen: ${c.lecturer}", "${c.room} ${c.building}".trim(), s, e)
                                } else if (events.isNotEmpty()) {
                                    val ev = events.first()
                                    triggerCalendarSync(ev.title, ev.notes, ev.location, ev.startMillis, ev.endMillis)
                                } else {
                                    onMessage("Tambahkan mata kuliah atau agenda terlebih dahulu")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("sync_device_calendar_button")
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sambung Kalender")
                        }
                        OutlinedButton(
                            onClick = {
                                val res = CalendarSyncHelper.shareIcsSchedule(context, courses, tasks, events)
                                if (res.isFailure) onMessage("Gagal membuat file jadwal .ics")
                            },
                            modifier = Modifier.weight(1f).testTag("export_ics_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor .ICS")
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            item {
                val importSwatch = StudyPastels.swatch(2, isDark)
                Card(
                    colors = CardDefaults.cardColors(containerColor = importSwatch.cardBg),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = importSwatch.iconBg,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = importSwatch.content
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Impor Jadwal dari Soft File",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Unggah PDF, foto/screenshot KRS, Word, Excel, atau CSV agar jadwal terisi otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.testTag("open_import_schedule_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Impor")
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (CampusLocationHelper.hasLocationPermission(context)) {
                                    scope.launch {
                                        val snap = CampusLocationHelper.fetchCurrentLocation(context)
                                        onLocationUpdated(snap)
                                        onMessage(if (snap != null) "Lokasi GPS diperbarui" else "Lokasi belum terbaca")
                                    }
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                                    )
                                }
                            },
                            modifier = Modifier.testTag("refresh_gps_button")
                        ) {
                            Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (campusLocation != null) "GPS Aktif" else "Cek Lokasi")
                        }
                    }
                    Button(
                        onClick = { showAddCourseDialog = true },
                        modifier = Modifier.testTag("add_course_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mata Kuliah")
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedDayFilter == 0L,
                            onClick = { selectedDayFilter = 0L },
                            label = { Text("Semua") }
                        )
                    }
                    items((1L..6L).toList()) { day ->
                        FilterChip(
                            selected = selectedDayFilter == day,
                            onClick = { selectedDayFilter = day },
                            label = { Text(dayOfWeekIndonesian(day)) }
                        )
                    }
                }
            }

            val filteredCourses = courses.filter { selectedDayFilter == 0L || it.dayOfWeek == selectedDayFilter }
            if (filteredCourses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.LocationOn,
                        title = "Belum ada mata kuliah",
                        subtitle = "Tambahkan mata kuliah lengkap dengan ruangan dan koordinat lokasi kelas."
                    )
                }
            } else {
                items(filteredCourses, key = { it.id }) { course ->
                    val courseSwatch = StudyPastels.swatch((course.dayOfWeek.toInt() - 1).coerceAtLeast(0), isDark)
                    val distanceMeters = if (campusLocation != null && course.latitude != null && course.longitude != null) {
                        CampusLocationHelper.distanceInMeters(
                            campusLocation.latitude,
                            campusLocation.longitude,
                            course.latitude,
                            course.longitude
                        )
                    } else null

                    Card(
                        colors = CardDefaults.cardColors(containerColor = courseSwatch.cardBg),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${course.code} • ${course.name}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${dayOfWeekIndonesian(course.dayOfWeek)} • ${formatMinutesRange(course.startTimeMinutes, course.endTimeMinutes)} • ${course.credits} SKS",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteCourse(course.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus mata kuliah")
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${course.room} ${course.building} • ${course.lecturer}".trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val locLabel = when {
                                    distanceMeters == null -> "Lokasi ruang tersimpan"
                                    distanceMeters <= 120L -> "Di area kelas (${distanceMeters}m)"
                                    else -> "Jarak ke kelas: ${distanceMeters}m"
                                }
                                StatusPill(
                                    label = locLabel,
                                    icon = Icons.Filled.MyLocation,
                                    containerColor = if (distanceMeters != null && distanceMeters <= 120L) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (distanceMeters != null && distanceMeters <= 120L) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                TextButton(
                                    onClick = {
                                        val (s, e) = CalendarSyncHelper.nextOccurrenceMillisForCourse(course)
                                        triggerCalendarSync(
                                            "${course.code} - ${course.name}",
                                            "Dosen: ${course.lecturer}",
                                            "${course.room} ${course.building}".trim(),
                                            s,
                                            e
                                        )
                                    }
                                ) {
                                    Text("Ke Kalender")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Academic Calendar + Personal Study Schedule
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Agenda Akademik & Belajar Pribadi",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Button(
                        onClick = { showAddEventDialog = true },
                        modifier = Modifier.testTag("add_calendar_event_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Agenda")
                    }
                }
            }

            if (events.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.EventAvailable,
                        title = "Kalender masih kosong",
                        subtitle = "Tambahkan jadwal ujian, agenda akademik, atau blok waktu belajar pribadi."
                    )
                }
            } else {
                items(events, key = { it.id }) { ev ->
                    val cat = CalendarCategory.safeValueOf(ev.category)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    label = cat.label,
                                    icon = Icons.Filled.CalendarMonth,
                                    containerColor = if (cat == CalendarCategory.UJIAN) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = if (cat == CalendarCategory.UJIAN) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                IconButton(onClick = { onDeleteEvent(ev.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus agenda")
                                }
                            }
                            Text(text = ev.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${formatDateTimeShort(ev.startMillis)} • ${ev.location.ifBlank { "Mandiri" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (ev.notes.isNotBlank()) {
                                Text(text = ev.notes, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        triggerCalendarSync(ev.title, ev.notes, ev.location, ev.startMillis, ev.endMillis)
                                    }
                                ) {
                                    Text("Sinkronkan ke Kalender HP")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCourseDialog) {
        AddCourseDialog(
            campusLocation = campusLocation,
            onDismiss = { showAddCourseDialog = false },
            onSave = { course ->
                onAddCourse(course)
                showAddCourseDialog = false
            }
        )
    }

    if (showImportDialog) {
        ScheduleImportDialog(
            state = scheduleImportState,
            onPickUri = onImportScheduleFromUri,
            onParseText = onImportScheduleFromText,
            onRemoveCourse = onRemoveImportedPreviewCourse,
            onConfirmSave = { coursesToSave ->
                onConfirmImportedCourses(coursesToSave)
                showImportDialog = false
            },
            onDismiss = {
                onResetScheduleImport()
                showImportDialog = false
            }
        )
    }

    if (showAddEventDialog) {
        AddCalendarEventDialog(
            onDismiss = { showAddEventDialog = false },
            onSave = { ev ->
                onAddEvent(ev)
                showAddEventDialog = false
            }
        )
    }

    if (showCalendarPickerDialog && pendingSyncPayload != null) {
        val (title, desc, range) = pendingSyncPayload!!
        AlertDialog(
            onDismissRequest = { showCalendarPickerDialog = false },
            title = { Text("Pilih Kalender Tujuan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pilih akun kalender Google, Outlook, atau kalender lokal di handphone Anda:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    deviceCalendars.take(6).forEach { cal ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val res = CalendarSyncHelper.insertIntoDeviceCalendar(
                                        context = context,
                                        calendarId = cal.id,
                                        title = title,
                                        description = desc,
                                        location = pendingSyncLocation,
                                        startMillis = range.first,
                                        endMillis = range.second
                                    )
                                    showCalendarPickerDialog = false
                                    onMessage(
                                        if (res.isSuccess) "Berhasil disinkronkan ke ${CalendarSyncHelper.detectProviderLabel(cal)}"
                                        else "Gagal menyinkronkan ke kalender"
                                    )
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(cal.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${CalendarSyncHelper.detectProviderLabel(cal)} • ${cal.accountName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCalendarPickerDialog = false
                        CalendarSyncHelper.openSystemCalendarIntent(
                            context, title, desc, pendingSyncLocation, range.first, range.second
                        )
                    }
                ) {
                    Text("Buka Aplikasi Kalender")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarPickerDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun AddCourseDialog(
    campusLocation: CampusLocationSnapshot?,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var lecturer by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var building by remember { mutableStateOf("") }
    var dayOfWeek by remember { mutableLongStateOf(1L) }
    var startHour by remember { mutableIntStateOf(8) }
    var pinLocation by remember { mutableStateOf(campusLocation != null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Mata Kuliah") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kode MK (mis. IF301)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Mata Kuliah *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("course_name_input")
                )
                OutlinedTextField(
                    value = lecturer,
                    onValueChange = { lecturer = it },
                    label = { Text("Dosen Pengampu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("Ruang *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = building,
                        onValueChange = { building = it },
                        label = { Text("Gedung") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Hari Kuliah", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1L..6L).toList()) { d ->
                        FilterChip(
                            selected = dayOfWeek == d,
                            onClick = { dayOfWeek = d },
                            label = { Text(dayOfWeekIndonesian(d).take(3)) }
                        )
                    }
                }
                Text("Jam Mulai: ${startHour.toString().padStart(2, '0')}:00", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(7, 8, 9, 10, 13, 15, 18)) { h ->
                        FilterChip(
                            selected = startHour == h,
                            onClick = { startHour = h },
                            label = { Text("${h}:00") }
                        )
                    }
                }
                if (campusLocation != null) {
                    FilterChip(
                        selected = pinLocation,
                        onClick = { pinLocation = !pinLocation },
                        label = { Text("Sematkan lokasi GPS kampus saat ini") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Course(
                                code = code.ifBlank { "MK" },
                                name = name,
                                lecturer = lecturer,
                                room = room.ifBlank { "R.101" },
                                building = building,
                                dayOfWeek = dayOfWeek,
                                startTimeMinutes = startHour * 60L,
                                endTimeMinutes = (startHour + 2) * 60L,
                                latitude = if (pinLocation) campusLocation?.latitude else null,
                                longitude = if (pinLocation) campusLocation?.longitude else null
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_course_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AddCalendarEventDialog(
    onDismiss: () -> Unit,
    onSave: (CalendarEventItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CalendarCategory.BELAJAR_PRIBADI) }
    var daysAhead by remember { mutableIntStateOf(1) }
    var location by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Agenda Kalender") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Agenda *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CalendarCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Text("Jadwalkan dalam:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0 to "Hari ini", 1 to "Besok", 3 to "3 Hari", 7 to "7 Hari")) { (d, lbl) ->
                        FilterChip(
                            selected = daysAhead == d,
                            onClick = { daysAhead = d },
                            label = { Text(lbl) }
                        )
                    }
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi / Ruang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val cal = Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, daysAhead)
                            if (daysAhead > 0) set(Calendar.HOUR_OF_DAY, 9) else add(Calendar.HOUR_OF_DAY, 1)
                            set(Calendar.MINUTE, 0)
                        }
                        val start = cal.timeInMillis
                        onSave(
                            CalendarEventItem(
                                title = title,
                                category = category.name,
                                startMillis = start,
                                endMillis = start + 5_400_000L,
                                location = location,
                                notes = notes,
                                syncedProvider = SyncedProvider.NONE.name
                            )
                        )
                    }
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ScheduleImportDialog(
    state: ScheduleImportUiState,
    onPickUri: (Uri) -> Unit,
    onParseText: (String) -> Unit,
    onRemoveCourse: (Int) -> Unit,
    onConfirmSave: (List<Course>) -> Unit,
    onDismiss: () -> Unit
) {
    var pastedText by remember { mutableStateOf("") }
    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPickUri(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Impor Jadwal Otomatis") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (state) {
                    is ScheduleImportUiState.Idle,
                    is ScheduleImportUiState.Error -> {
                        if (state is ScheduleImportUiState.Error) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Text(
                            text = "Pilih file KRS / jadwal kuliah (PDF, Foto/Screenshot, Word .docx, Excel .xlsx, atau CSV) untuk mengisi daftar mata kuliah secara otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                filePickerLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "image/*",
                                        "text/plain",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_schedule_file_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Pilih File Jadwal (PDF / Foto / Doc)")
                        }

                        OutlinedTextField(
                            value = pastedText,
                            onValueChange = { pastedText = it },
                            label = { Text("Atau tempel teks jadwal dari portal kampus") },
                            placeholder = { Text("Contoh: Senin 08:00-10:00 Algoritma R.302 Pak Budi") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paste_schedule_text_input")
                        )
                        if (pastedText.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onParseText(pastedText) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("parse_pasted_schedule_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Baca Teks Otomatis")
                            }
                        }
                    }

                    is ScheduleImportUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            Text(
                                text = state.label,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    is ScheduleImportUiState.Preview -> {
                        Text(
                            text = "Ditemukan ${state.courses.size} mata kuliah dari ${state.sourceLabel}. Periksa sebelum menyimpan:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.courses.size) { idx ->
                                val c = state.courses[idx]
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${c.code} • ${c.name}",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "${dayOfWeekIndonesian(c.dayOfWeek)} • ${formatMinutesRange(c.startTimeMinutes, c.endTimeMinutes)} • ${c.room}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (c.lecturer.isNotBlank()) {
                                                Text(
                                                    text = c.lecturer,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onRemoveCourse(idx) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("remove_preview_course_$idx")
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Hapus dari daftar impor"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state is ScheduleImportUiState.Preview) {
                Button(
                    onClick = { onConfirmSave(state.courses) },
                    modifier = Modifier.testTag("confirm_import_schedule_button")
                ) {
                    Text("Simpan ${state.courses.size} MK")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
            }
        },
        dismissButton = {
            if (state is ScheduleImportUiState.Preview) {
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
