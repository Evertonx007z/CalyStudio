package com.caly.studio.engine.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import com.caly.studio.engine.shaders.CalyEffectFactory
import java.io.File
import kotlin.math.abs

@UnstableApi
object CalyCompositionBuilder {
    fun buildExportComposition(context: Context, project: CalyProject): Composition? {
        val videoTrack = project.tracks.firstOrNull {
            it.type == TrackType.VIDEO && it.isVisible && it.clips.isNotEmpty()
        } ?: project.tracks.firstOrNull {
            it.type == TrackType.OVERLAY && it.isVisible && it.clips.isNotEmpty()
        } ?: return null

        val targetShortEdge = project.exportSettings.resolution.shortEdgePx
        val sequences = mutableListOf<EditedMediaItemSequence>()

        val sortedVideoClips = videoTrack.clips.sortedBy { it.startPositionMs }
        val hasEnhancedVideoVoice = !videoTrack.isMuted && sortedVideoClips.any { hasActiveEnhancedVoice(it) }
        val videoTrackHasAudio = !videoTrack.isMuted && sortedVideoClips.any {
            !it.isMuted && !hasActiveEnhancedVoice(it) && (it.volume > 0.01f || it.hasVolumeKeyframes) && it.kind != MediaKind.IMAGE
        }
        val videoItems = sortedVideoClips.map { clip ->
            val resolvedClip = if (clip.kind == MediaKind.IMAGE && hasActiveEnhancedImage(clip)) {
                clip.copy(
                    mediaUri = Uri.fromFile(File(clip.imageConfig.enhancedImagePath!!)).toString(),
                    width = clip.imageConfig.outputWidth.takeIf { it > 0 } ?: clip.width,
                    height = clip.imageConfig.outputHeight.takeIf { it > 0 } ?: clip.height
                )
            } else {
                clip
            }
            buildEditedMediaItem(
                clip = resolvedClip,
                sequenceHasAudio = videoTrackHasAudio,
                clipAudioMuted = videoTrack.isMuted || clip.isMuted || hasActiveEnhancedVoice(clip) || (clip.volume <= 0.01f && !clip.hasVolumeKeyframes),
                project = project,
                targetShortEdge = targetShortEdge,
                includeVideo = true
            )
        }
        if (videoItems.isEmpty()) return null
        val videoSeqTypes = if (videoTrackHasAudio) {
            setOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO)
        } else {
            setOf(C.TRACK_TYPE_VIDEO)
        }
        sequences += EditedMediaItemSequence.Builder(videoSeqTypes)
            .addItems(videoItems)
            .build()

        if (hasEnhancedVideoVoice) {
            val voiceSeqBuilder = EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
            var addedVoice = false
            for (clip in sortedVideoClips) {
                if (hasActiveEnhancedVoice(clip) && !clip.isMuted && (clip.volume > 0.01f || clip.hasVolumeKeyframes)) {
                    val enhancedClip = clip.copy(
                        mediaUri = Uri.fromFile(File(clip.audioConfig.enhancedAudioPath!!)).toString()
                    )
                    voiceSeqBuilder.addItem(
                        buildEditedMediaItem(
                            clip = enhancedClip,
                            sequenceHasAudio = true,
                            clipAudioMuted = false,
                            project = project,
                            targetShortEdge = targetShortEdge,
                            includeVideo = false
                        )
                    )
                    addedVoice = true
                } else {
                    voiceSeqBuilder.addGap(clip.timelineDurationMs * 1000L)
                }
            }
            if (addedVoice) {
                sequences += voiceSeqBuilder.build()
            }
        }

        project.tracks
            .filter { it.type == TrackType.AUDIO && !it.isMuted && it.clips.isNotEmpty() }
            .forEach { audioTrack ->
                val activeAudioClips = audioTrack.clips
                    .sortedBy { it.startPositionMs }
                    .filter { !it.isMuted && (it.volume > 0.01f || it.hasVolumeKeyframes) }
                val audioItems = activeAudioClips.map { clip ->
                    val resolvedClip = if (hasActiveEnhancedVoice(clip)) {
                        clip.copy(mediaUri = Uri.fromFile(File(clip.audioConfig.enhancedAudioPath!!)).toString())
                    } else {
                        clip
                    }
                    buildEditedMediaItem(
                        clip = resolvedClip,
                        sequenceHasAudio = true,
                        clipAudioMuted = false,
                        project = project,
                        targetShortEdge = targetShortEdge,
                        includeVideo = false
                    )
                }
                if (audioItems.isNotEmpty()) {
                    sequences += EditedMediaItemSequence.Builder(setOf(C.TRACK_TYPE_AUDIO))
                        .addItems(audioItems)
                        .build()
                }
            }

        val activeOverlayImages = project.tracks
            .filter { it.id != videoTrack.id && it.type == TrackType.OVERLAY && it.isVisible && it.clips.isNotEmpty() }
            .flatMap { it.clips }
            .filter { it.kind == MediaKind.IMAGE }
            .sortedBy { it.startPositionMs }

        val activeTextClips = project.tracks
            .filter { it.type == TrackType.TEXT && it.isVisible && it.clips.isNotEmpty() }
            .flatMap { it.clips }
            .filter { it.kind == MediaKind.TEXT && it.textConfig != null }
            .sortedBy { it.startPositionMs }

        val (outW, outH) = project.aspectRatio.resolveDimensions(targetShortEdge)
        val hasAnyGlEffects = activeOverlayImages.isNotEmpty() || activeTextClips.isNotEmpty() || sortedVideoClips.any { clip ->
            clip.kind == MediaKind.IMAGE ||
                clip.width != outW ||
                clip.height != outH ||
                !clip.transform.isIdentity ||
                !clip.colorGrade.isNeutral ||
                clip.hasAnyKeyframes ||
                abs(clip.speed - 1f) > 0.01f
        }

        val compositionBuilder = Composition.Builder(sequences)
        val overlays = mutableListOf<TextureOverlay>()
        if (activeOverlayImages.isNotEmpty()) {
            overlays += CalyImageOverlay(
                context = context,
                imageClips = activeOverlayImages,
                outWidth = outW,
                outHeight = outH
            )
        }
        if (activeTextClips.isNotEmpty()) {
            overlays += CalyTextOverlay(
                textClips = activeTextClips,
                outWidth = outW,
                outHeight = outH
            )
        }
        if (overlays.isNotEmpty()) {
            compositionBuilder.setEffects(Effects(emptyList(), listOf(OverlayEffect(overlays))))
        }
        if (hasAnyGlEffects) {
            compositionBuilder.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
        }
        return compositionBuilder.build()
    }

    private fun buildEditedMediaItem(
        clip: Clip,
        sequenceHasAudio: Boolean,
        clipAudioMuted: Boolean,
        project: CalyProject,
        targetShortEdge: Int,
        includeVideo: Boolean
    ): EditedMediaItem {
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(clip.mediaUri))
        val isTrimmed = clip.trimStartMs > 0L || clip.trimEndMs < clip.sourceDurationMs - 50L
        if (clip.kind != MediaKind.IMAGE && isTrimmed) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 100L))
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

        if (sequenceHasAudio) {
            val effectiveGain = if (clipAudioMuted) 0f else clip.volume
            val pitch = clip.audioConfig.pitchFactor
            if (abs(clip.speed - 1f) > 0.01f || abs(pitch - 1f) > 0.01f) {
                val sonic = SonicAudioProcessor().apply {
                    setSpeed(clip.speed)
                    setPitch(pitch)
                }
                audioProcessors += sonic
            }
            val cfg = clip.audioConfig
            if (clipAudioMuted || cfg.hasDspActive || cfg.fadeInMs > 0L || cfg.fadeOutMs > 0L || abs(effectiveGain - 1f) > 0.01f || clip.hasVolumeKeyframes) {
                val dsp = CalyAudioDspProcessor(
                    applyFadeEnvelope = !clipAudioMuted,
                    clipDurationMs = clip.timelineDurationMs,
                    volumeEvaluator = if (!clipAudioMuted && clip.hasVolumeKeyframes) {
                        { ms -> clip.evaluateVolumeAt(ms) }
                    } else {
                        null
                    }
                ).apply {
                    updateParameters(
                        bassDb = cfg.bassDb,
                        midDb = cfg.midDb,
                        trebleDb = cfg.trebleDb,
                        pan = cfg.pan,
                        gain = effectiveGain,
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
            .setRemoveAudio(!sequenceHasAudio)
            .setRemoveVideo(!includeVideo)

        if (clip.kind == MediaKind.IMAGE) {
            builder
                .setDurationUs(clip.timelineDurationMs * 1000L)
                .setFrameRate(project.exportSettings.frameRate)
        }

        return builder.build()
    }

    private fun hasActiveEnhancedVoice(clip: Clip): Boolean {
        val cfg = clip.audioConfig
        if (!cfg.voiceEnhanceEnabled || cfg.voiceEnhanceBypassCompare) return false
        val path = cfg.enhancedAudioPath ?: return false
        return File(path).let { it.exists() && it.length() > 44L }
    }

    private fun hasActiveEnhancedImage(clip: Clip): Boolean {
        val cfg = clip.imageConfig
        if (!cfg.enhanceEnabled || cfg.bypassCompare) return false
        val path = cfg.enhancedImagePath ?: return false
        return File(path).let { it.exists() && it.length() > 128L }
    }
}
