package com.caly.studio.engine.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipColorGrade
import java.io.File
import kotlin.math.max
import kotlin.math.pow

@UnstableApi
class CalyImageOverlay(
    private val context: Context,
    private val imageClips: List<Clip>,
    private val outWidth: Int,
    private val outHeight: Int
) : BitmapOverlay() {

    private var frameW = outWidth.coerceAtLeast(2)
    private var frameH = outHeight.coerceAtLeast(2)
    private val emptyBitmap: Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
    private var bufferA: Bitmap? = null
    private var bufferB: Bitmap? = null
    private var useA = true
    private val bitmapCache = HashMap<String, Bitmap>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clipPath = Path()
    private val dstRect = RectF()
    private val srcRect = Rect()

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        if (videoSize.width > 1 && videoSize.height > 1) {
            frameW = videoSize.width
            frameH = videoSize.height
        }
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val globalMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
        val activeClips = imageClips.filter { clip ->
            globalMs >= clip.startPositionMs && globalMs < clip.endPositionMs
        }
        if (activeClips.isEmpty()) {
            return emptyBitmap
        }
        val target = obtainBuffer()
        val canvas = Canvas(target)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        val cw = target.width.toFloat()
        val ch = target.height.toFloat()
        val unit = (minOf(cw, ch) / 420f).coerceAtLeast(0.5f)

        for (clip in activeClips) {
            val bmp = loadClipBitmap(clip) ?: continue
            val localMs = (globalMs - clip.startPositionMs).coerceIn(0L, clip.timelineDurationMs)
            val transform = clip.evaluateTransformAt(localMs)
            val opacity = transform.opacity.coerceIn(0f, 1f)
            if (opacity <= 0.005f) continue

            val grade = clip.evaluateColorGradeAt(localMs)
            val mediaRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
            val canvasRatio = cw / ch.coerceAtLeast(1f)
            val fitW: Float
            val fitH: Float
            if (mediaRatio > canvasRatio) {
                fitW = cw
                fitH = cw / mediaRatio
            } else {
                fitH = ch
                fitW = ch * mediaRatio
            }

            val cx = cw * (0.5f + transform.translationX)
            val cy = ch * (0.5f + transform.translationY)
            val scale = transform.scale.coerceIn(0.15f, 4f)

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(transform.rotationDegrees)
            canvas.scale(scale, scale)

            dstRect.set(-fitW * 0.5f, -fitH * 0.5f, fitW * 0.5f, fitH * 0.5f)
            if (scale < 0.99f) {
                val corner = 12f * unit
                clipPath.reset()
                clipPath.addRoundRect(dstRect, corner, corner, Path.Direction.CW)
                canvas.clipPath(clipPath)
            }

            paint.alpha = (opacity * 255f).toInt().coerceIn(0, 255)
            paint.colorFilter = if (grade.isNeutral) {
                null
            } else {
                ColorMatrixColorFilter(buildColorMatrix(grade))
            }
            srcRect.set(0, 0, bmp.width, bmp.height)
            canvas.drawBitmap(bmp, srcRect, dstRect, paint)

            if (grade.vignette > 0.01f) {
                val radius = (max(fitW, fitH) * (0.95f - grade.vignette * 0.28f)).coerceAtLeast(1f)
                val vAlpha = (grade.vignette * 0.85f * opacity * 255f).toInt().coerceIn(0, 230)
                vignettePaint.shader = RadialGradient(
                    0f,
                    0f,
                    radius,
                    Color.TRANSPARENT,
                    Color.argb(vAlpha, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(dstRect, vignettePaint)
                vignettePaint.shader = null
            }

            canvas.restore()
        }
        return target
    }

    private fun loadClipBitmap(clip: Clip): Bitmap? {
        val cfg = clip.imageConfig
        val enhancedPath = cfg.enhancedImagePath
        val useEnhanced = cfg.enhanceEnabled && !cfg.bypassCompare &&
            !enhancedPath.isNullOrBlank() && File(enhancedPath).let { it.exists() && it.length() > 128L }
        val key = if (useEnhanced) "file:$enhancedPath" else "uri:${clip.mediaUri}"
        bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }

        val decoded = if (useEnhanced) {
            BitmapFactory.decodeFile(enhancedPath)
        } else {
            CalyImageAiEngine.decodeOrientedBitmap(context, clip.mediaUri, maxInputEdge = max(frameW, frameH).coerceAtLeast(1920))
        }
        if (decoded != null) {
            bitmapCache[key] = decoded
        }
        return decoded
    }

    private fun buildColorMatrix(grade: ClipColorGrade): ColorMatrix {
        val expScale = 2f.pow(grade.exposure * 1.4f)
        val c = 1f + grade.contrast * 0.85f
        val offset = 128f * (1f - c)
        val combined = ColorMatrix(
            floatArrayOf(
                c * expScale, 0f, 0f, 0f, offset + grade.temperature * 30f,
                0f, c * expScale, 0f, 0f, offset,
                0f, 0f, c * expScale, 0f, offset - grade.temperature * 30f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val sat = ColorMatrix().apply { setSaturation((1f + grade.saturation).coerceAtLeast(0f)) }
        combined.postConcat(sat)
        return combined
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
        bitmapCache.values.forEach { if (!it.isRecycled) it.recycle() }
        bitmapCache.clear()
        bufferA = null
        bufferB = null
    }
}
