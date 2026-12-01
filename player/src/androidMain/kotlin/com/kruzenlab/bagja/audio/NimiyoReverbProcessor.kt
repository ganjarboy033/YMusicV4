/**
 * Port native Kotlin dari NimiyoReverbFX.js (Web Audio) supaya jalan di ExoPlayer.
 * Jalur: HP 250 Hz -> konvolusi plate 0.75 s -> LP 2800..9500 Hz -> wet; dry terpisah.
 * Pad XY: X = dry/wet (reverbWet), Y = tone/ruang (reverbRoomSize).
 */
package com.kruzenlab.bagja.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow

@UnstableApi
class NimiyoReverbProcessor : BaseAudioProcessor() {
    private var sr = 44100
    private var inCh = 2
    private var convL: BagjaPartitionedConvolver? = null
    private var convR: BagjaPartitionedConvolver? = null
    private val hpL = BagjaBiquad()
    private val hpR = BagjaBiquad()
    private val lpL = BagjaBiquad()
    private val lpR = BagjaBiquad()
    private var dryG = 1f
    private var wetG = 0f
    private var cutoff = -1f
    private var idleReset = true

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sr = inputAudioFormat.sampleRate
        inCh = inputAudioFormat.channelCount
        val ir = generateImpulse(sr, 0.75f, 0.42f)
        convL = BagjaPartitionedConvolver(ir[0])
        convR = BagjaPartitionedConvolver(ir[1])
        hpL.highpass(sr.toDouble(), 250.0, Q_707_DB)
        hpR.highpass(sr.toDouble(), 250.0, Q_707_DB)
        cutoff = -1f
        dryG = 1f
        wetG = 0f
        idleReset = true
        return AudioProcessor.AudioFormat(sr, 2, C.ENCODING_PCM_16BIT)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val frames = inputBuffer.remaining() / (2 * inCh)
        if (frames == 0) return
        val out = replaceOutputBuffer(frames * 4)
        val fx = BagjaMixerRepository.mixToolsFx.value
        val on = fx.reverbEnabled
        val x = fx.reverbWet.coerceIn(0f, 1f)
        val y = fx.reverbRoomSize.coerceIn(0f, 1f)
        val targetWet = if (on) x.pow(0.85f) * 1.3f else 0f
        val targetDry = if (on) 1f - x * 0.55f else 1f
        val fc = 2800f + y * 6700f
        if (abs(fc - cutoff) > 40f) {
            cutoff = fc
            lpL.lowpass(sr.toDouble(), fc.toDouble(), Q_707_DB)
            lpR.lowpass(sr.toDouble(), fc.toDouble(), Q_707_DB)
        }
        val cl = convL
        val cr = convR
        val active = on || wetG > 0.001f
        if (active && idleReset) idleReset = false
        if (!active && !idleReset) {
            cl?.reset(); cr?.reset(); hpL.reset(); hpR.reset(); lpL.reset(); lpR.reset()
            idleReset = true
        }
        for (i in 0 until frames) {
            val l = inputBuffer.short / 32768f
            val r = if (inCh == 2) inputBuffer.short / 32768f else l
            dryG += (targetDry - dryG) * SMOOTH
            wetG += (targetWet - wetG) * SMOOTH
            var ol = l * dryG
            var or = r * dryG
            if (active && cl != null && cr != null) {
                val wl = lpL.process(cl.tick(hpL.process(l)))
                val wr = lpR.process(cr.tick(hpR.process(r)))
                ol += wl * wetG
                or += wr * wetG
            }
            out.putShort(toShort(ol))
            out.putShort(toShort(or))
        }
        out.flip()
    }

    private fun toShort(v: Float): Short = (v * 32767f).toInt().coerceIn(-32768, 32767).toShort()

    override fun onFlush() {
        convL?.reset(); convR?.reset()
        hpL.reset(); hpR.reset(); lpL.reset(); lpR.reset()
    }

    override fun onReset() {
        convL = null
        convR = null
    }

    private fun generateImpulse(rate: Int, durationSec: Float, damping: Float): Array<FloatArray> {
        val len = floor(rate * durationSec).toInt()
        val l = FloatArray(len)
        val r = FloatArray(len)
        val rnd = Random(7L)
        var lpl = 0f
        var lpr = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / rate
            val env = exp(-t * 5.2f)
            val wl = (rnd.nextFloat() * 2f - 1f) * env
            val wr = (rnd.nextFloat() * 2f - 1f) * env
            lpl = lpl * damping + wl * (1f - damping)
            lpr = lpr * damping + wr * (1f - damping)
            l[i] = lpl * 0.85f
            r[i] = lpr * 0.85f
        }
        val taps = arrayOf(
            floatArrayOf(0.0047f, 0.65f, -0.6f), floatArrayOf(0.0083f, 0.55f, 0.6f),
            floatArrayOf(0.0127f, 0.45f, -0.4f), floatArrayOf(0.0225f, 0.38f, 0.4f),
            floatArrayOf(0.0359f, 0.32f, -0.3f), floatArrayOf(0.0604f, 0.25f, 0.3f),
        )
        for (tap in taps) {
            val idx = floor(tap[0] * rate).toInt()
            if (idx < len) {
                l[idx] += tap[1] * (1f - tap[2]) * 0.5f
                r[idx] += tap[1] * (1f + tap[2]) * 0.5f
            }
        }
        return arrayOf(l, r)
    }

    private companion object {
        const val SMOOTH = 0.002f
        const val Q_707_DB = -3.0103 // Q 0.707 dalam dB (konvensi BagjaBiquad)
    }
}
