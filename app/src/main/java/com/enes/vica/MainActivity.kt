package com.enes.vica

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.enes.vica.audio.AudioController
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.Song
import com.enes.vica.ui.DownloadsScreen
import com.enes.vica.ui.EditSongDialog
import com.enes.vica.ui.FullPlayerScreen
import com.enes.vica.ui.LibraryScreen
import com.enes.vica.ui.MiniPlayerBar
import com.enes.vica.ui.PlaylistPickerDialog
import com.enes.vica.ui.SearchScreen
import com.enes.vica.ui.SettingsScreen
import com.enes.vica.ui.VicaTheme
import com.enes.vica.ui.YouTubeScreen
import com.enes.vica.ui.YouTubeWebHolder
import com.enes.vica.youtube.DownloadManager

enum class MainTab(val label: String) {
    LIBRARY("Kütüphane"),
    SEARCH("Ara"),
    YOUTUBE("YouTube"),
    DOWNLOADS("İndirilenler"),
    SETTINGS("Ayarlar")
}

class MainActivity : ComponentActivity() {

    private var externalTabSwitch by mutableStateOf<MainTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            val accentIndex by AppPrefs.accentIndex.collectAsState()
            val appearance by AppPrefs.appearance.collectAsState()

            VicaTheme(accentIndex = accentIndex, appearance = appearance) {
                VicaRootContent(
                    externalTab = externalTabSwitch,
                    onExternalTabConsumed = { externalTabSwitch = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        AudioController.savePlaybackState()
        YouTubeWebHolder.pauseMedia()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                val count = DownloadManager.enqueueFromText(sharedText)
                if (count > 0) externalTabSwitch = MainTab.DOWNLOADS
            }
            Intent.ACTION_VIEW -> {
                val uri: Uri? = intent.data
                if (uri != null) {
                    LibraryStore.importUris(listOf(uri))
                    externalTabSwitch = MainTab.LIBRARY
                }
            }
        }
    }

    @Composable
    private fun VicaRootContent(
        externalTab: MainTab?,
        onExternalTabConsumed: () -> Unit
    ) {
        var selectedTab by remember { mutableStateOf(MainTab.LIBRARY) }
        var showFullPlayer by remember { mutableStateOf(false) }
        var pendingYouTubeQuery by remember { mutableStateOf<String?>(null) }

        var playlistTarget by remember { mutableStateOf<List<Song>?>(null) }
        var songToEdit by remember { mutableStateOf<Song?>(null) }
        var songsToDelete by remember { mutableStateOf<List<Song>?>(null) }

        val toast by LibraryStore.toast.collectAsState()
        val isPlaying by AudioController.isPlaying.collectAsState()
        val downloadItems by DownloadManager.items.collectAsState()
        val activeDownloads = downloadItems.count { it.status.isActive }

        // Request storage / media permissions on startup
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            LibraryStore.scanDeviceAndFolders(silent = true)
        }

        val filePickerLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            if (uris.isNotEmpty()) LibraryStore.importUris(uris)
        }

        LaunchedEffect(Unit) {
            val needed = buildList {
                if (Build.VERSION.SDK_INT >= 33) {
                    add(Manifest.permission.READ_MEDIA_AUDIO)
                    add(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    add(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }.filter {
                ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
            }
            if (needed.isNotEmpty()) {
                permissionLauncher.launch(needed.toTypedArray())
            } else {
                LibraryStore.scanDeviceAndFolders(silent = true)
            }
        }

        LaunchedEffect(externalTab) {
            if (externalTab != null) {
                selectedTab = externalTab
                onExternalTabConsumed()
            }
        }

        LaunchedEffect(isPlaying) {
            if (isPlaying) YouTubeWebHolder.pauseMedia()
        }

        LaunchedEffect(selectedTab) {
            if (selectedTab != MainTab.YOUTUBE) YouTubeWebHolder.pauseMedia()
        }

        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Scaffold(
                bottomBar = {
                    Column {
                        MiniPlayerBar(onOpenFullPlayer = { showFullPlayer = true })
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == MainTab.LIBRARY,
                                onClick = { selectedTab = MainTab.LIBRARY },
                                icon = { Icon(Icons.Default.LibraryMusic, null) },
                                label = { Text(MainTab.LIBRARY.label, maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.SEARCH,
                                onClick = { selectedTab = MainTab.SEARCH },
                                icon = { Icon(Icons.Default.Search, null) },
                                label = { Text(MainTab.SEARCH.label, maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.YOUTUBE,
                                onClick = { selectedTab = MainTab.YOUTUBE },
                                icon = { Icon(Icons.Default.PlayCircle, null) },
                                label = { Text(MainTab.YOUTUBE.label, maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.DOWNLOADS,
                                onClick = { selectedTab = MainTab.DOWNLOADS },
                                icon = {
                                    BadgedBox(badge = {
                                        if (activeDownloads > 0) Badge { Text("$activeDownloads") }
                                    }) {
                                        Icon(Icons.Default.Download, null)
                                    }
                                },
                                label = { Text(MainTab.DOWNLOADS.label, maxLines = 1) }
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.SETTINGS,
                                onClick = { selectedTab = MainTab.SETTINGS },
                                icon = { Icon(Icons.Default.Settings, null) },
                                label = { Text(MainTab.SETTINGS.label, maxLines = 1) }
                            )
                        }
                    }
                }
            ) { inner ->
                Box(modifier = Modifier.fillMaxSize().padding(inner)) {
                    when (selectedTab) {
                        MainTab.LIBRARY -> LibraryScreen(
                            onOpenYouTube = { selectedTab = MainTab.YOUTUBE },
                            onPickFiles = { filePickerLauncher.launch(arrayOf("audio/*")) },
                            onAddToPlaylist = { playlistTarget = it },
                            onEditSong = { songToEdit = it },
                            onConfirmDelete = { songsToDelete = it }
                        )
                        MainTab.SEARCH -> SearchScreen(
                            onSearchOnYouTube = { q ->
                                pendingYouTubeQuery = q
                                selectedTab = MainTab.YOUTUBE
                            },
                            onAddToPlaylist = { playlistTarget = it },
                            onEditSong = { songToEdit = it },
                            onConfirmDelete = { songsToDelete = it }
                        )
                        MainTab.YOUTUBE -> YouTubeScreen(
                            pendingSearchQuery = pendingYouTubeQuery,
                            onSearchQueryConsumed = { pendingYouTubeQuery = null },
                            onJumpToDownloads = { selectedTab = MainTab.DOWNLOADS }
                        )
                        MainTab.DOWNLOADS -> DownloadsScreen(
                            onOpenYouTube = { selectedTab = MainTab.YOUTUBE },
                            onAddToPlaylist = { playlistTarget = it },
                            onEditSong = { songToEdit = it },
                            onConfirmDelete = { songsToDelete = it }
                        )
                        MainTab.SETTINGS -> SettingsScreen()
                    }
                }
            }

            // Full Player Overlay
            AnimatedVisibility(
                visible = showFullPlayer,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                FullPlayerScreen(onDismiss = { showFullPlayer = false })
            }

            // Top Toast Pill
            AnimatedVisibility(
                visible = toast != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xE614111F),
                    shadowElevation = 8.dp,
                    modifier = Modifier.clip(CircleShape).clickable { LibraryStore.clearToast() }
                ) {
                    Text(
                        text = toast.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Global dialogs
        playlistTarget?.let { target ->
            PlaylistPickerDialog(songs = target, onDismiss = { playlistTarget = null })
        }
        songToEdit?.let { song ->
            EditSongDialog(song = song, onDismiss = { songToEdit = null })
        }
        songsToDelete?.let { list ->
            AlertDialog(
                onDismissRequest = { songsToDelete = null },
                title = { Text(if (list.size > 1) "${list.size} şarkı silinsin mi?" else "Şarkı silinsin mi?") },
                text = { Text("Seçili ses dosyası cihazdan silinecek.") },
                confirmButton = {
                    TextButton(onClick = {
                        LibraryStore.deleteSongs(list.map { it.id }.toSet())
                        songsToDelete = null
                    }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { songsToDelete = null }) { Text("Vazgeç") } }
            )
        }
    }
}
