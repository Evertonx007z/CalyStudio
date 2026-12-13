package com.caly.studio.engine.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodecInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.caly.studio.core.model.CalyProject
import com.caly.studio.core.model.CalyProjectSerializer
import com.caly.studio.core.model.ExportCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(
        val progressPercent: Int,
        val elapsedMs: Long
    ) : ExportUiState
    data class Completed(
        val outputUri: Uri,
        val displayName: String,
        val fileSizeBytes: Long,
        val durationMs: Long
    ) : ExportUiState
    data class Failed(val message: String) : ExportUiState
}

object ExportStateBus {
    private val mutableState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val state: StateFlow<ExportUiState> = mutableState.asStateFlow()

    internal fun emit(next: ExportUiState) {
        mutableState.value = next
    }

    fun reset() {
        mutableState.value = ExportUiState.Idle
    }
}

@UnstableApi
class CalyExportService : Service() {
    private var activeTransformer: Transformer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val progressHolder = ProgressHolder()
    private var startTimeMs = 0L
    private var tempOutputFile: File? = null
    private var currentProjectName: String = "CalyStudio"

    private val progressRunnable = object : Runnable {
        override fun run() {
            val transformer = activeTransformer ?: return
            val state = transformer.getProgress(progressHolder)
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                val pct = progressHolder.progress.coerceIn(0, 100)
                ExportStateBus.emit(
                    ExportUiState.Exporting(
                        progressPercent = pct,
                        elapsedMs = System.currentTimeMillis() - startTimeMs
                    )
                )
                updateNotification(pct)
            }
            mainHandler.postDelayed(this, 120L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelCurrentExport()
            stopSelf()
            return START_NOT_STICKY
        }

        val rawJson = intent?.getStringExtra(EXTRA_PROJECT_JSON)
        if (rawJson.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val project = runCatching { CalyProjectSerializer.decode(rawJson) }.getOrNull()
        if (project == null) {
            ExportStateBus.emit(ExportUiState.Failed("Invalid project payload"))
            stopSelf()
            return START_NOT_STICKY
        }

        currentProjectName = project.name
        ensureChannel()
        startForegroundCompat(0)
        startHardwareExport(project)
        return START_NOT_STICKY
    }

    private fun startHardwareExport(project: CalyProject) {
        val composition = CalyCompositionBuilder.buildExportComposition(project)
        if (composition == null) {
            ExportStateBus.emit(ExportUiState.Failed("Add at least one video or image clip before exporting"))
            stopSelf()
            return
        }

        val cacheDir = File(cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "CalyStudio" }
        val outFile = File(cacheDir, "${safeName}_$stamp.mp4")
        if (outFile.exists()) outFile.delete()
        tempOutputFile = outFile

        val bitrateBps = (project.exportSettings.bitrateMbps * 1_000_000).coerceIn(2_000_000, 80_000_000)
        val videoEncoderSettings = VideoEncoderSettings.Builder()
            .setBitrate(bitrateBps)
            .setBitrateMode(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR)
            .build()

        val encoderFactory = DefaultEncoderFactory.Builder(this)
            .setRequestedVideoEncoderSettings(videoEncoderSettings)
            .setEnableFallback(true)
            .build()

        val decoderFactory = DefaultDecoderFactory.Builder(this)
            .setEnableDecoderFallback(true)
            .build()

        val assetLoaderFactory = DefaultAssetLoaderFactory(
            this,
            decoderFactory,
            Clock.DEFAULT,
            null
        )

        val targetMime = when (project.exportSettings.codec) {
            ExportCodec.HEVC -> MimeTypes.VIDEO_H265
            ExportCodec.H264 -> MimeTypes.VIDEO_H264
        }

        startTimeMs = System.currentTimeMillis()
        ExportStateBus.emit(ExportUiState.Exporting(0, 0L))

        val transformer = Transformer.Builder(this)
            .setAssetLoaderFactory(assetLoaderFactory)
            .setEncoderFactory(encoderFactory)
            .setVideoMimeType(targetMime)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    mainHandler.removeCallbacks(progressRunnable)
                    activeTransformer = null
                    val finalDuration = exportResult.durationMs.takeIf { it > 0L } ?: project.totalDurationMs
                    val publishedUri = publishToGallery(outFile, outFile.name)
                    val fileSize = outFile.length()
                    if (publishedUri != null) {
                        outFile.delete()
                        ExportStateBus.emit(
                            ExportUiState.Completed(
                                outputUri = publishedUri,
                                displayName = outFile.name,
                                fileSizeBytes = fileSize,
                                durationMs = finalDuration
                            )
                        )
                    } else {
                        ExportStateBus.emit(
                            ExportUiState.Completed(
                                outputUri = Uri.fromFile(outFile),
                                displayName = outFile.name,
                                fileSizeBytes = fileSize,
                                durationMs = finalDuration
                            )
                        )
                    }
                    stopSelf()
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    mainHandler.removeCallbacks(progressRunnable)
                    activeTransformer = null
                    outFile.delete()
                    ExportStateBus.emit(
                        ExportUiState.Failed(formatFriendlyExportError(exportException))
                    )
                    stopSelf()
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(composition, outFile.absolutePath)
        mainHandler.post(progressRunnable)
    }

    private fun formatFriendlyExportError(e: ExportException): String {
        return when (e.errorCode) {
            ExportException.ERROR_CODE_DECODER_INIT_FAILED,
            ExportException.ERROR_CODE_DECODING_FAILED ->
                "O decodificador de vídeo do aparelho ficou ocupado ou não suportou este formato. Tente novamente ou reduza a resolução/FPS."
            ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
            ExportException.ERROR_CODE_ENCODING_FAILED,
            ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
                "O codificador de hardware não suportou esta combinação de resolução/FPS/codec. Tente 1080p ou H.264."
            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
            ExportException.ERROR_CODE_IO_NO_PERMISSION ->
                "Não foi possível acessar o arquivo de mídia original. Reimporte o clipe e tente novamente."
            else -> e.cause?.localizedMessage?.take(140)
                ?: e.localizedMessage?.take(140)
                ?: "Falha inesperada durante a renderização (${e.errorCodeName})."
        }
    }

    private fun cancelCurrentExport() {
        mainHandler.removeCallbacks(progressRunnable)
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
        tempOutputFile?.delete()
        ExportStateBus.emit(ExportUiState.Idle)
    }

    private fun publishToGallery(sourceFile: File, displayName: String): Uri? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/CalyStudio")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = contentResolver.insert(collection, values) ?: return null
            contentResolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            uri
        }.getOrNull()
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "CalyStudio Render",
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundCompat(progress: Int) {
        val notification = buildNotification(progress)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(progress: Int) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(progress))
    }

    private fun buildNotification(progress: Int) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentTitle("CalyStudio")
        .setContentText("$currentProjectName - $progress%")
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(100, progress, progress == 0)
        .build()

    override fun onDestroy() {
        mainHandler.removeCallbacks(progressRunnable)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "caly_studio_export"
        private const val NOTIFICATION_ID = 4201
        private const val EXTRA_PROJECT_JSON = "extra_project_json"
        private const val ACTION_CANCEL = "com.caly.studio.action.CANCEL_EXPORT"

        fun start(context: Context, project: CalyProject) {
            val intent = Intent(context, CalyExportService::class.java).apply {
                putExtra(EXTRA_PROJECT_JSON, CalyProjectSerializer.encode(project))
            }
            context.startForegroundService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, CalyExportService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
