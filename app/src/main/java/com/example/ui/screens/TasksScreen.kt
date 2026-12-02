package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.calendar.CalendarSyncHelper
import com.example.data.model.AcademicTask
import com.example.data.model.Course
import com.example.data.model.TaskType
import com.example.data.model.normalizeSafeHttpUrl
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTimeShort
import com.example.ui.components.formatDeadlineBadge

@Composable
fun TasksScreen(
    tasks: List<AcademicTask>,
    courses: List<Course>,
    openAddDialogInitially: Boolean = false,
    onConsumeOpenAddDialog: () -> Unit = {},
    onAddTask: (AcademicTask) -> Unit,
    onToggleTask: (AcademicTask, Boolean) -> Unit,
    onSyncTaskCalendar: (AcademicTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenInAppLink: (title: String, url: String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var filterIndex by remember { mutableIntStateOf(0) } // 0=Aktif, 1=Ujian & Mendesak, 2=Selesai, 3=Semua
    var showAddDialog by remember(openAddDialogInitially) { mutableStateOf(openAddDialogInitially) }

    val filteredTasks = remember(tasks, filterIndex) {
        val now = System.currentTimeMillis()
        when (filterIndex) {
            0 -> tasks.filter { !it.completed }
            1 -> tasks.filter { !it.completed && (it.taskType == TaskType.UJIAN.name || it.dueAtMillis - now <= 86_400_000L * 3) }
            2 -> tasks.filter { it.completed }
            else -> tasks
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("fab_add_task")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah tugas")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val labels = listOf("Aktif", "Ujian & Mendesak", "Selesai", "Semua")
                    items(labels.indices.toList()) { idx ->
                        FilterChip(
                            selected = filterIndex == idx,
                            onClick = { filterIndex = idx },
                            label = { Text(labels[idx]) }
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.TaskAlt,
                        title = "Daftar tugas kosong",
                        subtitle = "Ketuk + untuk menambah tugas mingguan, ujian, pengingat H-3 hari sampai H-3 jam, serta link tugas online."
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    val (deadlineText, urgent) = formatDeadlineBadge(task.dueAtMillis)
                    val offsetLabel = if (task.reminderOffsetHours >= 24L) {
                        "Pengingat H-${task.reminderOffsetHours / 24} Hari"
                    } else {
                        "Pengingat H-${task.reminderOffsetHours} Jam"
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = task.completed,
                                    onCheckedChange = { checked -> onToggleTask(task, checked) },
                                    modifier = Modifier.testTag("task_checkbox_${task.id}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else null
                                    )
                                    Text(
                                        text = "${TaskType.safeValueOf(task.taskType).label} • ${task.courseName.ifBlank { "Umum" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteTask(task.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus tugas")
                                }
                            }

                            if (task.description.isNotBlank()) {
                                Text(
                                    text = task.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    StatusPill(
                                        label = if (task.completed) "Selesai" else "$deadlineText (${formatDateTimeShort(task.dueAtMillis)})",
                                        icon = Icons.Filled.TaskAlt,
                                        containerColor = if (urgent && !task.completed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (urgent && !task.completed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                item {
                                    StatusPill(
                                        label = if (task.loudAlarmEnabled) "$offsetLabel • Alarm Keras" else offsetLabel,
                                        icon = Icons.Filled.AlarmOn,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (task.submissionLink.isNotBlank()) {
                                    Button(
                                        onClick = { onOpenInAppLink(task.title, task.submissionLink) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("open_task_link_${task.id}")
                                    ) {
                                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Buka Link Tugas")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        CalendarSyncHelper.openSystemCalendarIntent(
                                            context = context,
                                            title = "[${task.taskType}] ${task.title}",
                                            description = "${task.courseName} — ${task.description}",
                                            location = task.submissionLink,
                                            startMillis = task.dueAtMillis - 3_600_000L,
                                            endMillis = task.dueAtMillis
                                        )
                                        onSyncTaskCalendar(task)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (task.syncedToCalendar) "Tersambung" else "Ke Kalender")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            courses = courses,
            onDismiss = {
                showAddDialog = false
                onConsumeOpenAddDialog()
            },
            onSave = { newTask ->
                onAddTask(newTask)
                showAddDialog = false
                onConsumeOpenAddDialog()
            },
            onInvalid = onMessage
        )
    }
}

@Composable
private fun AddTaskDialog(
    courses: List<Course>,
    onDismiss: () -> Unit,
    onSave: (AcademicTask) -> Unit,
    onInvalid: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCourse by remember { mutableStateOf(courses.firstOrNull()) }
    var customCourseName by remember { mutableStateOf(courses.firstOrNull()?.name ?: "") }
    var taskType by remember { mutableStateOf(TaskType.TUGAS) }
    var dueOffsetHours by remember { mutableLongStateOf(24L) } // default 1 hari lagi
    var reminderOffsetHours by remember { mutableLongStateOf(24L) } // H-3 jam (3) .. H-3 hari (72)
    var submissionLink by remember { mutableStateOf("") }
    var loudAlarmEnabled by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tugas / Ujian") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Tugas / Ujian *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("task_title_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = customCourseName,
                        onValueChange = { customCourseName = it },
                        label = { Text("Mata Kuliah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (courses.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(courses) { c ->
                                FilterChip(
                                    selected = selectedCourse?.id == c.id,
                                    onClick = {
                                        selectedCourse = c
                                        customCourseName = c.name
                                    },
                                    label = { Text(c.code) }
                                )
                            }
                        }
                    }
                }
                item {
                    Text("Jenis", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TaskType.entries) { type ->
                            FilterChip(
                                selected = taskType == type,
                                onClick = { taskType = type },
                                label = { Text(type.label) }
                            )
                        }
                    }
                }
                item {
                    Text("Batas Waktu Deadline", style = MaterialTheme.typography.labelMedium)
                    val dueChoices = listOf(
                        4L to "4 Jam lagi",
                        12L to "12 Jam lagi",
                        24L to "1 Hari lagi",
                        72L to "3 Hari lagi",
                        168L to "7 Hari lagi"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(dueChoices) { (hrs, lbl) ->
                            FilterChip(
                                selected = dueOffsetHours == hrs,
                                onClick = { dueOffsetHours = hrs },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                item {
                    Text("Pengingat Otomatis (H-3 Hari s.d. H-3 Jam)", style = MaterialTheme.typography.labelMedium)
                    val remChoices = listOf(
                        72L to "H-3 Hari",
                        48L to "H-2 Hari",
                        24L to "H-1 Hari",
                        12L to "H-12 Jam",
                        3L to "H-3 Jam"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(remChoices) { (hrs, lbl) ->
                            FilterChip(
                                selected = reminderOffsetHours == hrs,
                                onClick = { reminderOffsetHours = hrs },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = submissionLink,
                        onValueChange = { submissionLink = it },
                        label = { Text("Link Tugas Online (https://...)") },
                        leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("task_link_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Catatan / Instruksi Tugas") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { loudAlarmEnabled = !loudAlarmEnabled }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bunyikan Alarm Keras", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Otomatis berbunyi keras saat mendekati deadline H-3 jam",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = loudAlarmEnabled,
                            onCheckedChange = { loudAlarmEnabled = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) {
                        onInvalid("Judul tugas wajib diisi")
                        return@Button
                    }
                    val normalizedLink = normalizeSafeHttpUrl(submissionLink)
                    if (normalizedLink == null) {
                        onInvalid("Link harus berformat URL valid (contoh: classroom.google.com/...)")
                        return@Button
                    }
                    onSave(
                        AcademicTask(
                            title = trimmedTitle,
                            description = description.trim(),
                            courseId = selectedCourse?.id ?: "",
                            courseName = customCourseName.trim().ifBlank { "Umum" },
                            taskType = taskType.name,
                            dueAtMillis = System.currentTimeMillis() + dueOffsetHours * 3_600_000L,
                            reminderOffsetHours = reminderOffsetHours,
                            loudAlarmEnabled = loudAlarmEnabled,
                            completed = false,
                            submissionLink = normalizedLink
                        )
                    )
                },
                modifier = Modifier.testTag("save_task_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
