package com.enes.vica.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.SubcomposeAsyncImage
import com.enes.vica.audio.AudioController
import com.enes.vica.data.Formatters
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.Song
import com.enes.vica.data.SongSource
import kotlin.math.abs
import kotlin.math.roundToInt

private val placeholderPalettes = listOf(
    listOf(Color(0xFF7D3BED), Color(0xFFF54587)),
    listOf(Color(0xFF218CF2), Color(0xFF5CD9CC)),
    listOf(Color(0xFFFA8C33), Color(0xFFED405C)),
    listOf(Color(0xFF33BF73), Color(0xFF1A73B3)),
    listOf(Color(0xFF594D73), Color(0xFF9973BF))
)

@Composable
fun ArtworkBox(
    artworkUri: String?,
    seed: String,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    cornerRadius: Dp = 8.dp
) {
    val palette = remember(seed) {
        val hash = abs(seed.hashCode())
        placeholderPalettes[hash % placeholderPalettes.size]
    }
    val boxMod = modifier
        .let { if (size != null) it.size(size) else it.aspectRatio(1f) }
        .clip(RoundedCornerShape(cornerRadius))

    @Composable
    fun Placeholder() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(palette)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(if (size != null) size * 0.44f else 44.dp)
            )
        }
    }

    Box(modifier = boxMod) {
        if (!artworkUri.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Placeholder() },
                error = { Placeholder() }
            )
        } else {
            Placeholder()
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    onAddToPlaylist: (List<Song>) -> Unit,
    onEdit: (Song) -> Unit,
    onConfirmDelete: (List<Song>) -> Unit,
    playlistContextId: String? = null,
    indexNumber: Int? = null,
    showPlayCount: Boolean = false
) {
    val currentSong by AudioController.currentSong.collectAsState()
    val isCurrent = currentSong?.id == song.id
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (indexNumber != null) {
            Text(
                text = "$indexNumber",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(26.dp)
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                ArtworkBox(artworkUri = song.artworkUri, seed = song.title, size = 48.dp, cornerRadius = 8.dp)
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (song.source == SongSource.YOUTUBE) {
                    Icon(
                        imageVector = Icons.Default.PlayCircle,
                        contentDescription = null,
                        tint = Color(0xFFFF3B30),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                } else if (song.source == SongSource.DIRECT_URL) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = Color(0xFF338CFF),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = "${song.artist} • ${Formatters.time(song.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showPlayCount) {
            Text(
                text = "${song.playCount}×",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        if (song.isFavorite) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(16.dp)
                    .padding(end = 2.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Seçenekler",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Çal") },
                    leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                    onClick = { menuExpanded = false; AudioController.playSongs(listOf(song)) }
                )
                DropdownMenuItem(
                    text = { Text("Sıradaki Olarak Çal") },
                    leadingIcon = { Icon(Icons.Default.PlaylistPlay, null) },
                    onClick = { menuExpanded = false; AudioController.playNext(song) }
                )
                DropdownMenuItem(
                    text = { Text("Sıraya Ekle") },
                    leadingIcon = { Icon(Icons.Default.QueueMusic, null) },
                    onClick = { menuExpanded = false; AudioController.addToQueue(listOf(song)) }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(if (song.isFavorite) "Favorilerden Çıkar" else "Favorilere Ekle") },
                    leadingIcon = {
                        Icon(if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
                    },
                    onClick = {
                        menuExpanded = false
                        LibraryStore.toggleFavorite(song.id)
                        LibraryStore.songById(song.id)?.let { AudioController.songUpdated(it) }
                    }
                )
                DropdownMenuItem(
                    text = { Text("Çalma Listesine Ekle") },
                    leadingIcon = { Icon(Icons.Default.PlaylistAdd, null) },
                    onClick = { menuExpanded = false; onAddToPlaylist(listOf(song)) }
                )
                if (playlistContextId != null) {
                    DropdownMenuItem(
                        text = { Text("Bu Listeden Çıkar") },
                        leadingIcon = { Icon(Icons.Default.RemoveCircleOutline, null) },
                        onClick = {
                            menuExpanded = false
                            LibraryStore.removeSongFromPlaylist(song.id, playlistContextId)
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Bilgileri Düzenle") },
                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                    onClick = { menuExpanded = false; onEdit(song) }
                )
                DropdownMenuItem(
                    text = { Text("Paylaş") },
                    leadingIcon = { Icon(Icons.Default.Share, null) },
                    onClick = { menuExpanded = false; shareSongFile(context, song) }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Cihazdan Sil", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuExpanded = false; onConfirmDelete(listOf(song)) }
                )
            }
        }
    }
}

fun shareSongFile(context: Context, song: Song) {
    runCatching {
        val file = song.actualFile
        val uri = if (file != null) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
            android.net.Uri.parse(song.uriString)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Şarkıyı Paylaş"))
    }.onFailure {
        LibraryStore.showToast("Paylaşılamadı")
    }
}

@Composable
fun PlayShuffleBar(songs: List<Song>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = {
                if (AudioController.shuffleEnabled.value) AudioController.toggleShuffle()
                AudioController.playSongs(songs)
            },
            enabled = songs.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Çal", fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = { AudioController.shufflePlay(songs) },
            enabled = songs.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                contentColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Karıştır", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Lag-free local-state slider: updates DSP engine directly while dragging,
 * commits to StateFlow/SharedPreferences only when finger lifts.
 */
@Composable
fun SmoothSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    snapStep: Float = 0f,
    enabled: Boolean = true,
    onLiveChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var local by remember { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (!dragging) local = value
    }

    fun snap(v: Float): Float =
        if (snapStep > 0f) ((v / snapStep).roundToInt() * snapStep).coerceIn(valueRange.start, valueRange.endInclusive)
        else v.coerceIn(valueRange.start, valueRange.endInclusive)

    Slider(
        value = local,
        onValueChange = { newVal ->
            dragging = true
            local = newVal
            onLiveChange(snap(newVal))
        },
        onValueChangeFinished = {
            dragging = false
            val finalVal = snap(local)
            local = finalVal
            onCommit(finalVal)
        },
        valueRange = valueRange,
        enabled = enabled,
        modifier = modifier
    )
}

@Composable
fun PlaylistPickerDialog(
    songs: List<Song>,
    onDismiss: () -> Unit
) {
    val playlists by LibraryStore.playlists.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Yeni Çalma Listesi") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Liste adı") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newName.trim().isNotEmpty(),
                    onClick = {
                        val created = LibraryStore.createPlaylist(newName, songs.map { it.id })
                        LibraryStore.showToast("\"${created.name}\" oluşturuldu")
                        showCreate = false
                        onDismiss()
                    }
                ) { Text("Oluştur") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("İptal") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Çalma Listesine Ekle") },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { newName = ""; showCreate = true }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Yeni Çalma Listesi Oluştur", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider()
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    LibraryStore.addToPlaylist(songs.map { it.id }, pl.id)
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.QueueMusic, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(pl.name, fontWeight = FontWeight.Medium)
                                Text("${pl.songIds.size} şarkı", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}

@Composable
fun EditSongDialog(song: Song, onDismiss: () -> Unit) {
    var title by remember(song.id) { mutableStateOf(song.title) }
    var artist by remember(song.id) { mutableStateOf(song.artist) }
    var album by remember(song.id) { mutableStateOf(song.album) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bilgileri Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Şarkı Adı") }, singleLine = true)
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Sanatçı") }, singleLine = true)
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Albüm") }, singleLine = true)
                Text(
                    text = "${song.fileExtension} • ${Formatters.time(song.durationMs)} • ${Formatters.bytes(song.fileSize)} • Klasör: ${song.folderName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val updated = song.copy(
                    title = title.trim().ifEmpty { song.title },
                    artist = artist.trim().ifEmpty { "Bilinmeyen Sanatçı" },
                    album = album.trim().ifEmpty { "Bilinmeyen Albüm" }
                )
                LibraryStore.updateSong(updated)
                AudioController.songUpdated(updated)
                LibraryStore.showToast("Kaydedildi")
                onDismiss()
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}
