package com.caly.studio.engine.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.caly.studio.core.model.Clip
import com.caly.studio.engine.shaders.CalyTextRenderer

@UnstableApi
class CalyTextOverlay(
    private val textClips: List<Clip>,
    private val outWidth: Int,
    private val outHeight: Int
) : BitmapOverlay() {

    private var frameW = outWidth.coerceAtLeast(2)
    private var frameH = outHeight.coerceAtLeast(2)
    private val emptyBitmap: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private var bufferA: Bitmap? = null
    private var bufferB: Bitmap? = null
    private var useA = true

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        if (videoSize.width > 1 && videoSize.height > 1) {
            frameW = videoSize.width
            frameH = videoSize.height
        }
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val globalMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
        val activeClips = textClips.filter { clip ->
            globalMs >= clip.startPositionMs && globalMs < clip.endPositionMs
        }
        if (activeClips.isEmpty()) {
            return emptyBitmap
        }
        val target = obtainBuffer()
        val canvas = Canvas(target)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val w = target.width.toFloat()
        val h = target.height.toFloat()
        for (clip in activeClips) {
            val localMs = (globalMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
            CalyTextRenderer.drawTextClip(
                canvas = canvas,
                clip = clip,
                localMs = localMs,
                canvasWidth = w,
                canvasHeight = h
            )
        }
        return target
    }

    private fun obtainBuffer(): Bitmap {
        val desiredW = frameW.coerceAtLeast(2)
        val desiredH = frameH.coerceAtLeast(2)
        val current = if (useA) bufferA else bufferB
        val resolved = if (current != null && !current.isRecycled && current.width == desiredW && current.height == desiredH) {
            current
        } else {
            current?.takeIf { !it.isRecycled }?.recycle()
            Bitmap.createBitmap(desiredW, desiredH, Bitmap.Config.ARGB_8888).also { created ->
                if (useA) bufferA = created else bufferB = created
            }
        }
        useA = !useA
        return resolved
    }

    override fun release() {
        super.release()
        bufferA?.takeIf { !it.isRecycled }?.recycle()
        bufferB?.takeIf { !it.isRecycled }?.recycle()
        if (!emptyBitmap.isRecycled) emptyBitmap.recycle()
        bufferA = null
        bufferB = null
    }
}
