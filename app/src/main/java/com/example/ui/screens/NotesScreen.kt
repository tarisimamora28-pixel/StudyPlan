package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.LectureNote
import com.example.data.model.normalizeSafeHttpUrl
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.StatusPill

@Composable
fun NotesScreen(
    notes: List<LectureNote>,
    offlineFallbackNotes: List<LectureNote>,
    courses: List<Course>,
    offlineMode: Boolean,
    onToggleOfflineMode: (Boolean) -> Unit,
    onSaveNote: (LectureNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onOpenInAppLink: (title: String, url: String) -> Unit,
    onMessage: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<LectureNote?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val activeSource = remember(notes, offlineFallbackNotes, offlineMode) {
        if (offlineMode && notes.isEmpty()) offlineFallbackNotes
        else if (offlineMode) notes.filter { it.offlineCached }.ifEmpty { offlineFallbackNotes }
        else notes
    }

    val filtered = remember(activeSource, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) activeSource
        else activeSource.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.courseName.contains(q, ignoreCase = true) ||
                it.content.contains(q, ignoreCase = true)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = LectureNote(
                        courseName = courses.firstOrNull()?.name ?: "",
                        offlineCached = true
                    )
                    showEditor = true
                },
                modifier = Modifier.testTag("fab_add_note")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah catatan kuliah")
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
                Card(
                    shape = RoundedCornerShape(20.dp),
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
                            Text("Mode Offline Materi", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${offlineFallbackNotes.size} catatan tersimpan lokal siap dibuka tanpa internet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = offlineMode,
                            onCheckedChange = onToggleOfflineMode,
                            modifier = Modifier.testTag("notes_offline_switch")
                        )
                    }
                }
            }

            item { OfflineModeBanner(offlineEnabled = offlineMode) }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("Cari catatan kuliah atau mata kuliah") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.MenuBook,
                        title = "Belum ada catatan kuliah",
                        subtitle = "Tulis ringkasan materi kuliahmu agar otomatis tersinkron ke cloud dan tersedia offline."
                    )
                }
            } else {
                items(filtered, key = { it.id.ifBlank { it.title } }) { note ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                    Text(note.title, style = MaterialTheme.typography.titleMedium)
                                    if (note.courseName.isNotBlank()) {
                                        Text(
                                            note.courseName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingNote = note
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit catatan")
                                    }
                                    if (note.id.isNotBlank()) {
                                        IconButton(onClick = { onDeleteNote(note.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus catatan")
                                        }
                                    }
                                }
                            }
                            if (note.content.isNotBlank()) {
                                Text(
                                    text = note.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        label = "Cloud Sync",
                                        icon = Icons.Filled.CloudDone,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (note.offlineCached) {
                                        StatusPill(
                                            label = "Offline Ready",
                                            icon = Icons.Filled.OfflinePin,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                if (note.materialUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenInAppLink(note.title, note.materialUrl) }
                                    ) {
                                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Buka Materi")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor && editingNote != null) {
        val current = editingNote!!
        var title by remember(current) { mutableStateOf(current.title) }
        var courseName by remember(current) { mutableStateOf(current.courseName) }
        var content by remember(current) { mutableStateOf(current.content) }
        var materialUrl by remember(current) { mutableStateOf(current.materialUrl) }
        var offlineCached by remember(current) { mutableStateOf(current.offlineCached) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (current.id.isBlank()) "Catatan Kuliah Baru" else "Edit Catatan Kuliah") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Judul Catatan *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it },
                            label = { Text("Mata Kuliah") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            label = { Text("Isi Ringkasan Materi") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = materialUrl,
                            onValueChange = { materialUrl = it },
                            label = { Text("Link Slide / PDF (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Simpan untuk Mode Offline", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = offlineCached, onCheckedChange = { offlineCached = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            onMessage("Judul catatan wajib diisi")
                            return@Button
                        }
                        val normalizedMaterialUrl = normalizeSafeHttpUrl(materialUrl)
                        if (normalizedMaterialUrl == null) {
                            onMessage("Link materi harus berformat URL valid (contoh: https://...)")
                            return@Button
                        }
                        onSaveNote(
                            current.copy(
                                title = title.trim(),
                                courseName = courseName.trim(),
                                content = content.trim(),
                                materialUrl = normalizedMaterialUrl,
                                offlineCached = offlineCached
                            )
                        )
                        showEditor = false
                    },
                    modifier = Modifier.testTag("save_note_button")
                ) {
                    Text("Simpan Cloud")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("Batal") }
            }
        )
    }
}
