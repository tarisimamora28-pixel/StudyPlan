package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill

@Composable
fun ForumScreen(
    posts: List<ForumPost>,
    selectedPostReplies: List<ForumReply>,
    authorName: String,
    currentUserId: String,
    onSelectPost: (String?) -> Unit,
    onCreatePost: (courseTag: String, title: String, body: String) -> Unit,
    onUpvotePost: (String) -> Unit,
    onAddReply: (postId: String, body: String) -> Unit,
    onDeletePost: (String) -> Unit,
    onDeleteReply: (postId: String, replyId: String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var activePost by remember { mutableStateOf<ForumPost?>(null) }
    var pendingDeletePost by remember { mutableStateOf<ForumPost?>(null) }
    var pendingDeleteReply by remember { mutableStateOf<Pair<String, ForumReply>?>(null) }

    LaunchedEffect(posts) {
        val openId = activePost?.id
        if (openId != null && posts.none { it.id == openId }) {
            activePost = null
            onSelectPost(null)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("fab_new_forum_post")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Buat diskusi baru")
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text("Forum Diskusi Komunitas", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(
                                "Berbagi catatan, tanya materi sulit, dan saling membantu antar mahasiswa.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            if (posts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Forum,
                        title = "Belum ada diskusi komunitas",
                        subtitle = "Mulai topik diskusi pertamamu dan dapatkan +20 XP!"
                    )
                }
            } else {
                items(posts, key = { it.id }) { post ->
                    val isOwner = post.authorId == currentUserId && currentUserId.isNotBlank()
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                activePost = post
                                onSelectPost(post.id)
                            }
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
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    StatusPill(
                                        label = post.courseTag,
                                        icon = Icons.Filled.Forum,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (isOwner) "oleh Anda" else "oleh ${post.authorName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isOwner) {
                                        IconButton(
                                            onClick = { pendingDeletePost = post },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_forum_post_${post.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Hapus diskusi",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                            Text(post.title, style = MaterialTheme.typography.titleMedium)
                            Text(post.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(onClick = { onUpvotePost(post.id) }) {
                                    Icon(Icons.Filled.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Membantu (${post.upvotes})")
                                }
                                OutlinedButton(
                                    onClick = {
                                        activePost = post
                                        onSelectPost(post.id)
                                    }
                                ) {
                                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Balas (${post.replyCount})")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var courseTag by remember { mutableStateOf("") }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Buat Diskusi Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courseTag,
                        onValueChange = { courseTag = it },
                        label = { Text("Topik / Mata Kuliah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Pertanyaan / Tips *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("forum_title_input")
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Isi Diskusi *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("forum_body_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && body.isNotBlank()) {
                            onCreatePost(courseTag.ifBlank { "Umum" }, title, body)
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("publish_forum_post_button")
                ) {
                    Text("Kirim")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Batal") }
            }
        )
    }

    activePost?.let { post ->
        var replyText by remember { mutableStateOf("") }
        val isPostOwner = post.authorId == currentUserId && currentUserId.isNotBlank()
        AlertDialog(
            onDismissRequest = {
                activePost = null
                onSelectPost(null)
            },
            title = { Text(post.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(post.body, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider()
                    Text("Balasan (${selectedPostReplies.size})", style = MaterialTheme.typography.titleSmall)
                    if (selectedPostReplies.isEmpty()) {
                        Text("Belum ada balasan. Jadilah yang pertama membantu!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(selectedPostReplies, key = { it.id }) { rep ->
                                val isReplyOwner = rep.authorId == currentUserId && currentUserId.isNotBlank()
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rep.authorName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            Text(rep.body, style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (isReplyOwner) {
                                            IconButton(
                                                onClick = { pendingDeleteReply = post.id to rep },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("delete_forum_reply_${rep.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteOutline,
                                                    contentDescription = "Hapus balasan",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            label = { Text("Tulis balasan untuk $authorName...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (replyText.isNotBlank()) {
                                    onAddReply(post.id, replyText)
                                    replyText = ""
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("send_forum_reply_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim balasan")
                        }
                    }
                }
            },
            dismissButton = if (isPostOwner) {
                {
                    TextButton(
                        onClick = { pendingDeletePost = post },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("dialog_delete_forum_post_button")
                    ) {
                        Text("Hapus Diskusi")
                    }
                }
            } else {
                null
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        activePost = null
                        onSelectPost(null)
                    }
                ) {
                    Text("Tutup")
                }
            }
        )
    }

    pendingDeletePost?.let { targetPost ->
        AlertDialog(
            onDismissRequest = { pendingDeletePost = null },
            title = { Text("Hapus Diskusi?") },
            text = {
                Text("Diskusi \"${targetPost.title}\" akan dihapus permanen dari forum.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePost(targetPost.id)
                        if (activePost?.id == targetPost.id) {
                            activePost = null
                            onSelectPost(null)
                        }
                        pendingDeletePost = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_forum_post_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePost = null }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingDeleteReply?.let { (postId, targetReply) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteReply = null },
            title = { Text("Hapus Balasan?") },
            text = {
                Text("Balasan ini akan dihapus permanen dari forum.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReply(postId, targetReply.id)
                        pendingDeleteReply = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_forum_reply_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteReply = null }) {
                    Text("Batal")
                }
            }
        )
    }
}
