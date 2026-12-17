package com.enes.vica.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

private data class LrclibDto(
    @SerializedName("trackName") val trackName: String? = null,
    @SerializedName("artistName") val artistName: String? = null,
    @SerializedName("duration") val duration: Double? = null,
    @SerializedName("instrumental") val instrumental: Boolean? = null,
    @SerializedName("plainLyrics") val plainLyrics: String? = null,
    @SerializedName("syncedLyrics") val syncedLyrics: String? = null
)

object LyricsService {
    private val gson = Gson()
    private lateinit var lyricsDir: File

    fun init(context: Context) {
        lyricsDir = File(context.filesDir, "lyrics").apply { mkdirs() }
    }

    private fun cacheFile(songId: String): File = File(lyricsDir, "$songId.json")

    fun cached(song: Song): LyricsData? {
        val file = cacheFile(song.id)
        if (!file.exists()) return null
        return runCatching { gson.fromJson(file.readText(), LyricsData::class.java) }.getOrNull()
    }

    fun store(lyrics: LyricsData, song: Song) {
        runCatching { cacheFile(song.id).writeText(gson.toJson(lyrics)) }
    }

    fun saveCustom(rawText: String, song: Song): LyricsData? {
        val trimmed = rawText.trim()
        val file = cacheFile(song.id)
        if (trimmed.isEmpty()) {
            file.delete()
            return null
        }
        val synced = parseLrc(trimmed)
        val data = LyricsData(synced = synced, plain = if (synced.isEmpty()) trimmed else null, instrumental = false)
        store(data, song)
        return data
    }

    fun editableText(lyrics: LyricsData?): String {
        if (lyrics == null) return ""
        if (lyrics.synced.isNotEmpty()) {
            return lyrics.synced.joinToString("\n") { line ->
                val totalSec = line.timeMs / 1000.0
                val min = (totalSec / 60).toInt()
                val sec = totalSec % 60.0
                String.format(Locale.US, "[%02d:%05.2f] %s", min, sec, line.text)
            }
        }
        return lyrics.plain.orEmpty()
    }

    fun clearCache() { lyricsDir.listFiles()?.forEach { it.delete() } }
    fun cacheSizeBytes(): Long = lyricsDir.listFiles()?.sumOf { it.length() } ?: 0L

    suspend fun fetch(song: Song, forceRefresh: Boolean = false): LyricsData? = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cached(song)?.let { return@withContext it }
        }
        val artist = if (song.artist == "Bilinmeyen Sanatçı" || song.artist == "YouTube") "" else song.artist
        val title = LibraryStore.cleanYouTubeTitle(song.title)
        val durSec = (song.durationMs / 1000L).toInt()

        if (artist.isNotBlank()) {
            val urlStr = buildString {
                append("https://lrclib.net/api/get?")
                append("artist_name=").append(enc(artist))
                append("&track_name=").append(enc(title))
                if (durSec > 0) append("&duration=").append(durSec)
            }
            val body = httpGet(urlStr)
            if (body != null) {
                val dto = runCatching { gson.fromJson(body, LrclibDto::class.java) }.getOrNull()
                val lyrics = dto?.let(::convert)
                if (lyrics != null) {
                    store(lyrics, song)
                    return@withContext lyrics
                }
            }
        }

        val q = "$artist $title".trim()
        if (q.isNotBlank()) {
            val body = httpGet("https://lrclib.net/api/search?q=${enc(q)}")
            if (body != null) {
                val list = runCatching {
                    gson.fromJson(body, Array<LrclibDto>::class.java)?.toList()
                }.getOrNull().orEmpty()
                val sorted = list.sortedWith(
                    compareBy<LrclibDto> { if (it.syncedLyrics.isNullOrBlank()) 1 else 0 }
                        .thenBy { abs((it.duration ?: 0.0) - durSec) }
                )
                for (item in sorted) {
                    val lyrics = convert(item)
                    if (lyrics != null) {
                        store(lyrics, song)
                        return@withContext lyrics
                    }
                }
            }
        }
        null
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun httpGet(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "VICA/1.0 (Android Music Player)")
        }
        try {
            if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun convert(dto: LrclibDto): LyricsData? {
        val synced = parseLrc(dto.syncedLyrics.orEmpty())
        val data = LyricsData(synced = synced, plain = dto.plainLyrics, instrumental = dto.instrumental == true)
        return if (data.isEmpty) null else data
    }

    fun parseLrc(text: String): List<LyricLine> {
        val regex = Regex("""\[(\d+):(\d+(?:\.\d+)?)]""")
        val lines = mutableListOf<LyricLine>()
        for (raw in text.lines()) {
            val matches = regex.findAll(raw).toList()
            if (matches.isEmpty()) continue
            val content = raw.substring(matches.last().range.last + 1).trim()
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toDoubleOrNull() ?: 0.0
                lines.add(LyricLine(timeMs = (min * 60_000L) + (sec * 1000.0).toLong(), text = content))
            }
        }
        return lines.sortedBy { it.timeMs }
    }
}
