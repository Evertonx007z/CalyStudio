package com.caly.studio.engine.media

import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import com.caly.studio.engine.shaders.CalyEffectFactory
import kotlin.math.abs

@UnstableApi
object CalyCompositionBuilder {
    fun buildExportComposition(project: CalyProject): Composition? {
        val videoTrack = project.tracks.firstOrNull {
            it.type == TrackType.VIDEO && it.isVisible && it.clips.isNotEmpty()
        } ?: project.tracks.firstOrNull {
            it.type == TrackType.OVERLAY && it.isVisible && it.clips.isNotEmpty()
        } ?: return null

        val targetShortEdge = project.exportSettings.resolution.shortEdgePx
        val sequences = mutableListOf<EditedMediaItemSequence>()

        val videoItems = videoTrack.clips.sortedBy { it.startPositionMs }.map { clip ->
            buildEditedMediaItem(
                clip = clip,
                trackMuted = videoTrack.isMuted,
                project = project,
                targetShortEdge = targetShortEdge,
                includeVideo = true
            )
        }
        if (videoItems.isEmpty()) return null
        sequences += EditedMediaItemSequence.Builder(videoItems).build()

        project.tracks
            .filter { it.type == TrackType.AUDIO && !it.isMuted && it.clips.isNotEmpty() }
            .forEach { audioTrack ->
                val audioItems = audioTrack.clips.sortedBy { it.startPositionMs }.map { clip ->
                    buildEditedMediaItem(
                        clip = clip,
                        trackMuted = false,
                        project = project,
                        targetShortEdge = targetShortEdge,
                        includeVideo = false
                    )
                }
                if (audioItems.isNotEmpty()) {
                    sequences += EditedMediaItemSequence.Builder(audioItems).build()
                }
            }

        return Composition.Builder(sequences)
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
    }

    private fun buildEditedMediaItem(
        clip: Clip,
        trackMuted: Boolean,
        project: CalyProject,
        targetShortEdge: Int,
        includeVideo: Boolean
    ): EditedMediaItem {
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(clip.mediaUri))
        if (clip.kind != MediaKind.IMAGE) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs)
                    .setEndPositionMs(clip.trimEndMs)
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<AudioProcessor>()

        if (includeVideo) {
            videoEffects += CalyEffectFactory.buildVideoEffects(
                clip = clip,
                aspectRatio = project.aspectRatio,
                targetShortEdgePx = targetShortEdge
            )
            if (abs(clip.speed - 1f) > 0.01f) {
                videoEffects += SpeedChangeEffect(clip.speed)
            }
        }

        val audioMuted = trackMuted || clip.isMuted || clip.volume <= 0.01f
        if (!audioMuted) {
            val pitch = clip.audioConfig.pitchFactor
            if (abs(clip.speed - 1f) > 0.01f || abs(pitch - 1f) > 0.01f) {
                val sonic = SonicAudioProcessor().apply {
                    setSpeed(clip.speed)
                    setPitch(pitch)
                }
                audioProcessors += sonic
            }
            val cfg = clip.audioConfig
            if (cfg.hasDspActive || cfg.fadeInMs > 0L || cfg.fadeOutMs > 0L || abs(clip.volume - 1f) > 0.01f) {
                val dsp = CalyAudioDspProcessor(
                    applyFadeEnvelope = true,
                    clipDurationMs = clip.timelineDurationMs
                ).apply {
                    updateParameters(
                        bassDb = cfg.bassDb,
                        midDb = cfg.midDb,
                        trebleDb = cfg.trebleDb,
                        pan = cfg.pan,
                        gain = clip.volume,
                        fadeInMs = cfg.fadeInMs,
                        fadeOutMs = cfg.fadeOutMs,
                        fadeCurve = cfg.fadeCurve
                    )
                }
                audioProcessors += dsp
            }
        }

        val builder = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setEffects(Effects(audioProcessors, videoEffects))
            .setRemoveAudio(audioMuted)
            .setRemoveVideo(!includeVideo)

        if (clip.kind == MediaKind.IMAGE) {
            builder
                .setDurationUs(clip.timelineDurationMs * 1000L)
                .setFrameRate(project.exportSettings.frameRate)
        }

        return builder.build()
    }
}
