package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicTask
import com.example.data.model.AttendanceRecord
import com.example.data.model.Course
import com.example.data.model.StudyLog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalStudyPlanDarkTheme
import com.example.ui.theme.StudyPastels
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun AnalyticsProgressScreen(
    courses: List<Course>,
    tasks: List<AcademicTask>,
    attendanceRecords: List<AttendanceRecord>,
    studyLogs: List<StudyLog>,
    onAddStudyLog: (courseName: String, topic: String, durationMinutes: Long, focusScore: Long) -> Unit
) {
    var timerRunning by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var courseInput by remember { mutableStateOf(courses.firstOrNull()?.name ?: "Belajar Mandiri") }
    var topicInput by remember { mutableStateOf("") }
    var manualMinutes by remember { mutableLongStateOf(30L) }
    var focusScore by remember { mutableLongStateOf(5L) }

    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val totalMinutes = remember(studyLogs) { studyLogs.sumOf { it.durationMinutes } }
    val completedTasks = remember(tasks) { tasks.count { it.completed } }
    val totalTasks = tasks.size.coerceAtLeast(1)
    val completionRatio = completedTasks.toFloat() / totalTasks.toFloat()

    // Last 7 days bar chart values
    val last7Days = remember(studyLogs) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale("id", "ID"))
        (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = fmt.format(cal.time)
            val mins = studyLogs.filter { it.dateKey == key }.sumOf { it.durationMinutes }
            labelFmt.format(cal.time) to mins
        }
    }

    val isDark = LocalStudyPlanDarkTheme.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val barPastels = remember(isDark) {
        (0..6).map { StudyPastels.swatch(it, isDark).content.copy(alpha = 0.78f) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Deep Analytics Overview Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Dasbor Analitik Belajar", style = MaterialTheme.typography.titleLarge)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnalyticsStatBox("Total Fokus", "${totalMinutes}m", 0, Modifier.weight(1f))
                        AnalyticsStatBox("Tugas Tuntas", "$completedTasks/${tasks.size}", 1, Modifier.weight(1f))
                        AnalyticsStatBox("Mata Kuliah", "${courses.size} MK", 2, Modifier.weight(1f))
                    }

                    Text(
                        text = "Progres Ketuntasan Tugas (${(completionRatio * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    LinearProgressIndicator(
                        progress = { completionRatio.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    Text(
                        text = "Durasi Belajar 7 Hari Terakhir (Menit)",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val maxVal = (last7Days.maxOfOrNull { it.second } ?: 60L).coerceAtLeast(30L).toFloat()
                        val slotWidth = size.width / last7Days.size.coerceAtLeast(1)
                        val barWidth = slotWidth * 0.48f
                        last7Days.forEachIndexed { idx, (_, mins) ->
                            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barWidth, size.height),
                                cornerRadius = CornerRadius(14f, 14f)
                            )
                            val barH = (mins.toFloat() / maxVal) * size.height
                            if (barH > 0f) {
                                drawRoundRect(
                                    color = barPastels[idx % barPastels.size],
                                    topLeft = Offset(x, size.height - barH),
                                    size = Size(barWidth, barH),
                                    cornerRadius = CornerRadius(14f, 14f)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        last7Days.forEach { (lbl, mins) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${mins}m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // 2. Study Progress Timer & Logger
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Pencatatan Progres Belajar", style = MaterialTheme.typography.titleMedium)
                    }

                    val mm = (elapsedSeconds / 60).toString().padStart(2, '0')
                    val ss = (elapsedSeconds % 60).toString().padStart(2, '0')
                    Text(
                        text = "$mm:$ss",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { timerRunning = !timerRunning },
                            modifier = Modifier.weight(1f).testTag("study_timer_toggle")
                        ) {
                            Icon(if (timerRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (timerRunning) "Jeda" else "Mulai Fokus")
                        }
                        if (elapsedSeconds > 0) {
                            OutlinedButton(
                                onClick = {
                                    timerRunning = false
                                    val mins = (elapsedSeconds / 60).coerceAtLeast(1)
                                    onAddStudyLog(
                                        courseInput.ifBlank { "Belajar Mandiri" },
                                        topicInput.ifBlank { "Sesi Timer Fokus" },
                                        mins.toLong(),
                                        focusScore
                                    )
                                    elapsedSeconds = 0
                                    topicInput = ""
                                }
                            ) {
                                Text("Simpan Timer")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = courseInput,
                        onValueChange = { courseInput = it },
                        label = { Text("Mata Kuliah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = topicInput,
                        onValueChange = { topicInput = it },
                        label = { Text("Topik / Materi yang Dipelajari *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("study_topic_input")
                    )
                    Text("Catat Cepat Durasi:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(15L, 30L, 45L, 60L, 90L)) { m ->
                            FilterChip(
                                selected = manualMinutes == m,
                                onClick = { manualMinutes = m },
                                label = { Text("${m}m") }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onAddStudyLog(
                                courseInput.ifBlank { "Belajar Mandiri" },
                                topicInput.ifBlank { "Review Materi Harian" },
                                manualMinutes,
                                focusScore
                            )
                            topicInput = ""
                        },
                        modifier = Modifier.fillMaxWidth().testTag("log_study_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Catat Aktivitas Belajar (${manualMinutes} Menit)")
                    }
                }
            }
        }

        // 3. Riwayat Aktivitas Harian
        item {
            Text("Riwayat Aktivitas Harian (${studyLogs.size})", style = MaterialTheme.typography.titleLarge)
        }

        if (studyLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "Belum ada riwayat belajar",
                    subtitle = "Mulai timer fokus atau catat aktivitas belajar harian untuk melihat analitik mendalam."
                )
            }
        } else {
            items(studyLogs, key = { it.id }) { log ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.topic, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${log.courseName} • ${log.dateKey}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("${log.durationMinutes}m", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStatBox(label: String, value: String, colorIndex: Int, modifier: Modifier = Modifier) {
    val isDark = LocalStudyPlanDarkTheme.current
    val swatch = StudyPastels.swatch(colorIndex, isDark)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = swatch.cardBg),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = swatch.content)
            Text(label, style = MaterialTheme.typography.labelSmall, color = swatch.content)
        }
    }
}
