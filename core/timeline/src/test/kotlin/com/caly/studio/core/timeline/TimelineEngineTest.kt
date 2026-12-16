package com.caly.studio.core.timeline

import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.CalyProjectSerializer
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.TrackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEngineTest {

    private fun sampleProject(ripple: Boolean = false): CalyProject = CalyProject(
        id = "proj_test",
        name = "Test Edit",
        createdAtEpochMs = 1000L,
        updatedAtEpochMs = 1000L,
        rippleModeEnabled = ripple,
        snappingEnabled = true
    )

    private fun sampleClip(
        id: String = "clip_1",
        startMs: Long = 0L,
        durationMs: Long = 4000L,
        speed: Float = 1f
    ): Clip = Clip(
        id = id,
        mediaUri = "content://media/video/$id",
        displayName = "$id.mp4",
        kind = MediaKind.VIDEO,
        startPositionMs = startMs,
        trimStartMs = 0L,
        trimEndMs = durationMs,
        sourceDurationMs = durationMs,
        speed = speed
    )

    @Test
    fun splitClipRespectsSpeedAndPreservesContinuity() {
        var project = sampleProject()
        project = TimelineEngine.addClip(project, sampleClip(id = "c1", durationMs = 6000L, speed = 2f))
        assertEquals(3000L, project.totalDurationMs)

        project = TimelineEngine.splitClip(project, "c1", 1500L)
        val clips = project.tracks.first().clips
        assertEquals(2, clips.size)
        assertEquals(0L, clips[0].startPositionMs)
        assertEquals(3000L, clips[0].trimEndMs)
        assertEquals(1500L, clips[1].startPositionMs)
        assertEquals(3000L, clips[1].trimStartMs)
        assertEquals(6000L, clips[1].trimEndMs)
    }

    @Test
    fun rippleDeleteClosesGapWhileFreeDeleteKeepsGap() {
        var freeProject = sampleProject(ripple = false)
        freeProject = TimelineEngine.addClip(freeProject, sampleClip(id = "a", startMs = 0L, durationMs = 2000L))
        freeProject = TimelineEngine.addClip(freeProject, sampleClip(id = "b", startMs = 2000L, durationMs = 2000L))
        freeProject = TimelineEngine.deleteClip(freeProject, "a")
        assertEquals(2000L, freeProject.tracks.first().clips.first().startPositionMs)

        var rippleProject = sampleProject(ripple = true)
        rippleProject = TimelineEngine.addClip(rippleProject, sampleClip(id = "a", startMs = 0L, durationMs = 2000L))
        rippleProject = TimelineEngine.addClip(rippleProject, sampleClip(id = "b", startMs = 2000L, durationMs = 2000L))
        rippleProject = TimelineEngine.deleteClip(rippleProject, "a")
        assertEquals(0L, rippleProject.tracks.first().clips.first().startPositionMs)
    }

    @Test
    fun snappingAlignsMovingClipToPlayhead() {
        var project = sampleProject(ripple = false)
        project = TimelineEngine.addClip(project, sampleClip(id = "a", startMs = 0L, durationMs = 2000L))
        val result = TimelineEngine.moveClip(
            project = project,
            clipId = "a",
            targetTrackId = project.tracks.first().id,
            desiredStartMs = 3080L,
            playheadMs = 3000L,
            snapThresholdMs = 150L
        )
        assertEquals(3000L, result.project.tracks.first().clips.first().startPositionMs)
        assertEquals(3000L, result.snapGuideMs)
    }

    @Test
    fun historyUndoRedoRoundTripsCleanly() {
        val base = sampleProject()
        val history = TimelineHistory(base)
        assertFalse(history.canUndo)

        val withClip = TimelineEngine.addClip(base, sampleClip())
        history.commit(withClip)
        assertTrue(history.canUndo)
        assertEquals(1, history.current.clipCount)

        history.undo()
        assertEquals(0, history.current.clipCount)
        assertTrue(history.canRedo)

        history.redo()
        assertEquals(1, history.current.clipCount)
    }

    @Test
    fun serializerAndBezierEasingWorkAccurately() {
        val project = TimelineEngine.addClip(sampleProject(), sampleClip())
        val raw = CalyProjectSerializer.encode(project)
        val decoded = CalyProjectSerializer.decode(raw)
        assertEquals(project.id, decoded.id)
        assertEquals(project.clipCount, decoded.clipCount)

        val mid = BezierEasing.EMPHASIZED.evaluate(0.5f)
        assertTrue(mid in 0.1f..0.99f)
        assertNotNull(decoded.tracks.firstOrNull())
    }

    @Test
    fun convertVideoToAudioSupportsReplaceAndExtractCopy() {
        var project = sampleProject()
        project = TimelineEngine.addClip(project, sampleClip(id = "v1", startMs = 1000L, durationMs = 3000L))
        val audioTrackId = project.tracks.first { it.type == com.caly.studio.core.model.TrackType.AUDIO }.id

        val (extractedProj, extractedClip) = TimelineEngine.convertVideoToAudio(
            project = project,
            clipId = "v1",
            targetAudioTrackId = audioTrackId,
            desiredStartMs = 1000L,
            keepOriginalVideoMuted = true
        )
        assertNotNull(extractedClip)
        assertEquals(MediaKind.AUDIO, extractedClip?.kind)
        assertTrue(extractedProj.tracks.first().clips.first().isMuted)
        assertEquals(1, extractedProj.tracks.first { it.id == audioTrackId }.clips.size)

        val (replacedProj, replacedClip) = TimelineEngine.convertVideoToAudio(
            project = project,
            clipId = "v1",
            targetAudioTrackId = audioTrackId,
            desiredStartMs = 500L,
            keepOriginalVideoMuted = false
        )
        assertNotNull(replacedClip)
        assertEquals(0, replacedProj.tracks.first().clips.size)
        assertEquals(1, replacedProj.tracks.first { it.id == audioTrackId }.clips.size)
        assertEquals(500L, replacedClip?.startPositionMs)
    }

    @Test
    fun keyframesSupportHoldOvershootAutoSyncAndSplit() {
        var project = sampleProject()
        project = TimelineEngine.addClip(project, sampleClip("k1", 0L, 4_000L))

        project = TimelineEngine.upsertKeyframes(
            project = project,
            clipId = "k1",
            localTimeMs = 0L,
            values = mapOf(AnimatableProperty.SCALE to 1f),
            easing = BezierEasing.OVERSHOOT
        )
        project = TimelineEngine.upsertKeyframes(
            project = project,
            clipId = "k1",
            localTimeMs = 2_000L,
            values = mapOf(AnimatableProperty.SCALE to 2f),
            easing = BezierEasing.HOLD
        )
        project = TimelineEngine.upsertKeyframes(
            project = project,
            clipId = "k1",
            localTimeMs = 4_000L,
            values = mapOf(AnimatableProperty.SCALE to 1f)
        )

        val clip = TimelineEngine.findClip(project, "k1")!!
        val midOvershoot = clip.evaluateTransformAt(1_200L).scale
        assertTrue(midOvershoot > 1.5f)
        assertEquals(2f, clip.evaluateTransformAt(3_500L).scale, 0.001f)
        assertEquals(1f, clip.evaluateTransformAt(4_000L).scale, 0.001f)

        val splitProject = TimelineEngine.splitClip(project, "k1", 1_000L)
        val clips = splitProject.tracks.first().clips
        assertEquals(2, clips.size)
        assertTrue(clips[0].hasTransformKeyframes)
        assertTrue(clips[1].hasTransformKeyframes)
        assertEquals(
            clips[0].evaluateTransformAt(1_000L).scale,
            clips[1].evaluateTransformAt(0L).scale,
            0.02f
        )
    }

    @Test
    fun imageClipCanBeStretchedArbitrarilyInBothDirections() {
        var project = sampleProject()
        val img = Clip(
            id = "img1",
            mediaUri = "content://media/logo.png",
            displayName = "logo.png",
            kind = MediaKind.IMAGE,
            startPositionMs = 2_000L,
            sourceDurationMs = 5_000L,
            trimStartMs = 0L,
            trimEndMs = 5_000L
        )
        project = TimelineEngine.addClip(project, img, preferredTrackId = "o1")
        project = TimelineEngine.upsertKeyframes(
            project = project,
            clipId = "img1",
            localTimeMs = 1_000L,
            values = mapOf(AnimatableProperty.SCALE to 1.4f)
        )

        project = TimelineEngine.trimClipEnd(project, "img1", 20_000L)
        val stretchedRight = TimelineEngine.findClip(project, "img1")!!
        assertEquals(25_000L, stretchedRight.timelineDurationMs)
        assertTrue(stretchedRight.sourceDurationMs >= 25_000L)

        project = TimelineEngine.trimClipStart(project, "img1", -1_500L)
        val stretchedBoth = TimelineEngine.findClip(project, "img1")!!
        assertEquals(500L, stretchedBoth.startPositionMs)
        assertEquals(26_500L, stretchedBoth.timelineDurationMs)
        assertEquals(listOf(2_500L), stretchedBoth.allKeyframeTimestampsMs())
    }

    @Test
    fun exportSizeEstimateScalesWithResolutionFpsAndCodec() {
        val base1080p30 = com.caly.studio.core.model.ExportSettings(
            resolution = com.caly.studio.core.model.ExportResolution.FHD_1080P,
            frameRate = 30,
            codec = com.caly.studio.core.model.ExportCodec.H264,
            bitrateMbps = 12
        )
        val hd720p24 = base1080p30.withAdaptedBitrate(
            resolution = com.caly.studio.core.model.ExportResolution.HD_720P,
            frameRate = 24
        )
        val uhd4k60 = base1080p30.withAdaptedBitrate(
            resolution = com.caly.studio.core.model.ExportResolution.UHD_4K,
            frameRate = 60
        )
        val uhd4k60Hevc = uhd4k60.withAdaptedBitrate(
            codec = com.caly.studio.core.model.ExportCodec.HEVC
        )

        val size720 = hd720p24.estimateSizeMb(31_100L)
        val size1080 = base1080p30.estimateSizeMb(31_100L)
        val size4k = uhd4k60.estimateSizeMb(31_100L)
        val size4kHevc = uhd4k60Hevc.estimateSizeMb(31_100L)

        assertTrue(size720 < size1080)
        assertTrue(size1080 < size4k)
        assertTrue(size4kHevc < size4k)
    }

    @Test
    fun textClipCreatesTrackStretchesSplitsAndAppliesPresets() {
        var project = sampleProject()
        val textCfg = com.caly.studio.core.model.ClipTextConfig(text = "CalyStudio Pro")
            .withPreset(com.caly.studio.core.model.TextStylePreset.NEON_CYBER)
        assertEquals("CalyStudio Pro", textCfg.text)
        assertEquals("CALYSTUDIO PRO", textCfg.resolvedDisplayText)
        assertTrue(textCfg.glowEnabled)
        assertTrue(textCfg.useGradient)

        val clip = Clip(
            id = "txt1",
            mediaUri = "caly://text/txt1",
            displayName = textCfg.text,
            kind = MediaKind.TEXT,
            startPositionMs = 1_000L,
            trimStartMs = 0L,
            trimEndMs = 3_000L,
            sourceDurationMs = 3_000L,
            textConfig = textCfg
        )
        project = TimelineEngine.addClip(project, clip)
        assertTrue(project.tracks.any { it.type == TrackType.TEXT })

        project = TimelineEngine.trimClipEnd(project, "txt1", 12_000L)
        val stretched = TimelineEngine.findClip(project, "txt1")!!
        assertEquals(15_000L, stretched.timelineDurationMs)

        project = TimelineEngine.splitClip(project, "txt1", 6_000L)
        val textClips = project.tracks.first { it.type == TrackType.TEXT }.clips
        assertEquals(2, textClips.size)
        assertEquals("CalyStudio Pro", textClips[0].textConfig?.text)
        assertEquals("CalyStudio Pro", textClips[1].textConfig?.text)
    }

    @Test
    fun imageAiConfigSerializesAndPreservesAcrossSplitAndDuplicate() {
        var project = sampleProject()
        val imgCfg = com.caly.studio.core.model.ClipImageConfig(
            enhanceEnabled = true,
            enhanceModel = com.caly.studio.core.model.ImageEnhanceModel.ULTRA_PLKSR,
            enhancePreset = com.caly.studio.core.model.ImageEnhancePreset.PORTRAIT,
            scaleFactor = com.caly.studio.core.model.ImageScaleFactor.X4,
            enhanceStrength = 0.82f,
            bypassCompare = false,
            enhancedImagePath = "/cache/img1_enhanced.png",
            sourceWidth = 720,
            sourceHeight = 1280,
            outputWidth = 2160,
            outputHeight = 3840
        )
        val img = Clip(
            id = "img_ai_1",
            mediaUri = "content://media/photo.png",
            displayName = "photo.png",
            kind = MediaKind.IMAGE,
            startPositionMs = 0L,
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            sourceDurationMs = 4_000L,
            imageConfig = imgCfg,
            width = 720,
            height = 1280
        )
        project = TimelineEngine.addClip(project, img)
        val encoded = CalyProjectSerializer.encode(project)
        val decoded = CalyProjectSerializer.decode(encoded)
        val restored = TimelineEngine.findClip(decoded, "img_ai_1")!!
        assertTrue(restored.imageConfig.enhanceEnabled)
        assertEquals(com.caly.studio.core.model.ImageEnhanceModel.ULTRA_PLKSR, restored.imageConfig.enhanceModel)
        assertEquals(com.caly.studio.core.model.ImageScaleFactor.X4, restored.imageConfig.scaleFactor)
        assertEquals(2160, restored.imageConfig.outputWidth)

        val split = TimelineEngine.splitClip(decoded, "img_ai_1", 2_000L)
        val splitClips = split.tracks.first { t -> t.clips.any { it.id == "img_ai_1" } }.clips
        assertEquals(2, splitClips.size)
        assertTrue(splitClips[0].imageConfig.enhanceEnabled)
        assertTrue(splitClips[1].imageConfig.enhanceEnabled)
        assertEquals("/cache/img1_enhanced.png", splitClips[1].imageConfig.enhancedImagePath)
    }
}
