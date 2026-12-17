package com.enes.vica.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.enes.vica.audio.AudioController
import com.enes.vica.data.AppPrefs
import com.enes.vica.data.EQPreset
import com.enes.vica.data.EightDSpeed
import com.enes.vica.data.Formatters
import com.enes.vica.data.LibraryStore
import com.enes.vica.data.LyricsData
import com.enes.vica.data.LyricsService
import com.enes.vica.data.RepeatMode
import com.enes.vica.data.ReverbStyle
import com.enes.vica.data.Song
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@Composable
fun MiniPlayerBar(onOpenFullPlayer: () -> Unit) {
    val song by AudioController.currentSong.collectAsState()
    val isPlaying by AudioController.isPlaying.collectAsState()
    val pos by AudioController.positionMs.collectAsState()
    val dur by AudioController.durationMs.collectAsState()

    val current = song ?: return
    val progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenFullPlayer),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkBox(artworkUri = current.artworkUri, seed = current.title, size = 44.dp, cornerRadius = 8.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = current.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { AudioController.togglePlayPause() }) {
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Oynat/Duraklat")
                }
                IconButton(onClick = { AudioController.next() }) {
                    Icon(Icons.Default.SkipNext, "Sonraki")
                }
            }
        }
    }
}

@Composable
fun FullPlayerScreen(onDismiss: () -> Unit) {
    val song by AudioController.currentSong.collectAsState()
    val isPlaying by AudioController.isPlaying.collectAsState()
    val pos by AudioController.positionMs.collectAsState()
    val dur by AudioController.durationMs.collectAsState()
    val shuffle by AudioController.shuffleEnabled.collectAsState()
    val repeat by AudioController.repeatMode.collectAsState()
    val eqEnabled by AudioController.eqEnabled.collectAsState()
    val eightD by AudioController.eightDEnabled.collectAsState()
    val reverbEnabled by AudioController.reverbEnabled.collectAsState()
    val reverbStyle by AudioController.reverbStyle.collectAsState()
    val rate by AudioController.rate.collectAsState()
    val loopA by AudioController.loopA.collectAsState()
    val loopB by AudioController.loopB.collectAsState()
    val sleepEnd by AudioController.sleepEndMs.collectAsState()
    val sleepEndTrack by AudioController.sleepAtEndOfTrack.collectAsState()
    val outputName by AudioController.outputRouteName.collectAsState()
    val headphones by AudioController.isHeadphonesConnected.collectAsState()

    var showEQ by remember { mutableStateOf(false) }
    var showEffects by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }

    var seeking by remember { mutableStateOf(false) }
    var seekPos by remember { mutableFloatStateOf(0f) }

    val current = song
    if (current == null) {
        onDismiss()
        return
    }

    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.35f),
                        Color(0xFF130E21),
                        Color(0xFF09070F)
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 22.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with headphone output chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.KeyboardArrowDown, "Kapat", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (headphones) Icons.Default.Headphones else Icons.Default.Speaker,
                            contentDescription = null,
                            tint = if (headphones) accent else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = outputName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (headphones) accent else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = current.album,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showQueue = true }) {
                    Icon(Icons.Default.QueueMusic, "Sıra", tint = Color.White)
                }
            }

            // Artwork
            ArtworkBox(
                artworkUri = current.artworkUri,
                seed = current.title,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .heightIn(max = 310.dp),
                cornerRadius = 20.dp
            )

            // Active DSP chips
            if (eightD || reverbEnabled || eqEnabled || loopA != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    if (eightD) EffectPill("8D") { showEffects = true }
                    if (reverbEnabled) EffectPill(reverbStyle.label) { showEffects = true }
                    if (eqEnabled) EffectPill("EQ") { showEQ = true }
                    if (loopA != null) EffectPill(if (loopB != null) "A-B" else "A…") { showEffects = true }
                }
            }

            // Title + Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = current.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = {
                    LibraryStore.toggleFavorite(current.id)
                    LibraryStore.songById(current.id)?.let { AudioController.songUpdated(it) }
                }) {
                    Icon(
                        imageVector = if (current.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favori",
                        tint = if (current.isFavorite) accent else Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Progress Slider
            Column(modifier = Modifier.fillMaxWidth()) {
                val safeDur = dur.coerceAtLeast(1L).toFloat()
                val displayPos = if (seeking) seekPos else pos.toFloat().coerceIn(0f, safeDur)
                Slider(
                    value = displayPos,
                    onValueChange = { seeking = true; seekPos = it },
                    onValueChangeFinished = {
                        AudioController.seekTo(seekPos.toLong())
                        seeking = false
                    },
                    valueRange = 0f..safeDur,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(Formatters.time(displayPos.toLong()), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                    if (abs(rate - 1f) > 0.01f) {
                        Text(String.format(Locale.US, "%.2fx", rate), style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                    }
                    Text("-${Formatters.time((dur - displayPos.toLong()).coerceAtLeast(0L))}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                }
            }

            // Transport controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { AudioController.toggleShuffle() }) {
                    Icon(Icons.Default.Shuffle, "Karıştır", tint = if (shuffle) accent else Color.White.copy(alpha = 0.6f))
                }
                IconButton(onClick = { AudioController.previous() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Default.SkipPrevious, "Önceki", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { AudioController.togglePlayPause() }, modifier = Modifier.size(72.dp)) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                        contentDescription = "Oynat/Duraklat",
                        tint = Color.White,
                        modifier = Modifier.size(66.dp)
                    )
                }
                IconButton(onClick = { AudioController.next() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Default.SkipNext, "Sonraki", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { AudioController.cycleRepeat() }) {
                    Icon(
                        imageVector = if (repeat == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Tekrar",
                        tint = if (repeat == RepeatMode.OFF) Color.White.copy(alpha = 0.6f) else accent
                    )
                }
            }

            // Bottom tool bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showLyrics = true }) {
                    Icon(Icons.Default.Lyrics, "Şarkı Sözleri", tint = Color.White.copy(alpha = 0.85f))
                }
                IconButton(onClick = { showEQ = true }) {
                    Icon(Icons.Default.Equalizer, "Ekolayzer", tint = if (eqEnabled) accent else Color.White.copy(alpha = 0.85f))
                }
                IconButton(onClick = { showEffects = true }) {
                    Icon(Icons.Default.Tune, "8D ve Ses Efektleri", tint = if (AudioController.hasActiveEffects()) accent else Color.White.copy(alpha = 0.85f))
                }
                IconButton(onClick = { showSleep = true }) {
                    Icon(Icons.Default.Bedtime, "Uyku Zamanlayıcısı", tint = if (sleepEnd != null || sleepEndTrack) accent else Color.White.copy(alpha = 0.85f))
                }
            }
        }
    }

    if (showEQ) EqualizerDialog(onDismiss = { showEQ = false })
    if (showEffects) SoundEffectsDialog(onDismiss = { showEffects = false })
    if (showLyrics) LyricsDialog(song = current, onDismiss = { showLyrics = false })
    if (showSleep) SleepTimerDialog(onDismiss = { showSleep = false })
    if (showQueue) QueueDialog(onDismiss = { showQueue = false })
}

@Composable
private fun EffectPill(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

// MARK: - 10-Band Equalizer Dialog (Smooth Sliders)

@Composable
fun EqualizerDialog(onDismiss: () -> Unit) {
    val eqEnabled by AudioController.eqEnabled.collectAsState()
    val preamp by AudioController.preampGain.collectAsState()
    val gains by AudioController.eqGains.collectAsState()
    val activePreset by AudioController.eqPreset.collectAsState()
    var livePreampDisplay by remember(preamp) { mutableFloatStateOf(preamp) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("10 Bant Ekolayzer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Bitti") }
                }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ekolayzer Aktif", modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Switch(checked = eqEnabled, onCheckedChange = { AudioController.setEqEnabled(it) })
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ön Yükseltme", style = MaterialTheme.typography.bodyMedium)
                        Text(String.format(Locale.US, "%+.1f dB", livePreampDisplay), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    SmoothSlider(
                        value = preamp,
                        valueRange = -12f..12f,
                        snapStep = 0.5f,
                        enabled = eqEnabled,
                        onLiveChange = { livePreampDisplay = it; AudioController.setLivePreamp(it) },
                        onCommit = { livePreampDisplay = it; AudioController.commitPreamp(it) }
                    )

                    Spacer(Modifier.height(8.dp))
                    Text("Hazır Profiller", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EQPreset.all.forEach { preset ->
                            FilterChip(
                                selected = activePreset == preset.name,
                                onClick = { AudioController.applyEqPreset(preset) },
                                label = { Text(preset.name) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Frekans Bantları (-12 / +12 dB)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))

                    for (i in 0 until 10) {
                        EQBandSliderRow(
                            label = EQPreset.bandLabels[i],
                            value = gains.getOrElse(i) { 0f },
                            enabled = eqEnabled,
                            onLiveChange = { AudioController.setLiveEqBand(i, it) },
                            onCommit = { AudioController.commitEqBand(i, it) }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            AudioController.applyEqPreset(EQPreset.all[0])
                            AudioController.commitPreamp(0f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Sıfırla (Düz)") }
                }
            }
        }
    }
}

@Composable
private fun EQBandSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onLiveChange: (Float) -> Unit,
    onCommit: (Float) -> Unit
) {
    var displayVal by remember(value) { mutableFloatStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp))
        SmoothSlider(
            value = value,
            valueRange = -12f..12f,
            snapStep = 0.5f,
            enabled = enabled,
            onLiveChange = { displayVal = it; onLiveChange(it) },
            onCommit = { displayVal = it; onCommit(it) },
            modifier = Modifier.weight(1f)
        )
        Text(
            text = String.format(Locale.US, "%+.0f", displayVal),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(32.dp)
        )
    }
}

// MARK: - 8D Audio, Reverb, Speed/Pitch, Balance & A-B Loop Dialog

@Composable
fun SoundEffectsDialog(onDismiss: () -> Unit) {
    val eightD by AudioController.eightDEnabled.collectAsState()
    val eightDSpeed by AudioController.eightDSpeed.collectAsState()
    val reverbEnabled by AudioController.reverbEnabled.collectAsState()
    val reverbStyle by AudioController.reverbStyle.collectAsState()
    val reverbWet by AudioController.reverbWetDry.collectAsState()
    val rate by AudioController.rate.collectAsState()
    val pitch by AudioController.pitchSemitones.collectAsState()
    val balance by AudioController.stereoBalance.collectAsState()
    val loopA by AudioController.loopA.collectAsState()
    val loopB by AudioController.loopB.collectAsState()
    val headphones by AudioController.isHeadphonesConnected.collectAsState()

    var liveWet by remember(reverbWet) { mutableFloatStateOf(reverbWet) }
    var liveRate by remember(rate) { mutableFloatStateOf(rate) }
    var livePitch by remember(pitch) { mutableFloatStateOf(pitch) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 650.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("8D ve Ses Efektleri", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Bitti") }
                }

                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 8D Audio
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("8D Ses Modu (360°)", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (headphones) "Kulaklık bağlı — en iyi 8D deneyimi hazır." else "En iyi 8D deneyimi için kulaklık takmanı öneririz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = eightD, onCheckedChange = { AudioController.setEightDEnabled(it) })
                    }
                    if (eightD) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EightDSpeed.entries.forEach { spd ->
                                FilterChip(
                                    selected = eightDSpeed == spd,
                                    onClick = { AudioController.setEightDSpeed(spd) },
                                    label = { Text(spd.label) }
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    // Reverb
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Yankı / Reverb", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Switch(checked = reverbEnabled, onCheckedChange = { AudioController.setReverbEnabled(it) })
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReverbStyle.entries.forEach { style ->
                            FilterChip(
                                selected = reverbStyle == style,
                                onClick = { AudioController.setReverbStyle(style) },
                                label = { Text(style.label) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Yankı Yoğunluğu", style = MaterialTheme.typography.bodyMedium)
                        Text("%${liveWet.toInt()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    SmoothSlider(
                        value = reverbWet,
                        valueRange = 0f..80f,
                        snapStep = 2f,
                        enabled = reverbEnabled,
                        onLiveChange = { liveWet = it; AudioController.setLiveReverbWetDry(it) },
                        onCommit = { liveWet = it; AudioController.commitReverbWetDry(it) }
                    )

                    HorizontalDivider()

                    // Speed & Pitch
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Çalma Hızı", fontWeight = FontWeight.SemiBold)
                        Text(String.format(Locale.US, "%.2fx", liveRate), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    SmoothSlider(
                        value = rate,
                        valueRange = 0.5f..2.0f,
                        snapStep = 0.05f,
                        onLiveChange = { liveRate = it; AudioController.setLiveRate(it) },
                        onCommit = { liveRate = it; AudioController.commitRate(it) }
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ton Kaydırma (Pitch)", fontWeight = FontWeight.SemiBold)
                        Text(String.format(Locale.US, "%+.1f yarım ton", livePitch), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    SmoothSlider(
                        value = pitch,
                        valueRange = -6f..6f,
                        snapStep = 0.5f,
                        onLiveChange = { livePitch = it; AudioController.setLivePitchSemitones(it) },
                        onCommit = { livePitch = it; AudioController.commitPitchSemitones(it) }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { AudioController.applySlowedReverb() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("Slowed+Reverb", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { AudioController.applyNightcore() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text("Nightcore", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = {
                            AudioController.commitRate(1f)
                            AudioController.commitPitchSemitones(0f)
                            AudioController.setReverbEnabled(false)
                        }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                            Text("Normal", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    HorizontalDivider()

                    // Stereo Balance
                    Text("Kulaklık Sol / Sağ Denge", fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("L", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SmoothSlider(
                            value = balance,
                            valueRange = -1f..1f,
                            snapStep = 0.05f,
                            enabled = !eightD,
                            onLiveChange = { AudioController.setLiveStereoBalance(it) },
                            onCommit = { AudioController.commitStereoBalance(if (abs(it) < 0.04f) 0f else it) },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        Text("R", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (abs(balance) > 0.01f) {
                        TextButton(onClick = { AudioController.commitStereoBalance(0f) }) { Text("Dengeyi Ortala") }
                    }

                    HorizontalDivider()

                    // A-B Loop
                    Text("A-B Bölüm Tekrarı", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { AudioController.setLoopPointA() }, modifier = Modifier.weight(1f)) {
                            Text(loopA?.let { "A: ${Formatters.time(it)}" } ?: "A Noktası")
                        }
                        OutlinedButton(onClick = { AudioController.setLoopPointB() }, enabled = loopA != null, modifier = Modifier.weight(1f)) {
                            Text(loopB?.let { "B: ${Formatters.time(it)}" } ?: "B Noktası")
                        }
                        if (loopA != null) {
                            IconButton(onClick = { AudioController.clearLoop() }) {
                                Icon(Icons.Default.Close, "Temizle", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Button(
                        onClick = { AudioController.resetAllEffects() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Tüm Efektleri Sıfırla") }
                }
            }
        }
    }
}

// MARK: - Synced & Editable Lyrics Dialog

@Composable
fun LyricsDialog(song: Song, onDismiss: () -> Unit) {
    val pos by AudioController.positionMs.collectAsState()
    val scope = rememberCoroutineScope()
    var lyrics by remember(song.id) { mutableStateOf<LyricsData?>(null) }
    var loading by remember(song.id) { mutableStateOf(true) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    fun load(force: Boolean) {
        loading = true
        scope.launch {
            lyrics = LyricsService.fetch(song, forceRefresh = force)
            loading = false
        }
    }

    LaunchedEffect(song.id) { load(false) }

    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Şarkı Sözlerini Düzenle") },
            text = {
                Column {
                    Text("Düz metin veya [00:12.50] şeklinde zaman kodlu LRC sözleri yapıştırabilirsin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    lyrics = LyricsService.saveCustom(draft, song)
                    editing = false
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("İptal") } }
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(min = 380.dp, max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(song.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { load(true) }) { Icon(Icons.Default.Refresh, "Yenile") }
                    IconButton(onClick = { draft = LyricsService.editableText(lyrics); editing = true }) { Icon(Icons.Default.Edit, "Düzenle") }
                    TextButton(onClick = onDismiss) { Text("Bitti") }
                }
                HorizontalDivider()
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        loading -> CircularProgressIndicator()
                        lyrics?.instrumental == true -> EmptyState(Icons.Default.GraphicEq, "Enstrümantal", "Bu parça sözsüz görünüyor.")
                        lyrics?.synced?.isNotEmpty() == true -> {
                            val lines = lyrics!!.synced
                            val activeIdx = lines.indexOfLast { it.timeMs <= pos + 250L }
                            val listState = rememberLazyListState()
                            LaunchedEffect(activeIdx) {
                                if (activeIdx >= 0) listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                            }
                            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxSize()) {
                                itemsIndexed(lines) { idx, line ->
                                    val isAct = idx == activeIdx
                                    Text(
                                        text = line.text.ifBlank { "♪" },
                                        style = if (isAct) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isAct) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isAct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxWidth().clickable { AudioController.seekTo(line.timeMs) }.padding(horizontal = 8.dp)
                                    )
                                }
                            }
                        }
                        !lyrics?.plain.isNullOrBlank() -> {
                            Text(
                                text = lyrics!!.plain!!,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
                            )
                        }
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyState(Icons.Default.Lyrics, "Şarkı sözü bulunamadı", "Şarkı bilgilerini düzenleyip yenileyebilir veya elle ekleyebilirsin.")
                            Button(onClick = { draft = ""; editing = true }) { Text("Şarkı Sözü Ekle") }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Sleep Timer & Queue Dialogs

@Composable
fun SleepTimerDialog(onDismiss: () -> Unit) {
    val sleepEnd by AudioController.sleepEndMs.collectAsState()
    val endOfTrack by AudioController.sleepAtEndOfTrack.collectAsState()
    val fadeOut by AppPrefs.sleepFadeOut.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Uyku Zamanlayıcısı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sleepEnd != null || endOfTrack) {
                    val minsLeft = sleepEnd?.let { ((it - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L) }
                    Text(
                        text = if (endOfTrack) "Bu şarkı bitince duracak" else "Aktif (~$minsLeft dk kaldı)",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(onClick = { AudioController.cancelSleepTimer(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Zamanlayıcıyı İptal Et")
                    }
                    HorizontalDivider()
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Yumuşak Kısma (Fade-Out)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = fadeOut, onCheckedChange = { AppPrefs.setSleepFadeOut(it) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(5, 10, 15, 30).forEach { m ->
                        OutlinedButton(onClick = { AudioController.setSleepTimer(m); onDismiss() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                            Text("${m}d")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(45, 60, 90).forEach { m ->
                        OutlinedButton(onClick = { AudioController.setSleepTimer(m); onDismiss() }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                            Text("${m}d")
                        }
                    }
                }
                TextButton(onClick = { AudioController.setSleepAtEndOfTrack(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Bu şarkının sonunda durdur")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}

@Composable
fun QueueDialog(onDismiss: () -> Unit) {
    val queue by AudioController.queue.collectAsState()
    val currentIndex by AudioController.currentIndex.collectAsState()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 580.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Çalma Sırası (${queue.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (currentIndex + 1 < queue.size) {
                        TextButton(onClick = { AudioController.clearUpNext() }) { Text("Sıradakileri Sil") }
                    }
                    TextButton(onClick = onDismiss) { Text("Bitti") }
                }
                HorizontalDivider()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    itemsIndexed(queue, key = { idx, s -> "${idx}_${s.id}" }) { idx, song ->
                        val isCur = idx == currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { AudioController.jumpToQueueIndex(idx) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkBox(artworkUri = song.artworkUri, seed = song.title, size = 40.dp, cornerRadius = 6.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            if (!isCur) {
                                IconButton(onClick = { AudioController.removeFromQueue(idx) }) {
                                    Icon(Icons.Default.Delete, "Çıkar", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
