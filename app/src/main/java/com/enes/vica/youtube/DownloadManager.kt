package com.enes.vica.youtube

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.AudioDownloadQuality
import com.enes.vica.data.DownloadFormat
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.SongSource
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class DownloadStatus {
    WAITING,
    FETCHING,
    DOWNLOADING,
    CONVERTING,
    FINISHED,
    FAILED;

    val isActive: Boolean
        get() = this == WAITING || this == FETCHING || this == DOWNLOADING || this == CONVERTING
}

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val videoId: String? = null,
    val sourceUrl: String,
    val title: String,
    val artist: String = "",
    val progress: Float = 0f,
    val status: DownloadStatus = DownloadStatus.WAITING,
    val statusDetail: String = "Bekliyor",
    val songId: String? = null,
    val formatLabel: String = "MP3"
) {
    val thumbnailUrl: String?
        get() = videoId?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" }
}

object DownloadManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val jobs = ConcurrentHashMap<String, Job>()

    private lateinit var appContext: Context
    @Volatile private var ytDlReady = false

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private val _isUpdatingEngine = MutableStateFlow(false)
    val isUpdatingEngine: StateFlow<Boolean> = _isUpdatingEngine.asStateFlow()

    val activeCount: Int get() = _items.value.count { it.status.isActive }

    fun init(context: Context) {
        appContext = context.applicationContext
        // Lazy warm-up on background thread so startup is instant
        scope.launch { ensureYtDlInitialized() }
    }

    private suspend fun ensureYtDlInitialized() {
        if (ytDlReady) return
        initMutex.withLock {
            if (ytDlReady) return
            YoutubeDL.getInstance().init(appContext)
            FFmpeg.getInstance().init(appContext)
            ytDlReady = true
        }
    }

    fun updateYtDlpEngine() {
        if (_isUpdatingEngine.value) return
        _isUpdatingEngine.value = true
        LibraryStore.showToast("yt-dlp güncelleniyor…")
        scope.launch {
            try {
                ensureYtDlInitialized()
                val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.NIGHTLY)
                val msg = when (status) {
                    YoutubeDL.UpdateStatus.DONE -> "yt-dlp en son sürüme güncellendi!"
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp zaten en güncel sürümde"
                    else -> "Güncelleme tamamlandı"
                }
                LibraryStore.showToast(msg)
            } catch (e: Exception) {
                LibraryStore.showToast("Güncelleme hatası: ${e.message ?: "İnternet bağlantını kontrol et"}")
            } finally {
                _isUpdatingEngine.value = false
            }
        }
    }

    fun isOnWiFi(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun isDownloadingVideo(videoId: String): Boolean =
        _items.value.any { it.videoId == videoId && it.status.isActive }

    fun itemForVideo(videoId: String): DownloadItem? =
        _items.value.firstOrNull { it.videoId == videoId }

    fun enqueueFromText(rawText: String): Int {
        val (videoIds, directUrls) = extractBatchInputs(rawText)
        val total = videoIds.size + directUrls.size
        var count = 0
        for (vid in videoIds) {
            if (!isDownloadingVideo(vid)) {
                downloadYouTube(vid, pageTitle = null, silentToast = total > 1)
                count++
            }
        }
        for (url in directUrls) {
            downloadDirectAudio(url, silentToast = total > 1)
            count++
        }
        if (count > 1) LibraryStore.showToast("$count indirme sıraya alındı")
        return count
    }

    fun downloadYouTube(videoId: String, pageTitle: String?, silentToast: Boolean = false) {
        if (AppPrefs.wifiOnlyDownloads.value && !isOnWiFi()) {
            LibraryStore.showToast("Sadece Wi-Fi ayarı açık (mobil veri engellendi)")
            return
        }
        if (isDownloadingVideo(videoId)) {
            if (!silentToast) LibraryStore.showToast("Bu şarkı zaten indiriliyor")
            return
        }

        val format = AppPrefs.downloadFormat.value
        val quality = AppPrefs.downloadQuality.value
        val url = "https://www.youtube.com/watch?v=$videoId"
        val item = DownloadItem(
            videoId = videoId,
            sourceUrl = url,
            title = pageTitle?.takeIf { it.isNotBlank() } ?: "YouTube videosu",
            status = DownloadStatus.WAITING,
            statusDetail = "Hazırlanıyor…",
            formatLabel = "${format.ext.uppercase(Locale.US)} ${quality.shortLabel}"
        )

        _items.value = listOf(item) + _items.value.filterNot { it.videoId == videoId && !it.status.isActive }
        if (!silentToast) LibraryStore.showToast("İndirme başladı (${item.formatLabel})")

        val job = scope.launch {
            runYouTubeDownload(item.id, videoId, url, pageTitle, format, quality)
        }
        jobs[item.id] = job
    }

    fun downloadDirectAudio(url: String, silentToast: Boolean = false) {
        if (AppPrefs.wifiOnlyDownloads.value && !isOnWiFi()) {
            LibraryStore.showToast("Sadece Wi-Fi ayarı açık (mobil veri engellendi)")
            return
        }
        val cleanName = UriUtil.guessNameFromUrl(url)
        val ext = url.substringBefore('?').substringAfterLast('.', "mp3").uppercase(Locale.US)
        val item = DownloadItem(
            sourceUrl = url,
            title = cleanName,
            status = DownloadStatus.DOWNLOADING,
            statusDetail = "İndiriliyor…",
            formatLabel = ext
        )
        _items.value = listOf(item) + _items.value
        if (!silentToast) LibraryStore.showToast("Ses dosyası indiriliyor")

        val job = scope.launch { runDirectDownload(item.id, url, cleanName) }
        jobs[item.id] = job
    }

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
        updateItem(id) { it.copy(status = DownloadStatus.FAILED, statusDetail = "İptal edildi") }
    }

    fun retry(item: DownloadItem) {
        if (item.videoId != null) {
            downloadYouTube(item.videoId, item.title)
        } else {
            remove(item.id)
            downloadDirectAudio(item.sourceUrl)
        }
    }

    fun remove(id: String) {
        jobs.remove(id)?.cancel()
        runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
        _items.value = _items.value.filterNot { it.id == id }
    }

    fun clearFinished() {
        _items.value = _items.value.filter { it.status.isActive }
    }

    private fun updateItem(id: String, transform: (DownloadItem) -> DownloadItem) {
        _items.value = _items.value.map { if (it.id == id) transform(it) else it }
    }

    // MARK: - yt-dlp + FFmpeg Real MP3 / M4A Pipeline

    private suspend fun runYouTubeDownload(
        id: String,
        videoId: String,
        url: String,
        pageTitle: String?,
        format: DownloadFormat,
        quality: AudioDownloadQuality
    ) {
        val tempDir = File(appContext.cacheDir, "dl_$id").apply { mkdirs() }
        try {
            updateItem(id) { it.copy(status = DownloadStatus.FETCHING, statusDetail = "Motor hazırlanıyor…") }
            ensureYtDlInitialized()

            // Fetch clean title & artist from oEmbed (lightweight & fast)
            val oembed = fetchOEmbed(videoId)
            val rawTitle = oembed?.first ?: pageTitle ?: videoId
            var artist = (oembed?.second ?: "")
                .replace(" - Topic", "")
                .replace("VEVO", "")
                .trim()
            var title = LibraryStore.cleanYouTubeTitle(rawTitle)
            LibraryStore.splitArtistTitle(title)?.let { (a, t) ->
                artist = a
                title = t
            }
            if (artist.isBlank()) artist = "YouTube"
            updateItem(id) {
                it.copy(
                    title = title,
                    artist = artist,
                    status = DownloadStatus.DOWNLOADING,
                    statusDetail = "Ses indiriliyor…"
                )
            }

            val outTemplate = File(tempDir, "audio.%(ext)s").absolutePath
            val request = YoutubeDLRequest(url).apply {
                addOption("-f", quality.ytFormatSelector)
                addOption("-x")
                addOption("--audio-format", format.ext)
                addOption("--audio-quality", quality.mp3Bitrate)
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("--add-metadata")
                addOption("-o", outTemplate)
            }

            YoutubeDL.getInstance().execute(request, id) { progress, _, line ->
                val p = (progress / 100f).coerceIn(0f, 1f)
                val isConverting = line.contains("[ExtractAudio]", ignoreCase = true) ||
                    line.contains("ffmpeg", ignoreCase = true) ||
                    progress >= 99.5f
                updateItem(id) { cur ->
                    cur.copy(
                        progress = if (isConverting) 0.99f else maxOf(cur.progress, p),
                        status = if (isConverting) DownloadStatus.CONVERTING else DownloadStatus.DOWNLOADING,
                        statusDetail = if (isConverting) "${format.ext.uppercase(Locale.US)} dönüştürülüyor…"
                        else "İndiriliyor • %${progress.toInt().coerceIn(0, 100)}"
                    )
                }
            }

            val produced = tempDir.listFiles()
                ?.filter { it.isFile && it.length() > 1024 }
                ?.maxByOrNull { it.length() }
                ?: throw IllegalStateException("İndirilen ses dosyası bulunamadı")

            val finalExt = produced.extension.ifBlank { format.ext }.lowercase(Locale.US)
            val baseName = "$artist - $title"
            val destination = LibraryStore.uniqueFile(LibraryStore.getYoutubeDir(), baseName, finalExt)
            produced.copyTo(destination, overwrite = true)

            val artworkBytes = fetchThumbnail(videoId, quality == AudioDownloadQuality.LOW)
            val song = LibraryStore.addDownloadedFile(
                file = destination,
                source = SongSource.YOUTUBE,
                youtubeId = videoId,
                titleOverride = title,
                artistOverride = artist,
                artworkBytes = artworkBytes
            )

            AppPrefs.autoPlaylistId.value?.let { pid ->
                if (LibraryStore.playlistById(pid) != null) {
                    LibraryStore.addToPlaylist(listOf(song.id), pid, silent = true)
                }
            }

            updateItem(id) {
                it.copy(
                    status = DownloadStatus.FINISHED,
                    progress = 1f,
                    statusDetail = "Tamamlandı (${finalExt.uppercase(Locale.US)})",
                    songId = song.id
                )
            }
            LibraryStore.showToast("İndirildi: $title")
        } catch (ce: CancellationException) {
            updateItem(id) { it.copy(status = DownloadStatus.FAILED, statusDetail = "İptal edildi") }
        } catch (e: Exception) {
            val raw = e.message.orEmpty()
            val friendly = when {
                raw.contains("Sign in", ignoreCase = true) -> "YouTube doğrulama istedi — Ayarlar'dan yt-dlp güncelle"
                raw.contains("HTTP Error 403", ignoreCase = true) -> "Erişim engellendi (403) — Ayarlar'dan yt-dlp güncelle"
                raw.isBlank() -> "İndirme başarısız"
                else -> raw.lines().lastOrNull { it.isNotBlank() }?.take(120) ?: raw.take(120)
            }
            updateItem(id) { it.copy(status = DownloadStatus.FAILED, statusDetail = friendly) }
        } finally {
            tempDir.deleteRecursively()
            jobs.remove(id)
        }
    }

    // MARK: - Direct Audio URL Pipeline

    private suspend fun runDirectDownload(id: String, urlStr: String, cleanName: String) {
        val ext = urlStr.substringBefore('?').substringAfterLast('.', "mp3").lowercase(Locale.US)
        val tmp = File(appContext.cacheDir, "direct_$id.$ext")
        try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "VICA/1.0 (Android)")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Sunucu hatası (${conn.responseCode})")
                }
                val total = conn.contentLengthLong
                var downloaded = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                val pct = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                updateItem(id) {
                                    it.copy(progress = pct, statusDetail = "İndiriliyor • %${(pct * 100).toInt()}")
                                }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }

            val dest = LibraryStore.uniqueFile(LibraryStore.getMusicDir(), cleanName, ext)
            tmp.copyTo(dest, overwrite = true)
            val song = LibraryStore.addDownloadedFile(dest, source = SongSource.DIRECT_URL)
            AppPrefs.autoPlaylistId.value?.let { pid ->
                if (LibraryStore.playlistById(pid) != null) {
                    LibraryStore.addToPlaylist(listOf(song.id), pid, silent = true)
                }
            }
            updateItem(id) {
                it.copy(
                    title = song.title,
                    artist = song.artist,
                    progress = 1f,
                    status = DownloadStatus.FINISHED,
                    statusDetail = "Tamamlandı",
                    songId = song.id
                )
            }
            LibraryStore.showToast("İndirildi: ${song.title}")
        } catch (ce: CancellationException) {
            updateItem(id) { it.copy(status = DownloadStatus.FAILED, statusDetail = "İptal edildi") }
        } catch (e: Exception) {
            updateItem(id) { it.copy(status = DownloadStatus.FAILED, statusDetail = e.message ?: "İndirilemedi") }
        } finally {
            tmp.delete()
            jobs.remove(id)
        }
    }

    private suspend fun fetchOEmbed(videoId: String): Pair<String?, String?>? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=$videoId")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            try {
                if (conn.responseCode != 200) return@runCatching null
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                val map = com.google.gson.Gson().fromJson(json, Map::class.java)
                val title = map["title"] as? String
                val author = map["author_name"] as? String
                title to author
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private suspend fun fetchThumbnail(videoId: String, lowData: Boolean): ByteArray? = withContext(Dispatchers.IO) {
        val candidates = if (lowData) listOf("hqdefault", "mqdefault") else listOf("sddefault", "hqdefault")
        for (name in candidates) {
            val bytes = runCatching {
                val conn = (URL("https://i.ytimg.com/vi/$videoId/$name.jpg").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                try {
                    if (conn.responseCode != 200) return@runCatching null
                    val raw = conn.inputStream.readBytes()
                    val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@runCatching null
                    if (bmp.width <= 130) { bmp.recycle(); return@runCatching null }
                    val contentH = minOf(bmp.height, (bmp.width * 9) / 16)
                    val side = minOf(contentH, bmp.width)
                    val x = (bmp.width - side) / 2
                    val y = (bmp.height - side) / 2
                    val cropped = Bitmap.createBitmap(bmp, x.coerceAtLeast(0), y.coerceAtLeast(0), side, side)
                    val baos = ByteArrayOutputStream()
                    cropped.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                    if (cropped !== bmp) cropped.recycle()
                    bmp.recycle()
                    baos.toByteArray()
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (bytes != null) return@withContext bytes
        }
        null
    }

    // MARK: - URL Parsing Helpers

    private val videoIdPattern = Regex(
        """(?:https?://)?(?:(?:www|m|music)\.)?(?:youtube\.com/(?:watch\?[^\s]*v=|shorts/|live/|embed/)|youtu\.be/)([A-Za-z0-9_-]{11})""",
        RegexOption.IGNORE_CASE
    )
    private val pureIdPattern = Regex("""^[A-Za-z0-9_-]{11}$""")
    private val directAudioExts = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")

    fun extractVideoId(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (pureIdPattern.matches(trimmed)) return trimmed
        return videoIdPattern.find(trimmed)?.groupValues?.getOrNull(1)
    }

    fun extractDirectAudioUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return null
        val path = trimmed.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "").lowercase(Locale.US)
        return if (directAudioExts.contains(ext)) trimmed else null
    }

    fun extractBatchInputs(rawText: String): Pair<List<String>, List<String>> {
        val ids = linkedSetOf<String>()
        val urls = linkedSetOf<String>()
        rawText.split(Regex("""\s+""")).forEach { token ->
            val t = token.trim()
            if (t.isEmpty()) return@forEach
            val vid = extractVideoId(t)
            if (vid != null) {
                ids.add(vid)
            } else {
                extractDirectAudioUrl(t)?.let { urls.add(it) }
            }
        }
        return ids.toList() to urls.toList()
    }
}

private object UriUtil {
    fun guessNameFromUrl(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val last = clean.substringAfterLast('/', "Ses Dosyası")
        val noExt = last.substringBeforeLast('.')
        return runCatching { java.net.URLDecoder.decode(noExt, "UTF-8") }.getOrDefault(noExt).ifBlank { "Ses Dosyası" }
    }
}
