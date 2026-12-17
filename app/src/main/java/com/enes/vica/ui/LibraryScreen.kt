package com.enes.vica.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.enes.vica.audio.AudioController
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.Formatters
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.Song
import com.enes.vica.data.SongSort

sealed class LibraryRoute {
    object Home : LibraryRoute()
    object AllSongs : LibraryRoute()
    object Albums : LibraryRoute()
    data class AlbumDetail(val albumName: String) : LibraryRoute()
    object Artists : LibraryRoute()
    data class ArtistDetail(val artistName: String) : LibraryRoute()
    object Playlists : LibraryRoute()
    data class PlaylistDetail(val playlistId: String) : LibraryRoute()
    object Folders : LibraryRoute()
    data class FolderDetail(val folderName: String) : LibraryRoute()
    object Favorites : LibraryRoute()
    object RecentlyAdded : LibraryRoute()
    object RecentlyPlayed : LibraryRoute()
    object MostPlayed : LibraryRoute()
    object Downloaded : LibraryRoute()
}

private data class CategoryTile(
    val title: String,
    val icon: ImageVector,
    val color: Color,
    val count: String,
    val route: LibraryRoute
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onOpenYouTube: () -> Unit,
    onPickFiles: () -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onEditSong: (Song) -> Unit,
    onConfirmDelete: (List<Song>) -> Unit
) {
    val songs by LibraryStore.songs.collectAsState()
    val playlists by LibraryStore.playlists.collectAsState()
    val isScanning by LibraryStore.isScanning.collectAsState()
    var routeStack by remember { mutableStateOf<List<LibraryRoute>>(listOf(LibraryRoute.Home)) }
    val currentRoute = routeStack.last()

    fun push(r: LibraryRoute) { routeStack = routeStack + r }
    fun pop() { if (routeStack.size > 1) routeStack = routeStack.dropLast(1) }

    when (currentRoute) {
        is LibraryRoute.Home -> {
            val categories = listOf(
                CategoryTile("Şarkılar", Icons.Default.MusicNote, Color(0xFFF54587), "${songs.size}", LibraryRoute.AllSongs),
                CategoryTile("Albümler", Icons.Default.Album, Color(0xFF8C5CF5), "${songs.map { it.album }.toSet().size}", LibraryRoute.Albums),
                CategoryTile("Sanatçılar", Icons.Default.Person, Color(0xFF338CFF), "${songs.map { it.artist }.toSet().size}", LibraryRoute.Artists),
                CategoryTile("Çalma Listeleri", Icons.Default.QueueMusic, Color(0xFFFF9426), "${playlists.size}", LibraryRoute.Playlists),
                CategoryTile("Klasörler", Icons.Default.Folder, Color(0xFF5C6BC0), "${LibraryStore.folders(songs).size}", LibraryRoute.Folders),
                CategoryTile("Favoriler", Icons.Default.Favorite, Color(0xFFE53935), "${songs.count { it.isFavorite }}", LibraryRoute.Favorites),
                CategoryTile("Son Eklenenler", Icons.Default.AccessTime, Color(0xFF2E9E5B), "", LibraryRoute.RecentlyAdded),
                CategoryTile("Son Çalınanlar", Icons.Default.History, Color(0xFF1AC7C2), "", LibraryRoute.RecentlyPlayed),
                CategoryTile("En Çok Çalınanlar", Icons.Default.LocalFireDepartment, Color(0xFFEBBF40), "", LibraryRoute.MostPlayed),
                CategoryTile("İndirilenler", Icons.Default.ArrowDownward, Color(0xFFD32F2F), "${LibraryStore.downloaded(songs).size}", LibraryRoute.Downloaded)
            )

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Kütüphane", fontWeight = FontWeight.Bold) },
                        actions = {
                            if (isScanning) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            IconButton(onClick = { LibraryStore.scanDeviceAndFolders(silent = false) }) {
                                Icon(Icons.Default.Refresh, "Tara")
                            }
                            IconButton(onClick = onPickFiles) {
                                Icon(Icons.Default.Add, "Dosya Ekle")
                            }
                        }
                    )
                }
            ) { inner ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (songs.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Default.MusicNote,
                                title = "Kütüphanen boş",
                                message = "Telefonundaki müzikleri taramak için yenile tuşuna bas, + ile dosya ekle veya YouTube sekmesinden MP3 indir."
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(onClick = onPickFiles, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Dosya Seç")
                                }
                                OutlinedButton(onClick = onOpenYouTube, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.PlayCircle, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("YouTube")
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    items(categories) { tile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { push(tile.route) }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tile.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(tile.icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(tile.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (tile.count.isNotEmpty()) {
                                Text(tile.count, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    val recent = LibraryStore.recentlyAdded(songs).take(15)
                    if (recent.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Son Eklenenler",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recent, key = { it.id }) { song ->
                                    Column(
                                        modifier = Modifier
                                            .width(126.dp)
                                            .clickable { AudioController.playSong(song, recent) }
                                    ) {
                                        ArtworkBox(artworkUri = song.artworkUri, seed = song.title, size = 126.dp, cornerRadius = 12.dp)
                                        Spacer(Modifier.height(6.dp))
                                        Text(song.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    val topPlayed = LibraryStore.mostPlayed(songs).take(5)
                    if (topPlayed.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "En Sevdiklerin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        items(topPlayed, key = { "top_${it.id}" }) { song ->
                            SongRow(
                                song = song,
                                onClick = { AudioController.playSong(song, topPlayed) },
                                onAddToPlaylist = onAddToPlaylist,
                                onEdit = onEditSong,
                                onConfirmDelete = onConfirmDelete,
                                showPlayCount = true
                            )
                        }
                    }
                }
            }
        }

        is LibraryRoute.AllSongs -> SongListSubScreen("Şarkılar", songs, true, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete)
        is LibraryRoute.Favorites -> SongListSubScreen("Favoriler", LibraryStore.favorites(songs), true, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete)
        is LibraryRoute.RecentlyAdded -> SongListSubScreen("Son Eklenenler", LibraryStore.recentlyAdded(songs), false, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete)
        is LibraryRoute.RecentlyPlayed -> SongListSubScreen("Son Çalınanlar", LibraryStore.recentlyPlayed(songs), false, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete)
        is LibraryRoute.MostPlayed -> SongListSubScreen("En Çok Çalınanlar", LibraryStore.mostPlayed(songs), false, true, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete)
        is LibraryRoute.Downloaded -> SongListSubScreen("İndirilenler", LibraryStore.downloaded(songs), true, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete)
        is LibraryRoute.FolderDetail -> SongListSubScreen(
            currentRoute.folderName,
            songs.filter { it.folderName == currentRoute.folderName },
            true, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete
        )

        is LibraryRoute.AlbumDetail -> SongListSubScreen(
            currentRoute.albumName,
            songs.filter { it.album == currentRoute.albumName }.sortedBy { it.title },
            false, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete
        )

        is LibraryRoute.ArtistDetail -> SongListSubScreen(
            currentRoute.artistName,
            songs.filter { it.artist == currentRoute.artistName }.sortedByDescending { it.playCount },
            false, false, null, ::pop, onAddToPlaylist, onEditSong, onConfirmDelete
        )

        is LibraryRoute.PlaylistDetail -> {
            val pl = playlists.firstOrNull { it.id == currentRoute.playlistId }
            val plSongs = pl?.let { LibraryStore.songsForPlaylist(it) }.orEmpty()
            SongListSubScreen(
                title = pl?.name ?: "Çalma Listesi",
                rawSongs = plSongs,
                allowSort = false,
                showPlayCount = false,
                playlistContextId = pl?.id,
                onBack = ::pop,
                onAddToPlaylist = onAddToPlaylist,
                onEditSong = onEditSong,
                onConfirmDelete = onConfirmDelete
            )
        }

        is LibraryRoute.Albums -> {
            val albums = remember(songs) { LibraryStore.albums(songs) }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Albümler") },
                        navigationIcon = { IconButton(onClick = ::pop) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } }
                    )
                }
            ) { inner ->
                if (albums.isEmpty()) {
                    EmptyState(Icons.Default.Album, "Albüm yok", "Şarkı ekledikçe albümler burada görünür.", Modifier.padding(inner))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize().padding(inner),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(albums, key = { it.id }) { album ->
                            Column(modifier = Modifier.clickable { push(LibraryRoute.AlbumDetail(album.name)) }) {
                                ArtworkBox(artworkUri = album.artworkUri, seed = album.name, cornerRadius = 12.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(album.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        is LibraryRoute.Artists -> {
            val artists = remember(songs) { LibraryStore.artists(songs) }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Sanatçılar") },
                        navigationIcon = { IconButton(onClick = ::pop) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } }
                    )
                }
            ) { inner ->
                LazyColumn(modifier = Modifier.fillMaxSize().padding(inner)) {
                    if (artists.isEmpty()) {
                        item { EmptyState(Icons.Default.Person, "Sanatçı yok", "Şarkı ekledikçe sanatçılar burada görünür.") }
                    }
                    items(artists, key = { it.name }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { push(LibraryRoute.ArtistDetail(artist.name)) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkBox(artworkUri = artist.artworkUri, seed = artist.name, size = 48.dp, cornerRadius = 24.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("${artist.songs.size} şarkı • ${artist.albumCount} albüm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        is LibraryRoute.Folders -> {
            val folders = remember(songs) { LibraryStore.folders(songs) }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Klasörler") },
                        navigationIcon = { IconButton(onClick = ::pop) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } }
                    )
                }
            ) { inner ->
                LazyColumn(modifier = Modifier.fillMaxSize().padding(inner)) {
                    if (folders.isEmpty()) {
                        item { EmptyState(Icons.Default.Folder, "Klasör yok", "Cihazındaki müzik klasörleri burada listelenir.") }
                    }
                    items(folders, key = { it.name }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { push(LibraryRoute.FolderDetail(folder.name)) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("${folder.songs.size} şarkı • ${Formatters.longDuration(folder.songs.sumOf { it.durationMs })}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        is LibraryRoute.Playlists -> {
            var showCreate by remember { mutableStateOf(false) }
            var newName by remember { mutableStateOf("") }
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Çalma Listeleri") },
                        navigationIcon = { IconButton(onClick = ::pop) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
                        actions = { IconButton(onClick = { newName = ""; showCreate = true }) { Icon(Icons.Default.Add, "Yeni Liste") } }
                    )
                }
            ) { inner ->
                LazyColumn(modifier = Modifier.fillMaxSize().padding(inner)) {
                    if (playlists.isEmpty()) {
                        item { EmptyState(Icons.Default.QueueMusic, "Çalma listesi yok", "Sağ üstteki + ile ilk çalma listeni oluştur.") }
                    }
                    items(playlists, key = { it.id }) { pl ->
                        val plSongs = LibraryStore.songsForPlaylist(pl)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { push(LibraryRoute.PlaylistDetail(pl.id)) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkBox(artworkUri = plSongs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri, seed = pl.name, size = 50.dp, cornerRadius = 10.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text("${plSongs.size} şarkı • ${Formatters.longDuration(plSongs.sumOf { it.durationMs })}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { LibraryStore.deletePlaylist(pl.id) }) {
                                Icon(Icons.Default.Delete, "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (showCreate) {
                AlertDialog(
                    onDismissRequest = { showCreate = false },
                    title = { Text("Yeni Çalma Listesi") },
                    text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Liste adı") }, singleLine = true) },
                    confirmButton = {
                        TextButton(enabled = newName.trim().isNotEmpty(), onClick = {
                            LibraryStore.createPlaylist(newName)
                            showCreate = false
                        }) { Text("Oluştur") }
                    },
                    dismissButton = { TextButton(onClick = { showCreate = false }) { Text("İptal") } }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongListSubScreen(
    title: String,
    rawSongs: List<Song>,
    allowSort: Boolean,
    showPlayCount: Boolean,
    playlistContextId: String?,
    onBack: () -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onEditSong: (Song) -> Unit,
    onConfirmDelete: (List<Song>) -> Unit
) {
    val sort by AppPrefs.songSort.collectAsState()
    var sortMenu by remember { mutableStateOf(false) }
    val songs = remember(rawSongs, sort, allowSort) {
        if (allowSort) sort.sort(rawSongs) else rawSongs
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") } },
                actions = {
                    if (allowSort) {
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sırala") }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                SongSort.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(if (s == sort) "✓ ${s.label}" else s.label) },
                                        onClick = { AppPrefs.setSongSort(s); sortMenu = false }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { inner ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(inner)) {
            if (songs.isEmpty()) {
                item { EmptyState(Icons.Default.MusicNote, "Şarkı yok", "Burada henüz şarkı bulunmuyor.") }
            } else {
                item {
                    PlayShuffleBar(songs)
                    Text(
                        "${songs.size} şarkı • ${Formatters.longDuration(songs.sumOf { it.durationMs })}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                itemsIndexed(songs, key = { _, s -> s.id }) { _, song ->
                    SongRow(
                        song = song,
                        onClick = { AudioController.playSong(song, songs) },
                        onAddToPlaylist = onAddToPlaylist,
                        onEdit = onEditSong,
                        onConfirmDelete = onConfirmDelete,
                        playlistContextId = playlistContextId,
                        showPlayCount = showPlayCount
                    )
                }
            }
        }
    }
}
