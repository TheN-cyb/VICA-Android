package com.enes.vica.data

import java.io.File
import java.util.Locale
import java.util.UUID

enum class SongSource {
    LOCAL,
    YOUTUBE,
    DIRECT_URL
}

enum class AudioDownloadQuality(
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val mp3Bitrate: String,
    val ytFormatSelector: String
) {
    LOW(
        label = "Veri Tasarrufu (128k)",
        shortLabel = "128k",
        subtitle = "En az internet (~%50 daha küçük boyut)",
        mp3Bitrate = "128K",
        ytFormatSelector = "ba[abr<=96]/ba[abr<=128]/ba/b"
    ),
    MEDIUM(
        label = "Dengeli (192k)",
        shortLabel = "192k",
        subtitle = "Kalite ve veri kullanımı dengeli",
        mp3Bitrate = "192K",
        ytFormatSelector = "ba[abr<=160]/ba/b"
    ),
    HIGH(
        label = "Yüksek Kalite (320k)",
        shortLabel = "320k",
        subtitle = "En yüksek ses kalitesi",
        mp3Bitrate = "320K",
        ytFormatSelector = "ba/b"
    )
}

enum class DownloadFormat(val label: String, val ext: String) {
    MP3("MP3 (Evrensel)", "mp3"),
    M4A("M4A (Hızlı / Az Pil)", "m4a")
}

enum class EightDSpeed(val label: String, val angularSpeedRadPerSec: Double) {
    SLOW("Yavaş", 0.55),
    NORMAL("Normal", 0.90),
    FAST("Hızlı", 1.45)
}

enum class ReverbStyle(val label: String, val roomSize: Float, val damping: Float) {
    ROOM("Oda", 0.52f, 0.55f),
    HALL("Konser Salonu", 0.78f, 0.35f),
    CATHEDRAL("Katedral", 0.90f, 0.22f),
    PLATE("Stüdyo", 0.65f, 0.45f)
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class SongSort(val label: String) {
    RECENTLY_ADDED("Son Eklenen"),
    TITLE("Şarkı Adı"),
    ARTIST("Sanatçı"),
    ALBUM("Albüm"),
    MOST_PLAYED("En Çok Çalınan"),
    DURATION("Süre");

    fun sort(songs: List<Song>): List<Song> = when (this) {
        RECENTLY_ADDED -> songs.sortedByDescending { it.addedAt }
        TITLE -> songs.sortedBy { it.title.lowercase(Locale.getDefault()) }
        ARTIST -> songs.sortedBy { it.artist.lowercase(Locale.getDefault()) }
        ALBUM -> songs.sortedBy { it.album.lowercase(Locale.getDefault()) }
        MOST_PLAYED -> songs.sortedByDescending { it.playCount }
        DURATION -> songs.sortedByDescending { it.durationMs }
    }
}

data class EQPreset(
    val name: String,
    val gains: List<Float>
) {
    companion object {
        val frequencies = floatArrayOf(32f, 64f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val bandLabels = listOf("32", "64", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

        val all = listOf(
            EQPreset("Düz", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
            EQPreset("Bas Güçlendirme", listOf(7f, 6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f)),
            EQPreset("Süper Bas", listOf(10f, 9f, 7f, 4f, 1f, -1f, -1f, 0f, 0f, 0f)),
            EQPreset("Tiz Güçlendirme", listOf(0f, 0f, 0f, 0f, 0f, 1f, 3f, 5f, 6f, 7f)),
            EQPreset("Vokal", listOf(-2f, -2f, -1f, 1f, 4f, 5f, 4f, 2f, 0f, -1f)),
            EQPreset("Pop", listOf(-1f, 1f, 3f, 4f, 3f, 0f, -1f, -1f, 1f, 2f)),
            EQPreset("Rock", listOf(5f, 4f, 2f, -1f, -2f, -1f, 2f, 4f, 5f, 5f)),
            EQPreset("Hip-Hop", listOf(6f, 5f, 2f, 3f, -1f, -1f, 1f, 0f, 2f, 3f)),
            EQPreset("Elektronik", listOf(5f, 4f, 1f, 0f, -2f, 2f, 1f, 2f, 5f, 6f)),
            EQPreset("Akustik", listOf(4f, 4f, 3f, 1f, 2f, 2f, 3f, 3f, 3f, 2f)),
            EQPreset("Klasik", listOf(4f, 3f, 3f, 2f, -1f, -1f, 0f, 2f, 3f, 4f)),
            EQPreset("Caz", listOf(3f, 2f, 1f, 2f, -2f, -2f, 0f, 1f, 3f, 4f)),
            EQPreset("Gece Modu", listOf(-3f, -2f, -1f, 0f, 1f, 1f, 0f, -2f, -4f, -6f)),
            EQPreset("Kulaklık", listOf(3f, 2f, 0f, -1f, 0f, 1f, 2f, 3f, 2f, 1f))
        )
    }
}

data class Song(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val filePath: String? = null,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 0,
    val lastPlayed: Long? = null,
    val isFavorite: Boolean = false,
    val artworkUri: String? = null,
    val source: SongSource = SongSource.LOCAL,
    val youtubeId: String? = null,
    val folderName: String = "Müzikler",
    val fileSize: Long = 0L
) {
    val fileExtension: String
        get() {
            val path = filePath ?: uriString
            val ext = path.substringAfterLast('.', "")
            return if (ext.length in 2..5) ext.uppercase(Locale.US) else "AUDIO"
        }

    val actualFile: File?
        get() = filePath?.let { File(it) }?.takeIf { it.exists() }
}

data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val songIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class AlbumGroup(
    val name: String,
    val artist: String,
    val songs: List<Song>
) {
    val id: String get() = "$name|$artist"
    val artworkUri: String? get() = songs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
}

data class ArtistGroup(
    val name: String,
    val songs: List<Song>
) {
    val albumCount: Int get() = songs.map { it.album }.toSet().size
    val artworkUri: String? get() = songs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
}

data class FolderGroup(
    val name: String,
    val songs: List<Song>
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsData(
    val synced: List<LyricLine> = emptyList(),
    val plain: String? = null,
    val instrumental: Boolean = false
) {
    val isEmpty: Boolean get() = synced.isEmpty() && plain.isNullOrBlank() && !instrumental
}

object Formatters {
    fun time(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun longDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        return if (h > 0L) "$h sa $m dk" else "$m dk"
    }

    fun bytes(size: Long): String {
        if (size <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            size >= gb -> String.format(Locale.getDefault(), "%.2f GB", size / gb)
            size >= mb -> String.format(Locale.getDefault(), "%.1f MB", size / mb)
            size >= kb -> String.format(Locale.getDefault(), "%.0f KB", size / kb)
            else -> "$size B"
        }
    }
}
