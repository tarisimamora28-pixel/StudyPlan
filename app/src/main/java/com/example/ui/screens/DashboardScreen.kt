package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AcademicTask
import com.example.data.model.BadgeCatalog
import com.example.data.model.Course
import com.example.data.model.StudyLog
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTimeShort
import com.example.ui.components.formatDeadlineBadge
import com.example.ui.theme.LocalStudyPlanDarkTheme
import com.example.ui.theme.StudyPastels
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val SCHEDULE = "schedule"
    const val TASKS = "tasks"
    const val NOTES = "notes"
    const val FORUM = "forum"
    const val ANALYTICS = "analytics"
    const val GAMIFICATION = "gamification"
    const val SETTINGS_ALARM = "settings_alarm"
    const val LINKS = "links"
    const val WEB_VIEWER = "web_viewer"
}

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    greetingText: String,
    darkMode: Boolean,
    offlineMode: Boolean,
    courses: List<Course>,
    tasks: List<AcademicTask>,
    studyLogs: List<StudyLog>,
    connectedLink: String,
    onEditGreeting: (String) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onToggleTask: (AcademicTask, Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onSaveConnectedLink: (String) -> Unit,
    onClearConnectedLink: () -> Unit,
    onOpenInAppLink: (title: String, url: String) -> Unit,
    onOpenQuickAddTask: () -> Unit,
    onMessage: (String) -> Unit
) {
    var showGreetingDialog by remember { mutableStateOf(false) }
    var draftGreeting by remember(greetingText) { mutableStateOf(greetingText) }

    val orderedTasks = remember(tasks) {
        tasks.sortedWith(compareBy<AcademicTask> { it.completed }.thenBy { it.dueAtMillis })
    }
    val pendingCount = remember(tasks) { tasks.count { !it.completed } }
    val completedCount = remember(tasks) { tasks.count { it.completed } }
    val totalMinutes = remember(studyLogs) { studyLogs.sumOf { it.durationMinutes } }

    val xp = profile?.xpPoints ?: 0L
    val streak = profile?.streakDays ?: 1L
    val levelLabel = BadgeCatalog.levelTitle(xp)
    val nextXp = BadgeCatalog.nextLevelXp(xp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Kartu Sapaan ("Hallo...") + Progress Ringkas
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.80f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_scholar_avatar_1796177886526),
                                    contentDescription = "Avatar Mahasiswa",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                )
                                StatusPill(
                                    label = if (offlineMode) "Mode Offline" else "Cloud Sinkron",
                                    icon = if (offlineMode) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    contentColor = if (offlineMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onToggleOfflineMode(!offlineMode) }
                                        .testTag("toggle_offline_pill")
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onToggleDarkMode(!darkMode) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("toggle_dark_mode_button")
                                ) {
                                    Icon(
                                        imageVector = if (darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                        contentDescription = if (darkMode) "Ganti ke Mode Terang" else "Ganti ke Mode Gelap",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        draftGreeting = greetingText
                                        showGreetingDialog = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("edit_greeting_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit sapaan Hallo",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    draftGreeting = greetingText
                                    showGreetingDialog = true
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = greetingText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ketuk untuk mengedit sapaan \"Hallo...\" Anda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(AppRoutes.GAMIFICATION) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$levelLabel • $xp XP",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Streak ${streak}h",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (xp.toFloat() / nextXp.toFloat()).coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        if (offlineMode) {
            item { OfflineModeBanner(offlineEnabled = true) }
        }

        // 2. Kolom Link Permanen
        item {
            SinglePermanentLinkCard(
                savedLink = connectedLink,
                onAutoSaveLink = onSaveConnectedLink,
                onClearLink = onClearConnectedLink,
                onOpenInApp = onOpenInAppLink,
                onMessage = onMessage
            )
        }

        // 3. Ringkasan Analitik Belajar (Cantik & Informatif)
        item {
            DashboardAnalyticsCard(
                totalMinutes = totalMinutes,
                completedTasks = completedCount,
                totalTasks = tasks.size,
                courseCount = courses.size,
                studyLogs = studyLogs,
                onOpenAnalytics = { onNavigate(AppRoutes.ANALYTICS) }
            )
        }

        // 4. Deadline & Ceklis Tugas
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deadline & Ceklis Tugas",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$pendingCount aktif • $completedCount selesai",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenQuickAddTask,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("quick_add_task_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tugas", style = MaterialTheme.typography.labelLarge)
                    }
                    TextButton(onClick = { onNavigate(AppRoutes.TASKS) }) {
                        Text("Semua")
                    }
                }
            }
        }

        if (orderedTasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.TaskAlt,
                    title = "Belum ada tugas aktif",
                    subtitle = "Tambahkan tugas atau ujian agar alarm pengingat H-3 hari sampai H-3 jam otomatis aktif."
                )
            }
        } else {
            items(orderedTasks.take(5).size) { idx ->
                val task = orderedTasks[idx]
                DashboardTaskRow(
                    task = task,
                    onCheckedChange = { checked -> onToggleTask(task, checked) },
                    onOpenLink = { onOpenInAppLink(task.title, task.submissionLink) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showGreetingDialog) {
        AlertDialog(
            onDismissRequest = { showGreetingDialog = false },
            title = { Text(stringResource(R.string.edit_greeting_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sesuaikan teks sapaan depan sesuai semangat belajar Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draftGreeting,
                        onValueChange = { if (it.length <= 100) draftGreeting = it },
                        label = { Text(stringResource(R.string.edit_greeting_hint)) },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("greeting_input_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (draftGreeting.isNotBlank()) {
                            onEditGreeting(draftGreeting)
                            showGreetingDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_greeting_button")
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGreetingDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun DashboardAnalyticsCard(
    totalMinutes: Long,
    completedTasks: Int,
    totalTasks: Int,
    courseCount: Int,
    studyLogs: List<StudyLog>,
    onOpenAnalytics: () -> Unit
) {
    val isDark = LocalStudyPlanDarkTheme.current
    val completionRatio = if (totalTasks > 0) completedTasks.toFloat() / totalTasks.toFloat() else 0f
    val last7Days = remember(studyLogs) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale("id", "ID"))
        (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = fmt.format(cal.time)
            val mins = studyLogs.filter { it.dateKey == key }.sumOf { it.durationMinutes }
            labelFmt.format(cal.time).take(3) to mins
        }
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val barPastels = remember(isDark) {
        (0..6).map { StudyPastels.swatch(it, isDark).content.copy(alpha = 0.8f) }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenAnalytics)
            .testTag("dashboard_analytics_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Analytics,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Analitik Belajar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Ketuntasan ${(completionRatio * 100).toInt()}% • Ketuk untuk detail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Buka halaman analitik lengkap",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniPastelMetric("Fokus", "${totalMinutes}m", 0, Modifier.weight(1f))
                MiniPastelMetric("Tugas", "$completedTasks/$totalTasks", 1, Modifier.weight(1f))
                MiniPastelMetric("Jadwal", "$courseCount MK", 2, Modifier.weight(1f))
            }

            LinearProgressIndicator(
                progress = { completionRatio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                val maxVal = (last7Days.maxOfOrNull { it.second } ?: 30L).coerceAtLeast(30L).toFloat()
                val slotWidth = size.width / last7Days.size.coerceAtLeast(1)
                val barWidth = slotWidth * 0.45f
                last7Days.forEachIndexed { idx, (_, mins) ->
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    val barH = (mins.toFloat() / maxVal) * size.height
                    if (barH > 0f) {
                        drawRoundRect(
                            color = barPastels[idx % barPastels.size],
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                last7Days.forEach { (dayLbl, _) ->
                    Text(
                        text = dayLbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPastelMetric(
    label: String,
    value: String,
    colorIndex: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalStudyPlanDarkTheme.current
    val swatch = StudyPastels.swatch(colorIndex, isDark)
    Surface(
        color = swatch.cardBg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = swatch.content,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = swatch.content
            )
        }
    }
}

@Composable
private fun DashboardTaskRow(
    task: AcademicTask,
    onCheckedChange: (Boolean) -> Unit,
    onOpenLink: () -> Unit
) {
    val (deadlineLabel, urgent) = formatDeadlineBadge(task.dueAtMillis)
    val badgeBg by animateColorAsState(
        targetValue = when {
            task.completed -> MaterialTheme.colorScheme.tertiaryContainer
            urgent -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        },
        label = "deadlineBg"
    )
    val badgeFg by animateColorAsState(
        targetValue = when {
            task.completed -> MaterialTheme.colorScheme.onTertiaryContainer
            urgent -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSecondaryContainer
        },
        label = "deadlineFg"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (task.completed) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.completed,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag("dashboard_task_checkbox_${task.id}")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${task.courseName.ifBlank { task.taskType }} • ${formatDateTimeShort(task.dueAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (task.completed) "Selesai" else deadlineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (task.submissionLink.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenLink)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Buka link tugas",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Link",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
