package com.enes.vica.audio

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.EQPreset
import com.enes.vica.data.EightDSpeed
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.RepeatMode
import com.enes.vica.data.ReverbStyle
import com.enes.vica.data.Song
import com.google.common.util.concurrent.ListenableFuture
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.pow

private data class SavedPlaybackState(
    val queueIds: List<String>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean
)

object AudioController {
    val audioProcessor = VicaAudioProcessor()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val gson = Gson()

    private lateinit var appContext: Context
    private lateinit var stateFile: File
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sleepJob: Job? = null
    private var pendingRestore = true

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    // Sound effects state
    private val _eqEnabled = MutableStateFlow(false)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqGains = MutableStateFlow(List(10) { 0f })
    val eqGains: StateFlow<List<Float>> = _eqGains.asStateFlow()

    private val _eqPreset = MutableStateFlow("Düz")
    val eqPreset: StateFlow<String> = _eqPreset.asStateFlow()

    private val _preampGain = MutableStateFlow(0f)
    val preampGain: StateFlow<Float> = _preampGain.asStateFlow()

    private val _eightDEnabled = MutableStateFlow(false)
    val eightDEnabled: StateFlow<Boolean> = _eightDEnabled.asStateFlow()

    private val _eightDSpeed = MutableStateFlow(EightDSpeed.NORMAL)
    val eightDSpeed: StateFlow<EightDSpeed> = _eightDSpeed.asStateFlow()

    private val _reverbEnabled = MutableStateFlow(false)
    val reverbEnabled: StateFlow<Boolean> = _reverbEnabled.asStateFlow()

    private val _reverbWetDry = MutableStateFlow(28f)
    val reverbWetDry: StateFlow<Float> = _reverbWetDry.asStateFlow()

    private val _reverbStyle = MutableStateFlow(ReverbStyle.HALL)
    val reverbStyle: StateFlow<ReverbStyle> = _reverbStyle.asStateFlow()

    private val _rate = MutableStateFlow(1.0f)
    val rate: StateFlow<Float> = _rate.asStateFlow()

    private val _pitchSemitones = MutableStateFlow(0f) // -6..+6 semitones
    val pitchSemitones: StateFlow<Float> = _pitchSemitones.asStateFlow()

    private val _stereoBalance = MutableStateFlow(0f)
    val stereoBalance: StateFlow<Float> = _stereoBalance.asStateFlow()

    // A-B Loop
    private val _loopA = MutableStateFlow<Long?>(null)
    val loopA: StateFlow<Long?> = _loopA.asStateFlow()

    private val _loopB = MutableStateFlow<Long?>(null)
    val loopB: StateFlow<Long?> = _loopB.asStateFlow()

    // Sleep timer
    private val _sleepEndMs = MutableStateFlow<Long?>(null)
    val sleepEndMs: StateFlow<Long?> = _sleepEndMs.asStateFlow()

    private val _sleepAtEndOfTrack = MutableStateFlow(false)
    val sleepAtEndOfTrack: StateFlow<Boolean> = _sleepAtEndOfTrack.asStateFlow()

    // Output route
    private val _outputRouteName = MutableStateFlow("Telefon Hoparlörü")
    val outputRouteName: StateFlow<String> = _outputRouteName.asStateFlow()

    private val _isHeadphonesConnected = MutableStateFlow(false)
    val isHeadphonesConnected: StateFlow<Boolean> = _isHeadphonesConnected.asStateFlow()

    private var originalQueue: List<Song> = emptyList()

    fun hasActiveEffects(): Boolean {
        return _eightDEnabled.value || _reverbEnabled.value ||
            abs(_rate.value - 1f) > 0.01f || abs(_pitchSemitones.value) > 0.05f ||
            abs(_stereoBalance.value) > 0.01f || _loopA.value != null
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        stateFile = File(appContext.filesDir, "playback_state.json")
        loadSavedEffectPrefs()
        setupAudioDeviceMonitor()
        connectService()
    }

    private fun loadSavedEffectPrefs() {
        val p = AppPrefs.raw()
        _eqEnabled.value = p.getBoolean("eqEnabled", false)
        _eqPreset.value = p.getString("eqPreset", "Düz") ?: "Düz"
        _preampGain.value = p.getFloat("preampGain", 0f)
        val savedGains = p.getString("eqGains", null)?.split(",")?.mapNotNull { it.toFloatOrNull() }
        _eqGains.value = if (savedGains != null && savedGains.size == 10) savedGains else List(10) { 0f }

        _eightDEnabled.value = p.getBoolean("eightDEnabled", false)
        _eightDSpeed.value = runCatching {
            EightDSpeed.valueOf(p.getString("eightDSpeed", EightDSpeed.NORMAL.name)!!)
        }.getOrDefault(EightDSpeed.NORMAL)

        _reverbEnabled.value = p.getBoolean("reverbEnabled", false)
        _reverbWetDry.value = p.getFloat("reverbWetDry", 28f)
        _reverbStyle.value = runCatching {
            ReverbStyle.valueOf(p.getString("reverbStyle", ReverbStyle.HALL.name)!!)
        }.getOrDefault(ReverbStyle.HALL)

        _stereoBalance.value = p.getFloat("stereoBalance", 0f)
        _repeatMode.value = runCatching {
            RepeatMode.valueOf(p.getString("repeatMode", RepeatMode.OFF.name)!!)
        }.getOrDefault(RepeatMode.OFF)

        syncProcessor()
    }

    private fun syncProcessor() {
        audioProcessor.eqEnabled = _eqEnabled.value
        audioProcessor.preampGainDb = _preampGain.value
        audioProcessor.setEqGains(_eqGains.value)
        audioProcessor.eightDEnabled = _eightDEnabled.value
        audioProcessor.eightDSpeed = _eightDSpeed.value
        audioProcessor.reverbEnabled = _reverbEnabled.value
        audioProcessor.reverbWetDry = _reverbWetDry.value
        audioProcessor.reverbStyle = _reverbStyle.value
        audioProcessor.stereoBalance = _stereoBalance.value
    }

    private fun setupAudioDeviceMonitor() {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun refresh() {
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val bt = outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            val wired = outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE
            }
            when {
                bt != null -> {
                    _outputRouteName.value = bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Kulaklık"
                    _isHeadphonesConnected.value = true
                }
                wired != null -> {
                    _outputRouteName.value = "Kablolu Kulaklık"
                    _isHeadphonesConnected.value = true
                }
                else -> {
                    _outputRouteName.value = "Telefon Hoparlörü"
                    _isHeadphonesConnected.value = false
                }
            }
        }
        refresh()
        am.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
        }, null)
    }

    private fun connectService() {
        val token = SessionToken(appContext, ComponentName(appContext, VicaPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                applyRepeatToPlayer()
                applySpeedPitchToPlayer()
                ctrl.addListener(playerListener)
                if (pendingRestore && ctrl.mediaItemCount == 0) {
                    pendingRestore = false
                    restorePlaybackState()
                }
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            _isPlaying.value = playing
            if (playing) startProgressLoop() else stopProgressLoop()
            if (!playing) savePlaybackState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = controller ?: return
            val idx = ctrl.currentMediaItemIndex
            if (idx in _queue.value.indices) {
                if (_sleepAtEndOfTrack.value && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    _sleepAtEndOfTrack.value = false
                    ctrl.pause()
                    LibraryStore.showToast("Şarkı bitti, uyku zamanlayıcısı durdurdu")
                }
                _currentIndex.value = idx
                val song = _queue.value[idx]
                _currentSong.value = song
                _durationMs.value = ctrl.duration.takeIf { it > 0 } ?: song.durationMs
                _positionMs.value = ctrl.currentPosition.coerceAtLeast(0L)
                clearLoop()
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    LibraryStore.markPlayed(song.id)
                }
                savePlaybackState()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = controller ?: return
            if (playbackState == Player.STATE_READY) {
                val dur = ctrl.duration
                if (dur > 0) _durationMs.value = dur
            } else if (playbackState == Player.STATE_ENDED) {
                _isPlaying.value = false
                if (_sleepAtEndOfTrack.value) _sleepAtEndOfTrack.value = false
            }
        }
    }

    private fun startProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    _positionMs.value = pos
                    val dur = ctrl.duration
                    if (dur > 0) _durationMs.value = dur

                    val a = _loopA.value
                    val b = _loopB.value
                    if (a != null && b != null && b > a + 500L && pos >= b) {
                        ctrl.seekTo(a)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun Song.toMediaItem(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply { artworkUri?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(meta)
            .build()
    }

    // MARK: - Playback Controls

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        val ctrl = controller ?: run {
            connectService()
            return
        }
        val safeIdx = startIndex.coerceIn(0, songs.lastIndex)
        originalQueue = songs
        val targetQueue: List<Song>
        val targetIndex: Int
        if (_shuffleEnabled.value) {
            val first = songs[safeIdx]
            val rest = songs.toMutableList().apply { removeAt(safeIdx) }.shuffled()
            targetQueue = listOf(first) + rest
            targetIndex = 0
        } else {
            targetQueue = songs
            targetIndex = safeIdx
        }

        _queue.value = targetQueue
        _currentIndex.value = targetIndex
        val firstSong = targetQueue[targetIndex]
        _currentSong.value = firstSong
        _durationMs.value = firstSong.durationMs
        _positionMs.value = 0L
        clearLoop()

        ctrl.volume = 1f
        ctrl.setMediaItems(targetQueue.map { it.toMediaItem() }, targetIndex, 0L)
        ctrl.prepare()
        ctrl.play()
        LibraryStore.markPlayed(firstSong.id)
        savePlaybackState()
    }

    fun playSong(song: Song, inList: List<Song>) {
        val idx = inList.indexOfFirst { it.id == song.id }.takeIf { it >= 0 } ?: 0
        playSongs(if (inList.isEmpty()) listOf(song) else inList, idx)
    }

    fun shufflePlay(songs: List<Song>) {
        if (songs.isEmpty()) return
        _shuffleEnabled.value = true
        playSongs(songs, songs.indices.random())
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            ctrl.volume = 1f
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0L)
            }
            ctrl.play()
        }
    }

    fun pause() { controller?.pause() }

    fun next() {
        val ctrl = controller ?: return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
            ctrl.play()
        } else if (_queue.value.isNotEmpty() && _repeatMode.value != RepeatMode.OFF) {
            ctrl.seekTo(0, 0L)
            ctrl.play()
        }
    }

    fun previous() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 3000L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
            ctrl.play()
        } else {
            ctrl.seekTo(0L)
        }
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceIn(0L, _durationMs.value.coerceAtLeast(1L))
        _positionMs.value = clamped
        controller?.seekTo(clamped)
    }

    fun toggleShuffle() {
        val cur = _currentSong.value
        _shuffleEnabled.value = !_shuffleEnabled.value
        val ctrl = controller ?: return
        if (cur == null || _queue.value.size <= 1) return

        val pos = ctrl.currentPosition
        val wasPlaying = ctrl.isPlaying
        val newQueue: List<Song>
        val newIdx: Int
        if (_shuffleEnabled.value) {
            val rest = _queue.value.filterNot { it.id == cur.id }.shuffled()
            newQueue = listOf(cur) + rest
            newIdx = 0
        } else {
            val base = if (originalQueue.isNotEmpty()) originalQueue else _queue.value
            newQueue = base
            newIdx = base.indexOfFirst { it.id == cur.id }.coerceAtLeast(0)
        }
        _queue.value = newQueue
        _currentIndex.value = newIdx
        ctrl.setMediaItems(newQueue.map { it.toMediaItem() }, newIdx, pos)
        ctrl.prepare()
        if (wasPlaying) ctrl.play()
        savePlaybackState()
    }

    fun cycleRepeat() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        AppPrefs.raw().edit().putString("repeatMode", _repeatMode.value.name).apply()
        applyRepeatToPlayer()
    }

    private fun applyRepeatToPlayer() {
        controller?.repeatMode = when (_repeatMode.value) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    // MARK: - Queue Manipulation

    fun playNext(song: Song) {
        val ctrl = controller ?: return
        if (_currentSong.value == null) {
            playSongs(listOf(song))
            return
        }
        val insertAt = (_currentIndex.value + 1).coerceAtMost(_queue.value.size)
        val updated = _queue.value.toMutableList().apply { add(insertAt, song) }
        _queue.value = updated
        ctrl.addMediaItem(insertAt, song.toMediaItem())
        LibraryStore.showToast("Sıradaki olarak eklendi")
    }

    fun addToQueue(songs: List<Song>) {
        if (songs.isEmpty()) return
        val ctrl = controller ?: return
        if (_currentSong.value == null) {
            playSongs(songs)
            return
        }
        _queue.value = _queue.value + songs
        ctrl.addMediaItems(songs.map { it.toMediaItem() })
        LibraryStore.showToast(if (songs.size == 1) "Sıraya eklendi" else "${songs.size} şarkı sıraya eklendi")
    }

    fun jumpToQueueIndex(index: Int) {
        val ctrl = controller ?: return
        if (index in _queue.value.indices) {
            ctrl.seekTo(index, 0L)
            ctrl.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val ctrl = controller ?: return
        if (index in _queue.value.indices && index != _currentIndex.value) {
            val updated = _queue.value.toMutableList().apply { removeAt(index) }
            _queue.value = updated
            ctrl.removeMediaItem(index)
            if (index < _currentIndex.value) _currentIndex.value -= 1
        }
    }

    fun clearUpNext() {
        val ctrl = controller ?: return
        val curIdx = _currentIndex.value
        if (curIdx + 1 < _queue.value.size) {
            _queue.value = _queue.value.take(curIdx + 1)
            ctrl.removeMediaItems(curIdx + 1, ctrl.mediaItemCount)
        }
    }

    fun songUpdated(updated: Song) {
        if (_currentSong.value?.id == updated.id) _currentSong.value = updated
        _queue.value = _queue.value.map { if (it.id == updated.id) updated else it }
    }

    // MARK: - Live Audio Effects (Zero slider lag!)

    fun setEqEnabled(enabled: Boolean) {
        _eqEnabled.value = enabled
        audioProcessor.eqEnabled = enabled
        AppPrefs.raw().edit().putBoolean("eqEnabled", enabled).apply()
    }

    fun setLivePreamp(db: Float) {
        audioProcessor.preampGainDb = db
    }

    fun commitPreamp(db: Float) {
        _preampGain.value = db
        audioProcessor.preampGainDb = db
        AppPrefs.raw().edit().putFloat("preampGain", db).apply()
    }

    fun setLiveEqBand(band: Int, db: Float) {
        audioProcessor.setEqBandGain(band, db)
    }

    fun commitEqBand(band: Int, db: Float) {
        val updated = _eqGains.value.toMutableList()
        if (band in 0..9) updated[band] = db
        _eqGains.value = updated
        _eqPreset.value = "Özel"
        audioProcessor.setEqBandGain(band, db)
        AppPrefs.raw().edit()
            .putString("eqGains", updated.joinToString(","))
            .putString("eqPreset", "Özel")
            .apply()
    }

    fun applyEqPreset(preset: EQPreset) {
        _eqPreset.value = preset.name
        _eqGains.value = preset.gains
        if (!_eqEnabled.value) _eqEnabled.value = true
        audioProcessor.eqEnabled = true
        audioProcessor.setEqGains(preset.gains)
        AppPrefs.raw().edit()
            .putBoolean("eqEnabled", true)
            .putString("eqPreset", preset.name)
            .putString("eqGains", preset.gains.joinToString(","))
            .apply()
    }

    fun setEightDEnabled(enabled: Boolean) {
        _eightDEnabled.value = enabled
        audioProcessor.eightDEnabled = enabled
        AppPrefs.raw().edit().putBoolean("eightDEnabled", enabled).apply()
    }

    fun setEightDSpeed(speed: EightDSpeed) {
        _eightDSpeed.value = speed
        audioProcessor.eightDSpeed = speed
        AppPrefs.raw().edit().putString("eightDSpeed", speed.name).apply()
    }

    fun setReverbEnabled(enabled: Boolean) {
        _reverbEnabled.value = enabled
        audioProcessor.reverbEnabled = enabled
        AppPrefs.raw().edit().putBoolean("reverbEnabled", enabled).apply()
    }

    fun setReverbStyle(style: ReverbStyle) {
        _reverbStyle.value = style
        audioProcessor.reverbStyle = style
        audioProcessor.markReverbDirty()
        AppPrefs.raw().edit().putString("reverbStyle", style.name).apply()
    }

    fun setLiveReverbWetDry(wet: Float) {
        audioProcessor.reverbWetDry = wet
    }

    fun commitReverbWetDry(wet: Float) {
        _reverbWetDry.value = wet
        audioProcessor.reverbWetDry = wet
        AppPrefs.raw().edit().putFloat("reverbWetDry", wet).apply()
    }

    fun setLiveRate(newRate: Float) {
        val pitchFactor = 2.0.pow(_pitchSemitones.value / 12.0).toFloat()
        controller?.playbackParameters = PlaybackParameters(newRate.coerceIn(0.5f, 2.0f), pitchFactor)
    }

    fun commitRate(newRate: Float) {
        _rate.value = newRate.coerceIn(0.5f, 2.0f)
        applySpeedPitchToPlayer()
    }

    fun setLivePitchSemitones(semitones: Float) {
        val pitchFactor = 2.0.pow(semitones / 12.0).toFloat().coerceIn(0.5f, 2.0f)
        controller?.playbackParameters = PlaybackParameters(_rate.value, pitchFactor)
    }

    fun commitPitchSemitones(semitones: Float) {
        _pitchSemitones.value = semitones.coerceIn(-6f, 6f)
        applySpeedPitchToPlayer()
    }

    private fun applySpeedPitchToPlayer() {
        val pitchFactor = 2.0.pow(_pitchSemitones.value / 12.0).toFloat().coerceIn(0.5f, 2.0f)
        controller?.playbackParameters = PlaybackParameters(_rate.value, pitchFactor)
    }

    fun setLiveStereoBalance(bal: Float) {
        audioProcessor.stereoBalance = bal
    }

    fun commitStereoBalance(bal: Float) {
        _stereoBalance.value = bal
        audioProcessor.stereoBalance = bal
        AppPrefs.raw().edit().putFloat("stereoBalance", bal).apply()
    }

    fun applySlowedReverb() {
        commitRate(0.85f)
        commitPitchSemitones(-1.5f)
        setReverbStyle(ReverbStyle.HALL)
        commitReverbWetDry(38f)
        setReverbEnabled(true)
        LibraryStore.showToast("Slowed + Reverb aktif")
    }

    fun applyNightcore() {
        commitRate(1.25f)
        commitPitchSemitones(3.0f)
        setReverbEnabled(false)
        LibraryStore.showToast("Nightcore aktif")
    }

    fun resetAllEffects() {
        commitRate(1.0f)
        commitPitchSemitones(0f)
        setEightDEnabled(false)
        setReverbEnabled(false)
        commitStereoBalance(0f)
        clearLoop()
        LibraryStore.showToast("Tüm ses efektleri sıfırlandı")
    }

    // MARK: - A-B Loop

    fun setLoopPointA() {
        val pos = controller?.currentPosition ?: _positionMs.value
        _loopA.value = pos
        if ((_loopB.value ?: Long.MAX_VALUE) <= pos) _loopB.value = null
        LibraryStore.showToast("A noktası: ${com.enes.vica.data.Formatters.time(pos)}")
    }

    fun setLoopPointB() {
        val pos = controller?.currentPosition ?: _positionMs.value
        val a = _loopA.value
        if (a != null && pos > a + 500L) {
            _loopB.value = pos
            LibraryStore.showToast("A-B tekrar aktif")
        } else {
            LibraryStore.showToast("B noktası A'dan sonra olmalı")
        }
    }

    fun clearLoop() {
        _loopA.value = null
        _loopB.value = null
    }

    // MARK: - Sleep Timer with Smooth Fade-Out

    fun setSleepTimer(minutes: Int) {
        cancelSleepTimer()
        _sleepAtEndOfTrack.value = false
        val totalMs = minutes * 60_000L
        _sleepEndMs.value = System.currentTimeMillis() + totalMs
        sleepJob = scope.launch {
            val fadeMs = if (AppPrefs.sleepFadeOut.value) minOf(15_000L, totalMs / 2) else 0L
            delay((totalMs - fadeMs).coerceAtLeast(0L))
            if (fadeMs > 0L) {
                val steps = 30
                val stepDelay = fadeMs / steps
                for (i in steps downTo 1) {
                    controller?.volume = i.toFloat() / steps.toFloat()
                    delay(stepDelay)
                }
            }
            controller?.pause()
            controller?.volume = 1f
            _sleepEndMs.value = null
        }
        LibraryStore.showToast("Uyku zamanlayıcısı: $minutes dk")
    }

    fun setSleepAtEndOfTrack() {
        cancelSleepTimer()
        _sleepAtEndOfTrack.value = true
        LibraryStore.showToast("Şarkı bitince duracak")
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _sleepEndMs.value = null
        _sleepAtEndOfTrack.value = false
        controller?.volume = 1f
    }

    // MARK: - State Persistence

    fun savePlaybackState() {
        val q = _queue.value
        if (q.isEmpty() || _currentSong.value == null) return
        val state = SavedPlaybackState(
            queueIds = q.map { it.id },
            currentIndex = _currentIndex.value,
            positionMs = controller?.currentPosition ?: _positionMs.value,
            shuffleEnabled = _shuffleEnabled.value
        )
        val json = gson.toJson(state)
        scope.launch(Dispatchers.IO) {
            runCatching { stateFile.writeText(json) }
        }
    }

    private fun restorePlaybackState() {
        if (!stateFile.exists()) return
        runCatching {
            val state = gson.fromJson(stateFile.readText(), SavedPlaybackState::class.java) ?: return
            val allMap = LibraryStore.songs.value.associateBy { it.id }
            val restored = state.queueIds.mapNotNull { allMap[it] }
            if (restored.isEmpty()) return
            val idx = state.currentIndex.coerceIn(0, restored.lastIndex)
            val song = restored[idx]
            originalQueue = restored
            _queue.value = restored
            _currentIndex.value = idx
            _shuffleEnabled.value = state.shuffleEnabled
            _currentSong.value = song
            _durationMs.value = song.durationMs
            _positionMs.value = state.positionMs.coerceIn(0L, song.durationMs.coerceAtLeast(1L))
            controller?.let { ctrl ->
                ctrl.setMediaItems(restored.map { it.toMediaItem() }, idx, _positionMs.value)
                ctrl.prepare()
            }
        }
    }
}
