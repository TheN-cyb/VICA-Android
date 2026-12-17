package com.enes.vica.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.enes.vica.audio.AudioController
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.AudioDownloadQuality
import com.enes.vica.data.DownloadFormat
import com.enes.vica.data.Formatters
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.Song
import com.enes.vica.youtube.DownloadItem
import com.enes.vica.youtube.DownloadManager
import com.enes.vica.youtube.DownloadStatus
import java.net.URLEncoder

// MARK: - Search Tab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onSearchOnYouTube: (String) -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onEditSong: (Song) -> Unit,
    onConfirmDelete: (List<Song>) -> Unit
) {
    val allSongs by LibraryStore.songs.collectAsState()
    var query by remember { mutableStateOf("") }
    val results = remember(query, allSongs) { LibraryStore.search(query, allSongs) }
    val recent = remember(allSongs) { LibraryStore.recentlyPlayed(allSongs).take(10) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Ara", fontWeight = FontWeight.Bold) }) }
    ) { inner ->
        Column(modifier = Modifier.fillMaxSize().padding(inner)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Şarkı, sanatçı veya albüm ara") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Temizle") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (query.isBlank()) {
                    if (recent.isNotEmpty()) {
                        item {
                            Text(
                                "Son Çalınanlar",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(recent, key = { it.id }) { song ->
                            SongRow(
                                song = song,
                                onClick = { AudioController.playSong(song, recent) },
                                onAddToPlaylist = onAddToPlaylist,
                                onEdit = onEditSong,
                                onConfirmDelete = onConfirmDelete
                            )
                        }
                    } else {
                        item {
                            EmptyState(Icons.Default.Search, "Kütüphanende Ara", "Şarkı, sanatçı veya albüm adına göre arama yapabilirsin.")
                        }
                    }
                } else {
                    if (results.isEmpty()) {
                        item {
                            EmptyState(Icons.Default.Search, "Sonuç yok", "\"$query\" kütüphanende bulunamadı.")
                        }
                    } else {
                        items(results, key = { it.id }) { song ->
                            SongRow(
                                song = song,
                                onClick = { AudioController.playSong(song, results) },
                                onAddToPlaylist = onAddToPlaylist,
                                onEdit = onEditSong,
                                onConfirmDelete = onConfirmDelete
                            )
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { onSearchOnYouTube(query) },
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        ) {
                            Icon(Icons.Default.PlayCircle, null)
                            Spacer(Modifier.width(8.dp))
                            Text("YouTube'da \"$query\" ara")
                        }
                    }
                }
            }
        }
    }
}

// MARK: - YouTube Browser Tab

object YouTubeWebHolder {
    var webView: WebView? = null
    var lastAutoDownloadedId: String? = null

    fun pauseMedia() {
        webView?.post {
            webView?.evaluateJavascript(
                "document.querySelectorAll('video,audio').forEach(function(v){v.pause();});",
                null
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeScreen(
    pendingSearchQuery: String?,
    onSearchQueryConsumed: () -> Unit,
    onJumpToDownloads: () -> Unit
) {
    val ytMusicDefault by AppPrefs.ytMusicDefault.collectAsState()
    val ytDataSaver by AppPrefs.ytDataSaver.collectAsState()
    val autoDownload by AppPrefs.autoDownloadFromBrowser.collectAsState()
    val format by AppPrefs.downloadFormat.collectAsState()
    val quality by AppPrefs.downloadQuality.collectAsState()
    val songs by LibraryStore.songs.collectAsState()
    val downloadItems by DownloadManager.items.collectAsState()

    var searchText by remember { mutableStateOf("") }
    var currentVideoId by remember { mutableStateOf<String?>(null) }
    var pageTitle by remember { mutableStateOf("") }
    var progress by remember { mutableIntStateOf(100) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    fun loadSearch(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val vid = DownloadManager.extractVideoId(trimmed)
        val url = if (vid != null) {
            "https://m.youtube.com/watch?v=$vid"
        } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://m.youtube.com/results?search_query=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        YouTubeWebHolder.webView?.loadUrl(url)
    }

    LaunchedEffect(pendingSearchQuery) {
        if (!pendingSearchQuery.isNullOrBlank()) {
            searchText = pendingSearchQuery
            loadSearch(pendingSearchQuery)
            onSearchQueryConsumed()
        }
    }

    fun handleUrlChange(url: String?, title: String?) {
        val vid = url?.let { DownloadManager.extractVideoId(it) }
        currentVideoId = vid
        if (!title.isNullOrBlank()) {
            pageTitle = title.removeSuffix(" - YouTube Music").removeSuffix(" - YouTube")
        }
        if (vid != null && AppPrefs.ytDataSaver.value) {
            YouTubeWebHolder.webView?.postDelayed({ YouTubeWebHolder.pauseMedia() }, 700)
        }
        if (vid != null &&
            AppPrefs.autoDownloadFromBrowser.value &&
            vid != YouTubeWebHolder.lastAutoDownloadedId &&
            !LibraryStore.containsYouTube(vid) &&
            !DownloadManager.isDownloadingVideo(vid)
        ) {
            YouTubeWebHolder.lastAutoDownloadedId = vid
            DownloadManager.downloadYouTube(vid, pageTitle.ifBlank { null })
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top browser bar
        Surface(tonalElevation = 3.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { YouTubeWebHolder.webView?.goBack() }, enabled = canGoBack, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { YouTubeWebHolder.webView?.goForward() }, enabled = canGoForward, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "İleri", modifier = Modifier.size(20.dp))
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchText.isEmpty()) {
                            Text(
                                "YouTube'da ara veya link",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { loadSearch(searchText); keyboard?.hide() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchText.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Temizle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp).clickable { searchText = "" }
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val nextVal = !autoDownload
                        AppPrefs.setAutoDownloadFromBrowser(nextVal)
                        LibraryStore.showToast(if (nextVal) "Oto İndir AÇIK: Açtığın şarkılar otomatik iner" else "Oto İndir kapalı")
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Oto İndir",
                        tint = if (autoDownload) Color(0xFF33CC66) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.MoreVert, "Menü")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("YouTube Ana Sayfa") }, onClick = { menuOpen = false; YouTubeWebHolder.webView?.loadUrl("https://m.youtube.com") })
                        DropdownMenuItem(text = { Text("YouTube Music") }, onClick = { menuOpen = false; YouTubeWebHolder.webView?.loadUrl("https://music.youtube.com") })
                        DropdownMenuItem(text = { Text("Sayfayı Yenile") }, onClick = { menuOpen = false; YouTubeWebHolder.webView?.reload() })
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Format: ${format.ext.uppercase()} (Değiştir)") },
                            onClick = {
                                val next = if (format == DownloadFormat.MP3) DownloadFormat.M4A else DownloadFormat.MP3
                                AppPrefs.setDownloadFormat(next)
                                LibraryStore.showToast("İndirme formatı: ${next.label}")
                                menuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("İndirilenler Sekmesine Git") },
                            onClick = { menuOpen = false; onJumpToDownloads() }
                        )
                    }
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(2.5.dp))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    YouTubeWebHolder.webView ?: WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = true
                        settings.loadsImagesAutomatically = true
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                handleUrlChange(view?.url, view?.title)
                            }
                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                handleUrlChange(view?.url, title)
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val scheme = request?.url?.scheme?.lowercase() ?: return false
                                return scheme != "http" && scheme != "https"
                            }
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                handleUrlChange(url, view?.title)
                            }
                            override fun onPageFinished(view: WebView?, url: String?) {
                                handleUrlChange(url, view?.title)
                                // Hide "Open in YouTube App" upsells cleanly
                                view?.evaluateJavascript(
                                    """(function(){var s=document.createElement('style');s.textContent='.open-app-button,ytm-mealbar-promo-renderer,ytm-promoted-sparkles-web-renderer{display:none!important;}';(document.head||document.documentElement).appendChild(s);})();""",
                                    null
                                )
                            }
                            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                handleUrlChange(url, view?.title)
                            }
                        }
                        loadUrl(if (ytMusicDefault) "https://music.youtube.com" else "https://m.youtube.com")
                        YouTubeWebHolder.webView = this
                    }
                }
            )

            // Floating Download MP3/M4A Banner
            val vid = currentVideoId
            if (vid != null) {
                val activeItem = downloadItems.firstOrNull { it.videoId == vid }
                val alreadyInLib = songs.any { it.youtubeId == vid }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xE812101C),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pageTitle.ifBlank { "Video hazır" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    activeItem != null && activeItem.status.isActive -> activeItem.statusDetail
                                    alreadyInLib -> "Kütüphanende zaten var"
                                    else -> "${format.ext.uppercase()} • ${quality.shortLabel}${if (ytDataSaver) " • Veri Tasarrufu" else ""}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alreadyInLib) Color(0xFF4CD964) else Color.White.copy(alpha = 0.75f),
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        if (activeItem != null && activeItem.status.isActive) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), color = Color.White, strokeWidth = 2.5.dp)
                        } else {
                            Button(
                                onClick = { DownloadManager.downloadYouTube(vid, pageTitle.ifBlank { null }) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.ArrowDownward, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (alreadyInLib) "Tekrar" else "İndir ${format.ext.uppercase()}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Downloads Tab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onOpenYouTube: () -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onEditSong: (Song) -> Unit,
    onConfirmDelete: (List<Song>) -> Unit
) {
    val items by DownloadManager.items.collectAsState()
    val songs by LibraryStore.songs.collectAsState()
    val downloadedSongs = remember(songs) { LibraryStore.downloaded(songs) }
    val format by AppPrefs.downloadFormat.collectAsState()
    val quality by AppPrefs.downloadQuality.collectAsState()
    val clipboard = LocalClipboardManager.current

    var linkText by remember { mutableStateOf("") }
    var showBatch by remember { mutableStateOf(false) }
    var batchText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("İndirilenler", fontWeight = FontWeight.Bold) },
                actions = {
                    if (items.any { !it.status.isActive }) {
                        TextButton(onClick = { DownloadManager.clearFinished() }) { Text("Temizle") }
                    }
                }
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Link & Batch download card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Linkten Hızlı İndir (YouTube / MP3 / M4A)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = linkText,
                                onValueChange = { linkText = it },
                                placeholder = { Text("YouTube veya ses linki…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { linkText = clipboard.getText()?.text.orEmpty() }) {
                                Icon(Icons.Default.ContentPaste, "Yapıştır")
                            }
                            Button(
                                enabled = linkText.isNotBlank(),
                                onClick = {
                                    val c = DownloadManager.enqueueFromText(linkText)
                                    if (c > 0) linkText = "" else LibraryStore.showToast("Geçerli bir link gir")
                                }
                            ) { Text("İndir") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DownloadFormat.entries.forEach { f ->
                                FilterChip(
                                    selected = format == f,
                                    onClick = { AppPrefs.setDownloadFormat(f) },
                                    label = { Text(f.ext.uppercase()) }
                                )
                            }
                            AudioDownloadQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = quality == q,
                                    onClick = { AppPrefs.setDownloadQuality(q) },
                                    label = { Text(q.shortLabel) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { batchText = clipboard.getText()?.text.orEmpty(); showBatch = true }) {
                                Icon(Icons.Default.PlaylistAdd, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Toplu Link İndir")
                            }
                            val wifi = DownloadManager.isOnWiFi()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (wifi) Icons.Default.Wifi else Icons.Default.WifiOff, null, tint = if (wifi) Color(0xFF33CC66) else Color(0xFFFF9426), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (wifi) "Wi-Fi" else "Mobil Veri", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Default.Download,
                        "Aktif indirme yok",
                        "YouTube sekmesinden video açıp İndir'e bas, Oto İndir'i aç ya da yukarıya link yapıştır."
                    )
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Button(onClick = onOpenYouTube) {
                            Icon(Icons.Default.PlayCircle, null)
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube'u Aç")
                        }
                    }
                }
            } else {
                item {
                    Text("İndirme Kuyruğu", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                }
                items(items, key = { it.id }) { item ->
                    DownloadQueueRow(item = item, downloadedSongs = downloadedSongs)
                }
            }

            if (downloadedSongs.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    Text("İndirilen Şarkılar (${downloadedSongs.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                }
                items(downloadedSongs, key = { "dl_${it.id}" }) { song ->
                    SongRow(
                        song = song,
                        onClick = { AudioController.playSong(song, downloadedSongs) },
                        onAddToPlaylist = onAddToPlaylist,
                        onEdit = onEditSong,
                        onConfirmDelete = onConfirmDelete
                    )
                }
            }
        }
    }

    if (showBatch) {
        AlertDialog(
            onDismissRequest = { showBatch = false },
            title = { Text("Toplu Link İndirme") },
            text = {
                Column {
                    Text("Her satıra bir YouTube veya MP3/M4A linki yapıştır:", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = batchText, onValueChange = { batchText = it }, modifier = Modifier.fillMaxWidth().height(180.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = batchText.isNotBlank(), onClick = {
                    val count = DownloadManager.enqueueFromText(batchText)
                    if (count == 0) LibraryStore.showToast("Geçerli link bulunamadı")
                    showBatch = false
                }) { Text("İndir") }
            },
            dismissButton = { TextButton(onClick = { showBatch = false }) { Text("İptal") } }
        )
    }
}

@Composable
private fun DownloadQueueRow(item: DownloadItem, downloadedSongs: List<Song>) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtworkBox(artworkUri = item.thumbnailUrl, seed = item.title, size = 46.dp, cornerRadius = 8.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.artist.isNotBlank()) {
                    Text(item.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(
                    text = "${item.formatLabel} • ${item.statusDetail}",
                    style = MaterialTheme.typography.labelSmall,
                    color = when (item.status) {
                        DownloadStatus.FINISHED -> Color(0xFF33CC66)
                        DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2
                )
            }
            when {
                item.status.isActive -> IconButton(onClick = { DownloadManager.cancel(item.id) }) { Icon(Icons.Default.Close, "İptal") }
                item.status == DownloadStatus.FAILED -> IconButton(onClick = { DownloadManager.retry(item) }) { Icon(Icons.Default.Refresh, "Tekrar Dene", tint = MaterialTheme.colorScheme.primary) }
                item.status == DownloadStatus.FINISHED -> {
                    val song = item.songId?.let { LibraryStore.songById(it) }
                    if (song != null) {
                        IconButton(onClick = { AudioController.playSong(song, downloadedSongs) }) {
                            Icon(Icons.Default.PlayCircle, "Çal", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else {
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF33CC66))
                    }
                }
            }
        }
        if (item.status == DownloadStatus.DOWNLOADING) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(progress = { item.progress }, modifier = Modifier.fillMaxWidth())
        } else if (item.status == DownloadStatus.FETCHING || item.status == DownloadStatus.CONVERTING) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

// MARK: - Settings Tab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val accentIndex by AppPrefs.accentIndex.collectAsState()
    val appearance by AppPrefs.appearance.collectAsState()
    val ytMusicDefault by AppPrefs.ytMusicDefault.collectAsState()
    val ytDataSaver by AppPrefs.ytDataSaver.collectAsState()
    val quality by AppPrefs.downloadQuality.collectAsState()
    val format by AppPrefs.downloadFormat.collectAsState()
    val wifiOnly by AppPrefs.wifiOnlyDownloads.collectAsState()
    val autoDownload by AppPrefs.autoDownloadFromBrowser.collectAsState()
    val autoPlaylistId by AppPrefs.autoPlaylistId.collectAsState()
    val pauseDisconnect by AppPrefs.pauseOnHeadphoneDisconnect.collectAsState()
    val sleepFade by AppPrefs.sleepFadeOut.collectAsState()

    val songs by LibraryStore.songs.collectAsState()
    val playlists by LibraryStore.playlists.collectAsState()
    val outputName by AudioController.outputRouteName.collectAsState()
    val headphones by AudioController.isHeadphonesConnected.collectAsState()
    val eqEnabled by AudioController.eqEnabled.collectAsState()
    val eqPreset by AudioController.eqPreset.collectAsState()
    val eightD by AudioController.eightDEnabled.collectAsState()
    val reverbEnabled by AudioController.reverbEnabled.collectAsState()
    val updatingEngine by DownloadManager.isUpdatingEngine.collectAsState()

    var showEQ by remember { mutableStateOf(false) }
    var showEffects by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val (musicSize, cacheSize) = remember(songs) { LibraryStore.storageStats() }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Ayarlar", fontWeight = FontWeight.Bold) }) }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance
            SettingsSection("Görünüm") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Sistem", 1 to "Koyu", 2 to "Açık").forEach { (tag, label) ->
                        FilterChip(selected = appearance == tag, onClick = { AppPrefs.setAppearance(tag) }, label = { Text(label) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Vurgu Rengi", style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VicaThemeColors.accents.forEachIndexed { idx, (_, color) ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { AppPrefs.setAccentIndex(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (accentIndex == idx) {
                                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Headphones & Audio
            SettingsSection("Kulaklık ve Ses") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Icon(if (headphones) Icons.Default.Headphones else Icons.Default.Speaker, null, tint = if (headphones) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text("Ses Çıkışı", modifier = Modifier.weight(1f))
                    Text(outputName, color = if (headphones) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                SettingsActionRow(Icons.Default.Tune, "8D Ses, Reverb ve Denge", if (eightD) "8D Açık" else if (reverbEnabled) "Reverb Açık" else "Kapalı") { showEffects = true }
                SettingsActionRow(Icons.Default.Equalizer, "10 Bant Ekolayzer", if (eqEnabled) eqPreset else "Kapalı") { showEQ = true }
                SettingsToggleRow("Kulaklık çıkınca otomatik duraklat", pauseDisconnect) { AppPrefs.setPauseOnHeadphoneDisconnect(it) }
                SettingsToggleRow("Uyku zamanlayıcısında yumuşak kısma", sleepFade) { AppPrefs.setSleepFadeOut(it) }
            }

            // Internet & Data Saver + MP3 Quality
            SettingsSection("İnternet, Format ve Veri Tasarrufu") {
                Text("İndirme Formatı", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DownloadFormat.entries.forEach { f ->
                        FilterChip(selected = format == f, onClick = { AppPrefs.setDownloadFormat(f) }, label = { Text(f.label) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Ses Kalitesi", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioDownloadQuality.entries.forEach { q ->
                        FilterChip(selected = quality == q, onClick = { AppPrefs.setDownloadQuality(q) }, label = { Text(q.label) })
                    }
                }
                Text(quality.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SettingsToggleRow("Sadece Wi-Fi'de indir", wifiOnly) { AppPrefs.setWifiOnlyDownloads(it) }
                SettingsToggleRow("YouTube Veri Tasarrufu (Oto oynatma kapalı)", ytDataSaver) { AppPrefs.setYtDataSaver(it) }
            }

            // YouTube & yt-dlp Engine
            SettingsSection("YouTube ve İndirme Motoru") {
                SettingsToggleRow("Varsayılan olarak YouTube Music aç", ytMusicDefault) { AppPrefs.setYtMusicDefault(it) }
                SettingsToggleRow("Video açınca otomatik indir (Oto İndir)", autoDownload) { AppPrefs.setAutoDownloadFromBrowser(it) }

                val selectedPlName = playlists.firstOrNull { it.id == autoPlaylistId }?.name ?: "Kapalı"
                Box {
                    SettingsActionRow(Icons.Default.PlaylistAdd, "İndirilenleri otomatik listeye ekle", selectedPlName) { showPlaylistMenu = true }
                    DropdownMenu(expanded = showPlaylistMenu, onDismissRequest = { showPlaylistMenu = false }) {
                        DropdownMenuItem(text = { Text("Kapalı") }, onClick = { AppPrefs.setAutoPlaylistId(null); showPlaylistMenu = false })
                        playlists.forEach { pl ->
                            DropdownMenuItem(text = { Text(pl.name) }, onClick = { AppPrefs.setAutoPlaylistId(pl.id); showPlaylistMenu = false })
                        }
                    }
                }
                if (playlists.isEmpty()) {
                    OutlinedButton(onClick = {
                        val pl = LibraryStore.ensurePlaylist("YouTube Müziklerim")
                        AppPrefs.setAutoPlaylistId(pl.id)
                        LibraryStore.showToast("\"YouTube Müziklerim\" oluşturuldu")
                    }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("\"YouTube Müziklerim\" Listesi Oluştur")
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { DownloadManager.updateYtDlpEngine() },
                    enabled = !updatingEngine,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (updatingEngine) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (updatingEngine) "yt-dlp Güncelleniyor…" else "yt-dlp İndirme Motorunu Güncelle")
                }
                Text(
                    "YouTube sistemini değiştirdiğinde buradan tek tuşla indirme motorunu güncelleyebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Stats & Storage
            SettingsSection("İstatistikler ve Depolama") {
                StatRow("Toplam Şarkı", "${songs.size}")
                StatRow("Toplam Dinleme", "${songs.sumOf { it.playCount }}")
                LibraryStore.topArtistName(songs)?.let { StatRow("En Çok Dinlenen", it) }
                StatRow("Toplam Süre", Formatters.longDuration(songs.sumOf { it.durationMs }))
                StatRow("Müzik Dosyaları", Formatters.bytes(musicSize))
                StatRow("Kapak ve Söz Önbelleği", Formatters.bytes(cacheSize))
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { LibraryStore.scanDeviceAndFolders(silent = false) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cihazdaki Müzikleri Yeniden Tara")
                }
                OutlinedButton(onClick = { LibraryStore.clearCaches() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Önbelleği Temizle")
                }
                TextButton(onClick = { showResetConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Dinleme İstatistiklerini Sıfırla", color = MaterialTheme.colorScheme.error)
                }
            }

            SettingsSection("Hakkında") {
                StatRow("Uygulama", "VICA Android")
                StatRow("Sürüm", "1.0.0")
                StatRow("Motor", "Media3 DSP + yt-dlp + FFmpeg")
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showEQ) EqualizerDialog(onDismiss = { showEQ = false })
    if (showEffects) SoundEffectsDialog(onDismiss = { showEffects = false })
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("İstatistikler sıfırlansın mı?") },
            text = { Text("Tüm dinleme sayıları ve son çalınanlar sıfırlanacak.") },
            confirmButton = {
                TextButton(onClick = { LibraryStore.resetPlayCounts(); showResetConfirm = false }) {
                    Text("Sıfırla", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("İptal") } }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
