package com.enes.vica.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.enes.vica.data.EQPreset
import com.enes.vica.data.EightDSpeed
import com.enes.vica.data.ReverbStyle
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Lightweight, allocation-free PCM DSP processor for Media3/ExoPlayer.
 * Provides universal 10-band Parametric EQ, Preamp, Stereo Reverb, 360° 8D Audio, and L/R Balance
 * on every Android 8+ device without relying on flaky vendor AudioEffect implementations.
 */
@OptIn(UnstableApi::class)
class VicaAudioProcessor : BaseAudioProcessor() {

    @Volatile var eqEnabled: Boolean = false
    @Volatile var preampGainDb: Float = 0f
    @Volatile var eightDEnabled: Boolean = false
    @Volatile var eightDSpeed: EightDSpeed = EightDSpeed.NORMAL
    @Volatile var reverbEnabled: Boolean = false
    @Volatile var reverbWetDry: Float = 28f // 0..80
    @Volatile var reverbStyle: ReverbStyle = ReverbStyle.HALL
    @Volatile var stereoBalance: Float = 0f // -1..1

    private val eqGainsDb = FloatArray(10) { 0f }
    @Volatile private var eqDirty = true
    @Volatile private var reverbDirty = true

    private var sampleRate = 44100
    private var channelCount = 2

    // Biquad coefficients for 10 peaking bands
    private val b0 = FloatArray(10) { 1f }
    private val b1 = FloatArray(10)
    private val b2 = FloatArray(10)
    private val a1 = FloatArray(10)
    private val a2 = FloatArray(10)

    // Biquad state per band per channel (up to 2 channels)
    private val z1L = FloatArray(10)
    private val z2L = FloatArray(10)
    private val z1R = FloatArray(10)
    private val z2R = FloatArray(10)

    // Lightweight Schroeder Stereo Reverb (4 comb + 2 all-pass per channel)
    private val combDelaysBase = intArrayOf(1116, 1188, 1277, 1356)
    private val allPassDelaysBase = intArrayOf(225, 556)
    private var combBufL: Array<FloatArray> = emptyArray()
    private var combBufR: Array<FloatArray> = emptyArray()
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combFilterStoreL = FloatArray(4)
    private val combFilterStoreR = FloatArray(4)

    private var apBufL: Array<FloatArray> = emptyArray()
    private var apBufR: Array<FloatArray> = emptyArray()
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    private var eightDPhase: Double = 0.0

    fun setEqGains(gains: List<Float>) {
        for (i in 0 until minOf(10, gains.size)) {
            eqGainsDb[i] = gains[i].coerceIn(-12f, 12f)
        }
        eqDirty = true
    }

    fun setEqBandGain(band: Int, gainDb: Float) {
        if (band in 0..9) {
            eqGainsDb[band] = gainDb.coerceIn(-12f, 12f)
            eqDirty = true
        }
    }

    fun markReverbDirty() {
        reverbDirty = true
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        initReverbBuffers(sampleRate)
        eqDirty = true
        reverbDirty = true
        return inputAudioFormat
    }

    private fun initReverbBuffers(sr: Int) {
        val scale = sr / 44100.0
        val spread = (23 * scale).toInt().coerceAtLeast(1)
        combBufL = Array(4) { i -> FloatArray(((combDelaysBase[i] * scale).toInt()).coerceAtLeast(64)) }
        combBufR = Array(4) { i -> FloatArray(((combDelaysBase[i] * scale).toInt() + spread).coerceAtLeast(64)) }
        apBufL = Array(2) { i -> FloatArray(((allPassDelaysBase[i] * scale).toInt()).coerceAtLeast(32)) }
        apBufR = Array(2) { i -> FloatArray(((allPassDelaysBase[i] * scale).toInt() + spread).coerceAtLeast(32)) }
        combIdxL.fill(0)
        combIdxR.fill(0)
        combFilterStoreL.fill(0f)
        combFilterStoreR.fill(0f)
        apIdxL.fill(0)
        apIdxR.fill(0)
    }

    private fun recomputeEqCoefficients() {
        val sr = sampleRate.toDouble()
        val q = 1.15
        for (i in 0 until 10) {
            val gain = eqGainsDb[i].toDouble()
            val freq = EQPreset.frequencies[i].toDouble().coerceAtMost(sr * 0.44)
            if (abs(gain) < 0.05) {
                b0[i] = 1f; b1[i] = 0f; b2[i] = 0f; a1[i] = 0f; a2[i] = 0f
                continue
            }
            val a = 10.0.pow(gain / 40.0)
            val omega = 2.0 * PI * freq / sr
            val sinW = sin(omega)
            val cosW = cos(omega)
            val alpha = sinW / (2.0 * q)

            val bb0 = 1.0 + alpha * a
            val bb1 = -2.0 * cosW
            val bb2 = 1.0 - alpha * a
            val aa0 = 1.0 + alpha / a
            val aa1 = -2.0 * cosW
            val aa2 = 1.0 - alpha / a

            b0[i] = (bb0 / aa0).toFloat()
            b1[i] = (bb1 / aa0).toFloat()
            b2[i] = (bb2 / aa0).toFloat()
            a1[i] = (aa1 / aa0).toFloat()
            a2[i] = (aa2 / aa0).toFloat()
        }
        eqDirty = false
    }

    override fun onFlush() {
        z1L.fill(0f); z2L.fill(0f)
        z1R.fill(0f); z2R.fill(0f)
        combFilterStoreL.fill(0f); combFilterStoreR.fill(0f)
        for (arr in combBufL) arr.fill(0f)
        for (arr in combBufR) arr.fill(0f)
        for (arr in apBufL) arr.fill(0f)
        for (arr in apBufR) arr.fill(0f)
    }

    override fun onReset() {
        onFlush()
    }

    private fun hasAnyActiveEffect(): Boolean {
        return eqEnabled || eightDEnabled || reverbEnabled || abs(stereoBalance) > 0.01f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outBuffer = replaceOutputBuffer(remaining)

        // Ultra-fast passthrough when no DSP effect is enabled -> saves CPU and battery
        if (!hasAnyActiveEffect()) {
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }

        if (eqDirty) recomputeEqCoefficients()

        val doEq = eqEnabled
        val preampLin = if (doEq) 10.0.pow(preampGainDb / 20.0).toFloat() else 1f
        val do8D = eightDEnabled
        val doReverb = reverbEnabled || do8D
        val wetPct = when {
            do8D -> maxOf(if (reverbEnabled) reverbWetDry else 0f, 20f) / 100f
            reverbEnabled -> reverbWetDry / 100f
            else -> 0f
        }
        val dryMix = 1f - wetPct * 0.45f
        val wetMix = wetPct * 0.65f
        val style = reverbStyle
        val roomFb = style.roomSize
        val damp1 = style.damping
        val damp2 = 1f - damp1

        val phaseStep = if (do8D) eightDSpeed.angularSpeedRadPerSec / sampleRate.toDouble() else 0.0
        val staticBal = stereoBalance.coerceIn(-1f, 1f)

        val invScale = 1f / 32768f

        if (channelCount == 2) {
            val frames = remaining / 4
            for (f in 0 until frames) {
                var l = inputBuffer.short * invScale
                var r = inputBuffer.short * invScale

                // 1) 10-band Parametric EQ + Preamp
                if (doEq) {
                    l *= preampLin
                    r *= preampLin
                    for (band in 0 until 10) {
                        val bb0 = b0[band]
                        val bb1 = b1[band]
                        val bb2 = b2[band]
                        val aa1 = a1[band]
                        val aa2 = a2[band]
                        if (bb0 == 1f && bb1 == 0f && bb2 == 0f) continue

                        val yL = bb0 * l + z1L[band]
                        z1L[band] = bb1 * l - aa1 * yL + z2L[band]
                        z2L[band] = bb2 * l - aa2 * yL
                        l = yL

                        val yR = bb0 * r + z1R[band]
                        z1R[band] = bb1 * r - aa1 * yR + z2R[band]
                        z2R[band] = bb2 * r - aa2 * yR
                        r = yR
                    }
                }

                // 2) Stereo Reverb
                if (doReverb && wetMix > 0.001f && combBufL.isNotEmpty()) {
                    val monoIn = (l + r) * 0.015f
                    var accL = 0f
                    var accR = 0f
                    for (c in 0 until 4) {
                        val bufL = combBufL[c]
                        val iL = combIdxL[c]
                        val outL = bufL[iL]
                        combFilterStoreL[c] = outL * damp2 + combFilterStoreL[c] * damp1
                        bufL[iL] = monoIn + combFilterStoreL[c] * roomFb
                        combIdxL[c] = if (iL + 1 >= bufL.size) 0 else iL + 1
                        accL += outL

                        val bufR = combBufR[c]
                        val iR = combIdxR[c]
                        val outR = bufR[iR]
                        combFilterStoreR[c] = outR * damp2 + combFilterStoreR[c] * damp1
                        bufR[iR] = monoIn + combFilterStoreR[c] * roomFb
                        combIdxR[c] = if (iR + 1 >= bufR.size) 0 else iR + 1
                        accR += outR
                    }
                    for (a in 0 until 2) {
                        val bL = apBufL[a]
                        val iL = apIdxL[a]
                        val bufOutL = bL[iL]
                        val vL = -accL + bufOutL
                        bL[iL] = accL + bufOutL * 0.5f
                        apIdxL[a] = if (iL + 1 >= bL.size) 0 else iL + 1
                        accL = vL

                        val bR = apBufR[a]
                        val iR = apIdxR[a]
                        val bufOutR = bR[iR]
                        val vR = -accR + bufOutR
                        bR[iR] = accR + bufOutR * 0.5f
                        apIdxR[a] = if (iR + 1 >= bR.size) 0 else iR + 1
                        accR = vR
                    }
                    l = l * dryMix + accL * wetMix
                    r = r * dryMix + accR * wetMix
                }

                // 3) 8D Spatial Panning or Static Stereo Balance
                if (do8D) {
                    eightDPhase += phaseStep
                    if (eightDPhase > 2.0 * PI) eightDPhase -= 2.0 * PI
                    val pan = sin(eightDPhase).toFloat() * 0.90f
                    val distMod = (0.86 + 0.14 * cos(eightDPhase)).toFloat()
                    // Equal-power panning law
                    val norm = (pan + 1f) * 0.5f
                    val gainL = sqrt((1f - norm).coerceIn(0f, 1f)) * distMod * 1.18f
                    val gainR = sqrt(norm.coerceIn(0f, 1f)) * distMod * 1.18f
                    l *= gainL
                    r *= gainR
                } else if (abs(staticBal) > 0.01f) {
                    if (staticBal > 0f) l *= (1f - staticBal)
                    else r *= (1f + staticBal)
                }

                // 4) Soft limiter to avoid harsh digital clipping
                outBuffer.putShort(softClipToShort(l))
                outBuffer.putShort(softClipToShort(r))
            }
        } else {
            val frames = remaining / 2
            for (f in 0 until frames) {
                var s = inputBuffer.short * invScale
                if (doEq) {
                    s *= preampLin
                    for (band in 0 until 10) {
                        val bb0 = b0[band]
                        val bb1 = b1[band]
                        val bb2 = b2[band]
                        val aa1 = a1[band]
                        val aa2 = a2[band]
                        if (bb0 == 1f && bb1 == 0f && bb2 == 0f) continue
                        val y = bb0 * s + z1L[band]
                        z1L[band] = bb1 * s - aa1 * y + z2L[band]
                        z2L[band] = bb2 * s - aa2 * y
                        s = y
                    }
                }
                outBuffer.putShort(softClipToShort(s))
            }
        }

        outBuffer.flip()
    }

    private fun softClipToShort(sample: Float): Short {
        val limited = if (sample > 0.95f || sample < -0.95f) tanh(sample.toDouble()).toFloat() else sample
        return (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
    }
}
