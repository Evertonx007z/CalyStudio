package com.caly.studio.desktop.engine

import com.caly.studio.core.model.Clip
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

object DesktopAudioDsp {
    const val SAMPLE_RATE = 48_000
    private const val GRAIN_FRAMES = 1536.0

    data class BiquadCoeffs(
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
                return BiquadCoeffs(
                    (b0 / a0).toFloat(),
                    (b1 / a0).toFloat(),
                    (b2 / a0).toFloat(),
                    (a1 / a0).toFloat(),
                    (a2 / a0).toFloat()
                )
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
                return BiquadCoeffs(
                    (b0 / a0).toFloat(),
                    (b1 / a0).toFloat(),
                    (b2 / a0).toFloat(),
                    (a1 / a0).toFloat(),
                    (a2 / a0).toFloat()
                )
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
                return BiquadCoeffs(
                    (b0 / a0).toFloat(),
                    (b1 / a0).toFloat(),
                    (b2 / a0).toFloat(),
                    (a1 / a0).toFloat(),
                    (a2 / a0).toFloat()
                )
            }
        }
    }

    class ClipEqChain {
        private var lowX1 = 0f
        private var lowX2 = 0f
        private var lowY1 = 0f
        private var lowY2 = 0f
        private var midX1 = 0f
        private var midX2 = 0f
        private var midY1 = 0f
        private var midY2 = 0f
        private var highX1 = 0f
        private var highX2 = 0f
        private var highY1 = 0f
        private var highY2 = 0f

        private var cachedBass = Float.NaN
        private var cachedMid = Float.NaN
        private var cachedTreble = Float.NaN
        private var lowC = BiquadCoeffs.IDENTITY
        private var midC = BiquadCoeffs.IDENTITY
        private var highC = BiquadCoeffs.IDENTITY

        fun reset() {
            lowX1 = 0f; lowX2 = 0f; lowY1 = 0f; lowY2 = 0f
            midX1 = 0f; midX2 = 0f; midY1 = 0f; midY2 = 0f
            highX1 = 0f; highX2 = 0f; highY1 = 0f; highY2 = 0f
        }

        fun ensureCoeffs(bassDb: Float, midDb: Float, trebleDb: Float, sampleRate: Int = SAMPLE_RATE) {
            if (bassDb == cachedBass && midDb == cachedMid && trebleDb == cachedTreble) return
            cachedBass = bassDb
            cachedMid = midDb
            cachedTreble = trebleDb
            val sr = sampleRate.toDouble()
            lowC = if (abs(bassDb) > 0.1f) BiquadCoeffs.lowShelf(sr, 140.0, bassDb.toDouble()) else BiquadCoeffs.IDENTITY
            midC = if (abs(midDb) > 0.1f) BiquadCoeffs.peaking(sr, 1000.0, 1.0, midDb.toDouble()) else BiquadCoeffs.IDENTITY
            highC = if (abs(trebleDb) > 0.1f) BiquadCoeffs.highShelf(sr, 6500.0, trebleDb.toDouble()) else BiquadCoeffs.IDENTITY
        }

        fun process(input: Float): Float {
            var s = input
            if (lowC !== BiquadCoeffs.IDENTITY) {
                val y = lowC.b0 * s + lowC.b1 * lowX1 + lowC.b2 * lowX2 - lowC.a1 * lowY1 - lowC.a2 * lowY2
                lowX2 = lowX1; lowX1 = s; lowY2 = lowY1; lowY1 = y
                s = y
            }
            if (midC !== BiquadCoeffs.IDENTITY) {
                val y = midC.b0 * s + midC.b1 * midX1 + midC.b2 * midX2 - midC.a1 * midY1 - midC.a2 * midY2
                midX2 = midX1; midX1 = s; midY2 = midY1; midY1 = y
                s = y
            }
            if (highC !== BiquadCoeffs.IDENTITY) {
                val y = highC.b0 * s + highC.b1 * highX1 + highC.b2 * highX2 - highC.a1 * highY1 - highC.a2 * highY2
                highX2 = highX1; highX1 = s; highY2 = highY1; highY1 = y
                s = y
            }
            return s
        }
    }

    fun readInterpolated(pcm: ShortArray, pos: Double): Float {
        if (pcm.isEmpty()) return 0f
        val idx0 = floor(pos).toInt()
        if (idx0 < 0 || idx0 >= pcm.size) return 0f
        val frac = (pos - idx0).toFloat()
        val s0 = pcm[idx0] / 32768f
        val idx1 = idx0 + 1
        val s1 = if (idx1 < pcm.size) pcm[idx1] / 32768f else s0
        return s0 + (s1 - s0) * frac
    }

    fun readClipSample(
        pcm: ShortArray,
        trimStartSamples: Double,
        localSampleIdx: Double,
        speed: Double,
        pitchFactor: Double
    ): Float {
        val basePos = trimStartSamples + localSampleIdx * speed
        if (abs(pitchFactor - 1.0) <= 0.004) {
            return readInterpolated(pcm, basePos)
        }
        val phaseRate = (1.0 - pitchFactor) / GRAIN_FRAMES
        var phaseA = (localSampleIdx * phaseRate) % 1.0
        if (phaseA < 0.0) phaseA += 1.0
        var phaseB = phaseA + 0.5
        if (phaseB >= 1.0) phaseB -= 1.0

        val winA = 0.5 * (1.0 - cos(2.0 * PI * phaseA))
        val winB = 0.5 * (1.0 - cos(2.0 * PI * phaseB))
        val posA = basePos - (phaseA - 0.5) * GRAIN_FRAMES * speed
        val posB = basePos - (phaseB - 0.5) * GRAIN_FRAMES * speed
        val sA = readInterpolated(pcm, posA)
        val sB = readInterpolated(pcm, posB)
        return (sA * winA + sB * winB).toFloat()
    }

    fun mixClipRange(
        clip: Clip,
        pcm: ShortArray,
        timelineStartFrame: Long,
        frameCount: Int,
        mixL: FloatArray,
        mixR: FloatArray,
        eqChain: ClipEqChain,
        sampleRate: Int = SAMPLE_RATE
    ) {
        val clipStartFrame = (clip.startPositionMs * sampleRate.toLong()) / 1000L
        val clipEndFrame = (clip.endPositionMs * sampleRate.toLong()) / 1000L
        val rangeStart = maxOf(0, (clipStartFrame - timelineStartFrame).toInt())
        val rangeEnd = minOf(frameCount, (clipEndFrame - timelineStartFrame).toInt())
        if (rangeStart >= rangeEnd) return

        val cfg = clip.audioConfig
        val eqActive = abs(cfg.bassDb) > 0.1f || abs(cfg.midDb) > 0.1f || abs(cfg.trebleDb) > 0.1f
        if (eqActive) {
            eqChain.ensureCoeffs(cfg.bassDb, cfg.midDb, cfg.trebleDb, sampleRate)
        }
        val pan = cfg.pan.coerceIn(-1f, 1f)
        val gainL = if (pan > 0f) 1f - pan else 1f
        val gainR = if (pan < 0f) 1f + pan else 1f
        val durMs = clip.timelineDurationMs.coerceAtLeast(1L)
        val trimStartSamples = (clip.trimStartMs / 1000.0) * sampleRate.toDouble()
        val speed = clip.speed.coerceIn(0.25f, 4.0f).toDouble()
        val pitchFactor = 2.0.pow(cfg.pitchSemitones.coerceIn(-12f, 12f).toDouble() / 12.0)
        val invRateMs = 1000.0 / sampleRate.toDouble()

        for (i in rangeStart until rangeEnd) {
            val localFrame = (timelineStartFrame + i) - clipStartFrame
            val localMs = (localFrame * invRateMs).toLong().coerceIn(0L, durMs)
            var sample = readClipSample(pcm, trimStartSamples, localFrame.toDouble(), speed, pitchFactor)
            if (eqActive) {
                sample = eqChain.process(sample)
            }
            val env = cfg.evaluateFadeEnvelope(localMs, durMs)
            val vol = clip.evaluateVolumeAt(localMs) * env
            sample *= vol
            if (sample > 0.92f || sample < -0.92f) {
                sample = tanh(sample.toDouble()).toFloat()
            }
            mixL[i] += sample * gainL
            mixR[i] += sample * gainR
        }
    }

    fun softLimit(sample: Float): Float {
        return if (sample > 0.95f || sample < -0.95f) {
            tanh(sample.toDouble()).toFloat()
        } else {
            sample
        }
    }
}
