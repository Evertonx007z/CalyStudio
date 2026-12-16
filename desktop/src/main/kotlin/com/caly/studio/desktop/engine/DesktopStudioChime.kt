package com.caly.studio.desktop.engine

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object DesktopStudioChime {
    private const val SAMPLE_RATE = 44_100

    fun playVoiceSuccess() {
        playNotes(
            notes = listOf(
                Triple(523.25, 0.0, 0.28),
                Triple(659.25, 0.08, 0.30),
                Triple(783.99, 0.16, 0.36),
                Triple(1046.50, 0.25, 0.48)
            ),
            totalSeconds = 0.85,
            volume = 0.22
        )
    }

    fun playImageSuccess() {
        playNotes(
            notes = listOf(
                Triple(587.33, 0.0, 0.28),
                Triple(739.99, 0.075, 0.30),
                Triple(880.00, 0.15, 0.34),
                Triple(1174.66, 0.225, 0.44),
                Triple(1479.98, 0.30, 0.52)
            ),
            totalSeconds = 0.92,
            volume = 0.20
        )
    }

    private fun playNotes(
        notes: List<Triple<Double, Double, Double>>,
        totalSeconds: Double,
        volume: Double
    ) {
        thread(isDaemon = true, name = "CalyStudioChime") {
            runCatching {
                val totalSamples = (SAMPLE_RATE * totalSeconds).toInt()
                val mix = DoubleArray(totalSamples)
                for ((freq, startSec, durSec) in notes) {
                    val startSample = (startSec * SAMPLE_RATE).toInt()
                    val count = (durSec * SAMPLE_RATE).toInt()
                    for (i in 0 until count) {
                        val idx = startSample + i
                        if (idx >= totalSamples) break
                        val t = i.toDouble() / SAMPLE_RATE
                        val attack = (t / 0.012).coerceIn(0.0, 1.0)
                        val decay = exp(-t * 6.5)
                        val fundamental = sin(2.0 * PI * freq * t)
                        val shimmer = 0.28 * sin(2.0 * PI * freq * 2.0 * t)
                        val bell = 0.10 * sin(2.0 * PI * freq * 3.0 * t)
                        mix[idx] += (fundamental + shimmer + bell) * attack * decay
                    }
                }
                val pcm = ByteArray(totalSamples * 2)
                for (i in 0 until totalSamples) {
                    val clamped = (mix[i] * volume).coerceIn(-0.95, 0.95)
                    val s = (clamped * 32767.0).toInt().toShort()
                    pcm[i * 2] = (s.toInt() and 0xFF).toByte()
                    pcm[i * 2 + 1] = ((s.toInt() ushr 8) and 0xFF).toByte()
                }
                val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, 1, true, false)
                val info = DataLine.Info(SourceDataLine::class.java, format)
                val line = AudioSystem.getLine(info) as SourceDataLine
                line.open(format)
                line.start()
                line.write(pcm, 0, pcm.size)
                line.drain()
                line.close()
            }
        }
    }
}
