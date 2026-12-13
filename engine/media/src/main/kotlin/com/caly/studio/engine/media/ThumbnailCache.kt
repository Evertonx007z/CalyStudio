package com.caly.studio.engine.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class ThumbnailCache(private val context: Context) {
    private val dispatcher = Dispatchers.IO.limitedParallelism(2)

    private val memoryCache = object : LruCache<String, Bitmap>(36 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun loadCover(uri: String): Bitmap? = withContext(dispatcher) {
        val key = "cover#$uri"
        memoryCache.get(key)?.let { return@withContext it }
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(uri))
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 3000L
            val targetUs = (durationMs * 180L).coerceIn(500_000L, 4_000_000L)
            val bmp = retriever.getScaledFrameAtTime(
                targetUs,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                360,
                220
            )
            if (bmp != null) memoryCache.put(key, bmp)
            bmp
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadStrip(
        uri: String,
        trimStartMs: Long,
        trimEndMs: Long,
        count: Int
    ): List<Bitmap> = withContext(dispatcher) {
        if (count <= 0) return@withContext emptyList()
        val span = (trimEndMs - trimStartMs).coerceAtLeast(100L)
        val step = span / count.coerceAtLeast(1)
        val results = mutableListOf<Bitmap>()
        var retriever: MediaMetadataRetriever? = null
        try {
            for (i in 0 until count) {
                val sampleMs = trimStartMs + step * i + step / 2
                val key = cacheKey(uri, sampleMs)
                val cached = memoryCache.get(key)
                if (cached != null) {
                    results += cached
                    continue
                }
                if (retriever == null) {
                    retriever = MediaMetadataRetriever().apply {
                        setDataSource(context, Uri.parse(uri))
                    }
                }
                val bmp = retriever.getScaledFrameAtTime(
                    sampleMs * 1000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    160,
                    108
                )
                if (bmp != null) {
                    memoryCache.put(key, bmp)
                    results += bmp
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever?.release() }
        }
        results
    }

    fun clear() {
        memoryCache.evictAll()
    }

    private fun cacheKey(uri: String, timeMs: Long): String {
        val bucket = (timeMs / 250L) * 250L
        return "$uri#$bucket"
    }
}
