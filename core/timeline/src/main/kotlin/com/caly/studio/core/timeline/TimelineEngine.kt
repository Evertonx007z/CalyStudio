package com.caly.studio.core.timeline

import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.Keyframe
import com.caly.studio.core.model.KeyframeTrack
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.Track
import com.caly.studio.core.model.TrackType
import java.util.UUID
import kotlin.math.abs

data class SnapResult(
    val positionMs: Long,
    val snapGuideMs: Long?
)

data class MoveClipResult(
    val project: CalyProject,
    val snapGuideMs: Long?
)

object TimelineEngine {
    private const val MIN_CLIP_TIMELINE_MS = 150L
    private const val MAX_IMAGE_DURATION_MS = 3_600_000L

    private val trackAccents = listOf(
        0xFF7C4DFFL,
        0xFF00BFA5L,
        0xFFFF6D00L,
        0xFF2979FFL,
        0xFFFF4081L,
        0xFF00C853L
    )

    fun addTrack(project: CalyProject, type: TrackType): CalyProject {
        val sameTypeCount = project.tracks.count { it.type == type } + 1
        val label = when (type) {
            TrackType.VIDEO -> "Video $sameTypeCount"
            TrackType.OVERLAY -> "Overlay $sameTypeCount"
            TrackType.TEXT -> "Texto $sameTypeCount"
            TrackType.AUDIO -> "Audio $sameTypeCount"
            TrackType.ADJUSTMENT -> "FX $sameTypeCount"
        }
        val accent = when (type) {
            TrackType.TEXT -> 0xFFFF4081L
            else -> trackAccents[project.tracks.size % trackAccents.size]
        }
        val newTrack = Track(
            id = "track_${UUID.randomUUID().toString().take(8)}",
            name = label,
            type = type,
            accentColorArgb = accent
        )
        return project.copy(
            tracks = project.tracks + newTrack,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    fun addClip(
        project: CalyProject,
        clip: Clip,
        preferredTrackId: String? = null
    ): CalyProject {
        val compatibleTypes = compatibleTrackTypes(clip.kind)
        val targetTrack = project.tracks.firstOrNull {
            it.id == preferredTrackId && it.type in compatibleTypes && !it.isLocked
        } ?: project.tracks.firstOrNull {
            it.type in compatibleTypes && !it.isLocked
        }

        val workingProject = if (targetTrack == null) {
            addTrack(project, compatibleTypes.first())
        } else {
            project
        }

        val resolvedTrack = workingProject.tracks.first {
            if (targetTrack != null) it.id == targetTrack.id else it.type in compatibleTypes && !it.isLocked
        }

        val desiredStart = if (clip.startPositionMs >= 0L) {
            clip.startPositionMs
        } else {
            resolvedTrack.clips.maxOfOrNull { it.endPositionMs } ?: 0L
        }

        val placedStart = resolveNonOverlappingStart(
            existingClips = resolvedTrack.clips,
            desiredStartMs = desiredStart,
            durationMs = clip.timelineDurationMs,
            rippleMode = workingProject.rippleModeEnabled
        )

        val placedClip = clip.copy(startPositionMs = placedStart)
        val updatedTracks = workingProject.tracks.map { track ->
            if (track.id == resolvedTrack.id) {
                val sorted = (track.clips + placedClip).sortedBy { it.startPositionMs }
                track.copy(clips = if (workingProject.rippleModeEnabled) compactTrack(sorted) else sorted)
            } else {
                track
            }
        }
        return workingProject.copy(
            tracks = updatedTracks,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    fun splitClip(
        project: CalyProject,
        clipId: String,
        playheadMs: Long
    ): CalyProject {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val clip = track.clips.first { it.id == clipId }

        val leftTimelineDuration = playheadMs - clip.startPositionMs
        val rightTimelineDuration = clip.endPositionMs - playheadMs
        if (leftTimelineDuration < MIN_CLIP_TIMELINE_MS || rightTimelineDuration < MIN_CLIP_TIMELINE_MS) {
            return project
        }

        val splitSourceDelta = (leftTimelineDuration * clip.speed).toLong()
        val splitSourceMs = (clip.trimStartMs + splitSourceDelta)
            .coerceIn(clip.trimStartMs + 50L, clip.trimEndMs - 50L)

        val (leftKeyframes, rightKeyframes) = partitionKeyframesOnSplit(clip, leftTimelineDuration)
        val leftClip = clip.copy(
            trimEndMs = splitSourceMs,
            keyframes = leftKeyframes
        )
        val rightClip = clip.copy(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            startPositionMs = leftClip.endPositionMs,
            trimStartMs = splitSourceMs,
            keyframes = rightKeyframes
        )

        val updatedTracks = project.tracks.map { t ->
            if (t.id == track.id) {
                val replaced = t.clips.flatMap { c ->
                    if (c.id == clipId) listOf(leftClip, rightClip) else listOf(c)
                }.sortedBy { it.startPositionMs }
                t.copy(clips = replaced)
            } else {
                t
            }
        }

        return project.copy(
            tracks = updatedTracks,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    fun trimClipStart(
        project: CalyProject,
        clipId: String,
        deltaTimelineMs: Long
    ): CalyProject {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val clip = track.clips.first { it.id == clipId }

        val isStretchable = clip.kind == MediaKind.IMAGE || clip.kind == MediaKind.TEXT
        val maxAdvanceTimeline = clip.timelineDurationMs - MIN_CLIP_TIMELINE_MS
        val maxRetreatBySource = if (isStretchable) {
            (MAX_IMAGE_DURATION_MS - clip.timelineDurationMs).coerceAtLeast(0L)
        } else {
            (clip.trimStartMs / clip.speed).toLong()
        }
        val maxRetreatByTimeline = clip.startPositionMs
        val previousClipEnd = track.clips
            .filter { it.id != clipId && it.endPositionMs <= clip.startPositionMs }
            .maxOfOrNull { it.endPositionMs } ?: 0L
        val maxRetreatByNeighbor = clip.startPositionMs - previousClipEnd

        val allowedMinDelta = -minOf(maxRetreatBySource, maxRetreatByTimeline, maxRetreatByNeighbor)
        val clampedDelta = deltaTimelineMs.coerceIn(allowedMinDelta, maxAdvanceTimeline)
        if (clampedDelta == 0L) return project

        val sourceDelta = (clampedDelta * clip.speed).toLong()
        val newStart = (clip.startPositionMs + clampedDelta).coerceAtLeast(0L)
        val updatedClip = if (isStretchable) {
            val newDur = (clip.timelineDurationMs - clampedDelta).coerceIn(MIN_CLIP_TIMELINE_MS, MAX_IMAGE_DURATION_MS)
            val newTrimEnd = (clip.trimStartMs + (newDur * clip.speed).toLong()).coerceAtLeast(clip.trimStartMs + 50L)
            val shiftedKfs = shiftKeyframesForStartTrim(clip.keyframes, clampedDelta, newDur)
            clip.copy(
                startPositionMs = newStart,
                trimStartMs = 0L,
                trimEndMs = newTrimEnd,
                sourceDurationMs = maxOf(clip.sourceDurationMs, newTrimEnd),
                keyframes = shiftedKfs
            )
        } else {
            val newTrimStart = (clip.trimStartMs + sourceDelta).coerceIn(0L, clip.trimEndMs - 50L)
            val newDur = ((clip.trimEndMs - newTrimStart) / clip.speed).toLong().coerceAtLeast(MIN_CLIP_TIMELINE_MS)
            val shiftedKfs = shiftKeyframesForStartTrim(clip.keyframes, clampedDelta, newDur)
            clip.copy(
                startPositionMs = newStart,
                trimStartMs = newTrimStart,
                keyframes = shiftedKfs
            )
        }

        val updatedTracks = project.tracks.map { t ->
            if (t.id == track.id) {
                val mapped = t.clips.map { if (it.id == clipId) updatedClip else it }
                    .sortedBy { it.startPositionMs }
                t.copy(clips = if (project.rippleModeEnabled) compactTrack(mapped) else mapped)
            } else {
                t
            }
        }
        return project.copy(tracks = updatedTracks, updatedAtEpochMs = System.currentTimeMillis())
    }

    fun trimClipEnd(
        project: CalyProject,
        clipId: String,
        deltaTimelineMs: Long
    ): CalyProject {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val clip = track.clips.first { it.id == clipId }

        val isStretchable = clip.kind == MediaKind.IMAGE || clip.kind == MediaKind.TEXT
        val maxShrink = -(clip.timelineDurationMs - MIN_CLIP_TIMELINE_MS)
        val remainingSourceTimeline = if (isStretchable) {
            (MAX_IMAGE_DURATION_MS - clip.timelineDurationMs).coerceAtLeast(0L)
        } else {
            ((clip.sourceDurationMs - clip.trimEndMs) / clip.speed).toLong()
        }
        val nextClipStart = track.clips
            .filter { it.id != clipId && it.startPositionMs >= clip.endPositionMs }
            .minOfOrNull { it.startPositionMs }
        val maxGrowByNeighbor = if (!project.rippleModeEnabled && nextClipStart != null) {
            nextClipStart - clip.endPositionMs
        } else {
            Long.MAX_VALUE
        }

        val allowedMaxDelta = minOf(remainingSourceTimeline, maxGrowByNeighbor)
        val clampedDelta = deltaTimelineMs.coerceIn(maxShrink, allowedMaxDelta)
        if (clampedDelta == 0L) return project

        val sourceDelta = (clampedDelta * clip.speed).toLong()
        val maxSourceEnd = if (isStretchable) {
            maxOf(clip.sourceDurationMs, clip.trimStartMs + (MAX_IMAGE_DURATION_MS * clip.speed).toLong())
        } else {
            clip.sourceDurationMs
        }
        val newTrimEnd = (clip.trimEndMs + sourceDelta)
            .coerceIn(clip.trimStartMs + 50L, maxSourceEnd)
        val newSourceDur = if (isStretchable) {
            maxOf(clip.sourceDurationMs, newTrimEnd)
        } else {
            clip.sourceDurationMs
        }
        val updatedClip = clip.copy(trimEndMs = newTrimEnd, sourceDurationMs = newSourceDur)
        val actualEndDelta = updatedClip.endPositionMs - clip.endPositionMs

        val updatedTracks = project.tracks.map { t ->
            if (t.id == track.id) {
                val mapped = t.clips.map { c ->
                    when {
                        c.id == clipId -> updatedClip
                        project.rippleModeEnabled && c.startPositionMs >= clip.endPositionMs ->
                            c.copy(startPositionMs = (c.startPositionMs + actualEndDelta).coerceAtLeast(0L))
                        else -> c
                    }
                }.sortedBy { it.startPositionMs }
                t.copy(clips = mapped)
            } else {
                t
            }
        }
        return project.copy(tracks = updatedTracks, updatedAtEpochMs = System.currentTimeMillis())
    }

    fun moveClip(
        project: CalyProject,
        clipId: String,
        targetTrackId: String,
        desiredStartMs: Long,
        playheadMs: Long,
        snapThresholdMs: Long = 160L
    ): MoveClipResult {
        val sourceTrack = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } }
            ?: return MoveClipResult(project, null)
        val clip = sourceTrack.clips.first { it.id == clipId }
        val targetTrack = project.tracks.firstOrNull { it.id == targetTrackId } ?: sourceTrack

        if (sourceTrack.isLocked || targetTrack.isLocked) {
            return MoveClipResult(project, null)
        }
        if (targetTrack.type !in compatibleTrackTypes(clip.kind)) {
            return MoveClipResult(project, null)
        }

        val rawStart = desiredStartMs.coerceAtLeast(0L)
        val snap = if (project.snappingEnabled) {
            findSnapPosition(
                project = project,
                movingClipId = clipId,
                candidateStartMs = rawStart,
                clipDurationMs = clip.timelineDurationMs,
                playheadMs = playheadMs,
                thresholdMs = snapThresholdMs
            )
        } else {
            SnapResult(rawStart, null)
        }

        val otherClipsOnTarget = targetTrack.clips.filter { it.id != clipId }
        val nonOverlappingStart = resolveNonOverlappingStart(
            existingClips = otherClipsOnTarget,
            desiredStartMs = snap.positionMs,
            durationMs = clip.timelineDurationMs,
            rippleMode = false
        )

        val movedClip = clip.copy(startPositionMs = nonOverlappingStart)
        val updatedTracks = project.tracks.map { t ->
            when {
                t.id == sourceTrack.id && t.id == targetTrack.id -> {
                    val list = (otherClipsOnTarget + movedClip).sortedBy { it.startPositionMs }
                    t.copy(clips = if (project.rippleModeEnabled) compactTrack(list) else list)
                }
                t.id == sourceTrack.id -> {
                    val list = t.clips.filter { it.id != clipId }
                    t.copy(clips = if (project.rippleModeEnabled) compactTrack(list) else list)
                }
                t.id == targetTrack.id -> {
                    val list = (t.clips + movedClip).sortedBy { it.startPositionMs }
                    t.copy(clips = if (project.rippleModeEnabled) compactTrack(list) else list)
                }
                else -> t
            }
        }

        return MoveClipResult(
            project = project.copy(tracks = updatedTracks, updatedAtEpochMs = System.currentTimeMillis()),
            snapGuideMs = snap.snapGuideMs
        )
    }

    fun duplicateClip(project: CalyProject, clipId: String): CalyProject {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val original = track.clips.first { it.id == clipId }
        val copy = original.copy(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            startPositionMs = original.endPositionMs
        )
        return addClip(project, copy, preferredTrackId = track.id)
    }

    fun convertVideoToAudio(
        project: CalyProject,
        clipId: String,
        targetAudioTrackId: String,
        desiredStartMs: Long,
        keepOriginalVideoMuted: Boolean
    ): Pair<CalyProject, Clip?> {
        val sourceTrack = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } }
            ?: return project to null
        val original = sourceTrack.clips.first { it.id == clipId }
        if (sourceTrack.isLocked || original.kind != MediaKind.VIDEO) return project to null

        val targetTrack = project.tracks.firstOrNull { it.id == targetAudioTrackId && it.type == TrackType.AUDIO && !it.isLocked }
            ?: project.tracks.firstOrNull { it.type == TrackType.AUDIO && !it.isLocked }
            ?: return project to null

        val audioClipId = if (keepOriginalVideoMuted) {
            "clip_${UUID.randomUUID().toString().take(8)}"
        } else {
            original.id
        }

        val placedStart = resolveNonOverlappingStart(
            existingClips = targetTrack.clips,
            desiredStartMs = desiredStartMs.coerceAtLeast(0L),
            durationMs = original.timelineDurationMs,
            rippleMode = false
        )

        val audioClip = original.copy(
            id = audioClipId,
            kind = MediaKind.AUDIO,
            startPositionMs = placedStart,
            isMuted = false
        )

        val updatedTracks = project.tracks.map { track ->
            when (track.id) {
                sourceTrack.id -> {
                    if (keepOriginalVideoMuted) {
                        track.copy(clips = track.clips.map { if (it.id == clipId) it.copy(isMuted = true) else it })
                    } else {
                        val remaining = track.clips.filter { it.id != clipId }
                        track.copy(clips = if (project.rippleModeEnabled) compactTrack(remaining) else remaining)
                    }
                }
                targetTrack.id -> {
                    val nextClips = (track.clips + audioClip).sortedBy { it.startPositionMs }
                    track.copy(clips = nextClips)
                }
                else -> track
            }
        }

        val updatedProject = project.copy(
            tracks = updatedTracks,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        return updatedProject to audioClip
    }

    fun deleteClip(project: CalyProject, clipId: String): CalyProject {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val removed = track.clips.first { it.id == clipId }
        val updatedTracks = project.tracks.map { t ->
            if (t.id == track.id) {
                val remaining = t.clips.filter { it.id != clipId }.map { c ->
                    if (project.rippleModeEnabled && c.startPositionMs >= removed.endPositionMs) {
                        c.copy(startPositionMs = (c.startPositionMs - removed.timelineDurationMs).coerceAtLeast(0L))
                    } else {
                        c
                    }
                }
                t.copy(clips = remaining)
            } else {
                t
            }
        }
        return project.copy(tracks = updatedTracks, updatedAtEpochMs = System.currentTimeMillis())
    }

    fun updateClip(
        project: CalyProject,
        clipId: String,
        updater: (Clip) -> Clip
    ): CalyProject {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val updatedTracks = project.tracks.map { t ->
            if (t.id == track.id) {
                val mapped = t.clips.map { c -> if (c.id == clipId) updater(c) else c }
                    .sortedBy { it.startPositionMs }
                t.copy(clips = if (project.rippleModeEnabled) compactTrack(mapped) else mapped)
            } else {
                t
            }
        }
        return project.copy(tracks = updatedTracks, updatedAtEpochMs = System.currentTimeMillis())
    }

    fun toggleTrackMute(project: CalyProject, trackId: String): CalyProject =
        project.copy(
            tracks = project.tracks.map { if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it },
            updatedAtEpochMs = System.currentTimeMillis()
        )

    fun toggleTrackLock(project: CalyProject, trackId: String): CalyProject =
        project.copy(
            tracks = project.tracks.map { if (it.id == trackId) it.copy(isLocked = !it.isLocked) else it },
            updatedAtEpochMs = System.currentTimeMillis()
        )

    fun toggleTrackVisibility(project: CalyProject, trackId: String): CalyProject =
        project.copy(
            tracks = project.tracks.map { if (it.id == trackId) it.copy(isVisible = !it.isVisible) else it },
            updatedAtEpochMs = System.currentTimeMillis()
        )

    fun toggleRippleMode(project: CalyProject): CalyProject {
        val next = !project.rippleModeEnabled
        val updatedTracks = if (next) {
            project.tracks.map { track ->
                if (track.type == TrackType.VIDEO) {
                    track.copy(clips = compactTrack(track.clips))
                } else {
                    track
                }
            }
        } else {
            project.tracks
        }
        return project.copy(
            rippleModeEnabled = next,
            tracks = updatedTracks,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    fun toggleSnapping(project: CalyProject): CalyProject =
        project.copy(
            snappingEnabled = !project.snappingEnabled,
            updatedAtEpochMs = System.currentTimeMillis()
        )

    fun setAspectRatio(project: CalyProject, aspectRatio: AspectRatio): CalyProject =
        project.copy(
            aspectRatio = aspectRatio,
            updatedAtEpochMs = System.currentTimeMillis()
        )

    fun setExportSettings(project: CalyProject, settings: ExportSettings): CalyProject =
        project.copy(
            exportSettings = settings,
            updatedAtEpochMs = System.currentTimeMillis()
        )

    fun findClip(project: CalyProject, clipId: String?): Clip? {
        if (clipId == null) return null
        return project.tracks.asSequence().flatMap { it.clips.asSequence() }.firstOrNull { it.id == clipId }
    }

    fun upsertKeyframes(
        project: CalyProject,
        clipId: String,
        localTimeMs: Long,
        values: Map<AnimatableProperty, Float>,
        easing: BezierEasing? = null
    ): CalyProject {
        if (values.isEmpty()) return project
        return updateClip(project, clipId) { clip ->
            upsertKeyframesOnClip(clip, localTimeMs, values, easing)
        }
    }

    fun upsertKeyframesOnClip(
        clip: Clip,
        localTimeMs: Long,
        values: Map<AnimatableProperty, Float>,
        easing: BezierEasing? = null
    ): Clip {
        if (values.isEmpty()) return clip
        val clampedTime = localTimeMs.coerceIn(0L, clip.timelineDurationMs)
        val byProp = clip.keyframes.associateBy { it.property }.toMutableMap()
        values.forEach { (prop, value) ->
            val existingTrack = byProp[prop]
            val list = existingTrack?.keyframes?.toMutableList() ?: mutableListOf()
            val nearIdx = list.indexOfFirst { abs(it.timeOffsetMs - clampedTime) <= KEYFRAME_MERGE_TOLERANCE_MS }
            if (nearIdx >= 0) {
                val prev = list[nearIdx]
                list[nearIdx] = prev.copy(
                    timeOffsetMs = clampedTime,
                    value = value,
                    easing = easing ?: prev.easing
                )
            } else {
                val inheritedEasing = easing ?: clip.activeSegmentEasingAt(clampedTime, setOf(prop))
                list += Keyframe(
                    timeOffsetMs = clampedTime,
                    value = value,
                    easing = inheritedEasing
                )
            }
            byProp[prop] = KeyframeTrack(
                property = prop,
                keyframes = list.sortedBy { it.timeOffsetMs }
            )
        }
        return clip.copy(keyframes = byProp.values.filter { it.keyframes.isNotEmpty() })
    }

    fun toggleKeyframesAt(
        project: CalyProject,
        clipId: String,
        localTimeMs: Long,
        properties: Set<AnimatableProperty>,
        defaultEasing: BezierEasing = BezierEasing.EASE_IN_OUT
    ): CalyProject {
        if (properties.isEmpty()) return project
        return updateClip(project, clipId) { clip ->
            val clampedTime = localTimeMs.coerceIn(0L, clip.timelineDurationMs)
            if (clip.hasKeyframeAt(clampedTime, KEYFRAME_MERGE_TOLERANCE_MS, properties)) {
                deleteKeyframesOnClip(clip, clampedTime, properties)
            } else {
                val captured = properties.associateWith { prop ->
                    clip.evaluatePropertyAt(prop, clampedTime)
                }
                upsertKeyframesOnClip(clip, clampedTime, captured, defaultEasing)
            }
        }
    }

    fun deleteKeyframesAt(
        project: CalyProject,
        clipId: String,
        localTimeMs: Long,
        properties: Set<AnimatableProperty>? = null
    ): CalyProject = updateClip(project, clipId) { clip ->
        deleteKeyframesOnClip(clip, localTimeMs, properties)
    }

    fun updateSegmentEasing(
        project: CalyProject,
        clipId: String,
        localTimeMs: Long,
        easing: BezierEasing,
        properties: Set<AnimatableProperty>? = null
    ): CalyProject = updateClip(project, clipId) { clip ->
        val clampedTime = localTimeMs.coerceIn(0L, clip.timelineDurationMs)
        val updatedTracks = clip.keyframes.map { track ->
            if (properties != null && track.property !in properties) return@map track
            if (track.keyframes.isEmpty()) return@map track
            val sorted = track.keyframes.sortedBy { it.timeOffsetMs }.toMutableList()
            val exactIdx = sorted.indexOfFirst { abs(it.timeOffsetMs - clampedTime) <= KEYFRAME_MERGE_TOLERANCE_MS }
            val targetIdx = when {
                exactIdx >= 0 -> exactIdx
                else -> sorted.indexOfLast { it.timeOffsetMs <= clampedTime }.takeIf { it >= 0 } ?: 0
            }
            sorted[targetIdx] = sorted[targetIdx].copy(easing = easing)
            track.copy(keyframes = sorted)
        }
        clip.copy(keyframes = updatedTracks)
    }

    fun clearKeyframes(
        project: CalyProject,
        clipId: String,
        properties: Set<AnimatableProperty>? = null
    ): CalyProject = updateClip(project, clipId) { clip ->
        if (properties == null) {
            clip.copy(keyframes = emptyList())
        } else {
            clip.copy(keyframes = clip.keyframes.filterNot { it.property in properties })
        }
    }

    fun previousKeyframeMs(
        clip: Clip,
        localTimeMs: Long,
        properties: Set<AnimatableProperty>? = null
    ): Long? {
        val all = clip.allKeyframeTimestampsMs(properties)
        return all.lastOrNull { it < localTimeMs - KEYFRAME_MERGE_TOLERANCE_MS }
    }

    fun nextKeyframeMs(
        clip: Clip,
        localTimeMs: Long,
        properties: Set<AnimatableProperty>? = null
    ): Long? {
        val all = clip.allKeyframeTimestampsMs(properties)
        return all.firstOrNull { it > localTimeMs + KEYFRAME_MERGE_TOLERANCE_MS }
    }

    fun syncAutoKeyframes(
        previous: Clip,
        updated: Clip,
        localTimeMs: Long
    ): Clip {
        if (!previous.hasAnyKeyframes) return updated
        val toUpsert = mutableMapOf<AnimatableProperty, Float>()
        fun checkProp(prop: AnimatableProperty, prevVal: Float, nextVal: Float) {
            val hasTrack = previous.keyframes.any { it.property == prop && it.keyframes.isNotEmpty() }
            if (hasTrack && abs(prevVal - nextVal) > 1e-4f) {
                toUpsert[prop] = nextVal
            }
        }
        val prevT = previous.evaluateTransformAt(localTimeMs)
        val nextT = updated.transform
        checkProp(AnimatableProperty.SCALE, prevT.scale, nextT.scale)
        checkProp(AnimatableProperty.POS_X, prevT.translationX, nextT.translationX)
        checkProp(AnimatableProperty.POS_Y, prevT.translationY, nextT.translationY)
        checkProp(AnimatableProperty.ROTATION, prevT.rotationDegrees, nextT.rotationDegrees)
        checkProp(AnimatableProperty.OPACITY, prevT.opacity, nextT.opacity)

        val prevC = previous.evaluateColorGradeAt(localTimeMs)
        val nextC = updated.colorGrade
        checkProp(AnimatableProperty.EXPOSURE, prevC.exposure, nextC.exposure)
        checkProp(AnimatableProperty.CONTRAST, prevC.contrast, nextC.contrast)
        checkProp(AnimatableProperty.SATURATION, prevC.saturation, nextC.saturation)
        checkProp(AnimatableProperty.TEMPERATURE, prevC.temperature, nextC.temperature)
        checkProp(AnimatableProperty.VIGNETTE, prevC.vignette, nextC.vignette)

        val prevVol = previous.evaluateVolumeAt(localTimeMs)
        checkProp(AnimatableProperty.VOLUME, prevVol, updated.volume)

        return if (toUpsert.isEmpty()) updated else upsertKeyframesOnClip(updated, localTimeMs, toUpsert)
    }

    private fun deleteKeyframesOnClip(
        clip: Clip,
        localTimeMs: Long,
        properties: Set<AnimatableProperty>?
    ): Clip {
        val clampedTime = localTimeMs.coerceIn(0L, clip.timelineDurationMs)
        val updatedTracks = clip.keyframes.mapNotNull { track ->
            if (properties != null && track.property !in properties) return@mapNotNull track
            val filtered = track.keyframes.filterNot { abs(it.timeOffsetMs - clampedTime) <= KEYFRAME_MERGE_TOLERANCE_MS }
            if (filtered.isEmpty()) null else track.copy(keyframes = filtered)
        }
        return clip.copy(keyframes = updatedTracks)
    }

    private fun partitionKeyframesOnSplit(
        clip: Clip,
        splitLocalMs: Long
    ): Pair<List<KeyframeTrack>, List<KeyframeTrack>> {
        if (!clip.hasAnyKeyframes) return emptyList<KeyframeTrack>() to emptyList()
        val leftTracks = mutableListOf<KeyframeTrack>()
        val rightTracks = mutableListOf<KeyframeTrack>()
        clip.keyframes.forEach { track ->
            val sorted = track.keyframes.sortedBy { it.timeOffsetMs }
            if (sorted.isEmpty()) return@forEach
            val leftKfs = sorted.filter { it.timeOffsetMs < splitLocalMs }.toMutableList()
            val rightKfs = sorted
                .filter { it.timeOffsetMs >= splitLocalMs }
                .map { it.copy(timeOffsetMs = (it.timeOffsetMs - splitLocalMs).coerceAtLeast(0L)) }
                .toMutableList()

            val crossesSplit = sorted.first().timeOffsetMs < splitLocalMs && sorted.last().timeOffsetMs > splitLocalMs
            if (crossesSplit) {
                val boundaryVal = track.evaluate(splitLocalMs, clip.basePropertyValue(track.property))
                val prevKf = sorted.lastOrNull { it.timeOffsetMs <= splitLocalMs }
                val boundaryEasing = prevKf?.easing ?: BezierEasing.EASE_IN_OUT
                if (leftKfs.none { abs(it.timeOffsetMs - splitLocalMs) <= 20L }) {
                    leftKfs += Keyframe(splitLocalMs, boundaryVal, boundaryEasing)
                }
                if (rightKfs.none { it.timeOffsetMs <= 20L }) {
                    rightKfs.add(0, Keyframe(0L, boundaryVal, boundaryEasing))
                }
            }
            if (leftKfs.isNotEmpty()) leftTracks += track.copy(keyframes = leftKfs.sortedBy { it.timeOffsetMs })
            if (rightKfs.isNotEmpty()) rightTracks += track.copy(keyframes = rightKfs.sortedBy { it.timeOffsetMs })
        }
        return leftTracks to rightTracks
    }

    private const val KEYFRAME_MERGE_TOLERANCE_MS = 55L

    fun compatibleTrackTypes(kind: MediaKind): List<TrackType> = when (kind) {
        MediaKind.VIDEO -> listOf(TrackType.VIDEO, TrackType.OVERLAY)
        MediaKind.IMAGE -> listOf(TrackType.OVERLAY, TrackType.VIDEO)
        MediaKind.AUDIO -> listOf(TrackType.AUDIO)
        MediaKind.TEXT -> listOf(TrackType.TEXT)
    }

    private fun compactTrack(clips: List<Clip>): List<Clip> {
        var cursor = 0L
        return clips.sortedBy { it.startPositionMs }.map { clip ->
            val compacted = clip.copy(startPositionMs = cursor)
            cursor += compacted.timelineDurationMs
            compacted
        }
    }

    private fun resolveNonOverlappingStart(
        existingClips: List<Clip>,
        desiredStartMs: Long,
        durationMs: Long,
        rippleMode: Boolean
    ): Long {
        if (existingClips.isEmpty()) return desiredStartMs.coerceAtLeast(0L)
        val sorted = existingClips.sortedBy { it.startPositionMs }
        if (rippleMode) {
            return sorted.last().endPositionMs
        }
        var candidate = desiredStartMs.coerceAtLeast(0L)
        for (other in sorted) {
            val candidateEnd = candidate + durationMs
            val overlaps = candidate < other.endPositionMs && candidateEnd > other.startPositionMs
            if (overlaps) {
                candidate = other.endPositionMs
            }
        }
        return candidate
    }

    private fun findSnapPosition(
        project: CalyProject,
        movingClipId: String,
        candidateStartMs: Long,
        clipDurationMs: Long,
        playheadMs: Long,
        thresholdMs: Long
    ): SnapResult {
        val snapTargets = buildList {
            add(0L)
            add(playheadMs)
            project.tracks.forEach { track ->
                track.clips.forEach { c ->
                    if (c.id != movingClipId) {
                        add(c.startPositionMs)
                        add(c.endPositionMs)
                        c.audioConfig.beatMarkersMs.forEach { beatOffset ->
                            val absBeat = c.startPositionMs + beatOffset
                            if (absBeat in c.startPositionMs..c.endPositionMs) {
                                add(absBeat)
                            }
                        }
                    }
                }
            }
        }

        var bestStart = candidateStartMs
        var bestGuide: Long? = null
        var bestDistance = thresholdMs + 1L

        val candidateEnd = candidateStartMs + clipDurationMs
        for (target in snapTargets) {
            val startDist = abs(candidateStartMs - target)
            if (startDist < bestDistance) {
                bestDistance = startDist
                bestStart = target
                bestGuide = target
            }
            val endDist = abs(candidateEnd - target)
            if (endDist < bestDistance && target >= clipDurationMs) {
                bestDistance = endDist
                bestStart = target - clipDurationMs
                bestGuide = target
            }
        }
        return SnapResult(bestStart.coerceAtLeast(0L), bestGuide)
    }

    private fun shiftKeyframesForStartTrim(
        tracks: List<KeyframeTrack>,
        deltaStartMs: Long,
        newDurationMs: Long
    ): List<KeyframeTrack> {
        if (tracks.isEmpty() || deltaStartMs == 0L) return tracks
        return tracks.mapNotNull { track ->
            val shifted = track.keyframes.mapNotNull { kf ->
                val t = kf.timeOffsetMs - deltaStartMs
                if (t in 0L..newDurationMs) kf.copy(timeOffsetMs = t) else null
            }.sortedBy { it.timeOffsetMs }
            if (shifted.isEmpty()) null else track.copy(keyframes = shifted)
        }
    }
}
