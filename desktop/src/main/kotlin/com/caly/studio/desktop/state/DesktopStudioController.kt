package com.caly.studio.desktop.state

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.skia.Image as SkiaImage
import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.AudioEqPreset
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipAudioConfig
import com.caly.studio.core.model.ClipColorGrade
import com.caly.studio.core.model.ClipImageConfig
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.ClipTransform
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.FadeCurve
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.StudioPreferences
import com.caly.studio.core.model.TextStylePreset
import com.caly.studio.core.model.TrackType
import com.caly.studio.core.model.VideoScaleMode
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.core.timeline.TimelineEngine
import com.caly.studio.core.timeline.TimelineHistory
import com.caly.studio.engine.nativecore.CalyNativeEngine
import com.caly.studio.desktop.engine.DesktopExportEngine
import com.caly.studio.desktop.engine.DesktopExportProgress
import com.caly.studio.desktop.engine.DesktopHardwareCapabilities
import com.caly.studio.desktop.engine.DesktopHardwareDetector
import com.caly.studio.desktop.engine.DesktopImageAiEngine
import com.caly.studio.desktop.engine.DesktopImageAiProgress
import com.caly.studio.desktop.engine.DesktopImageAiStage
import com.caly.studio.desktop.engine.DesktopMediaProbe
import com.caly.studio.desktop.engine.DesktopPaths
import com.caly.studio.desktop.engine.DesktopPreferencesRepository
import com.caly.studio.desktop.engine.DesktopProbedMedia
import com.caly.studio.desktop.engine.DesktopProjectRepository
import com.caly.studio.desktop.engine.DesktopStudioChime
import com.caly.studio.desktop.engine.DesktopVideoEngine
import com.caly.studio.desktop.engine.DesktopAudioDsp
import com.caly.studio.desktop.engine.DesktopVoiceAiEngine
import com.caly.studio.desktop.engine.DesktopVoiceAiProgress
import com.caly.studio.desktop.engine.DesktopVoiceAiStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class DesktopBrowserTab(val label: String) {
    MEDIA("Mídia"),
    AUDIO("Áudio"),
    TEXT("Texto"),
    AI("IA Studio")
}

enum class DesktopInspectorTab(val label: String) {
    TRANSFORM("Transformar"),
    COLOR("Cor"),
    SPEED("Velocidade"),
    KEYFRAMES("Animação"),
    AUDIO("Áudio"),
    TEXT("Texto"),
    VOICE_AI("Voz IA"),
    IMAGE_AI("Foto IA")
}

data class DesktopSplitEffectEvent(
    val id: Long,
    val trackId: String,
    val splitPositionMs: Long
)

data class DesktopDeleteEffectEvent(
    val id: Long,
    val trackId: String,
    val startPositionMs: Long,
    val durationMs: Long,
    val accentColorArgb: Long
)

data class DesktopAudioMorphEffectEvent(
    val id: Long,
    val trackId: String,
    val startPositionMs: Long,
    val durationMs: Long,
    val fromColorArgb: Long,
    val toColorArgb: Long
)

data class DesktopStudioState(
    val projects: List<CalyProject> = emptyList(),
    val projectCovers: Map<String, ImageBitmap> = emptyMap(),
    val activeProject: CalyProject? = null,
    val preferences: StudioPreferences = StudioPreferences(),
    val hardware: DesktopHardwareCapabilities = DesktopHardwareDetector.detect(),
    val mediaBin: List<DesktopProbedMedia> = emptyList(),
    val mediaBinThumbnails: Map<String, ImageBitmap> = emptyMap(),
    val selectedClipId: String? = null,
    val browserTab: DesktopBrowserTab = DesktopBrowserTab.MEDIA,
    val inspectorTab: DesktopInspectorTab = DesktopInspectorTab.TRANSFORM,
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val pixelsPerSecond: Float = 96f,
    val showSafeGuides: Boolean = false,
    val previewZoom: Float = 1f,
    val snapGuideMs: Long? = null,
    val splitEffect: DesktopSplitEffectEvent? = null,
    val deleteEffect: DesktopDeleteEffectEvent? = null,
    val audioMorphEffect: DesktopAudioMorphEffectEvent? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeVisualFrames: Map<String, ImageBitmap> = emptyMap(),
    val clipThumbnails: Map<String, List<ImageBitmap>> = emptyMap(),
    val clipWaveforms: Map<String, FloatArray> = emptyMap(),
    val voiceAiProgress: DesktopVoiceAiProgress = DesktopVoiceAiProgress(),
    val voiceAiCelebrationClipId: String? = null,
    val imageAiProgress: DesktopImageAiProgress = DesktopImageAiProgress(),
    val imageAiCelebrationClipId: String? = null,
    val imageCompareClipId: String? = null,
    val showExportDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val isTextInputFocused: Boolean = false,
    val isDetectingBeats: Boolean = false,
    val modelCacheVersion: Int = 0,
    val exportProgress: DesktopExportProgress = DesktopExportProgress(),
    val statusToast: String? = null
) {
    val selectedClip: Clip?
        get() = activeProject?.let { TimelineEngine.findClip(it, selectedClipId) }
}

data class LivePreviewSnapshot(
    val playheadMs: Long = 0L,
    val frames: Map<String, SkiaImage> = emptyMap()
)

class DesktopStudioController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val projectRepo = DesktopProjectRepository()
    private val prefsRepo = DesktopPreferencesRepository()
    val videoEngine = DesktopVideoEngine()
    private var history: TimelineHistory? = null

    private val _state = MutableStateFlow(
        prefsRepo.load().let { loadedPrefs ->
            DesktopStudioState(
                preferences = loadedPrefs,
                showSafeGuides = loadedPrefs.showSafeGuides,
                hardware = DesktopHardwareDetector.detect()
            )
        }
    )
    val state: StateFlow<DesktopStudioState> = _state.asStateFlow()

    private val _livePlayheadMs = MutableStateFlow(0L)
    val livePlayheadMs: StateFlow<Long> = _livePlayheadMs.asStateFlow()

    private val _liveVisualFrames = MutableStateFlow<Map<String, SkiaImage>>(emptyMap())
    val liveVisualFrames: StateFlow<Map<String, SkiaImage>> = _liveVisualFrames.asStateFlow()

    private val _livePreview = MutableStateFlow(LivePreviewSnapshot())
    val livePreview: StateFlow<LivePreviewSnapshot> = _livePreview.asStateFlow()

    private val historyLock = Any()
    private var transientSnapshot: CalyProject? = null

    private var playbackJob: Job? = null
    private var frameDecodeJob: Job? = null
    private var saveJob: Job? = null
    private var voiceAiJob: Job? = null
    private var voiceRemasterJob: Job? = null
    private var imageAiJob: Job? = null
    private var imageRemasterJob: Job? = null
    private var beatDetectJob: Job? = null
    private var exportJob: Job? = null
    private var toastJob: Job? = null

    init {
        refreshProjects()
    }

    fun refreshProjects() {
        scope.launch {
            val list = projectRepo.listProjects()
            _state.update { it.copy(projects = list) }
            list.forEach { proj ->
                val firstVisual = proj.tracks.asSequence()
                    .flatMap { it.clips.asSequence() }
                    .firstOrNull { (it.kind == MediaKind.VIDEO || it.kind == MediaKind.IMAGE) && it.mediaUri.isNotBlank() }
                if (firstVisual != null && !_state.value.projectCovers.containsKey(proj.id)) {
                    scope.launch {
                        val cover = if (firstVisual.kind == MediaKind.IMAGE) {
                            videoEngine.getCachedImageBitmap(videoEngine.resolveEffectiveImagePath(firstVisual))
                        } else {
                            DesktopMediaProbe.extractThumbnailStrip(firstVisual.mediaUri, firstVisual.trimStartMs, firstVisual.trimEndMs, 1).firstOrNull()
                        }
                        if (cover != null) {
                            _state.update { st -> st.copy(projectCovers = st.projectCovers + (proj.id to cover)) }
                        }
                    }
                }
            }
        }
    }

    fun quickCreateProjectFromFiles(files: List<File>) {
        val valid = files.filter { it.exists() && it.isFile }
        if (valid.isEmpty()) return
        val caly = valid.firstOrNull { it.extension.equals("caly", ignoreCase = true) }
        if (caly != null) {
            importCalyFile(caly)
            return
        }
        scope.launch {
            val firstProbed = DesktopMediaProbe.probe(valid.first())
            val ratio = if (firstProbed.kind == MediaKind.VIDEO || firstProbed.kind == MediaKind.IMAGE) {
                AspectRatio.fromDimensions(firstProbed.width, firstProbed.height)
            } else {
                AspectRatio.LANDSCAPE_16_9
            }
            val title = valid.first().nameWithoutExtension.take(28).ifBlank { "Edição Rápida" }
            val created = projectRepo.createProject(title, ratio, 60, ExportResolution.FHD_1080P)
            refreshProjects()
            openProject(created)
            importFiles(valid, autoAddToTimeline = true)
        }
    }

    fun clearSplitEffect() {
        _state.update { it.copy(splitEffect = null) }
    }

    fun clearDeleteEffect() {
        _state.update { it.copy(deleteEffect = null) }
    }

    fun clearAudioMorphEffect() {
        _state.update { it.copy(audioMorphEffect = null) }
    }

    fun createAndOpenProject(
        name: String,
        aspectRatio: AspectRatio,
        frameRate: Int,
        resolution: ExportResolution
    ) {
        scope.launch {
            val created = projectRepo.createProject(name, aspectRatio, frameRate, resolution)
            refreshProjects()
            openProject(created)
        }
    }

    fun openProject(project: CalyProject) {
        stopPlayback()
        val h = TimelineHistory(project).also { history = it }
        val firstClip = project.tracks.firstOrNull()?.clips?.firstOrNull()
        _livePlayheadMs.value = 0L
        _liveVisualFrames.value = emptyMap()
        _livePreview.value = LivePreviewSnapshot()
        _state.update {
            it.copy(
                activeProject = project,
                selectedClipId = firstClip?.id,
                playheadMs = 0L,
                canUndo = h.canUndo,
                canRedo = h.canRedo,
                inspectorTab = defaultInspectorTabFor(firstClip),
                mediaBin = extractBinFromProject(project)
            )
        }
        rebuildProjectAssets(project)
        refreshPreviewFrames(0L, streaming = false)
        healStaleVideoClips(project)
    }

    private fun healStaleVideoClips(project: CalyProject) {
        scope.launch {
            val staleClips = project.tracks.asSequence()
                .flatMap { it.clips.asSequence() }
                .filter { it.kind == MediaKind.VIDEO && it.sourceDurationMs == 4_000L && it.mediaUri.isNotBlank() }
                .toList()
            if (staleClips.isEmpty()) return@launch
            for (clip in staleClips) {
                val file = DesktopMediaProbe.resolveLocalFile(clip.mediaUri)
                if (!file.exists()) continue
                val probed = DesktopMediaProbe.probe(file, MediaKind.VIDEO)
                if (probed.durationMs != clip.sourceDurationMs || probed.width != clip.width || probed.height != clip.height) {
                    mutateProject(recordHistory = false) { p ->
                        TimelineEngine.updateClip(p, clip.id) { c ->
                            c.copy(
                                sourceDurationMs = probed.durationMs,
                                trimEndMs = if (c.trimEndMs == 4_000L) probed.durationMs else c.trimEndMs.coerceAtMost(probed.durationMs),
                                width = probed.width,
                                height = probed.height
                            )
                        }
                    }
                    _state.update { st ->
                        val updatedBin = st.mediaBin.map { m -> if (m.path == probed.path) probed else m }
                        st.copy(mediaBin = updatedBin)
                    }
                    val strip = DesktopMediaProbe.extractThumbnailStrip(probed.path, 0L, probed.durationMs, 1)
                    strip.firstOrNull()?.let { bmp ->
                        _state.update { st -> st.copy(mediaBinThumbnails = st.mediaBinThumbnails + (probed.path to bmp)) }
                    }
                    TimelineEngine.findClip(_state.value.activeProject ?: return@launch, clip.id)?.let { updated ->
                        loadAssetsForClip(updated)
                    }
                    refreshPreviewFrames(_state.value.playheadMs, streaming = false)
                }
            }
        }
    }

    fun closeProjectToHome() {
        stopPlayback()
        val current = _state.value.activeProject
        if (current != null) {
            scope.launch {
                projectRepo.saveProject(current)
                refreshProjects()
            }
        }
        _state.update {
            it.copy(
                activeProject = null,
                selectedClipId = null,
                isPlaying = false,
                imageCompareClipId = null,
                showExportDialog = false
            )
        }
    }

    fun deleteProject(projectId: String) {
        scope.launch {
            projectRepo.deleteProject(projectId)
            refreshProjects()
        }
    }

    fun duplicateProject(project: CalyProject) {
        scope.launch {
            projectRepo.duplicateProject(project)
            refreshProjects()
            showToast("Projeto duplicado")
        }
    }

    fun importCalyFile(file: File) {
        scope.launch {
            val imported = projectRepo.importProjectFile(file)
            if (imported != null) {
                refreshProjects()
                openProject(imported)
                showToast("Projeto ${imported.name} importado")
            } else {
                showToast("Arquivo .caly inválido")
            }
        }
    }

    fun exportCalyFile(project: CalyProject, destFile: File) {
        scope.launch {
            val ok = projectRepo.exportProjectFile(project, destFile)
            showToast(if (ok) "Projeto salvo em ${destFile.name}" else "Erro ao salvar arquivo .caly")
        }
    }

    fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        val next = transform(_state.value.preferences)
        _state.update { it.copy(preferences = next) }
        scope.launch { prefsRepo.save(next) }
    }

    fun setBrowserTab(tab: DesktopBrowserTab) {
        _state.update { it.copy(browserTab = tab) }
    }

    fun setInspectorTab(tab: DesktopInspectorTab) {
        _state.update { it.copy(inspectorTab = tab) }
    }

    fun setShowSettingsDialog(show: Boolean) {
        _state.update { it.copy(showSettingsDialog = show) }
    }

    fun setShowExportDialog(show: Boolean) {
        _state.update { it.copy(showExportDialog = show) }
    }

    fun setTextInputFocused(focused: Boolean) {
        _state.update { it.copy(isTextInputFocused = focused) }
    }

    fun toggleSafeGuides() {
        val nextShow = !_state.value.showSafeGuides
        _state.update { it.copy(showSafeGuides = nextShow) }
        updatePreferences { it.copy(showSafeGuides = nextShow) }
    }

    fun beginTransientEdit() {
        synchronized(historyLock) {
            if (transientSnapshot == null) {
                transientSnapshot = _state.value.activeProject
            }
        }
    }

    fun commitTransientEdit() {
        synchronized(historyLock) {
            val before = transientSnapshot ?: return
            transientSnapshot = null
            val current = _state.value.activeProject ?: return
            if (before == current) return
            val h = history ?: return
            h.replaceCurrent(before)
            h.commit(current)
            _state.update {
                it.copy(
                    canUndo = h.canUndo,
                    canRedo = h.canRedo
                )
            }
            scheduleAutosave(current)
        }
    }

    fun createProjectAndImport(
        name: String,
        ratio: AspectRatio,
        fps: Int,
        res: ExportResolution,
        files: List<File>
    ) {
        scope.launch {
            val created = projectRepo.createProject(name, ratio, fps, res)
            refreshProjects()
            openProject(created)
            if (files.isNotEmpty()) {
                importFiles(files, autoAddToTimeline = true)
            }
        }
    }

    fun setPreviewZoom(zoom: Float) {
        _state.update { it.copy(previewZoom = zoom.coerceIn(0.4f, 2.5f)) }
    }

    fun setTimelineZoom(pps: Float) {
        _state.update { it.copy(pixelsPerSecond = pps.coerceIn(24f, 320f)) }
    }

    fun selectClip(clipId: String?) {
        val clip = _state.value.activeProject?.let { TimelineEngine.findClip(it, clipId) }
        _state.update {
            it.copy(
                selectedClipId = clipId,
                inspectorTab = resolveInspectorTabFor(clip, it.inspectorTab)
            )
        }
    }

    fun importFiles(files: List<File>, autoAddToTimeline: Boolean = true, preferredTrackType: TrackType? = null) {
        if (files.isEmpty()) return
        scope.launch {
            val added = mutableListOf<DesktopProbedMedia>()
            for (file in files) {
                if (!file.exists() || !file.isFile) continue
                val probed = DesktopMediaProbe.probe(file)
                added += probed
                if (probed.kind == MediaKind.IMAGE) {
                    videoEngine.getCachedImageBitmap(probed.path)?.let { bmp ->
                        _state.update { st -> st.copy(mediaBinThumbnails = st.mediaBinThumbnails + (probed.path to bmp)) }
                    }
                } else if (probed.kind == MediaKind.VIDEO) {
                    val strip = DesktopMediaProbe.extractThumbnailStrip(probed.path, 0L, probed.durationMs, 1)
                    strip.firstOrNull()?.let { bmp ->
                        _state.update { st -> st.copy(mediaBinThumbnails = st.mediaBinThumbnails + (probed.path to bmp)) }
                    }
                }
            }
            if (added.isEmpty()) return@launch
            _state.update { st ->
                val existing = st.mediaBin.associateBy { it.path }.toMutableMap()
                added.forEach { existing[it.path] = it }
                st.copy(mediaBin = existing.values.toList())
            }
            if (autoAddToTimeline) {
                added.forEach { probed ->
                    addProbedMediaToTimeline(probed, preferredTrackType)
                }
            }
            showToast("${added.size} arquivo(s) importado(s)")
        }
    }

    fun addProbedMediaToTimeline(
        probed: DesktopProbedMedia,
        preferredTrackType: TrackType? = null,
        atPlayhead: Boolean = false
    ) {
        val project = _state.value.activeProject ?: return
        val preferredTrackId = when {
            preferredTrackType != null -> project.tracks.firstOrNull { it.type == preferredTrackType && !it.isLocked }?.id
            probed.kind == MediaKind.IMAGE -> project.tracks.firstOrNull { it.type == TrackType.OVERLAY && !it.isLocked }?.id
            probed.kind == MediaKind.AUDIO -> project.tracks.firstOrNull { it.type == TrackType.AUDIO && !it.isLocked }?.id
            else -> project.tracks.firstOrNull { it.type == TrackType.VIDEO && !it.isLocked }?.id
        }
        val startMs = if (atPlayhead) _state.value.playheadMs else -1L
        val clip = DesktopMediaProbe.toClip(probed, startPositionMs = startMs)
        mutateProject { p -> TimelineEngine.addClip(p, clip, preferredTrackId) }
        selectClip(clip.id)
        loadAssetsForClip(clip)
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun addTextClip(preset: TextStylePreset = TextStylePreset.VIRAL_BOLD, initialText: String = "CalyStudio") {
        val project = _state.value.activeProject ?: return
        val textConfig = ClipTextConfig(text = initialText).withPreset(preset)
        val clip = Clip(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            mediaUri = "",
            displayName = initialText.take(24),
            kind = MediaKind.TEXT,
            startPositionMs = _state.value.playheadMs,
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            sourceDurationMs = 4_000L,
            textConfig = textConfig
        )
        val textTrackId = project.tracks.firstOrNull { it.type == TrackType.TEXT && !it.isLocked }?.id
        mutateProject { p -> TimelineEngine.addClip(p, clip, textTrackId) }
        _state.update {
            it.copy(
                selectedClipId = clip.id,
                inspectorTab = DesktopInspectorTab.TEXT
            )
        }
    }

    fun addTrack(type: TrackType) {
        mutateProject { TimelineEngine.addTrack(it, type) }
    }

    fun toggleTrackMute(trackId: String) {
        mutateProject { TimelineEngine.toggleTrackMute(it, trackId) }
    }

    fun toggleTrackLock(trackId: String) {
        mutateProject { TimelineEngine.toggleTrackLock(it, trackId) }
    }

    fun toggleTrackVisibility(trackId: String) {
        mutateProject { TimelineEngine.toggleTrackVisibility(it, trackId) }
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun toggleSnapping() {
        mutateProject { TimelineEngine.toggleSnapping(it) }
    }

    fun toggleRippleMode() {
        mutateProject { TimelineEngine.toggleRippleMode(it) }
    }

    fun setAspectRatio(ratio: AspectRatio) {
        mutateProject { TimelineEngine.setAspectRatio(it, ratio) }
    }

    fun setExportSettings(settings: ExportSettings) {
        mutateProject(recordHistory = false) { TimelineEngine.setExportSettings(it, settings) }
    }

    fun splitSelectedAtPlayhead() {
        val project = _state.value.activeProject ?: return
        val clipId = _state.value.selectedClipId ?: findClipUnderPlayhead()?.id ?: return
        val pos = _livePlayheadMs.value
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } }
        val beforeIds = project.tracks.flatMap { it.clips }.map { it.id }.toSet()
        mutateProject { TimelineEngine.splitClip(it, clipId, pos) }
        val afterProject = _state.value.activeProject
        val newClips = afterProject?.tracks?.flatMap { it.clips }?.filter { it.id !in beforeIds }.orEmpty()
        if (newClips.isNotEmpty() && track != null) {
            newClips.forEach { loadAssetsForClip(it) }
            _state.update {
                it.copy(
                    splitEffect = DesktopSplitEffectEvent(
                        id = System.nanoTime(),
                        trackId = track.id,
                        splitPositionMs = pos
                    )
                )
            }
        }
        refreshPreviewFrames(pos, streaming = false)
    }

    fun duplicateSelectedClip() {
        val project = _state.value.activeProject ?: return
        val clipId = _state.value.selectedClipId ?: return
        val beforeIds = project.tracks.flatMap { it.clips }.map { it.id }.toSet()
        mutateProject { TimelineEngine.duplicateClip(it, clipId) }
        val newClips = _state.value.activeProject?.tracks?.flatMap { it.clips }?.filter { it.id !in beforeIds }.orEmpty()
        newClips.forEach { loadAssetsForClip(it) }
        newClips.firstOrNull()?.let { selectClip(it.id) }
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun deleteSelectedClip() {
        val project = _state.value.activeProject ?: return
        val clipId = _state.value.selectedClipId ?: return
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } }
        val clip = track?.clips?.firstOrNull { it.id == clipId }
        mutateProject { TimelineEngine.deleteClip(it, clipId) }
        _state.update {
            it.copy(
                selectedClipId = null,
                deleteEffect = if (track != null && clip != null) {
                    DesktopDeleteEffectEvent(
                        id = System.nanoTime(),
                        trackId = track.id,
                        startPositionMs = clip.startPositionMs,
                        durationMs = clip.timelineDurationMs,
                        accentColorArgb = track.accentColorArgb
                    )
                } else null
            )
        }
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun extractAudioFromSelectedClip() {
        val project = _state.value.activeProject ?: return
        val clipId = _state.value.selectedClipId ?: return
        val clip = TimelineEngine.findClip(project, clipId) ?: return
        if (clip.kind != MediaKind.VIDEO) return
        var audioTrackId = project.tracks.firstOrNull { it.type == TrackType.AUDIO && !it.isLocked }?.id
        if (audioTrackId == null) {
            mutateProject { TimelineEngine.addTrack(it, TrackType.AUDIO) }
            audioTrackId = _state.value.activeProject?.tracks?.lastOrNull { it.type == TrackType.AUDIO && !it.isLocked }?.id
        }
        if (audioTrackId == null) {
            showToast("Desbloqueie ou adicione uma faixa de Áudio")
            return
        }
        convertVideoClipToAudio(clipId, audioTrackId, clip.startPositionMs, keepOriginalVideoMuted = true)
    }

    fun convertVideoClipToAudio(
        clipId: String,
        targetAudioTrackId: String,
        desiredStartMs: Long,
        keepOriginalVideoMuted: Boolean = true
    ) {
        val project = _state.value.activeProject ?: return
        val sourceTrack = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return
        val targetTrack = project.tracks.firstOrNull { it.id == targetAudioTrackId } ?: return
        var extracted: Clip? = null
        mutateProject { p ->
            val (next, audioClip) = TimelineEngine.convertVideoToAudio(
                project = p,
                clipId = clipId,
                targetAudioTrackId = targetAudioTrackId,
                desiredStartMs = desiredStartMs,
                keepOriginalVideoMuted = keepOriginalVideoMuted
            )
            extracted = audioClip
            next
        }
        extracted?.let { audioClip ->
            selectClip(audioClip.id)
            loadAssetsForClip(audioClip)
            _state.update {
                it.copy(
                    audioMorphEffect = DesktopAudioMorphEffectEvent(
                        id = System.nanoTime(),
                        trackId = targetTrack.id,
                        startPositionMs = audioClip.startPositionMs,
                        durationMs = audioClip.timelineDurationMs,
                        fromColorArgb = sourceTrack.accentColorArgb,
                        toColorArgb = targetTrack.accentColorArgb
                    )
                )
            }
            showToast("Áudio extraído para ${targetTrack.name}")
        }
    }

    fun moveClip(clipId: String, targetTrackId: String, desiredStartMs: Long, commitHistory: Boolean) {
        val project = _state.value.activeProject ?: return
        val result = TimelineEngine.moveClip(
            project = project,
            clipId = clipId,
            targetTrackId = targetTrackId,
            desiredStartMs = desiredStartMs,
            playheadMs = _state.value.playheadMs
        )
        applyProject(
            result.project,
            recordHistory = commitHistory,
            snapGuideMs = if (commitHistory) null else result.snapGuideMs
        )
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun clearSnapGuide() {
        _state.update { it.copy(snapGuideMs = null) }
    }

    fun trimClipStart(clipId: String, deltaMs: Long, commitHistory: Boolean = false) {
        mutateProject(recordHistory = commitHistory) { TimelineEngine.trimClipStart(it, clipId, deltaMs) }
    }

    fun trimClipEnd(clipId: String, deltaMs: Long, commitHistory: Boolean = false) {
        mutateProject(recordHistory = commitHistory) { TimelineEngine.trimClipEnd(it, clipId, deltaMs) }
    }

    fun updateSelectedClipTransform(
        recordHistory: Boolean = false,
        updater: (ClipTransform) -> ClipTransform
    ) {
        val clipId = _state.value.selectedClipId ?: return
        val playhead = _state.value.playheadMs
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { clip ->
                val localMs = (playhead - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
                val updated = clip.copy(transform = updater(clip.evaluateTransformAt(localMs)))
                TimelineEngine.syncAutoKeyframes(clip, updated, localMs)
            }
        }
    }

    fun updateSelectedClipColor(
        recordHistory: Boolean = false,
        updater: (ClipColorGrade) -> ClipColorGrade
    ) {
        val clipId = _state.value.selectedClipId ?: return
        val playhead = _state.value.playheadMs
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { clip ->
                val localMs = (playhead - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
                val updated = clip.copy(colorGrade = updater(clip.evaluateColorGradeAt(localMs)))
                TimelineEngine.syncAutoKeyframes(clip, updated, localMs)
            }
        }
    }

    fun updateSelectedClipSpeed(speed: Float, recordHistory: Boolean = true) {
        val clipId = _state.value.selectedClipId ?: return
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { it.copy(speed = speed.coerceIn(0.25f, 4f)) }
        }
    }

    fun updateSelectedClipVolume(volume: Float, recordHistory: Boolean = false) {
        val clipId = _state.value.selectedClipId ?: return
        val playhead = _state.value.playheadMs
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { clip ->
                val localMs = (playhead - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
                val updated = clip.copy(volume = volume.coerceIn(0f, 2f))
                TimelineEngine.syncAutoKeyframes(clip, updated, localMs)
            }
        }
    }

    fun toggleSelectedClipMute() {
        val clipId = _state.value.selectedClipId ?: return
        mutateProject { project ->
            TimelineEngine.updateClip(project, clipId) { it.copy(isMuted = !it.isMuted) }
        }
    }

    fun updateSelectedClipAudio(recordHistory: Boolean = true, updater: (ClipAudioConfig) -> ClipAudioConfig) {
        val clipId = _state.value.selectedClipId ?: return
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { it.copy(audioConfig = updater(it.audioConfig)) }
        }
    }

    fun applyEqPreset(preset: AudioEqPreset) {
        updateSelectedClipAudio {
            it.copy(
                eqPreset = preset,
                bassDb = preset.bassDb,
                midDb = preset.midDb,
                trebleDb = preset.trebleDb
            )
        }
    }

    fun updateSelectedClipText(recordHistory: Boolean = true, updater: (ClipTextConfig) -> ClipTextConfig) {
        val clipId = _state.value.selectedClipId ?: return
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { clip ->
                val current = clip.textConfig ?: ClipTextConfig()
                val next = updater(current)
                clip.copy(
                    displayName = next.text.ifBlank { "Texto" }.take(24),
                    textConfig = next
                )
            }
        }
    }

    fun importCustomFontForSelectedText(fontFile: File) {
        if (!fontFile.exists()) return
        scope.launch(Dispatchers.IO) {
            val dest = File(DesktopPaths.fontsDir, fontFile.name)
            runCatching { fontFile.copyTo(dest, overwrite = true) }
            withContext(Dispatchers.Main) {
                updateSelectedClipText {
                    it.copy(customFontPath = dest.absolutePath, customFontName = fontFile.nameWithoutExtension)
                }
                showToast("Fonte ${fontFile.nameWithoutExtension} carregada")
            }
        }
    }

    fun detectBeatsForSelectedClip(sensitivity: Float = 1.35f) {
        val clip = _state.value.selectedClip ?: return
        if (clip.kind != MediaKind.AUDIO && clip.kind != MediaKind.VIDEO) return
        beatDetectJob?.cancel()
        _state.update { it.copy(isDetectingBeats = true) }
        beatDetectJob = scope.launch {
            runCatching {
                val path = videoEngine.resolveEffectiveAudioPath(clip)
                val pcm = videoEngine.getOrDecodeAudioPcm48kMono(path)
                val rawBeats = if (pcm != null && pcm.isNotEmpty()) {
                    val totalDurMs = (pcm.size.toDouble() / DesktopAudioDsp.SAMPLE_RATE.toDouble()) * 1000.0
                    val bucketCount = (totalDurMs / 25.0).toInt().coerceIn(32, 4096)
                    val peaks = CalyNativeEngine.computeWaveformPeaks(pcm, bucketCount)
                    val bucketMs = (totalDurMs / peaks.size.coerceAtLeast(1)).toFloat()
                    CalyNativeEngine.detectBeatsMs(peaks, bucketMs, sensitivity.coerceIn(1.05f, 2.2f))
                } else {
                    LongArray(0)
                }
                val startMs = clip.trimStartMs
                val endMs = clip.trimEndMs
                val localBeats = rawBeats
                    .filter { it in startMs..endMs }
                    .map { ((it - startMs) / clip.speed.coerceIn(0.25f, 4f)).toLong() }
                    .distinct()
                updateSelectedClipAudio(recordHistory = true) { it.copy(beatMarkersMs = localBeats) }
                showToast(
                    if (localBeats.isNotEmpty()) "${localBeats.size} batidas detectadas"
                    else "Nenhuma batida forte encontrada"
                )
            }.onFailure {
                showToast("Erro ao detectar batidas")
            }
            _state.update { it.copy(isDetectingBeats = false) }
        }
    }

    fun clearBeatsForSelectedClip() {
        updateSelectedClipAudio(recordHistory = true) { it.copy(beatMarkersMs = emptyList()) }
        showToast("Marcadores de batida removidos")
    }

    fun deleteVoiceAiModel(model: VoiceEnhanceModel) {
        scope.launch(Dispatchers.IO) {
            DesktopVoiceAiEngine.deleteModel(model)
            _state.update { it.copy(modelCacheVersion = it.modelCacheVersion + 1) }
            showToast("Modelo ${model.label} removido do disco")
        }
    }

    fun deleteImageAiModel(model: ImageEnhanceModel) {
        scope.launch(Dispatchers.IO) {
            DesktopImageAiEngine.deleteModel(model)
            _state.update { it.copy(modelCacheVersion = it.modelCacheVersion + 1) }
            showToast("Modelo ${model.label} removido do disco")
        }
    }

    fun toggleKeyframeAtPlayhead(properties: Set<AnimatableProperty>) {
        val clip = _state.value.selectedClip ?: return
        val localMs = (_livePlayheadMs.value - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        mutateProject { TimelineEngine.toggleKeyframesAt(it, clip.id, localMs, properties) }
    }

    fun updateKeyframeEasing(
        easing: BezierEasing,
        properties: Set<AnimatableProperty>? = null,
        recordHistory: Boolean = true
    ) {
        val clip = _state.value.selectedClip ?: return
        val localMs = (_state.value.playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        mutateProject(recordHistory = recordHistory) {
            TimelineEngine.updateSegmentEasing(it, clip.id, localMs, easing, properties)
        }
    }

    fun clearSelectedClipKeyframes(properties: Set<AnimatableProperty>? = null) {
        val clip = _state.value.selectedClip ?: return
        mutateProject { TimelineEngine.clearKeyframes(it, clip.id, properties) }
    }

    fun jumpToAdjacentKeyframe(next: Boolean, properties: Set<AnimatableProperty>? = null) {
        val clip = _state.value.selectedClip ?: return
        val localMs = (_state.value.playheadMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val targetLocal = if (next) {
            TimelineEngine.nextKeyframeMs(clip, localMs, properties)
        } else {
            TimelineEngine.previousKeyframeMs(clip, localMs, properties)
        } ?: return
        seekTo(clip.startPositionMs + targetLocal)
    }

    fun undo() {
        val h = history ?: return
        if (!h.canUndo) return
        val restored = h.undo()
        applyProject(restored, recordHistory = false)
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun redo() {
        val h = history ?: return
        if (!h.canRedo) return
        val restored = h.redo()
        applyProject(restored, recordHistory = false)
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun seekTo(ms: Long) {
        val total = _state.value.activeProject?.totalDurationMs ?: 0L
        val clamped = ms.coerceIn(0L, maxOf(total, 0L))
        if (_state.value.isPlaying) {
            stopPlayback()
        }
        _livePlayheadMs.value = clamped
        _livePreview.value = _livePreview.value.copy(playheadMs = clamped)
        _state.update { it.copy(playheadMs = clamped) }
        refreshPreviewFrames(clamped, streaming = false)
    }

    fun stepFrames(deltaFrames: Int) {
        val fps = (_state.value.activeProject?.frameRate ?: 30).coerceIn(15, 60)
        val stepMs = (1000L / fps) * deltaFrames
        seekTo(_livePlayheadMs.value + stepMs)
    }

    fun togglePlayback() {
        if (_state.value.isPlaying) stopPlayback() else startPlayback()
    }

    fun startPlayback() {
        val project = _state.value.activeProject ?: return
        val total = project.totalDurationMs
        if (total <= 0L) return

        val curPos = _livePlayheadMs.value
        val startPos = if (curPos >= total - 40L) 0L else curPos
        _livePlayheadMs.value = startPos
        _livePreview.value = _livePreview.value.copy(playheadMs = startPos)
        _state.update { it.copy(isPlaying = true, playheadMs = startPos) }

        val fps = project.frameRate.coerceIn(24, 60)
        val renderFps = fps.coerceIn(24, 30)

        frameDecodeJob?.cancel()
        playbackJob?.cancel()
        playbackJob = scope.launch {
            withContext(Dispatchers.IO) {
                val activeAtStart = project.tracks
                    .filter { it.isVisible && (it.type == TrackType.VIDEO || it.type == TrackType.OVERLAY) }
                    .mapNotNull { t -> t.clips.firstOrNull { startPos in it.startPositionMs until it.endPositionMs } }
                activeAtStart.forEach { clip ->
                    if (clip.kind == MediaKind.VIDEO) {
                        videoEngine.prepareStreamForPlayback(clip, startPos, renderFps)
                    }
                }
            }
            if (!isActive || !_state.value.isPlaying) return@launch

            val startWall = System.nanoTime()
            videoEngine.startAudioPlayback(
                projectProvider = { _state.value.activeProject ?: project },
                playheadMsProvider = { _livePlayheadMs.value }
            )

            val framePeriodNs = 1_000_000_000L / renderFps.toLong()
            var tick = 0L
            while (isActive && _state.value.isPlaying) {
                val elapsedMs = (System.nanoTime() - startWall) / 1_000_000L
                val nextPos = startPos + elapsedMs
                val activeDur = _state.value.activeProject?.totalDurationMs ?: total
                if (nextPos >= activeDur) {
                    videoEngine.stopAudioPlayback()
                    videoEngine.stopVideoStream()
                    _livePlayheadMs.value = activeDur
                    _state.update { it.copy(playheadMs = activeDur, isPlaying = false) }
                    decodeFramesSync(activeDur, streaming = false)
                    break
                }
                decodeFramesSync(nextPos, streaming = true)
                tick++
                val nextTargetNs = startWall + tick * framePeriodNs
                val waitMs = (nextTargetNs - System.nanoTime()) / 1_000_000L
                if (waitMs > 1L) {
                    delay(waitMs)
                }
            }
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        videoEngine.stopAudioPlayback()
        videoEngine.stopVideoStream()
        val finalPos = _livePlayheadMs.value
        _state.update { it.copy(isPlaying = false, playheadMs = finalPos) }
    }

    fun selectVoiceAiModel(model: VoiceEnhanceModel) {
        val clip = _state.value.selectedClip ?: return
        updateSelectedClipAudio(recordHistory = false) { it.copy(voiceEnhanceModel = model) }
        if (clip.audioConfig.voiceEnhanceEnabled && DesktopVoiceAiEngine.hasCachedStems(clip.id, model)) {
            remasterVoiceAiInBackground(clip.id, model, clip.audioConfig.voiceEnhancePreset, clip.audioConfig.voiceEnhanceStrength)
        }
    }

    fun selectVoiceAiPreset(preset: VoiceEnhancePreset) {
        val clip = _state.value.selectedClip ?: return
        updateSelectedClipAudio(recordHistory = false) { it.copy(voiceEnhancePreset = preset) }
        if (clip.audioConfig.voiceEnhanceEnabled && DesktopVoiceAiEngine.hasCachedStems(clip.id, clip.audioConfig.voiceEnhanceModel)) {
            remasterVoiceAiInBackground(clip.id, clip.audioConfig.voiceEnhanceModel, preset, clip.audioConfig.voiceEnhanceStrength)
        }
    }

    fun updateVoiceAiStrength(strength: Float) {
        val clip = _state.value.selectedClip ?: return
        val clamped = strength.coerceIn(0f, 1f)
        updateSelectedClipAudio(recordHistory = false) { it.copy(voiceEnhanceStrength = clamped) }
        if (clip.audioConfig.voiceEnhanceEnabled && DesktopVoiceAiEngine.hasCachedStems(clip.id, clip.audioConfig.voiceEnhanceModel)) {
            remasterVoiceAiInBackground(clip.id, clip.audioConfig.voiceEnhanceModel, clip.audioConfig.voiceEnhancePreset, clamped)
        }
    }

    fun toggleVoiceAiBypass() {
        updateSelectedClipAudio(recordHistory = false) { it.copy(voiceEnhanceBypassCompare = !it.voiceEnhanceBypassCompare) }
    }

    fun disableVoiceAi() {
        updateSelectedClipAudio {
            it.copy(voiceEnhanceEnabled = false, voiceEnhanceBypassCompare = false)
        }
        _state.update { it.copy(voiceAiCelebrationClipId = null) }
    }

    fun runVoiceAiEnhancement() {
        val clip = _state.value.selectedClip ?: return
        if (clip.kind != MediaKind.VIDEO && clip.kind != MediaKind.AUDIO) return
        val cfg = clip.audioConfig
        voiceAiJob?.cancel()
        _state.update { it.copy(voiceAiCelebrationClipId = null) }
        voiceAiJob = scope.launch {
            runCatching {
                val outWav = DesktopVoiceAiEngine.enhanceClipAudio(
                    clipId = clip.id,
                    mediaUri = clip.mediaUri,
                    model = cfg.voiceEnhanceModel,
                    preset = cfg.voiceEnhancePreset,
                    strength = cfg.voiceEnhanceStrength,
                    onUpdate = { prog -> _state.update { it.copy(voiceAiProgress = prog) } }
                )
                videoEngine.invalidatePath(outWav)
                mutateProject { p ->
                    TimelineEngine.updateClip(p, clip.id) { c ->
                        c.copy(
                            audioConfig = c.audioConfig.copy(
                                voiceEnhanceEnabled = true,
                                voiceEnhanceBypassCompare = false,
                                enhancedAudioPath = outWav
                            )
                        )
                    }
                }
                DesktopStudioChime.playVoiceSuccess()
                _state.update { it.copy(voiceAiCelebrationClipId = clip.id) }
                showToast("Voz IA aplicada com sucesso!")
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        voiceAiProgress = DesktopVoiceAiProgress(
                            stage = DesktopVoiceAiStage.FAILED,
                            detail = err.message ?: "Erro ao processar Voz IA",
                            model = cfg.voiceEnhanceModel,
                            clipId = clip.id
                        )
                    )
                }
            }
        }
    }

    fun cancelVoiceAi() {
        voiceAiJob?.cancel()
        _state.update { it.copy(voiceAiProgress = DesktopVoiceAiProgress()) }
    }

    private fun remasterVoiceAiInBackground(
        clipId: String,
        model: VoiceEnhanceModel,
        preset: VoiceEnhancePreset,
        strength: Float
    ) {
        voiceRemasterJob?.cancel()
        voiceRemasterJob = scope.launch {
            delay(90)
            val outWav = DesktopVoiceAiEngine.remasterFromCache(clipId, model, preset, strength) ?: return@launch
            videoEngine.invalidatePath(outWav)
            mutateProject(recordHistory = false) { p ->
                TimelineEngine.updateClip(p, clipId) { c ->
                    c.copy(audioConfig = c.audioConfig.copy(enhancedAudioPath = outWav, voiceEnhanceEnabled = true))
                }
            }
        }
    }

    fun selectImageAiModel(model: ImageEnhanceModel) {
        val clip = _state.value.selectedClip ?: return
        updateSelectedClipImage(recordHistory = false) { it.copy(enhanceModel = model) }
        if (clip.imageConfig.enhanceEnabled && DesktopImageAiEngine.hasCachedStems(clip.id, model, clip.imageConfig.scaleFactor)) {
            remasterImageAiInBackground(clip.id, model, clip.imageConfig.scaleFactor, clip.imageConfig.enhancePreset, clip.imageConfig.enhanceStrength)
        }
    }

    fun selectImageAiScale(scale: ImageScaleFactor) {
        val clip = _state.value.selectedClip ?: return
        updateSelectedClipImage(recordHistory = false) { it.copy(scaleFactor = scale) }
        if (clip.imageConfig.enhanceEnabled && DesktopImageAiEngine.hasCachedStems(clip.id, clip.imageConfig.enhanceModel, scale)) {
            remasterImageAiInBackground(clip.id, clip.imageConfig.enhanceModel, scale, clip.imageConfig.enhancePreset, clip.imageConfig.enhanceStrength)
        }
    }

    fun selectImageAiPreset(preset: ImageEnhancePreset) {
        val clip = _state.value.selectedClip ?: return
        updateSelectedClipImage(recordHistory = false) { it.copy(enhancePreset = preset) }
        if (clip.imageConfig.enhanceEnabled && DesktopImageAiEngine.hasCachedStems(clip.id, clip.imageConfig.enhanceModel, clip.imageConfig.scaleFactor)) {
            remasterImageAiInBackground(clip.id, clip.imageConfig.enhanceModel, clip.imageConfig.scaleFactor, preset, clip.imageConfig.enhanceStrength)
        }
    }

    fun updateImageAiStrength(strength: Float) {
        val clip = _state.value.selectedClip ?: return
        val clamped = strength.coerceIn(0f, 1f)
        updateSelectedClipImage(recordHistory = false) { it.copy(enhanceStrength = clamped) }
        if (clip.imageConfig.enhanceEnabled && DesktopImageAiEngine.hasCachedStems(clip.id, clip.imageConfig.enhanceModel, clip.imageConfig.scaleFactor)) {
            remasterImageAiInBackground(clip.id, clip.imageConfig.enhanceModel, clip.imageConfig.scaleFactor, clip.imageConfig.enhancePreset, clamped)
        }
    }

    fun toggleImageAiBypass() {
        updateSelectedClipImage(recordHistory = false) { it.copy(bypassCompare = !it.bypassCompare) }
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun disableImageAi() {
        updateSelectedClipImage { it.copy(enhanceEnabled = false, bypassCompare = false) }
        _state.update { it.copy(imageAiCelebrationClipId = null) }
        refreshPreviewFrames(_state.value.playheadMs, streaming = false)
    }

    fun openImageCompareDialog(clipId: String?) {
        _state.update { it.copy(imageCompareClipId = clipId) }
    }

    fun runImageAiEnhancement() {
        val clip = _state.value.selectedClip ?: return
        if (clip.kind != MediaKind.IMAGE) return
        val cfg = clip.imageConfig
        imageAiJob?.cancel()
        _state.update { it.copy(imageAiCelebrationClipId = null) }
        imageAiJob = scope.launch {
            runCatching {
                val res = DesktopImageAiEngine.enhanceClipImage(
                    clipId = clip.id,
                    mediaUri = clip.mediaUri,
                    model = cfg.enhanceModel,
                    preset = cfg.enhancePreset,
                    scaleFactor = cfg.scaleFactor,
                    strength = cfg.enhanceStrength,
                    hardwareProfile = _state.value.hardware.profile,
                    onUpdate = { prog -> _state.update { it.copy(imageAiProgress = prog) } }
                )
                videoEngine.invalidatePath(res.outputPath)
                mutateProject { p ->
                    TimelineEngine.updateClip(p, clip.id) { c ->
                        c.copy(
                            imageConfig = c.imageConfig.copy(
                                enhanceEnabled = true,
                                bypassCompare = false,
                                enhancedImagePath = res.outputPath,
                                sourceWidth = res.sourceWidth,
                                sourceHeight = res.sourceHeight,
                                outputWidth = res.outputWidth,
                                outputHeight = res.outputHeight
                            )
                        )
                    }
                }
                DesktopStudioChime.playImageSuccess()
                _state.update { it.copy(imageAiCelebrationClipId = clip.id) }
                refreshPreviewFrames(_state.value.playheadMs, streaming = false)
                showToast("Imagem melhorada: ${res.sourceWidth}x${res.sourceHeight} -> ${res.outputWidth}x${res.outputHeight}")
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        imageAiProgress = DesktopImageAiProgress(
                            stage = DesktopImageAiStage.FAILED,
                            detail = err.message ?: "Erro ao melhorar imagem",
                            model = cfg.enhanceModel,
                            clipId = clip.id
                        )
                    )
                }
            }
        }
    }

    fun cancelImageAi() {
        imageAiJob?.cancel()
        _state.update { it.copy(imageAiProgress = DesktopImageAiProgress()) }
    }

    private fun remasterImageAiInBackground(
        clipId: String,
        model: ImageEnhanceModel,
        scaleFactor: ImageScaleFactor,
        preset: ImageEnhancePreset,
        strength: Float
    ) {
        imageRemasterJob?.cancel()
        imageRemasterJob = scope.launch {
            delay(95)
            val outPath = DesktopImageAiEngine.remasterFromCache(clipId, model, scaleFactor, preset, strength) ?: return@launch
            videoEngine.invalidatePath(outPath)
            mutateProject(recordHistory = false) { p ->
                TimelineEngine.updateClip(p, clipId) { c ->
                    c.copy(imageConfig = c.imageConfig.copy(enhancedImagePath = outPath, enhanceEnabled = true))
                }
            }
            refreshPreviewFrames(_state.value.playheadMs, streaming = false)
        }
    }

    private fun updateSelectedClipImage(recordHistory: Boolean = true, updater: (ClipImageConfig) -> ClipImageConfig) {
        val clipId = _state.value.selectedClipId ?: return
        mutateProject(recordHistory = recordHistory) { project ->
            TimelineEngine.updateClip(project, clipId) { it.copy(imageConfig = updater(it.imageConfig)) }
        }
    }

    fun startExport(outputFile: File) {
        val project = _state.value.activeProject ?: return
        stopPlayback()
        exportJob?.cancel()
        exportJob = scope.launch {
            runCatching {
                DesktopExportEngine.exportProject(
                    project = project,
                    settings = project.exportSettings,
                    outputFile = outputFile,
                    videoEngine = videoEngine,
                    onProgress = { prog -> _state.update { it.copy(exportProgress = prog) } }
                )
                DesktopStudioChime.playImageSuccess()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        exportProgress = DesktopExportProgress(
                            isRunning = false,
                            error = err.message ?: "Erro na exportação"
                        )
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _state.update { it.copy(exportProgress = DesktopExportProgress()) }
    }

    fun clearExportResult() {
        _state.update { it.copy(exportProgress = DesktopExportProgress()) }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _state.update { it.copy(statusToast = message) }
        toastJob = scope.launch {
            delay(3200)
            _state.update { it.copy(statusToast = null) }
        }
    }

    fun shutdown() {
        stopPlayback()
        voiceAiJob?.cancel()
        voiceRemasterJob?.cancel()
        imageAiJob?.cancel()
        imageRemasterJob?.cancel()
        beatDetectJob?.cancel()
        exportJob?.cancel()
        videoEngine.release()
        scope.cancel()
    }

    private fun mutateProject(recordHistory: Boolean = true, block: (CalyProject) -> CalyProject) {
        synchronized(historyLock) {
            val current = _state.value.activeProject ?: return
            val next = block(current)
            if (next == current) {
                if (recordHistory && transientSnapshot != null) {
                    commitTransientEdit()
                }
                return
            }
            applyProject(next, recordHistory = recordHistory)
        }
    }

    private fun applyProject(
        next: CalyProject,
        recordHistory: Boolean,
        snapGuideMs: Long? = _state.value.snapGuideMs
    ) {
        synchronized(historyLock) {
            val h = history
            if (h != null) {
                if (recordHistory) {
                    val before = transientSnapshot
                    transientSnapshot = null
                    if (before != null && before != next) {
                        h.replaceCurrent(before)
                        h.commit(next)
                    } else {
                        h.commit(next)
                    }
                } else {
                    h.replaceCurrent(next)
                }
            }
            _state.update {
                it.copy(
                    activeProject = next,
                    canUndo = h?.canUndo ?: false,
                    canRedo = h?.canRedo ?: false,
                    snapGuideMs = snapGuideMs
                )
            }
            scheduleAutosave(next)
        }
    }

    private fun scheduleAutosave(project: CalyProject) {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(700)
            projectRepo.saveProject(project)
        }
    }

    private fun refreshPreviewFrames(timeMs: Long, streaming: Boolean) {
        frameDecodeJob?.cancel()
        frameDecodeJob = scope.launch {
            decodeFramesSync(timeMs, streaming)
        }
    }

    private suspend fun decodeFramesSync(timeMs: Long, streaming: Boolean) {
        val project = _state.value.activeProject ?: return
        val allowEnd = !_state.value.isPlaying
        val activeClips = project.tracks
            .filter { it.isVisible && (it.type == TrackType.VIDEO || it.type == TrackType.OVERLAY) }
            .mapNotNull { track ->
                track.clips.firstOrNull {
                    timeMs in it.startPositionMs until it.endPositionMs ||
                        (allowEnd && timeMs > 0L && timeMs == it.endPositionMs)
                }
            }

        if (streaming) {
            videoEngine.retainActiveStreams(activeClips.filter { it.kind == MediaKind.VIDEO }.map { it.id }.toSet())
        }

        val prevFrames = _liveVisualFrames.value
        val frames = HashMap<String, SkiaImage>(activeClips.size)
        for (clip in activeClips) {
            val queryMs = if (timeMs >= clip.endPositionMs) (clip.endPositionMs - 1L).coerceAtLeast(clip.startPositionMs) else timeMs
            val img = videoEngine.decodeClipSkiaImage(clip, queryMs, streamingPlayback = streaming, fps = project.frameRate)
                ?: prevFrames[clip.id]
            if (img != null) {
                frames[clip.id] = img
            }
        }
        _livePlayheadMs.value = timeMs
        _liveVisualFrames.value = frames
        _livePreview.value = LivePreviewSnapshot(playheadMs = timeMs, frames = frames)
    }

    private fun rebuildProjectAssets(project: CalyProject) {
        project.tracks.forEach { track ->
            track.clips.forEach { clip -> loadAssetsForClip(clip) }
        }
    }

    private fun loadAssetsForClip(clip: Clip) {
        if (clip.kind == MediaKind.TEXT) return
        scope.launch {
            if (clip.kind == MediaKind.VIDEO || clip.kind == MediaKind.IMAGE) {
                val count = if (clip.kind == MediaKind.IMAGE) 1 else ((clip.timelineDurationMs / 1500L).toInt().coerceIn(4, 24))
                val thumbs = DesktopMediaProbe.extractThumbnailStrip(clip.mediaUri, clip.trimStartMs, clip.trimEndMs, count)
                if (thumbs.isNotEmpty()) {
                    _state.update { it.copy(clipThumbnails = it.clipThumbnails + (clip.id to thumbs)) }
                }
            }
            if (clip.kind == MediaKind.AUDIO || clip.kind == MediaKind.VIDEO) {
                val buckets = (clip.timelineDurationMs / 65L).toInt().coerceIn(180, 2600)
                val peaks = DesktopMediaProbe.extractWaveformPeaks(clip.mediaUri, bucketCount = buckets)
                if (peaks.isNotEmpty()) {
                    _state.update { it.copy(clipWaveforms = it.clipWaveforms + (clip.id to peaks)) }
                }
                videoEngine.getOrDecodeAudioPcm48kMono(videoEngine.resolveEffectiveAudioPath(clip))
            }
        }
    }

    private fun findClipUnderPlayhead(): Clip? {
        val project = _state.value.activeProject ?: return null
        val pos = _livePlayheadMs.value
        return project.tracks.asSequence()
            .flatMap { it.clips.asSequence() }
            .firstOrNull { pos in (it.startPositionMs + 150L)..(it.endPositionMs - 150L) }
    }

    private fun extractBinFromProject(project: CalyProject): List<DesktopProbedMedia> =
        project.tracks.asSequence()
            .flatMap { it.clips.asSequence() }
            .filter { it.kind != MediaKind.TEXT && it.mediaUri.isNotBlank() }
            .distinctBy { it.mediaUri }
            .map {
                DesktopProbedMedia(
                    path = it.mediaUri,
                    displayName = it.displayName,
                    kind = it.kind,
                    durationMs = it.sourceDurationMs,
                    width = it.width,
                    height = it.height
                )
            }
            .toList()

    private fun defaultInspectorTabFor(clip: Clip?): DesktopInspectorTab = when (clip?.kind) {
        MediaKind.TEXT -> DesktopInspectorTab.TEXT
        MediaKind.AUDIO -> DesktopInspectorTab.AUDIO
        MediaKind.IMAGE -> DesktopInspectorTab.IMAGE_AI
        else -> DesktopInspectorTab.TRANSFORM
    }

    private fun resolveInspectorTabFor(clip: Clip?, current: DesktopInspectorTab): DesktopInspectorTab {
        if (clip == null) return DesktopInspectorTab.TRANSFORM
        return when (clip.kind) {
            MediaKind.TEXT -> if (current in setOf(DesktopInspectorTab.TEXT, DesktopInspectorTab.TRANSFORM, DesktopInspectorTab.KEYFRAMES)) current else DesktopInspectorTab.TEXT
            MediaKind.AUDIO -> if (current in setOf(DesktopInspectorTab.AUDIO, DesktopInspectorTab.VOICE_AI, DesktopInspectorTab.SPEED, DesktopInspectorTab.KEYFRAMES)) current else DesktopInspectorTab.AUDIO
            MediaKind.IMAGE -> if (current in setOf(DesktopInspectorTab.IMAGE_AI, DesktopInspectorTab.TRANSFORM, DesktopInspectorTab.COLOR, DesktopInspectorTab.KEYFRAMES)) current else DesktopInspectorTab.IMAGE_AI
            MediaKind.VIDEO -> if (current in setOf(DesktopInspectorTab.TRANSFORM, DesktopInspectorTab.COLOR, DesktopInspectorTab.SPEED, DesktopInspectorTab.KEYFRAMES, DesktopInspectorTab.AUDIO, DesktopInspectorTab.VOICE_AI)) current else DesktopInspectorTab.TRANSFORM
        }
    }
}
