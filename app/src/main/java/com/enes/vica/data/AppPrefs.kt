package com.enes.vica.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppPrefs {
    private lateinit var prefs: SharedPreferences

    private val _accentIndex = MutableStateFlow(0)
    val accentIndex: StateFlow<Int> = _accentIndex.asStateFlow()

    private val _appearance = MutableStateFlow(1) // 0=System, 1=Dark, 2=Light
    val appearance: StateFlow<Int> = _appearance.asStateFlow()

    private val _ytMusicDefault = MutableStateFlow(false)
    val ytMusicDefault: StateFlow<Boolean> = _ytMusicDefault.asStateFlow()

    private val _ytDataSaver = MutableStateFlow(true)
    val ytDataSaver: StateFlow<Boolean> = _ytDataSaver.asStateFlow()

    private val _downloadQuality = MutableStateFlow(AudioDownloadQuality.MEDIUM)
    val downloadQuality: StateFlow<AudioDownloadQuality> = _downloadQuality.asStateFlow()

    private val _downloadFormat = MutableStateFlow(DownloadFormat.MP3)
    val downloadFormat: StateFlow<DownloadFormat> = _downloadFormat.asStateFlow()

    private val _wifiOnlyDownloads = MutableStateFlow(false)
    val wifiOnlyDownloads: StateFlow<Boolean> = _wifiOnlyDownloads.asStateFlow()

    private val _autoDownloadFromBrowser = MutableStateFlow(false)
    val autoDownloadFromBrowser: StateFlow<Boolean> = _autoDownloadFromBrowser.asStateFlow()

    private val _autoPlaylistId = MutableStateFlow<String?>(null)
    val autoPlaylistId: StateFlow<String?> = _autoPlaylistId.asStateFlow()

    private val _pauseOnHeadphoneDisconnect = MutableStateFlow(true)
    val pauseOnHeadphoneDisconnect: StateFlow<Boolean> = _pauseOnHeadphoneDisconnect.asStateFlow()

    private val _sleepFadeOut = MutableStateFlow(true)
    val sleepFadeOut: StateFlow<Boolean> = _sleepFadeOut.asStateFlow()

    private val _songSort = MutableStateFlow(SongSort.RECENTLY_ADDED)
    val songSort: StateFlow<SongSort> = _songSort.asStateFlow()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("vica_prefs", Context.MODE_PRIVATE)
        _accentIndex.value = prefs.getInt("accentIndex", 0)
        _appearance.value = prefs.getInt("appearance", 1)
        _ytMusicDefault.value = prefs.getBoolean("ytMusicDefault", false)
        _ytDataSaver.value = prefs.getBoolean("ytDataSaver", true)
        _downloadQuality.value = runCatching {
            AudioDownloadQuality.valueOf(prefs.getString("downloadQuality", AudioDownloadQuality.MEDIUM.name)!!)
        }.getOrDefault(AudioDownloadQuality.MEDIUM)
        _downloadFormat.value = runCatching {
            DownloadFormat.valueOf(prefs.getString("downloadFormat", DownloadFormat.MP3.name)!!)
        }.getOrDefault(DownloadFormat.MP3)
        _wifiOnlyDownloads.value = prefs.getBoolean("wifiOnlyDownloads", false)
        _autoDownloadFromBrowser.value = prefs.getBoolean("autoDownloadFromBrowser", false)
        _autoPlaylistId.value = prefs.getString("autoPlaylistId", null)
        _pauseOnHeadphoneDisconnect.value = prefs.getBoolean("pauseOnHeadphoneDisconnect", true)
        _sleepFadeOut.value = prefs.getBoolean("sleepFadeOut", true)
        _songSort.value = runCatching {
            SongSort.valueOf(prefs.getString("songSort", SongSort.RECENTLY_ADDED.name)!!)
        }.getOrDefault(SongSort.RECENTLY_ADDED)
    }

    fun setAccentIndex(v: Int) { _accentIndex.value = v; prefs.edit().putInt("accentIndex", v).apply() }
    fun setAppearance(v: Int) { _appearance.value = v; prefs.edit().putInt("appearance", v).apply() }
    fun setYtMusicDefault(v: Boolean) { _ytMusicDefault.value = v; prefs.edit().putBoolean("ytMusicDefault", v).apply() }
    fun setYtDataSaver(v: Boolean) { _ytDataSaver.value = v; prefs.edit().putBoolean("ytDataSaver", v).apply() }
    fun setDownloadQuality(v: AudioDownloadQuality) { _downloadQuality.value = v; prefs.edit().putString("downloadQuality", v.name).apply() }
    fun setDownloadFormat(v: DownloadFormat) { _downloadFormat.value = v; prefs.edit().putString("downloadFormat", v.name).apply() }
    fun setWifiOnlyDownloads(v: Boolean) { _wifiOnlyDownloads.value = v; prefs.edit().putBoolean("wifiOnlyDownloads", v).apply() }
    fun setAutoDownloadFromBrowser(v: Boolean) { _autoDownloadFromBrowser.value = v; prefs.edit().putBoolean("autoDownloadFromBrowser", v).apply() }
    fun setAutoPlaylistId(v: String?) { _autoPlaylistId.value = v; prefs.edit().putString("autoPlaylistId", v).apply() }
    fun setPauseOnHeadphoneDisconnect(v: Boolean) { _pauseOnHeadphoneDisconnect.value = v; prefs.edit().putBoolean("pauseOnHeadphoneDisconnect", v).apply() }
    fun setSleepFadeOut(v: Boolean) { _sleepFadeOut.value = v; prefs.edit().putBoolean("sleepFadeOut", v).apply() }
    fun setSongSort(v: SongSort) { _songSort.value = v; prefs.edit().putString("songSort", v.name).apply() }
    fun raw(): SharedPreferences = prefs
}
