package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.normalizeSafeHttpUrl
import com.example.ui.components.StatusPill
import com.example.ui.components.openExternalTaskUrl
import kotlinx.coroutines.delay

@Composable
fun SinglePermanentLinkCard(
    savedLink: String,
    onAutoSaveLink: (String) -> Unit,
    onClearLink: () -> Unit,
    onOpenInApp: (title: String, url: String) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var draftUrl by remember { mutableStateOf(savedLink) }
    var lastObservedSaved by remember { mutableStateOf(savedLink) }

    // Keep text field synced when savedLink arrives from DataStore/Firestore on startup or another device
    LaunchedEffect(savedLink) {
        if (savedLink != lastObservedSaved) {
            if (draftUrl.isBlank() || normalizeSafeHttpUrl(draftUrl) == lastObservedSaved || draftUrl == lastObservedSaved) {
                draftUrl = savedLink
            }
            lastObservedSaved = savedLink
        }
    }

    val normalizedDraft = remember(draftUrl) { normalizeSafeHttpUrl(draftUrl) }
    val isValidNonEmpty = !normalizedDraft.isNullOrBlank()
    val isSavedSynced = isValidNonEmpty && normalizedDraft == savedLink

    // Automatically save once user enters or pastes a valid link (no Save button required!)
    LaunchedEffect(draftUrl, savedLink) {
        val candidate = normalizeSafeHttpUrl(draftUrl)
        if (!candidate.isNullOrBlank() && candidate != savedLink) {
            delay(650L)
            onAutoSaveLink(candidate)
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Link Kuliah Saya",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                StatusPill(
                    label = when {
                        isSavedSynced -> "Tersimpan Permanen"
                        isValidNonEmpty -> "Menyimpan..."
                        else -> "Isi Sekali"
                    },
                    icon = if (isSavedSynced) Icons.Filled.CloudDone else Icons.Filled.Schedule,
                    containerColor = if (isSavedSynced) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (isSavedSynced) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }

            OutlinedTextField(
                value = draftUrl,
                onValueChange = { if (it.length <= 500) draftUrl = it },
                label = { Text("Masukkan link (otomatis tersimpan selamanya)") },
                placeholder = { Text("https://classroom.google.com/...") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                trailingIcon = {
                    if (draftUrl.isNotBlank()) {
                        IconButton(
                            onClick = {
                                draftUrl = ""
                                if (savedLink.isNotBlank()) {
                                    onClearLink()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_single_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = "Hapus & ganti link"
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(
                    onGo = {
                        val candidate = normalizeSafeHttpUrl(draftUrl)
                        if (candidate.isNullOrBlank()) {
                            onMessage("Masukkan URL yang valid, contoh: https://classroom.google.com")
                        } else {
                            onAutoSaveLink(candidate)
                            onOpenInApp("Link Kuliah", candidate)
                        }
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("single_permanent_link_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val candidate = normalizeSafeHttpUrl(draftUrl)
                        if (candidate.isNullOrBlank()) {
                            onMessage("Masukkan link terlebih dahulu, contoh: classroom.google.com")
                        } else {
                            if (candidate != savedLink) {
                                onAutoSaveLink(candidate)
                            }
                            onOpenInApp("Link Kuliah", candidate)
                        }
                    },
                    enabled = draftUrl.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_single_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Buka Link di Aplikasi")
                }

                OutlinedButton(
                    onClick = {
                        val candidate = normalizeSafeHttpUrl(draftUrl)
                        if (candidate.isNullOrBlank()) {
                            onMessage("Masukkan link terlebih dahulu")
                        } else {
                            if (candidate != savedLink) {
                                onAutoSaveLink(candidate)
                            }
                            if (!openExternalTaskUrl(context, candidate)) {
                                onMessage("Gagal membuka link di browser luar")
                            }
                        }
                    },
                    enabled = draftUrl.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_single_link_external_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Buka di browser luar",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LinksHubScreen(
    connectedLink: String,
    onSaveConnectedLink: (String) -> Unit,
    onClearConnectedLink: () -> Unit,
    onOpenInApp: (title: String, url: String) -> Unit,
    onMessage: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SinglePermanentLinkCard(
                savedLink = connectedLink,
                onAutoSaveLink = onSaveConnectedLink,
                onClearLink = onClearConnectedLink,
                onOpenInApp = onOpenInApp,
                onMessage = onMessage
            )
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Cara Kerja Link Permanen",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Cukup masukkan link satu kali pada kolom di atas. Tautan langsung tersimpan permanen di perangkat & cloud akun Anda, sehingga saat membuka StudyPlan lagi Anda tinggal tekan Buka Link tanpa perlu mengetik ulang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserScreen(
    title: String,
    url: String,
    onOpenExternal: (String) -> Unit,
    onInvalidUrl: () -> Unit,
    onClose: () -> Unit
) {
    val safeInitialUrl = remember(url) {
        normalizeSafeHttpUrl(url)?.takeIf { it.isNotBlank() }
    }

    if (safeInitialUrl == null) {
        LaunchedEffect(Unit) {
            onInvalidUrl()
            onClose()
        }
        return
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember(safeInitialUrl) { mutableStateOf(safeInitialUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var hasLoadError by remember { mutableStateOf(false) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Halaman sebelumnya"
                    )
                }
                IconButton(
                    onClick = {
                        hasLoadError = false
                        webViewRef?.reload()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Muat ulang halaman"
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (currentUrl.startsWith("https://", ignoreCase = true)) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Koneksi HTTPS Aman",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = Uri.parse(currentUrl).host ?: currentUrl,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { onOpenExternal(currentUrl) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("browser_open_external_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Buka $title di browser luar"
                    )
                }
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("in_app_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            builtInZoomControls = true
                            displayZoomControls = false
                            allowFileAccess = false
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                val scheme = request?.url?.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") {
                                    currentUrl = target
                                    return false
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                hasLoadError = false
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                canGoBack = view?.canGoBack() == true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    hasLoadError = true
                                }
                            }
                        }
                        loadUrl(safeInitialUrl)
                        webViewRef = this
                    }
                },
                update = { wv ->
                    webViewRef = wv
                    if (wv.url != safeInitialUrl && currentUrl == safeInitialUrl && !wv.canGoBack()) {
                        wv.loadUrl(safeInitialUrl)
                    }
                }
            )

            if (hasLoadError) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Halaman gagal dimuat di dalam aplikasi",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pastikan koneksi internet aktif, atau buka tautan ini di browser luar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    hasLoadError = false
                                    webViewRef?.loadUrl(currentUrl)
                                }
                            ) {
                                Text("Coba Lagi")
                            }
                            Button(onClick = { onOpenExternal(currentUrl) }) {
                                Text("Buka di Browser")
                            }
                        }
                    }
                }
            }
        }
    }
}
