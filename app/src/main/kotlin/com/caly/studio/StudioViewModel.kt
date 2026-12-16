package com.caly.studio

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.caly.studio.engine.media.CalyAudioDspProcessor
import com.caly.studio.engine.nativecore.CalyNativeEngine
import com.caly.studio.core.designsystem.StudioPreferencesRepository
import com.caly.studio.core.model.AnimatableProperty
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ExportResolution
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.ExportSettings
import com.caly.studio.core.model.HardwareProfile
import com.caly.studio.core.model.ImageEnhanceModel
import com.caly.studio.core.model.ImageEnhancePreset
import com.caly.studio.core.model.ImageScaleFactor
import com.caly.studio.core.model.MediaKind
import com.caly.studio.core.model.StudioPreferences
import com.caly.studio.core.model.TrackType
import com.caly.studio.core.model.VoiceEnhanceModel
import com.caly.studio.core.model.VoiceEnhancePreset
import com.caly.studio.core.timeline.TimelineEngine
import com.caly.studio.core.timeline.TimelineHistory
import com.caly.studio.engine.media.CalyExportService
import com.caly.studio.engine.media.CalyImageAiEngine
import com.caly.studio.engine.media.CalyVoiceAiEngine
import com.caly.studio.engine.media.ExportStateBus
import com.caly.studio.engine.media.ExportUiState
import com.caly.studio.engine.media.HardwareProfileDetector
import com.caly.studio.engine.media.ImageAiProgress
import com.caly.studio.engine.media.ImageAiStage
import com.caly.studio.engine.media.MediaProbe
import com.caly.studio.engine.media.ProjectRepository
import com.caly.studio.engine.media.ThumbnailCache
import com.caly.studio.engine.media.VoiceAiProgress
import com.caly.studio.engine.media.VoiceAiStage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InspectorTab {
    NONE,
    SPEED,
    TRANSFORM,
    COLOR,
    KEYFRAMES,
    AUDIO,
    FADE,
    PITCH_SPEED,
    AUDIO_EQ,
    BEATS,
    VOICE_AI,
    IMAGE_AI,
    TEXT_EDIT,
    TEXT_PRESETS,
    TEXT_FONT,
    TEXT_STYLE,
    TEXT_ANIMATION
}

data class SplitEffectEvent(
    val id: Long,
    val trackIndex: Int,
    val splitTimeMs: Long
)

data class DeleteEffectEvent(
    val id: Long,
    val trackIndex: Int,
    val startPositionMs: Long,
    val durationMs: Long,
    val accentColorArgb: Long
)

data class PendingAudioConversion(
    val clipId: String,
    val clipName: String,
    val targetAudioTrackId: String,
    val desiredStartMs: Long
)

data class AudioMorphEffectEvent(
    val id: Long,
    val trackIndex: Int,
    val startPositionMs: Long,
    val durationMs: Long,
    val fromColorArgb: Long,
    val toColorArgb: Long
)

data class SmoothScrollRequest(
    val id: Long,
    val targetMs: Long
)

data class EditorUiState(
    val project: CalyProject? = null,
    val selectedClipId: String? = null,
    val externalSeekNonce: Long = 0L,
    val isPlaying: Boolean = false,
    val snapGuideMs: Long? = null,
    val smoothScrollRequest: SmoothScrollRequest? = null,
    val splitEffect: SplitEffectEvent? = null,
    val deleteEffect: DeleteEffectEvent? = null,
    val pendingAudioConversion: PendingAudioConversion? = null,
    val audioMorphEffect: AudioMorphEffectEvent? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val inspectorTab: InspectorTab = InspectorTab.NONE,
    val showExportSheet: Boolean = false,
    val showImageCompareViewer: Boolean = false,
    val pixelsPerSecond: Float = 72f,
    val thumbnailStrips: Map<String, List<Bitmap>> = emptyMap(),
    val waveforms: Map<String, FloatArray> = emptyMap()
) {
    val selectedClip: Clip?
        get() = project?.let { TimelineEngine.findClip(it, selectedClipId) }
}

@UnstableApi
class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val preferencesRepo = StudioPreferencesRepository(appContext)
    private val projectRepo = ProjectRepository(appContext)
    private val thumbnailCache = ThumbnailCache(appContext)

    val hardwareProfile: HardwareProfile = HardwareProfileDetector.detect(appContext)

    val preferences: StateFlow<StudioPreferences> = preferencesRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = StudioPreferences()
    )

    val exportState: StateFlow<ExportUiState> = ExportStateBus.state

    private val _projects = MutableStateFlow<List<CalyProject>>(emptyList())
    val projects: StateFlow<List<CalyProject>> = _projects.asStateFlow()

    private val _projectCovers = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val projectCovers: StateFlow<Map<String, Bitmap>> = _projectCovers.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _playheadMs = MutableStateFlow(0L)
    val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

    private val _voiceAiProgress = MutableStateFlow(VoiceAiProgress())
    val voiceAiProgress: StateFlow<VoiceAiProgress> = _voiceAiProgress.asStateFlow()

    private val _imageAiProgress = MutableStateFlow(ImageAiProgress())
    val imageAiProgress: StateFlow<ImageAiProgress> = _imageAiProgress.asStateFlow()

    private var voiceAiJob: Job? = null
    private var voiceRemasterJob: Job? = null
    private var imageAiJob: Job? = null
    private var imageRemasterJob: Job? = null

    val previewPlayer: ExoPlayer by lazy {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(appContext)
            .setAudioAttributes(attrs, false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    val overlayPlayer: ExoPlayer by lazy {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(appContext)
            .setAudioAttributes(attrs, false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    val liveAudioDsp = CalyAudioDspProcessor(applyFadeEnvelope = false)

    val audioTrackPlayer: ExoPlayer by lazy {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(liveAudioDsp))
                    .build()
            }
        }
        ExoPlayer.Builder(appContext, renderersFactory)
            .setAudioAttributes(attrs, false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
    }

    val voiceTrackPlayer: ExoPlayer by lazy {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        ExoPlayer.Builder(appContext)
            .setAudioAttributes(attrs, false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
    }

    private var history: TimelineHistory? = null

    fun pausePreview() {
        _editorState.value = _editorState.value.copy(isPlaying = false)
        previewPlayer.playWhenReady = false
        overlayPlayer.playWhenReady = false
        audioTrackPlayer.playWhenReady = false
        voiceTrackPlayer.playWhenReady = false
    }

    fun pauseAndClearPreview() {
        _editorState.value = _editorState.value.copy(isPlaying = false)
        previewPlayer.playWhenReady = false
        previewPlayer.stop()
        previewPlayer.clearMediaItems()
        overlayPlayer.playWhenReady = false
        overlayPlayer.stop()
        overlayPlayer.clearMediaItems()
        audioTrackPlayer.playWhenReady = false
        audioTrackPlayer.stop()
        audioTrackPlayer.clearMediaItems()
        voiceTrackPlayer.playWhenReady = false
        voiceTrackPlayer.stop()
        voiceTrackPlayer.clearMediaItems()
    }

    init {
        refreshProjects()
    }

    fun refreshProjects() {
        viewModelScope.launch {
            val list = projectRepo.listProjects()
            _projects.value = list
            list.forEach { proj ->
                val firstVisual = proj.tracks
                    .asSequence()
                    .flatMap { it.clips.asSequence() }
                    .firstOrNull { it.kind == MediaKind.VIDEO }
                if (firstVisual != null && !_projectCovers.value.containsKey(proj.id)) {
                    launch {
                        val cover = thumbnailCache.loadCover(firstVisual.mediaUri)
                        if (cover != null) {
                            _projectCovers.value = _projectCovers.value + (proj.id to cover)
                        }
                    }
                }
            }
        }
    }

    fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        viewModelScope.launch {
            preferencesRepo.update(transform)
        }
    }

    fun createAndOpenProject(
        name: String,
        aspectRatio: AspectRatio,
        frameRate: Int = 30,
        resolution: ExportResolution = ExportResolution.FHD_1080P,
        initialMediaUris: List<Uri> = emptyList(),
        autoDetectRatio: Boolean = false,
        onOpened: (String) -> Unit
    ) {
        viewModelScope.launch {
            val created = projectRepo.createProject(name, aspectRatio, frameRate, resolution)
            var working = created
            var lastClipId: String? = null
            var detectedRatio = aspectRatio

            if (initialMediaUris.isNotEmpty()) {
                for ((index, uri) in initialMediaUris.withIndex()) {
                    takePersistableRead(uri)
                    val probed = MediaProbe.probe(appContext, uri, null)
                    if (index == 0 && autoDetectRatio && probed.kind == MediaKind.VIDEO) {
                        detectedRatio = AspectRatio.fromDimensions(probed.width, probed.height)
                        working = TimelineEngine.setAspectRatio(working, detectedRatio)
                    }
                    val clip = MediaProbe.toClip(probed, startPositionMs = -1L)
                    working = TimelineEngine.addClip(working, clip)
                    lastClipId = clip.id
                }
                working = projectRepo.saveProject(working)
            }

            refreshProjects()
            setActiveProject(working, initialSelectionId = lastClipId)
            onOpened(working.id)
        }
    }

    fun quickEditVideos(uris: List<Uri>, onOpened: (String) -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            takePersistableRead(uris.first())
            val firstProbe = MediaProbe.probe(appContext, uris.first(), null)
            val baseName = firstProbe.displayName.substringBeforeLast('.').ifBlank { "Edição Rápida" }
            val detectedRatio = AspectRatio.fromDimensions(firstProbe.width, firstProbe.height)
            val detectedRes = when {
                minOf(firstProbe.width, firstProbe.height) >= 2000 -> ExportResolution.UHD_4K
                minOf(firstProbe.width, firstProbe.height) >= 1000 -> ExportResolution.FHD_1080P
                else -> ExportResolution.HD_720P
            }

            var working = projectRepo.createProject(
                name = baseName,
                aspectRatio = detectedRatio,
                frameRate = 30,
                resolution = detectedRes
            )
            var lastClipId: String? = null
            for ((index, uri) in uris.withIndex()) {
                if (index > 0) takePersistableRead(uri)
                val probed = if (index == 0) firstProbe else MediaProbe.probe(appContext, uri, null)
                val clip = MediaProbe.toClip(probed, startPositionMs = -1L)
                working = TimelineEngine.addClip(working, clip)
                lastClipId = clip.id
            }
            working = projectRepo.saveProject(working)
            refreshProjects()
            setActiveProject(working, initialSelectionId = lastClipId)
            onOpened(working.id)
        }
    }

    fun openProject(projectId: String, onOpened: () -> Unit = {}) {
        viewModelScope.launch {
            val loaded = projectRepo.loadProject(projectId) ?: return@launch
            setActiveProject(loaded)
            onOpened()
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            projectRepo.deleteProject(projectId)
            if (_editorState.value.project?.id == projectId) {
                history = null
                _editorState.value = EditorUiState()
            }
            refreshProjects()
        }
    }

    fun duplicateProject(project: CalyProject) {
        viewModelScope.launch {
            projectRepo.duplicateProject(project)
            refreshProjects()
        }
    }

    fun importProjectJson(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            val imported = projectRepo.importProjectJsonFromUri(uri) ?: return@launch
            refreshProjects()
            setActiveProject(imported)
            onImported(imported.id)
        }
    }

    fun exportProjectJson(project: CalyProject, targetUri: Uri) {
        viewModelScope.launch {
            projectRepo.exportProjectJsonToUri(project, targetUri)
        }
    }

    private fun setActiveProject(project: CalyProject, initialSelectionId: String? = null) {
        history = TimelineHistory(project)
        val firstClip = initialSelectionId ?: project.tracks.firstOrNull()?.clips?.firstOrNull()?.id
        _playheadMs.value = 0L
        _editorState.value = EditorUiState(
            project = project,
            selectedClipId = firstClip,
            isPlaying = false,
            canUndo = false,
            canRedo = false
        )
        preloadProjectAssets(project)
    }

    private fun preloadProjectAssets(project: CalyProject) {
        project.tracks.flatMap { it.clips }.forEach { clip ->
            extractVisualAssetForClip(clip)
        }
    }

    private fun extractVisualAssetForClip(clip: Clip) {
        if (clip.kind == MediaKind.VIDEO) {
            if (_editorState.value.thumbnailStrips.containsKey(clip.id)) return
            viewModelScope.launch {
                val frameCount = ((clip.timelineDurationMs / 3500L).toInt() + 4).coerceIn(6, 20)
                val strip = thumbnailCache.loadStrip(
                    uri = clip.mediaUri,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs,
                    count = frameCount
                )
                if (strip.isNotEmpty()) {
                    _editorState.value = _editorState.value.copy(
                        thumbnailStrips = _editorState.value.thumbnailStrips + (clip.id to strip)
                    )
                }
            }
        } else if (clip.kind == MediaKind.IMAGE) {
            if (_editorState.value.thumbnailStrips.containsKey(clip.id)) return
            viewModelScope.launch {
                val thumb = withContext(Dispatchers.IO) {
                    runCatching {
                        val uri = Uri.parse(clip.mediaUri)
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        appContext.contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it, null, bounds)
                        }
                        var sample = 1
                        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                        while (maxDim / sample > 240) sample *= 2
                        val decode = BitmapFactory.Options().apply { inSampleSize = sample }
                        appContext.contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it, null, decode)
                        }
                    }.getOrNull()
                }
                if (thumb != null) {
                    _editorState.value = _editorState.value.copy(
                        thumbnailStrips = _editorState.value.thumbnailStrips + (clip.id to listOf(thumb))
                    )
                }
            }
        } else if (clip.kind == MediaKind.AUDIO) {
            if (_editorState.value.waveforms.containsKey(clip.id)) return
            viewModelScope.launch {
                val buckets = (clip.timelineDurationMs / 750L).toInt().coerceIn(72, 240)
                val peaks = MediaProbe.extractWaveformPeaks(appContext, clip.mediaUri, buckets)
                if (peaks.isNotEmpty()) {
                    _editorState.value = _editorState.value.copy(
                        waveforms = _editorState.value.waveforms + (clip.id to peaks)
                    )
                }
            }
        }
    }

    fun importMediaUris(
        uris: List<Uri>,
        forcedKind: MediaKind? = null,
        asOverlay: Boolean = false
    ) {
        if (uris.isEmpty()) return
        val currentProject = _editorState.value.project ?: return
        val wasEmpty = currentProject.clipCount == 0
        val currentPlayhead = _playheadMs.value
        viewModelScope.launch {
            var working = currentProject
            var firstAddedClip: Clip? = null
            var lastAddedClip: Clip? = null

            val overlayTrackId = if (asOverlay) {
                working.tracks.firstOrNull { it.type == TrackType.OVERLAY && !it.isLocked }?.id
                    ?: run {
                        working = TimelineEngine.addTrack(working, TrackType.OVERLAY)
                        working.tracks.last { it.type == TrackType.OVERLAY }.id
                    }
            } else {
                null
            }

            for ((index, uri) in uris.withIndex()) {
                takePersistableRead(uri)
                val probed = MediaProbe.probe(appContext, uri, forcedKind)
                if (wasEmpty && !asOverlay && index == 0 && probed.kind == MediaKind.VIDEO) {
                    val autoRatio = AspectRatio.fromDimensions(probed.width, probed.height)
                    working = TimelineEngine.setAspectRatio(working, autoRatio)
                }
                val baseClip = MediaProbe.toClip(
                    probed = probed,
                    startPositionMs = if (asOverlay) currentPlayhead else -1L
                )
                val clip = if (asOverlay) {
                    baseClip.copy(
                        transform = baseClip.transform.copy(scale = 0.58f)
                    )
                } else {
                    baseClip
                }
                working = TimelineEngine.addClip(
                    project = working,
                    clip = clip,
                    preferredTrackId = overlayTrackId
                )
                val placed = TimelineEngine.findClip(working, clip.id) ?: clip
                if (firstAddedClip == null) firstAddedClip = placed
                lastAddedClip = placed
                extractVisualAssetForClip(placed)
            }
            commitProject(working, selectClipId = lastAddedClip?.id)
            val focusClip = firstAddedClip ?: lastAddedClip
            if (focusClip != null) {
                _editorState.value = _editorState.value.copy(
                    isPlaying = false,
                    smoothScrollRequest = SmoothScrollRequest(
                        id = System.nanoTime(),
                        targetMs = focusClip.startPositionMs
                    )
                )
            }
        }
    }

    fun clearSmoothScrollRequest() {
        _editorState.value = _editorState.value.copy(smoothScrollRequest = null)
    }

    fun clearSnapGuide() {
        _editorState.value = _editorState.value.copy(snapGuideMs = null)
    }

    private fun takePersistableRead(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun addTrack(type: TrackType) {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.addTrack(project, type))
    }

    fun addTextClip(initialText: String = "Seu texto") {
        val project = _editorState.value.project ?: return
        val startMs = _playheadMs.value.coerceAtLeast(0L)
        val clipId = "text_${java.util.UUID.randomUUID().toString().take(8)}"
        val config = ClipTextConfig(text = initialText)
        val clip = Clip(
            id = clipId,
            mediaUri = "caly://text/$clipId",
            displayName = initialText,
            kind = MediaKind.TEXT,
            startPositionMs = startMs,
            trimStartMs = 0L,
            trimEndMs = 3_500L,
            sourceDurationMs = 3_500L,
            textConfig = config
        )
        val next = TimelineEngine.addClip(project, clip)
        commitProject(next, selectClipId = clipId)
        _editorState.value = _editorState.value.copy(
            isPlaying = false,
            inspectorTab = InspectorTab.TEXT_EDIT
        )
    }

    fun importCustomFontUri(uri: Uri) {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.kind != MediaKind.TEXT) return
        viewModelScope.launch {
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val fontsDir = java.io.File(appContext.filesDir, "fonts").apply { mkdirs() }
                    var rawName = "Fonte"
                    appContext.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            rawName = cursor.getString(0) ?: rawName
                        }
                    }
                    val ext = rawName.substringAfterLast('.', "ttf").lowercase().takeIf { it == "ttf" || it == "otf" } ?: "ttf"
                    val cleanBase = rawName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9 _-]"), "").trim().ifEmpty { "Fonte" }
                    val outFile = java.io.File(fontsDir, "${cleanBase}_${System.currentTimeMillis()}.$ext")
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    if (outFile.length() > 0L) outFile.absolutePath to cleanBase else null
                }.getOrNull()
            } ?: return@launch
            updateSelectedClip(commit = true) { c ->
                val cfg = c.textConfig ?: ClipTextConfig()
                c.copy(textConfig = cfg.copy(customFontPath = saved.first, customFontName = saved.second))
            }
        }
    }

    fun selectClip(clipId: String?) {
        val prevClip = _editorState.value.selectedClip
        val nextClip = _editorState.value.project?.let { TimelineEngine.findClip(it, clipId) }
        val prevGroup = when (prevClip?.kind) {
            MediaKind.AUDIO -> 1
            MediaKind.TEXT -> 2
            MediaKind.IMAGE -> 3
            else -> 0
        }
        val nextGroup = when (nextClip?.kind) {
            MediaKind.AUDIO -> 1
            MediaKind.TEXT -> 2
            MediaKind.IMAGE -> 3
            else -> 0
        }
        val keepTab = if (clipId == null || (prevClip != null && nextClip != null && prevGroup != nextGroup)) {
            InspectorTab.NONE
        } else {
            _editorState.value.inspectorTab
        }
        _editorState.value = _editorState.value.copy(
            selectedClipId = clipId,
            snapGuideMs = null,
            inspectorTab = keepTab,
            showImageCompareViewer = if (clipId == null || nextClip?.kind != MediaKind.IMAGE) false else _editorState.value.showImageCompareViewer
        )
    }

    fun selectClipAndOpenTransform(clipId: String) {
        _editorState.value = _editorState.value.copy(
            selectedClipId = clipId,
            snapGuideMs = null,
            inspectorTab = InspectorTab.TRANSFORM
        )
    }

    fun selectClipAndOpenTextEdit(clipId: String) {
        _editorState.value = _editorState.value.copy(
            selectedClipId = clipId,
            snapGuideMs = null,
            inspectorTab = InspectorTab.TEXT_EDIT
        )
    }

    fun detectBeatsForSelectedClip(sensitivity: Float = 1.32f) {
        val state = _editorState.value
        val clip = state.selectedClip ?: return
        viewModelScope.launch {
            val peaks = _editorState.value.waveforms[clip.id]
                ?: MediaProbe.extractWaveformPeaks(appContext, clip.mediaUri, 200).also { extracted ->
                    if (extracted.isNotEmpty()) {
                        _editorState.value = _editorState.value.copy(
                            waveforms = _editorState.value.waveforms + (clip.id to extracted)
                        )
                    }
                }
            if (peaks.size < 4) return@launch
            val bucketMs = clip.timelineDurationMs.toFloat() / peaks.size.toFloat()
            val detected = CalyNativeEngine.detectBeatsMs(peaks, bucketMs, sensitivity).toList()
            updateSelectedClip(commit = true) { c ->
                c.copy(audioConfig = c.audioConfig.copy(beatMarkersMs = detected))
            }
        }
    }

    fun clearBeatsForSelectedClip() {
        updateSelectedClip(commit = true) { c ->
            c.copy(audioConfig = c.audioConfig.copy(beatMarkersMs = emptyList()))
        }
    }

    fun runVoiceEnhancement(
        model: VoiceEnhanceModel,
        preset: VoiceEnhancePreset,
        strength: Float
    ) {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.kind != MediaKind.VIDEO && clip.kind != MediaKind.AUDIO) return
        voiceAiJob?.cancel()
        pausePreview()
        voiceAiJob = viewModelScope.launch {
            try {
                val wavPath = CalyVoiceAiEngine.enhanceClipAudio(
                    context = appContext,
                    clipId = clip.id,
                    mediaUri = clip.mediaUri,
                    model = model,
                    preset = preset,
                    strength = strength,
                    onUpdate = { _voiceAiProgress.value = it }
                )
                val latestProject = _editorState.value.project ?: return@launch
                val updated = TimelineEngine.updateClip(latestProject, clip.id) { c ->
                    c.copy(
                        audioConfig = c.audioConfig.copy(
                            voiceEnhanceEnabled = true,
                            voiceEnhanceModel = model,
                            voiceEnhancePreset = preset,
                            voiceEnhanceStrength = strength,
                            voiceEnhanceBypassCompare = false,
                            enhancedAudioPath = wavPath
                        )
                    )
                }
                commitProject(updated)
            } catch (_: kotlinx.coroutines.CancellationException) {
                _voiceAiProgress.value = VoiceAiProgress(stage = VoiceAiStage.IDLE)
            } catch (t: Throwable) {
                android.util.Log.e("CalyVoiceAi", "Voice enhancement failed for ${model.name}", t)
                _voiceAiProgress.value = VoiceAiProgress(
                    stage = VoiceAiStage.FAILED,
                    progress = 0f,
                    detail = t.message ?: "Erro ao processar voz com IA",
                    model = model,
                    clipId = clip.id
                )
            }
        }
    }

    fun cancelVoiceEnhancement() {
        voiceAiJob?.cancel()
        voiceAiJob = null
        _voiceAiProgress.value = VoiceAiProgress(stage = VoiceAiStage.IDLE)
    }

    fun dismissVoiceAiStatus() {
        _voiceAiProgress.value = VoiceAiProgress(stage = VoiceAiStage.IDLE)
    }

    fun remasterSelectedVoice(
        preset: VoiceEnhancePreset,
        strength: Float,
        commit: Boolean
    ) {
        val clip = _editorState.value.selectedClip ?: return
        val cfg = clip.audioConfig
        updateSelectedClip(commit = commit) { c ->
            c.copy(
                audioConfig = c.audioConfig.copy(
                    voiceEnhancePreset = preset,
                    voiceEnhanceStrength = strength
                )
            )
        }
        if (!cfg.voiceEnhanceEnabled) return
        voiceRemasterJob?.cancel()
        voiceRemasterJob = viewModelScope.launch {
            if (!commit) kotlinx.coroutines.delay(90L)
            val newPath = CalyVoiceAiEngine.remasterFromCache(
                context = appContext,
                clipId = clip.id,
                model = cfg.voiceEnhanceModel,
                preset = preset,
                strength = strength
            ) ?: return@launch
            val proj = _editorState.value.project ?: return@launch
            val next = TimelineEngine.updateClip(proj, clip.id) { c ->
                c.copy(
                    audioConfig = c.audioConfig.copy(
                        voiceEnhancePreset = preset,
                        voiceEnhanceStrength = strength,
                        enhancedAudioPath = newPath
                    )
                )
            }
            if (commit) commitProject(next) else previewProjectEdit(next)
        }
    }

    fun toggleVoiceBeforeAfter() {
        updateSelectedClip(commit = true) { c ->
            c.copy(
                audioConfig = c.audioConfig.copy(
                    voiceEnhanceBypassCompare = !c.audioConfig.voiceEnhanceBypassCompare
                )
            )
        }
    }

    fun disableVoiceEnhancement() {
        updateSelectedClip(commit = true) { c ->
            c.copy(
                audioConfig = c.audioConfig.copy(
                    voiceEnhanceEnabled = false,
                    voiceEnhanceBypassCompare = false
                )
            )
        }
    }

    fun deleteVoiceModel(model: VoiceEnhanceModel) {
        CalyVoiceAiEngine.deleteModel(appContext, model)
    }

    fun runImageEnhancement(
        model: ImageEnhanceModel,
        preset: ImageEnhancePreset,
        scaleFactor: ImageScaleFactor,
        strength: Float
    ) {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.kind != MediaKind.IMAGE) return
        imageAiJob?.cancel()
        pausePreview()
        imageAiJob = viewModelScope.launch {
            try {
                val result = CalyImageAiEngine.enhanceClipImage(
                    context = appContext,
                    clipId = clip.id,
                    mediaUri = clip.mediaUri,
                    model = model,
                    preset = preset,
                    scaleFactor = scaleFactor,
                    strength = strength,
                    hardwareProfile = hardwareProfile,
                    onUpdate = { _imageAiProgress.value = it }
                )
                val latestProject = _editorState.value.project ?: return@launch
                val updated = TimelineEngine.updateClip(latestProject, clip.id) { c ->
                    c.copy(
                        imageConfig = c.imageConfig.copy(
                            enhanceEnabled = true,
                            enhanceModel = model,
                            enhancePreset = preset,
                            scaleFactor = scaleFactor,
                            enhanceStrength = strength,
                            bypassCompare = false,
                            enhancedImagePath = result.outputPath,
                            sourceWidth = result.sourceWidth,
                            sourceHeight = result.sourceHeight,
                            outputWidth = result.outputWidth,
                            outputHeight = result.outputHeight
                        )
                    )
                }
                commitProject(updated)
            } catch (_: kotlinx.coroutines.CancellationException) {
                _imageAiProgress.value = ImageAiProgress(stage = ImageAiStage.IDLE)
            } catch (t: Throwable) {
                android.util.Log.e("CalyImageAi", "Image enhancement failed for ${model.name}", t)
                _imageAiProgress.value = ImageAiProgress(
                    stage = ImageAiStage.FAILED,
                    progress = 0f,
                    detail = t.message ?: "Erro ao melhorar imagem com IA",
                    model = model,
                    clipId = clip.id
                )
            }
        }
    }

    fun cancelImageEnhancement() {
        imageAiJob?.cancel()
        imageAiJob = null
        _imageAiProgress.value = ImageAiProgress(stage = ImageAiStage.IDLE)
    }

    fun dismissImageAiStatus() {
        _imageAiProgress.value = ImageAiProgress(stage = ImageAiStage.IDLE)
    }

    fun remasterSelectedImage(
        preset: ImageEnhancePreset,
        strength: Float,
        commit: Boolean
    ) {
        val clip = _editorState.value.selectedClip ?: return
        if (clip.kind != MediaKind.IMAGE) return
        val cfg = clip.imageConfig
        updateSelectedClip(commit = commit) { c ->
            c.copy(
                imageConfig = c.imageConfig.copy(
                    enhancePreset = preset,
                    enhanceStrength = strength
                )
            )
        }
        if (!cfg.enhanceEnabled) return
        imageRemasterJob?.cancel()
        imageRemasterJob = viewModelScope.launch {
            if (!commit) kotlinx.coroutines.delay(95L)
            val newPath = CalyImageAiEngine.remasterFromCache(
                context = appContext,
                clipId = clip.id,
                model = cfg.enhanceModel,
                scaleFactor = cfg.scaleFactor,
                preset = preset,
                strength = strength
            ) ?: return@launch
            val proj = _editorState.value.project ?: return@launch
            val next = TimelineEngine.updateClip(proj, clip.id) { c ->
                c.copy(
                    imageConfig = c.imageConfig.copy(
                        enhancePreset = preset,
                        enhanceStrength = strength,
                        enhancedImagePath = newPath
                    )
                )
            }
            if (commit) commitProject(next) else previewProjectEdit(next)
        }
    }

    fun toggleImageBeforeAfter() {
        updateSelectedClip(commit = true) { c ->
            c.copy(
                imageConfig = c.imageConfig.copy(
                    bypassCompare = !c.imageConfig.bypassCompare
                )
            )
        }
    }

    fun disableImageEnhancement() {
        _editorState.value = _editorState.value.copy(showImageCompareViewer = false)
        updateSelectedClip(commit = true) { c ->
            c.copy(
                imageConfig = c.imageConfig.copy(
                    enhanceEnabled = false,
                    bypassCompare = false
                )
            )
        }
    }

    fun deleteImageModel(model: ImageEnhanceModel) {
        CalyImageAiEngine.deleteModel(appContext, model)
    }

    fun setShowImageCompareViewer(show: Boolean) {
        if (show) pausePreview()
        _editorState.value = _editorState.value.copy(showImageCompareViewer = show)
    }

    fun setInspectorTab(tab: InspectorTab) {
        val next = if (_editorState.value.inspectorTab == tab) InspectorTab.NONE else tab
        _editorState.value = _editorState.value.copy(inspectorTab = next)
    }

    fun splitAtPlayhead() {
        val state = _editorState.value
        val project = state.project ?: return
        val playhead = _playheadMs.value
        val targetClipId = state.selectedClipId?.takeIf { id ->
            val c = TimelineEngine.findClip(project, id)
            c != null && playhead > c.startPositionMs && playhead < c.endPositionMs
        } ?: project.tracks
            .asSequence()
            .filter { !it.isLocked }
            .flatMap { it.clips.asSequence() }
            .firstOrNull { playhead > it.startPositionMs && playhead < it.endPositionMs }
            ?.id ?: return

        val targetTrackIndex = project.tracks.indexOfFirst { t -> t.clips.any { it.id == targetClipId } }
        val next = TimelineEngine.splitClip(project, targetClipId, playhead)
        if (next != project) {
            commitProject(next, selectClipId = targetClipId)
            if (targetTrackIndex >= 0) {
                _editorState.value = _editorState.value.copy(
                    splitEffect = SplitEffectEvent(
                        id = System.nanoTime(),
                        trackIndex = targetTrackIndex,
                        splitTimeMs = playhead
                    )
                )
            }
            preloadProjectAssets(next)
        }
    }

    fun clearSplitEffect() {
        _editorState.value = _editorState.value.copy(splitEffect = null)
    }

    fun trimSelectedStart(deltaMs: Long, commit: Boolean) {
        val state = _editorState.value
        val project = state.project ?: return
        val clipId = state.selectedClipId ?: return
        val next = TimelineEngine.trimClipStart(project, clipId, deltaMs)
        if (commit) commitProject(next) else previewProjectEdit(next)
    }

    fun trimSelectedEnd(deltaMs: Long, commit: Boolean) {
        val state = _editorState.value
        val project = state.project ?: return
        val clipId = state.selectedClipId ?: return
        val next = TimelineEngine.trimClipEnd(project, clipId, deltaMs)
        if (commit) commitProject(next) else previewProjectEdit(next)
    }

    fun moveClip(clipId: String, targetTrackId: String, desiredStartMs: Long, commit: Boolean) {
        val state = _editorState.value
        val project = state.project ?: return
        val snapThresholdMs = (14f / state.pixelsPerSecond * 1000f).toLong().coerceIn(80L, 260L)
        val result = TimelineEngine.moveClip(
            project = project,
            clipId = clipId,
            targetTrackId = targetTrackId,
            desiredStartMs = desiredStartMs,
            playheadMs = _playheadMs.value,
            snapThresholdMs = snapThresholdMs
        )
        _editorState.value = _editorState.value.copy(
            snapGuideMs = if (commit) null else result.snapGuideMs
        )
        if (commit) commitProject(result.project) else previewProjectEdit(result.project)
    }

    fun duplicateSelectedClip() {
        val state = _editorState.value
        val project = state.project ?: return
        val clipId = state.selectedClipId ?: return
        val next = TimelineEngine.duplicateClip(project, clipId)
        commitProject(next)
        preloadProjectAssets(next)
    }

    fun deleteSelectedClip() {
        val state = _editorState.value
        val project = state.project ?: return
        val clipId = state.selectedClipId ?: return
        val trackIndex = project.tracks.indexOfFirst { t -> t.clips.any { it.id == clipId } }
        val track = project.tracks.getOrNull(trackIndex)
        val clip = track?.clips?.firstOrNull { it.id == clipId }
        val next = TimelineEngine.deleteClip(project, clipId)
        val nextMax = next.totalDurationMs.coerceAtLeast(0L)
        val currentPlayhead = _playheadMs.value
        val needsPullBack = currentPlayhead > nextMax
        val targetPlayhead = currentPlayhead.coerceAtMost(nextMax)
        commitProject(next, selectClipId = null)
        _playheadMs.value = targetPlayhead
        _editorState.value = _editorState.value.copy(
            inspectorTab = InspectorTab.NONE,
            smoothScrollRequest = if (needsPullBack) {
                SmoothScrollRequest(id = System.nanoTime(), targetMs = targetPlayhead)
            } else {
                _editorState.value.smoothScrollRequest
            },
            deleteEffect = if (clip != null && track != null && trackIndex >= 0) {
                DeleteEffectEvent(
                    id = System.nanoTime(),
                    trackIndex = trackIndex,
                    startPositionMs = clip.startPositionMs,
                    durationMs = clip.timelineDurationMs,
                    accentColorArgb = track.accentColorArgb
                )
            } else {
                null
            }
        )
    }

    fun clearDeleteEffect() {
        _editorState.value = _editorState.value.copy(deleteEffect = null)
    }

    fun requestConvertVideoToAudio(
        clipId: String,
        targetAudioTrackId: String,
        desiredStartMs: Long
    ) {
        val project = _editorState.value.project ?: return
        val clip = TimelineEngine.findClip(project, clipId) ?: return
        if (clip.kind != MediaKind.VIDEO) return
        _editorState.value = _editorState.value.copy(
            snapGuideMs = null,
            pendingAudioConversion = PendingAudioConversion(
                clipId = clip.id,
                clipName = clip.displayName,
                targetAudioTrackId = targetAudioTrackId,
                desiredStartMs = desiredStartMs.coerceAtLeast(0L)
            )
        )
    }

    fun dismissConvertVideoToAudio() {
        _editorState.value = _editorState.value.copy(pendingAudioConversion = null)
    }

    fun confirmConvertVideoToAudio(keepOriginalVideoMuted: Boolean) {
        val pending = _editorState.value.pendingAudioConversion ?: return
        val project = _editorState.value.project ?: return
        val sourceTrack = project.tracks.firstOrNull { t -> t.clips.any { it.id == pending.clipId } }
        val targetIndex = project.tracks.indexOfFirst { it.id == pending.targetAudioTrackId }
            .takeIf { it >= 0 }
            ?: project.tracks.indexOfFirst { it.type == TrackType.AUDIO }
        val targetTrack = project.tracks.getOrNull(targetIndex)

        val (nextProject, audioClip) = TimelineEngine.convertVideoToAudio(
            project = project,
            clipId = pending.clipId,
            targetAudioTrackId = pending.targetAudioTrackId,
            desiredStartMs = pending.desiredStartMs,
            keepOriginalVideoMuted = keepOriginalVideoMuted
        )

        _editorState.value = _editorState.value.copy(pendingAudioConversion = null)
        if (audioClip != null && targetTrack != null && targetIndex >= 0) {
            commitProject(nextProject, selectClipId = audioClip.id)
            _editorState.value = _editorState.value.copy(
                thumbnailStrips = _editorState.value.thumbnailStrips - audioClip.id,
                audioMorphEffect = AudioMorphEffectEvent(
                    id = System.nanoTime(),
                    trackIndex = targetIndex,
                    startPositionMs = audioClip.startPositionMs,
                    durationMs = audioClip.timelineDurationMs,
                    fromColorArgb = sourceTrack?.accentColorArgb ?: 0xFF7C4DFFL,
                    toColorArgb = targetTrack.accentColorArgb
                )
            )
            extractVisualAssetForClip(audioClip)
        }
    }

    fun clearAudioMorphEffect() {
        _editorState.value = _editorState.value.copy(audioMorphEffect = null)
    }

    fun updateSelectedClip(commit: Boolean = true, updater: (Clip) -> Clip) {
        val state = _editorState.value
        val project = state.project ?: return
        val clipId = state.selectedClipId ?: return
        val playhead = _playheadMs.value
        val next = TimelineEngine.updateClip(project, clipId) { prev ->
            val localMs = (playhead - prev.startPositionMs).coerceIn(0L, prev.timelineDurationMs)
            val mutated = updater(prev)
            TimelineEngine.syncAutoKeyframes(prev, mutated, localMs)
        }
        if (commit) commitProject(next) else previewProjectEdit(next)
    }

    fun defaultKeyframePropertiesForCurrentContext(clip: Clip, tab: InspectorTab): Set<AnimatableProperty> = when {
        clip.kind == MediaKind.AUDIO || tab == InspectorTab.AUDIO || tab == InspectorTab.FADE || tab == InspectorTab.AUDIO_EQ ->
            setOf(AnimatableProperty.VOLUME)
        tab == InspectorTab.COLOR ->
            setOf(
                AnimatableProperty.EXPOSURE,
                AnimatableProperty.CONTRAST,
                AnimatableProperty.SATURATION,
                AnimatableProperty.TEMPERATURE,
                AnimatableProperty.VIGNETTE
            )
        else ->
            setOf(
                AnimatableProperty.SCALE,
                AnimatableProperty.POS_X,
                AnimatableProperty.POS_Y,
                AnimatableProperty.ROTATION,
                AnimatableProperty.OPACITY
            )
    }

    fun toggleKeyframeAtPlayhead(properties: Set<AnimatableProperty>? = null) {
        val state = _editorState.value
        val project = state.project ?: return
        val clip = state.selectedClip ?: return
        val localMs = (_playheadMs.value - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val targetProps = properties ?: defaultKeyframePropertiesForCurrentContext(clip, state.inspectorTab)
        val next = TimelineEngine.toggleKeyframesAt(
            project = project,
            clipId = clip.id,
            localTimeMs = localMs,
            properties = targetProps
        )
        commitProject(next)
    }

    fun updateKeyframeEasingAtPlayhead(
        easing: BezierEasing,
        properties: Set<AnimatableProperty>? = null,
        commit: Boolean = true
    ) {
        val state = _editorState.value
        val project = state.project ?: return
        val clip = state.selectedClip ?: return
        val localMs = (_playheadMs.value - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val next = TimelineEngine.updateSegmentEasing(
            project = project,
            clipId = clip.id,
            localTimeMs = localMs,
            easing = easing,
            properties = properties
        )
        if (commit) commitProject(next) else previewProjectEdit(next)
    }

    fun clearKeyframesOnSelected(properties: Set<AnimatableProperty>? = null) {
        val state = _editorState.value
        val project = state.project ?: return
        val clipId = state.selectedClipId ?: return
        val next = TimelineEngine.clearKeyframes(project, clipId, properties)
        commitProject(next)
    }

    fun jumpToPreviousKeyframe(properties: Set<AnimatableProperty>? = null) {
        val state = _editorState.value
        val clip = state.selectedClip ?: return
        val localMs = (_playheadMs.value - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val prevLocal = TimelineEngine.previousKeyframeMs(clip, localMs, properties) ?: return
        val targetGlobal = (clip.startPositionMs + prevLocal).coerceAtLeast(0L)
        _editorState.value = _editorState.value.copy(
            isPlaying = false,
            smoothScrollRequest = SmoothScrollRequest(id = System.nanoTime(), targetMs = targetGlobal)
        )
    }

    fun jumpToNextKeyframe(properties: Set<AnimatableProperty>? = null) {
        val state = _editorState.value
        val clip = state.selectedClip ?: return
        val localMs = (_playheadMs.value - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
        val nextLocal = TimelineEngine.nextKeyframeMs(clip, localMs, properties) ?: return
        val targetGlobal = (clip.startPositionMs + nextLocal).coerceAtLeast(0L)
        _editorState.value = _editorState.value.copy(
            isPlaying = false,
            smoothScrollRequest = SmoothScrollRequest(id = System.nanoTime(), targetMs = targetGlobal)
        )
    }

    fun toggleTrackMute(trackId: String) {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.toggleTrackMute(project, trackId))
    }

    fun toggleTrackLock(trackId: String) {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.toggleTrackLock(project, trackId))
    }

    fun toggleTrackVisibility(trackId: String) {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.toggleTrackVisibility(project, trackId))
    }

    fun toggleRippleMode() {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.toggleRippleMode(project))
    }

    fun toggleSnapping() {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.toggleSnapping(project))
    }

    fun setAspectRatio(aspectRatio: AspectRatio) {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.setAspectRatio(project, aspectRatio))
    }

    fun updateExportSettings(settings: ExportSettings) {
        val project = _editorState.value.project ?: return
        commitProject(TimelineEngine.setExportSettings(project, settings))
    }

    fun setZoom(pixelsPerSecond: Float) {
        _editorState.value = _editorState.value.copy(
            pixelsPerSecond = pixelsPerSecond.coerceIn(24f, 220f)
        )
    }

    fun scrubTo(positionMs: Long) {
        val current = _editorState.value
        val maxDuration = (current.project?.totalDurationMs ?: 0L).coerceAtLeast(1000L)
        val clamped = positionMs.coerceIn(0L, maxDuration)
        _playheadMs.value = clamped
        if (current.isPlaying) {
            _editorState.value = current.copy(isPlaying = false)
        }
    }

    fun seekFromPlayback(positionMs: Long) {
        val current = _editorState.value
        if (!current.isPlaying) return
        val maxDuration = (current.project?.totalDurationMs ?: 0L).coerceAtLeast(1000L)
        _playheadMs.value = positionMs.coerceIn(0L, maxDuration)
    }

    fun seekTo(positionMs: Long) {
        val current = _editorState.value
        val maxDuration = (current.project?.totalDurationMs ?: 0L).coerceAtLeast(1000L)
        _playheadMs.value = positionMs.coerceIn(0L, maxDuration)
        _editorState.value = current.copy(
            externalSeekNonce = current.externalSeekNonce + 1L
        )
    }

    fun stepFrame(direction: Int) {
        val fps = (_editorState.value.project?.frameRate ?: 30).coerceAtLeast(24)
        val frameMs = (1000L / fps).coerceAtLeast(16L)
        seekTo(_playheadMs.value + direction * frameMs)
    }

    fun setPlaying(playing: Boolean) {
        _editorState.value = _editorState.value.copy(isPlaying = playing)
    }

    fun setShowExportSheet(show: Boolean) {
        if (!show && exportState.value !is ExportUiState.Exporting) {
            ExportStateBus.reset()
        }
        _editorState.value = _editorState.value.copy(showExportSheet = show)
    }

    fun startHardwareExport() {
        val project = _editorState.value.project ?: return
        pauseAndClearPreview()
        CalyExportService.start(appContext, project)
    }

    fun cancelHardwareExport() {
        CalyExportService.cancel(appContext)
    }

    fun undo() {
        val hist = history ?: return
        if (!hist.canUndo) return
        val prev = hist.undo()
        applyHistoryState(prev)
    }

    fun redo() {
        val hist = history ?: return
        if (!hist.canRedo) return
        val next = hist.redo()
        applyHistoryState(next)
    }

    private fun commitProject(next: CalyProject, selectClipId: String? = _editorState.value.selectedClipId) {
        val hist = history ?: TimelineHistory(next).also { history = it }
        val committed = hist.commit(next)
        val prevPlayhead = _playheadMs.value
        val clampedPlayhead = prevPlayhead.coerceIn(0L, committed.totalDurationMs.coerceAtLeast(0L))
        if (clampedPlayhead != prevPlayhead) {
            _playheadMs.value = clampedPlayhead
        }
        _editorState.value = _editorState.value.copy(
            project = committed,
            externalSeekNonce = if (clampedPlayhead != prevPlayhead) {
                _editorState.value.externalSeekNonce + 1L
            } else {
                _editorState.value.externalSeekNonce
            },
            selectedClipId = selectClipId?.takeIf { TimelineEngine.findClip(committed, it) != null },
            canUndo = hist.canUndo,
            canRedo = hist.canRedo
        )
        viewModelScope.launch {
            projectRepo.saveProject(committed)
            refreshProjects()
        }
    }

    private fun previewProjectEdit(next: CalyProject) {
        val hist = history ?: return
        hist.replaceCurrent(next)
        val prevPlayhead = _playheadMs.value
        val clampedPlayhead = prevPlayhead.coerceIn(0L, next.totalDurationMs.coerceAtLeast(0L))
        if (clampedPlayhead != prevPlayhead) {
            _playheadMs.value = clampedPlayhead
        }
        _editorState.value = _editorState.value.copy(
            project = next
        )
    }

    private fun applyHistoryState(project: CalyProject) {
        val hist = history ?: return
        val prevPlayhead = _playheadMs.value
        val clampedPlayhead = prevPlayhead.coerceIn(0L, project.totalDurationMs.coerceAtLeast(0L))
        if (clampedPlayhead != prevPlayhead) {
            _playheadMs.value = clampedPlayhead
        }
        _editorState.value = _editorState.value.copy(
            project = project,
            externalSeekNonce = if (clampedPlayhead != prevPlayhead) {
                _editorState.value.externalSeekNonce + 1L
            } else {
                _editorState.value.externalSeekNonce
            },
            selectedClipId = _editorState.value.selectedClipId?.takeIf {
                TimelineEngine.findClip(project, it) != null
            },
            canUndo = hist.canUndo,
            canRedo = hist.canRedo
        )
        viewModelScope.launch {
            projectRepo.saveProject(project)
            refreshProjects()
        }
    }

    override fun onCleared() {
        voiceAiJob?.cancel()
        voiceRemasterJob?.cancel()
        imageAiJob?.cancel()
        imageRemasterJob?.cancel()
        runCatching { previewPlayer.release() }
        runCatching { overlayPlayer.release() }
        runCatching { audioTrackPlayer.release() }
        runCatching { voiceTrackPlayer.release() }
        thumbnailCache.clear()
        super.onCleared()
    }
}
