package com.caly.studio.engine.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.caly.studio.core.model.FadeCurve
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

@UnstableApi
class CalyAudioDspProcessor(
    private val applyFadeEnvelope: Boolean = false,
    private val clipDurationMs: Long = 0L,
    private val volumeEvaluator: ((Long) -> Float)? = null
) : BaseAudioProcessor() {

    @Volatile private var bassDb: Float = 0f
    @Volatile private var midDb: Float = 0f
    @Volatile private var trebleDb: Float = 0f
    @Volatile private var pan: Float = 0f
    @Volatile private var gain: Float = 1f
    @Volatile private var fadeInMs: Long = 0L
    @Volatile private var fadeOutMs: Long = 0L
    @Volatile private var fadeCurve: FadeCurve = FadeCurve.SMOOTH
    @Volatile private var coeffsDirty: Boolean = true

    private var sampleRate = 48000
    private var channelCount = 2
    private var processedFrames: Long = 0L

    private var lowBiquads = Array(2) { BiquadState() }
    private var midBiquads = Array(2) { BiquadState() }
    private var highBiquads = Array(2) { BiquadState() }

    private var lowCoeffs = BiquadCoeffs.IDENTITY
    private var midCoeffs = BiquadCoeffs.IDENTITY
    private var highCoeffs = BiquadCoeffs.IDENTITY

    fun updateParameters(
        bassDb: Float,
        midDb: Float,
        trebleDb: Float,
        pan: Float,
        gain: Float,
        fadeInMs: Long = 0L,
        fadeOutMs: Long = 0L,
        fadeCurve: FadeCurve = FadeCurve.SMOOTH
    ) {
        val changedEq = this.bassDb != bassDb || this.midDb != midDb || this.trebleDb != trebleDb
        this.bassDb = bassDb.coerceIn(-12f, 12f)
        this.midDb = midDb.coerceIn(-12f, 12f)
        this.trebleDb = trebleDb.coerceIn(-12f, 12f)
        this.pan = pan.coerceIn(-1f, 1f)
        this.gain = gain.coerceIn(0f, 2f)
        this.fadeInMs = fadeInMs.coerceAtLeast(0L)
        this.fadeOutMs = fadeOutMs.coerceAtLeast(0L)
        this.fadeCurve = fadeCurve
        if (changedEq) {
            coeffsDirty = true
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        if (lowBiquads.size < channelCount) {
            lowBiquads = Array(channelCount) { BiquadState() }
            midBiquads = Array(channelCount) { BiquadState() }
            highBiquads = Array(channelCount) { BiquadState() }
        }
        coeffsDirty = true
        return inputAudioFormat
    }

    override fun onFlush() {
        lowBiquads.forEach { it.reset() }
        midBiquads.forEach { it.reset() }
        highBiquads.forEach { it.reset() }
        processedFrames = 0L
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val eqActive = abs(bassDb) > 0.1f || abs(midDb) > 0.1f || abs(trebleDb) > 0.1f
        val panActive = abs(pan) > 0.01f && channelCount == 2
        val gainActive = abs(gain - 1f) > 0.01f
        val fadeActive = applyFadeEnvelope && (fadeInMs > 0L || fadeOutMs > 0L) && clipDurationMs > 0L
        val keyframeVolActive = volumeEvaluator != null

        if (!eqActive && !panActive && !gainActive && !fadeActive && !keyframeVolActive) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            processedFrames += remaining / (2 * channelCount)
            return
        }

        if (coeffsDirty) {
            recomputeCoeffs()
            coeffsDirty = false
        }

        val frameSize = 2 * channelCount
        val frameCount = remaining / frameSize
        if (frameCount <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val out = replaceOutputBuffer(frameCount * frameSize)
        val currentGain = gain
        val currentPan = pan
        val leftPanGain = if (currentPan > 0f) 1f - currentPan else 1f
        val rightPanGain = if (currentPan < 0f) 1f + currentPan else 1f

        val lC = lowCoeffs
        val mC = midCoeffs
        val hC = highCoeffs
        val invRateMs = 1000.0 / sampleRate.toDouble()
        val evaluator = volumeEvaluator
        var cachedKfGain = currentGain

        for (f in 0 until frameCount) {
            if (evaluator != null && (f and 63) == 0) {
                val tMs = ((processedFrames + f) * invRateMs).toLong()
                cachedKfGain = evaluator(tMs).coerceIn(0f, 2f)
            }
            var envGain = if (evaluator != null) cachedKfGain else currentGain
            if (fadeActive) {
                val tMs = ((processedFrames + f) * invRateMs).toLong()
                if (fadeInMs > 0L && tMs < fadeInMs) {
                    envGain *= fadeCurve.evaluate(tMs.toFloat() / fadeInMs.toFloat())
                }
                val remMs = clipDurationMs - tMs
                if (fadeOutMs > 0L && remMs < fadeOutMs) {
                    envGain *= fadeCurve.evaluate(remMs.toFloat() / fadeOutMs.toFloat())
                }
            }

            for (ch in 0 until channelCount) {
                var sample = inputBuffer.short.toFloat() / 32768f
                if (eqActive) {
                    sample = lowBiquads[ch].process(sample, lC)
                    sample = midBiquads[ch].process(sample, mC)
                    sample = highBiquads[ch].process(sample, hC)
                }
                val chPan = if (channelCount == 2) (if (ch == 0) leftPanGain else rightPanGain) else 1f
                sample *= envGain * chPan
                if (sample > 0.92f || sample < -0.92f) {
                    sample = tanh(sample.toDouble()).toFloat()
                }
                val pcm = (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                out.putShort(pcm)
            }
        }

        inputBuffer.position(inputBuffer.limit())
        processedFrames += frameCount
        out.flip()
    }

    private fun recomputeCoeffs() {
        val sr = sampleRate.toDouble()
        lowCoeffs = if (abs(bassDb) > 0.1f) BiquadCoeffs.lowShelf(sr, 140.0, bassDb.toDouble()) else BiquadCoeffs.IDENTITY
        midCoeffs = if (abs(midDb) > 0.1f) BiquadCoeffs.peaking(sr, 1000.0, 1.0, midDb.toDouble()) else BiquadCoeffs.IDENTITY
        highCoeffs = if (abs(trebleDb) > 0.1f) BiquadCoeffs.highShelf(sr, 6500.0, trebleDb.toDouble()) else BiquadCoeffs.IDENTITY
    }

    private class BiquadState {
        var x1 = 0f
        var x2 = 0f
        var y1 = 0f
        var y2 = 0f

        fun reset() {
            x1 = 0f
            x2 = 0f
            y1 = 0f
            y2 = 0f
        }

        fun process(x: Float, c: BiquadCoeffs): Float {
            val y = c.b0 * x + c.b1 * x1 + c.b2 * x2 - c.a1 * y1 - c.a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }
    }

    private data class BiquadCoeffs(
        val b0: Float,
        val b1: Float,
        val b2: Float,
        val a1: Float,
        val a2: Float
    ) {
        companion object {
            val IDENTITY = BiquadCoeffs(1f, 0f, 0f, 0f, 0f)

            fun lowShelf(sr: Double, freq: Double, gainDb: Double): BiquadCoeffs {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sr
                val cosW = cos(w0)
                val sinW = sin(w0)
                val alpha = sinW / 2.0 * sqrt(2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val b0 = a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)
                val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)
                val b2 = a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)
                val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
                val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW)
                val a2 = (a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha
                return BiquadCoeffs((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())
            }

            fun highShelf(sr: Double, freq: Double, gainDb: Double): BiquadCoeffs {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sr
                val cosW = cos(w0)
                val sinW = sin(w0)
                val alpha = sinW / 2.0 * sqrt(2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val b0 = a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)
                val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)
                val b2 = a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)
                val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
                val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW)
                val a2 = (a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha
                return BiquadCoeffs((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())
            }

            fun peaking(sr: Double, freq: Double, q: Double, gainDb: Double): BiquadCoeffs {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sr
                val cosW = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val b0 = 1.0 + alpha * a
                val b1 = -2.0 * cosW
                val b2 = 1.0 - alpha * a
                val a0 = 1.0 + alpha / a
                val a1 = -2.0 * cosW
                val a2 = 1.0 - alpha / a
                return BiquadCoeffs((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())
            }
        }
    }
}
