package com.caly.studio

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.caly.studio.core.designsystem.CalyMotion
import com.caly.studio.core.designsystem.CalyStudioTheme
import com.caly.studio.core.model.SurfaceThemeMode
import com.caly.studio.ui.editor.EditorScreen
import com.caly.studio.ui.home.HomeScreen
import com.caly.studio.ui.settings.SettingsScreen

@UnstableApi
class MainActivity : ComponentActivity() {
    private val pendingIncomingVideoUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureIncomingIntent(intent)

        setContent {
            val vm: StudioViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()
            val projects by vm.projects.collectAsStateWithLifecycle()
            val projectCovers by vm.projectCovers.collectAsStateWithLifecycle()
            val editorState by vm.editorState.collectAsStateWithLifecycle()
            val exportState by vm.exportState.collectAsStateWithLifecycle()
            val voiceAiProgress by vm.voiceAiProgress.collectAsStateWithLifecycle()
            val imageAiProgress by vm.imageAiProgress.collectAsStateWithLifecycle()
            val incomingUri by pendingIncomingVideoUri

            val systemDark = isSystemInDarkTheme()
            val darkBars = when (prefs.surfaceMode) {
                SurfaceThemeMode.AMOLED_BLACK, SurfaceThemeMode.DARK -> true
                SurfaceThemeMode.LIGHT -> false
                SurfaceThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(darkBars) {
                val style = if (darkBars) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            CalyStudioTheme(preferences = prefs) {
                val navController = rememberNavController()
                val enterDuration = if (prefs.motionPreference == com.caly.studio.core.model.MotionPreference.REDUCED) 120 else 260
                val exitDuration = if (prefs.motionPreference == com.caly.studio.core.model.MotionPreference.REDUCED) 100 else 200

                LaunchedEffect(incomingUri) {
                    val uri = incomingUri ?: return@LaunchedEffect
                    pendingIncomingVideoUri.value = null
                    vm.quickEditVideos(listOf(uri)) {
                        navController.navigate("editor") {
                            launchSingleTop = true
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        enterTransition = {
                            slideInHorizontally(
                                animationSpec = tween(enterDuration, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> (fullWidth * 0.18f).toInt() }
                            ) + fadeIn(tween(enterDuration, easing = FastOutSlowInEasing))
                        },
                        exitTransition = {
                            slideOutHorizontally(
                                animationSpec = tween(exitDuration, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
                            ) + fadeOut(tween(exitDuration, easing = FastOutSlowInEasing))
                        },
                        popEnterTransition = {
                            slideInHorizontally(
                                animationSpec = tween(enterDuration, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
                            ) + fadeIn(tween(enterDuration, easing = FastOutSlowInEasing))
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                animationSpec = tween(exitDuration, easing = FastOutSlowInEasing),
                                targetOffsetX = { fullWidth -> (fullWidth * 0.22f).toInt() }
                            ) + fadeOut(tween(exitDuration, easing = FastOutSlowInEasing))
                        }
                    ) {
                    composable("home") {
                        HomeScreen(
                            projects = projects,
                            projectCovers = projectCovers,
                            onCreateProject = { name, ratio, fps, res, uris ->
                                vm.createAndOpenProject(
                                    name = name,
                                    aspectRatio = ratio,
                                    frameRate = fps,
                                    resolution = res,
                                    initialMediaUris = uris,
                                    autoDetectRatio = false
                                ) {
                                    navController.navigate("editor")
                                }
                            },
                            onQuickEditVideos = { uris ->
                                vm.quickEditVideos(uris) {
                                    navController.navigate("editor")
                                }
                            },
                            onOpenProject = { id ->
                                vm.openProject(id) {
                                    navController.navigate("editor")
                                }
                            },
                            onDeleteProject = vm::deleteProject,
                            onDuplicateProject = vm::duplicateProject,
                            onImportProjectUri = { uri ->
                                vm.importProjectJson(uri) {
                                    navController.navigate("editor")
                                }
                            },
                            onExportProjectUri = vm::exportProjectJson,
                            onOpenSettings = { navController.navigate("settings") }
                        )
                    }

                    composable("editor") {
                        EditorScreen(
                            uiState = editorState,
                            playheadMsFlow = vm.playheadMs,
                            exoPlayer = vm.previewPlayer,
                            overlayPlayer = vm.overlayPlayer,
                            audioPlayer = vm.audioTrackPlayer,
                            voicePlayer = vm.voiceTrackPlayer,
                            liveAudioDsp = vm.liveAudioDsp,
                            hardwareProfile = vm.hardwareProfile,
                            exportState = exportState,
                            voiceAiProgress = voiceAiProgress,
                            imageAiProgress = imageAiProgress,
                            onBack = {
                                vm.pausePreview()
                                navController.popBackStack()
                            },
                            onDisposePreview = vm::pauseAndClearPreview,
                            onOpenSettings = { navController.navigate("settings") },
                            onImportMedia = { uris, kind, asOverlay ->
                                vm.importMediaUris(uris, kind, asOverlay)
                            },
                            onClearSmoothScroll = vm::clearSmoothScrollRequest,
                            onClearSnapGuide = vm::clearSnapGuide,
                            onAddTrack = vm::addTrack,
                            onAddText = { vm.addTextClip() },
                            onImportFont = vm::importCustomFontUri,
                            onSelectClip = vm::selectClip,
                            onSelectAndOpenTransform = vm::selectClipAndOpenTransform,
                            onSelectAndOpenTextEdit = vm::selectClipAndOpenTextEdit,
                            onSetInspectorTab = vm::setInspectorTab,
                            onSplit = vm::splitAtPlayhead,
                            onSplitEffectFinished = vm::clearSplitEffect,
                            onDeleteEffectFinished = vm::clearDeleteEffect,
                            onRequestConvertToAudio = vm::requestConvertVideoToAudio,
                            onConfirmConvertToAudio = vm::confirmConvertVideoToAudio,
                            onDismissConvertToAudio = vm::dismissConvertVideoToAudio,
                            onAudioMorphFinished = vm::clearAudioMorphEffect,
                            onDetectBeats = vm::detectBeatsForSelectedClip,
                            onClearBeats = vm::clearBeatsForSelectedClip,
                            onRunVoiceEnhance = vm::runVoiceEnhancement,
                            onCancelVoiceEnhance = vm::cancelVoiceEnhancement,
                            onDismissVoiceAiStatus = vm::dismissVoiceAiStatus,
                            onRemasterVoice = vm::remasterSelectedVoice,
                            onToggleVoiceBeforeAfter = vm::toggleVoiceBeforeAfter,
                            onDisableVoiceEnhance = vm::disableVoiceEnhancement,
                            onDeleteVoiceModel = vm::deleteVoiceModel,
                            onRunImageEnhance = vm::runImageEnhancement,
                            onCancelImageEnhance = vm::cancelImageEnhancement,
                            onDismissImageAiStatus = vm::dismissImageAiStatus,
                            onRemasterImage = vm::remasterSelectedImage,
                            onToggleImageBeforeAfter = vm::toggleImageBeforeAfter,
                            onDisableImageEnhance = vm::disableImageEnhancement,
                            onDeleteImageModel = vm::deleteImageModel,
                            onSetShowImageCompare = vm::setShowImageCompareViewer,
                            onTrimStart = vm::trimSelectedStart,
                            onTrimEnd = vm::trimSelectedEnd,
                            onMoveClip = vm::moveClip,
                            onDuplicate = vm::duplicateSelectedClip,
                            onDelete = vm::deleteSelectedClip,
                            onUpdateClip = vm::updateSelectedClip,
                            onToggleKeyframe = vm::toggleKeyframeAtPlayhead,
                            onUpdateKeyframeEasing = vm::updateKeyframeEasingAtPlayhead,
                            onClearKeyframes = vm::clearKeyframesOnSelected,
                            onJumpPrevKeyframe = vm::jumpToPreviousKeyframe,
                            onJumpNextKeyframe = vm::jumpToNextKeyframe,
                            onToggleTrackMute = vm::toggleTrackMute,
                            onToggleTrackLock = vm::toggleTrackLock,
                            onToggleTrackVisibility = vm::toggleTrackVisibility,
                            onToggleRipple = vm::toggleRippleMode,
                            onToggleSnap = vm::toggleSnapping,
                            onSetAspectRatio = vm::setAspectRatio,
                            onZoomChange = vm::setZoom,
                            onSeek = vm::seekTo,
                            onScrub = vm::scrubTo,
                            onPlaybackSeek = vm::seekFromPlayback,
                            onStepFrame = vm::stepFrame,
                            onSetPlaying = vm::setPlaying,
                            onUndo = vm::undo,
                            onRedo = vm::redo,
                            onShowExport = vm::setShowExportSheet,
                            onUpdateExportSettings = vm::updateExportSettings,
                            onStartExport = vm::startHardwareExport,
                            onCancelExport = vm::cancelHardwareExport
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            preferences = prefs,
                            hardwareProfile = vm.hardwareProfile,
                            onUpdatePreferences = vm::updatePreferences,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        captureIncomingIntent(intent)
    }

    private fun captureIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
        if (uri != null) {
            pendingIncomingVideoUri.value = uri
        }
    }
}
