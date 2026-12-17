package com.enes.vica.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

object LibraryStore {
    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var appContext: Context
    private lateinit var songsFile: File
    private lateinit var playlistsFile: File
    private lateinit var artworkDir: File
    private lateinit var appMusicDir: File
    private lateinit var appYoutubeDir: File

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private var saveJob: Job? = null
    private var toastJob: Job? = null
    private val audioExts = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "aiff", "m4b", "wma")

    fun init(context: Context) {
        appContext = context.applicationContext
        songsFile = File(appContext.filesDir, "library.json")
        playlistsFile = File(appContext.filesDir, "playlists.json")
        artworkDir = File(appContext.filesDir, "artwork").apply { mkdirs() }
        val baseMusic = appContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: File(appContext.filesDir, "music")
        appMusicDir = File(baseMusic, "VICA").apply { mkdirs() }
        appYoutubeDir = File(baseMusic, "YouTube").apply { mkdirs() }
        loadPersisted()
    }

    fun getYoutubeDir(): File = appYoutubeDir
    fun getMusicDir(): File = appMusicDir

    fun showToast(message: String) {
        _toast.value = message
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(2500)
            if (_toast.value == message) _toast.value = null
        }
    }

    fun clearToast() { _toast.value = null }

    private fun loadPersisted() {
        runCatching {
            if (songsFile.exists()) {
                val type = object : TypeToken<List<Song>>() {}.type
                val loaded: List<Song>? = gson.fromJson(songsFile.readText(), type)
                if (loaded != null) _songs.value = loaded
            }
        }
        runCatching {
            if (playlistsFile.exists()) {
                val type = object : TypeToken<List<Playlist>>() {}.type
                val loaded: List<Playlist>? = gson.fromJson(playlistsFile.readText(), type)
                if (loaded != null) _playlists.value = loaded
            }
        }
    }

    fun save() {
        saveJob?.cancel()
        val songsSnap = _songs.value
        val playlistsSnap = _playlists.value
        saveJob = scope.launch {
            delay(350)
            runCatching { songsFile.writeText(gson.toJson(songsSnap)) }
            runCatching { playlistsFile.writeText(gson.toJson(playlistsSnap)) }
        }
    }

    fun songById(id: String): Song? = _songs.value.firstOrNull { it.id == id }
    fun playlistById(id: String): Playlist? = _playlists.value.firstOrNull { it.id == id }

    fun songsForPlaylist(playlist: Playlist): List<Song> {
        val map = _songs.value.associateBy { it.id }
        return playlist.songIds.mapNotNull { map[it] }
    }

    fun favorites(list: List<Song> = _songs.value): List<Song> =
        list.filter { it.isFavorite }.sortedBy { it.title.lowercase(Locale.getDefault()) }

    fun recentlyAdded(list: List<Song> = _songs.value): List<Song> =
        list.sortedByDescending { it.addedAt }.take(50)

    fun recentlyPlayed(list: List<Song> = _songs.value): List<Song> =
        list.filter { it.lastPlayed != null }.sortedByDescending { it.lastPlayed ?: 0L }.take(50)

    fun mostPlayed(list: List<Song> = _songs.value): List<Song> =
        list.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(50)

    fun downloaded(list: List<Song> = _songs.value): List<Song> =
        list.filter { it.source == SongSource.YOUTUBE || it.source == SongSource.DIRECT_URL }
            .sortedByDescending { it.addedAt }

    fun albums(list: List<Song> = _songs.value): List<AlbumGroup> =
        list.groupBy { it.album }.map { (name, items) ->
            val topArtist = items.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }?.key.orEmpty()
            AlbumGroup(name, topArtist, items.sortedBy { it.title.lowercase(Locale.getDefault()) })
        }.sortedBy { it.name.lowercase(Locale.getDefault()) }

    fun artists(list: List<Song> = _songs.value): List<ArtistGroup> =
        list.groupBy { it.artist }.map { (name, items) ->
            ArtistGroup(name, items.sortedBy { it.title.lowercase(Locale.getDefault()) })
        }.sortedBy { it.name.lowercase(Locale.getDefault()) }

    fun folders(list: List<Song> = _songs.value): List<FolderGroup> =
        list.groupBy { it.folderName }.map { (name, items) ->
            FolderGroup(name, items.sortedBy { it.title.lowercase(Locale.getDefault()) })
        }.sortedBy { it.name.lowercase(Locale.getDefault()) }

    fun search(query: String, list: List<Song> = _songs.value): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return list.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }

    fun containsYouTube(videoId: String): Boolean = _songs.value.any { it.youtubeId == videoId }

    fun topArtistName(list: List<Song> = _songs.value): String? {
        val grouped = list.groupBy { it.artist }.mapValues { (_, items) -> items.sumOf { it.playCount } }
        val top = grouped.maxByOrNull { it.value } ?: return null
        return if (top.value > 0) top.key else null
    }

    fun scanDeviceAndFolders(silent: Boolean = true) {
        if (_isScanning.value) return
        _isScanning.value = true
        scope.launch {
            try {
                val existingByPath = _songs.value.associateBy { it.filePath ?: it.uriString }
                val existingByUri = _songs.value.associateBy { it.uriString }
                val discovered = mutableListOf<Song>()
                val seenKeys = mutableSetOf<String>()

                for (dir in listOf(appYoutubeDir, appMusicDir)) {
                    dir.walkTopDown().filter { it.isFile && isAudioFile(it) }.forEach { file ->
                        val key = file.absolutePath
                        seenKeys.add(key)
                        val existing = existingByPath[key]
                        if (existing != null) {
                            discovered.add(existing)
                        } else {
                            val src = if (dir == appYoutubeDir) SongSource.YOUTUBE else SongSource.LOCAL
                            discovered.add(buildSongFromFile(file, source = src))
                        }
                    }
                }

                runCatching {
                    val projection = arrayOf(
                        MediaStore.Audio.Media._ID,
                        MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.ARTIST,
                        MediaStore.Audio.Media.ALBUM,
                        MediaStore.Audio.Media.ALBUM_ID,
                        MediaStore.Audio.Media.DURATION,
                        MediaStore.Audio.Media.SIZE,
                        MediaStore.Audio.Media.DATA,
                        MediaStore.Audio.Media.DATE_ADDED
                    )
                    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000"
                    appContext.contentResolver.query(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        projection,
                        selection,
                        null,
                        "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                    )?.use { cursor ->
                        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                        val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                        val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                        val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                        val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                        val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                        val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

                        while (cursor.moveToNext()) {
                            val mediaId = cursor.getLong(idCol)
                            val dur = cursor.getLong(durCol)
                            if (dur < 5_000L) continue
                            val contentUri = ContentUris.withAppendedId(
                                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                mediaId
                            ).toString()
                            val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                            val key = path ?: contentUri
                            if (seenKeys.contains(key)) continue
                            seenKeys.add(key)

                            val existing = existingByPath[key] ?: existingByUri[contentUri]
                            if (existing != null) {
                                discovered.add(existing)
                                continue
                            }

                            var title = cursor.getString(titleCol).orEmpty().trim()
                            var artist = cursor.getString(artistCol).orEmpty().trim()
                            if (artist.equals("<unknown>", ignoreCase = true)) artist = ""
                            if (artist.isEmpty()) {
                                splitArtistTitle(title)?.let { (a, t) ->
                                    artist = a
                                    title = t
                                }
                            }
                            if (artist.isEmpty()) artist = "Bilinmeyen Sanatçı"
                            if (title.isEmpty()) title = File(path ?: "Şarkı").nameWithoutExtension

                            val album = cursor.getString(albumCol).orEmpty().trim().let {
                                if (it.isEmpty() || it.equals("<unknown>", ignoreCase = true)) "Bilinmeyen Albüm" else it
                            }
                            val albumId = cursor.getLong(albumIdCol)
                            val artUri = if (albumId > 0) {
                                ContentUris.withAppendedId(
                                    Uri.parse("content://media/external/audio/albumart"),
                                    albumId
                                ).toString()
                            } else null

                            val folder = path?.let { File(it).parentFile?.name } ?: "Müzikler"
                            val isVicaDownload = folder.equals("VICA", ignoreCase = true) ||
                                folder.equals("YouTube", ignoreCase = true)

                            discovered.add(
                                Song(
                                    uriString = contentUri,
                                    filePath = path,
                                    title = title,
                                    artist = artist,
                                    album = album,
                                    durationMs = dur,
                                    addedAt = cursor.getLong(addedCol) * 1000L,
                                    artworkUri = artUri,
                                    source = if (isVicaDownload) SongSource.YOUTUBE else SongSource.LOCAL,
                                    folderName = folder,
                                    fileSize = cursor.getLong(sizeCol)
                                )
                            )
                        }
                    }
                }

                for (old in _songs.value) {
                    val key = old.filePath ?: old.uriString
                    if (!seenKeys.contains(key)) {
                        val fileExists = old.filePath?.let { File(it).exists() } ?: false
                        if (fileExists) {
                            seenKeys.add(key)
                            discovered.add(old)
                        }
                    }
                }

                val oldCount = _songs.value.size
                _songs.value = discovered
                save()
                val diff = discovered.size - oldCount
                if (!silent) {
                    showToast(if (diff > 0) "$diff yeni şarkı bulundu" else "Kütüphane güncel (${discovered.size} şarkı)")
                } else if (diff > 0 && oldCount > 0) {
                    showToast("$diff yeni şarkı bulundu")
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            var addedCount = 0
            val newSongs = mutableListOf<Song>()
            for (uri in uris) {
                runCatching {
                    val displayName = queryFileName(uri) ?: "sarki_${System.currentTimeMillis()}.mp3"
                    val baseName = displayName.substringBeforeLast('.')
                    val ext = displayName.substringAfterLast('.', "mp3").lowercase(Locale.US)
                    val dest = uniqueFile(appMusicDir, baseName, ext)
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(dest).use { output -> input.copyTo(output) }
                    }
                    if (dest.exists() && dest.length() > 0) {
                        newSongs.add(buildSongFromFile(dest, source = SongSource.LOCAL))
                        addedCount++
                    }
                }
            }
            if (newSongs.isNotEmpty()) {
                _songs.value = newSongs + _songs.value
                save()
            }
            showToast(if (addedCount > 0) "$addedCount şarkı eklendi" else "Ses dosyası eklenemedi")
        }
    }

    suspend fun addDownloadedFile(
        file: File,
        source: SongSource = SongSource.YOUTUBE,
        youtubeId: String? = null,
        titleOverride: String? = null,
        artistOverride: String? = null,
        artworkBytes: ByteArray? = null
    ): Song = withContext(Dispatchers.IO) {
        MediaScannerConnection.scanFile(appContext, arrayOf(file.absolutePath), null, null)
        val song = buildSongFromFile(
            file = file,
            source = source,
            youtubeId = youtubeId,
            titleOverride = titleOverride,
            artistOverride = artistOverride,
            artworkBytes = artworkBytes
        )
        _songs.value = listOf(song) + _songs.value.filterNot { it.filePath == song.filePath }
        save()
        song
    }

    fun buildSongFromFile(
        file: File,
        source: SongSource = SongSource.LOCAL,
        youtubeId: String? = null,
        titleOverride: String? = null,
        artistOverride: String? = null,
        artworkBytes: ByteArray? = null
    ): Song {
        var metaTitle: String? = null
        var metaArtist: String? = null
        var metaAlbum: String? = null
        var durationMs = 0L
        var embeddedArt: ByteArray? = null

        val mmr = MediaMetadataRetriever()
        runCatching {
            mmr.setDataSource(file.absolutePath)
            metaTitle = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            metaArtist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            metaAlbum = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            embeddedArt = mmr.embeddedPicture
        }
        runCatching { mmr.release() }

        var title = titleOverride?.takeIf { it.isNotBlank() }
            ?: metaTitle?.takeIf { it.isNotBlank() }
            ?: file.nameWithoutExtension
        var artist = artistOverride?.takeIf { it.isNotBlank() }
            ?: metaArtist?.takeIf { it.isNotBlank() }
            ?: ""

        if (artist.isBlank()) {
            splitArtistTitle(title)?.let { (a, t) ->
                artist = a
                title = t
            }
        }
        if (artist.isBlank()) artist = if (source == SongSource.YOUTUBE) "YouTube" else "Bilinmeyen Sanatçı"

        val album = metaAlbum?.takeIf { it.isNotBlank() } ?: when (source) {
            SongSource.YOUTUBE -> "YouTube"
            SongSource.DIRECT_URL -> "İndirilenler"
            SongSource.LOCAL -> "Bilinmeyen Albüm"
        }

        val artBytes = artworkBytes ?: embeddedArt
        val artUri = artBytes?.let { saveArtworkBytes(it) }

        return Song(
            uriString = Uri.fromFile(file).toString(),
            filePath = file.absolutePath,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            addedAt = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
            artworkUri = artUri,
            source = source,
            youtubeId = youtubeId,
            folderName = file.parentFile?.name ?: "Müzikler",
            fileSize = file.length()
        )
    }

    fun saveArtworkBytes(bytes: ByteArray): String? = runCatching {
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val maxSide = 600
        val w = decoded.width
        val h = decoded.height
        val scaled = if (w > maxSide || h > maxSide) {
            val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
            Bitmap.createScaledBitmap(decoded, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
        } else decoded
        val outFile = File(artworkDir, "${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { fos -> scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos) }
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        Uri.fromFile(outFile).toString()
    }.getOrNull()

    fun updateSong(updated: Song) {
        _songs.value = _songs.value.map { if (it.id == updated.id) updated else it }
        save()
    }

    fun toggleFavorite(songId: String) {
        _songs.value = _songs.value.map { if (it.id == songId) it.copy(isFavorite = !it.isFavorite) else it }
        save()
    }

    fun markPlayed(songId: String) {
        val now = System.currentTimeMillis()
        _songs.value = _songs.value.map { if (it.id == songId) it.copy(playCount = it.playCount + 1, lastPlayed = now) else it }
        save()
    }

    fun deleteSongs(ids: Set<String>) {
        val targets = _songs.value.filter { ids.contains(it.id) }
        _songs.value = _songs.value.filterNot { ids.contains(it.id) }
        _playlists.value = _playlists.value.map { pl -> pl.copy(songIds = pl.songIds.filterNot { ids.contains(it) }) }
        scope.launch {
            for (song in targets) {
                song.actualFile?.let { runCatching { it.delete() } }
                if (song.uriString.startsWith("content://")) {
                    runCatching { appContext.contentResolver.delete(Uri.parse(song.uriString), null, null) }
                }
            }
        }
        save()
        showToast(if (targets.size == 1) "Şarkı silindi" else "${targets.size} şarkı silindi")
    }

    fun resetPlayCounts() {
        _songs.value = _songs.value.map { it.copy(playCount = 0, lastPlayed = null) }
        save()
        showToast("İstatistikler sıfırlandı")
    }

    fun createPlaylist(name: String, songIds: List<String> = emptyList()): Playlist {
        val trimmed = name.trim().ifEmpty { "Yeni Çalma Listesi" }
        val pl = Playlist(name = trimmed, songIds = songIds)
        _playlists.value = _playlists.value + pl
        save()
        return pl
    }

    fun ensurePlaylist(name: String): Playlist {
        _playlists.value.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it }
        return createPlaylist(name)
    }

    fun renamePlaylist(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _playlists.value = _playlists.value.map { if (it.id == id) it.copy(name = trimmed) else it }
        save()
    }

    fun deletePlaylist(id: String) {
        _playlists.value = _playlists.value.filterNot { it.id == id }
        if (AppPrefs.autoPlaylistId.value == id) AppPrefs.setAutoPlaylistId(null)
        save()
    }

    fun addToPlaylist(songIds: List<String>, playlistId: String, silent: Boolean = false) {
        var added = 0
        var targetName = ""
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id != playlistId) pl
            else {
                targetName = pl.name
                val existing = pl.songIds.toMutableList()
                for (sid in songIds) {
                    if (!existing.contains(sid)) {
                        existing.add(sid)
                        added++
                    }
                }
                pl.copy(songIds = existing)
            }
        }
        save()
        if (!silent && targetName.isNotEmpty()) {
            showToast(if (added > 0) "\"$targetName\" listesine eklendi" else "Zaten listede")
        }
    }

    fun removeSongFromPlaylist(songId: String, playlistId: String) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == playlistId) pl.copy(songIds = pl.songIds.filterNot { it == songId }) else pl
        }
        save()
        showToast("Listeden çıkarıldı")
    }

    fun clearCaches() {
        LyricsService.clearCache()
        appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        showToast("Önbellek temizlendi")
    }

    fun storageStats(): Pair<Long, Long> {
        val musicBytes = _songs.value.sumOf { it.fileSize }
        val cacheBytes = LyricsService.cacheSizeBytes() + (artworkDir.listFiles()?.sumOf { it.length() } ?: 0L)
        return musicBytes to cacheBytes
    }

    private fun isAudioFile(file: File): Boolean = audioExts.contains(file.extension.lowercase(Locale.US))

    private fun queryFileName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("""[/\\?%*|":<>#\n\r\t]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(110)
        return cleaned.ifEmpty { "Sarki" }
    }

    fun uniqueFile(dir: File, baseName: String, ext: String): File {
        dir.mkdirs()
        val safe = sanitizeFileName(baseName)
        var candidate = File(dir, "$safe.$ext")
        var idx = 2
        while (candidate.exists()) {
            candidate = File(dir, "$safe ($idx).$ext")
            idx++
        }
        return candidate
    }

    fun splitArtistTitle(text: String): Pair<String, String>? {
        for (sep in listOf(" - ", " – ", " — ", " | ")) {
            val idx = text.indexOf(sep)
            if (idx > 0 && idx + sep.length < text.length) {
                val a = text.substring(0, idx).trim()
                val t = text.substring(idx + sep.length).trim()
                if (a.isNotEmpty() && t.isNotEmpty()) return a to t
            }
        }
        return null
    }

    fun cleanYouTubeTitle(title: String): String {
        var t = title
        val patterns = listOf(
            Regex("""\((official|resmi)[^)]*\)""", RegexOption.IGNORE_CASE),
            Regex("""\[(official|resmi)[^\]]*]""", RegexOption.IGNORE_CASE),
            Regex("""\((lyrics?|lyric video|audio|video|hd|4k|klip|sözleri)[^)]*\)""", RegexOption.IGNORE_CASE),
            Regex("""\[(lyrics?|lyric video|audio|video|hd|4k|klip|sözleri)[^\]]*]""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) t = t.replace(p, "")
        return t.replace(Regex("""\s+"""), " ").trim()
    }
}
