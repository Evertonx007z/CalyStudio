package com.caly.studio.engine.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.MediaKind
import com.caly.studio.engine.nativecore.CalyNativeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import java.util.UUID

data class ProbedMedia(
    val uri: String,
    val displayName: String,
    val kind: MediaKind,
    val durationMs: Long,
    val width: Int,
    val height: Int
)

object MediaProbe {
    suspend fun probe(context: Context, uri: Uri, forcedKind: MediaKind? = null): ProbedMedia =
        withContext(Dispatchers.IO) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val kind = forcedKind ?: when {
                mime.startsWith("audio/") -> MediaKind.AUDIO
                mime.startsWith("image/") -> MediaKind.IMAGE
                else -> MediaKind.VIDEO
            }
            val displayName = resolveDisplayName(context, uri)
            if (kind == MediaKind.IMAGE) {
                var imgW = 1920
                var imgH = 1080
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        var w = opts.outWidth
                        var h = opts.outHeight
                        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                            ExifInterface(stream).getAttributeInt(
                                ExifInterface.TAG_ORIENTATION,
                                ExifInterface.ORIENTATION_NORMAL
                            )
                        } ?: ExifInterface.ORIENTATION_NORMAL
                        if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                            orientation == ExifInterface.ORIENTATION_TRANSVERSE
                        ) {
                            val tmp = w
                            w = h
                            h = tmp
                        }
                        imgW = w
                        imgH = h
                    }
                }
                return@withContext ProbedMedia(
                    uri = uri.toString(),
                    displayName = displayName,
                    kind = MediaKind.IMAGE,
                    durationMs = 4000L,
                    width = imgW,
                    height = imgH
                )
            }

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(500L)
                    ?: 3000L
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 1920
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 1080
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                val (w, h) = if (rotation == 90 || rotation == 270) rawHeight to rawWidth else rawWidth to rawHeight
                ProbedMedia(
                    uri = uri.toString(),
                    displayName = displayName,
                    kind = kind,
                    durationMs = duration,
                    width = w,
                    height = h
                )
            } catch (_: Throwable) {
                ProbedMedia(
                    uri = uri.toString(),
                    displayName = displayName,
                    kind = kind,
                    durationMs = 4000L,
                    width = 1920,
                    height = 1080
                )
            } finally {
                runCatching { retriever.release() }
            }
        }

    fun toClip(probed: ProbedMedia, startPositionMs: Long = -1L): Clip = Clip(
        id = "clip_${UUID.randomUUID().toString().take(8)}",
        mediaUri = probed.uri,
        displayName = probed.displayName,
        kind = probed.kind,
        startPositionMs = startPositionMs,
        trimStartMs = 0L,
        trimEndMs = probed.durationMs,
        sourceDurationMs = probed.durationMs,
        width = probed.width,
        height = probed.height
    )

    suspend fun extractWaveformPeaks(
        context: Context,
        uriString: String,
        bucketCount: Int = 64
    ): FloatArray = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, Uri.parse(uriString), null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext FloatArray(0)
            }
            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return@withContext FloatArray(0)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            val maxSamples = 180_000
            val collected = ShortArray(maxSamples)
            var count = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var iterations = 0

            while (count < maxSamples && iterations < 400) {
                iterations++
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val remaining = shortBuf.remaining()
                        val stride = (remaining / 256).coerceAtLeast(1)
                        var idx = 0
                        while (idx < remaining && count < maxSamples) {
                            collected[count++] = shortBuf.get(idx)
                            idx += stride
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
            if (count == 0) return@withContext FloatArray(0)
            CalyNativeEngine.computeWaveformPeaks(collected.copyOf(count), bucketCount)
        } catch (_: Throwable) {
            FloatArray(0)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Media" } ?: "Media"
    }
}
