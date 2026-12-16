package com.caly.studio.engine.shaders

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.TextAlignment
import com.caly.studio.core.model.TextAnimationType
import com.caly.studio.core.model.TextFontStyle
import com.caly.studio.core.model.TextLoopAnimation
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object CalyFontCache {
    private val fileCache = ConcurrentHashMap<String, Typeface>()
    private val styleCache = ConcurrentHashMap<String, Typeface>()

    fun resolveTypeface(config: ClipTextConfig): Typeface {
        val customPath = config.customFontPath
        if (!customPath.isNullOrBlank()) {
            val cached = fileCache[customPath]
            if (cached != null) {
                return applyWeightItalic(cached, config.fontWeight, config.italic, "custom:$customPath")
            }
            val file = File(customPath)
            if (file.exists() && file.length() > 0L) {
                val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (loaded != null) {
                    fileCache[customPath] = loaded
                    return applyWeightItalic(loaded, config.fontWeight, config.italic, "custom:$customPath")
                }
            }
        }
        val base = when (config.fontStyle) {
            TextFontStyle.MODERN_SANS -> Typeface.create("sans-serif", Typeface.NORMAL)
            TextFontStyle.BOLD_DISPLAY -> Typeface.create("sans-serif-black", Typeface.NORMAL)
            TextFontStyle.CONDENSED_IMPACT -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            TextFontStyle.CINEMA_SERIF -> Typeface.SERIF
            TextFontStyle.MONO_TECH -> Typeface.MONOSPACE
            TextFontStyle.ROUNDED_CLEAN -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            TextFontStyle.EDITORIAL_ITALIC -> Typeface.SERIF
            TextFontStyle.HAND_MARKER -> Typeface.create("cursive", Typeface.NORMAL)
        }
        return applyWeightItalic(base, config.fontWeight, config.italic, config.fontStyle.name)
    }

    private fun applyWeightItalic(
        base: Typeface,
        weight: Int,
        italic: Boolean,
        tag: String
    ): Typeface {
        val clampedWeight = weight.coerceIn(100, 950)
        val key = "$tag:$clampedWeight:$italic"
        return styleCache.getOrPut(key) {
            Typeface.create(base, clampedWeight, italic)
        }
    }
}

object CalyTextRenderer {
    private const val SCRAMBLE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#@%&*+=/?"
    private const val MAX_SPRITE_CACHE_BYTES = 18 * 1024 * 1024
    private const val MAX_SPRITE_EDGE_PX = 2048

    private val cyanFilter = PorterDuffColorFilter(Color.rgb(0, 240, 255), PorterDuff.Mode.SRC_ATOP)
    private val magentaFilter = PorterDuffColorFilter(Color.rgb(255, 30, 142), PorterDuff.Mode.SRC_ATOP)

    private class CachedSprite(
        val bitmap: Bitmap,
        val boxW: Float,
        val boxH: Float,
        val drawLeft: Float,
        val drawTop: Float,
        val drawW: Float,
        val drawH: Float
    )

    private class CachedTokenSprite(
        val bitmap: Bitmap,
        val drawLeft: Float,
        val drawTop: Float,
        val drawW: Float,
        val drawH: Float
    )

    private class CachedLayout(
        val lines: List<String>,
        val lineWidths: FloatArray,
        val maxLineWidth: Float,
        val glyphHeight: Float,
        val lineStep: Float,
        val ascent: Float,
        val totalTextH: Float,
        val boxW: Float,
        val boxH: Float
    )

    private class DrawScratch {
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val glitchPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            style = Paint.Style.FILL
        }
        val rect = RectF()
        val dstRect = RectF()
        val camera = Camera()
        val matrix = Matrix()
        val hueMatrix = ColorMatrix()
    }

    private val scratchThreadLocal = ThreadLocal.withInitial { DrawScratch() }

    private val blockSpriteCache = object : LruCache<String, CachedSprite>(MAX_SPRITE_CACHE_BYTES) {
        override fun sizeOf(key: String, value: CachedSprite): Int = value.bitmap.allocationByteCount.coerceAtLeast(1)
    }

    private val tokenSpriteCache = object : LruCache<String, CachedTokenSprite>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: CachedTokenSprite): Int = value.bitmap.allocationByteCount.coerceAtLeast(1)
    }

    private val layoutCache = LruCache<String, CachedLayout>(64)

    data class TextLayoutMetrics(
        val boxWidthPx: Float,
        val boxHeightPx: Float
    )

    fun measureTextBounds(
        config: ClipTextConfig,
        canvasWidth: Float,
        canvasHeight: Float
    ): TextLayoutMetrics {
        val unit = (min(canvasWidth, canvasHeight) / 420f).coerceAtLeast(0.25f)
        val layout = resolveLayout(config, config.resolvedDisplayText.ifEmpty { " " }, canvasWidth, unit)
        return TextLayoutMetrics(
            boxWidthPx = layout.boxW,
            boxHeightPx = layout.boxH
        )
    }

    fun drawTextClip(
        canvas: Canvas,
        clip: Clip,
        localMs: Long,
        canvasWidth: Float,
        canvasHeight: Float,
        bypassInOutAnimation: Boolean = false
    ) {
        val config = clip.textConfig ?: return
        val rawDisplay = config.resolvedDisplayText
        if (rawDisplay.isEmpty()) return

        val durMs = clip.timelineDurationMs.coerceAtLeast(100L)
        val clampedLocal = localMs.coerceIn(0L, durMs)
        val transform = clip.evaluateTransformAt(clampedLocal)
        if (transform.opacity <= 0.005f) return

        val unit = (min(canvasWidth, canvasHeight) / 420f).coerceAtLeast(0.25f)
        val inDur = config.inDurationMs.coerceIn(80L, durMs)
        val outDur = config.outDurationMs.coerceIn(80L, durMs)

        val inT = if (!bypassInOutAnimation && config.inAnimation != TextAnimationType.NONE && clampedLocal < inDur) {
            (clampedLocal.toFloat() / inDur.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
        val remaining = durMs - clampedLocal
        val outT = if (!bypassInOutAnimation && config.outAnimation != TextAnimationType.NONE && remaining < outDur) {
            (1f - remaining.toFloat() / outDur.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val activeAnim = when {
            outT > 0f && config.outAnimation != TextAnimationType.NONE -> config.outAnimation
            inT < 1f && config.inAnimation != TextAnimationType.NONE -> config.inAnimation
            else -> TextAnimationType.NONE
        }
        val animProgress = when {
            outT > 0f && config.outAnimation != TextAnimationType.NONE -> 1f - outT
            inT < 1f && config.inAnimation != TextAnimationType.NONE -> inT
            else -> 1f
        }
        val isExiting = outT > 0f && config.outAnimation != TextAnimationType.NONE

        val timeSec = clampedLocal / 1000f
        val loopSpeed = config.loopSpeed.coerceIn(0.2f, 3.5f)
        val loopIntensity = config.loopIntensity.coerceIn(0.1f, 2.5f)

        var animAlpha = 1f
        var animScaleX = 1f
        var animScaleY = 1f
        var animOffsetX = 0f
        var animOffsetY = 0f
        var animSkewX = 0f
        var animRotDeg = 0f
        var softFocusAmount = 0f
        var animTrackingDelta = 0f
        var flip3DAngleX = 0f
        var glitchStrength = 0f
        var useMaskClip = false
        var maskSlideDir = 0f

        when (activeAnim) {
            TextAnimationType.NONE -> Unit
            TextAnimationType.FADE_BLUR -> {
                val e = BezierEasing.EASE_OUT.evaluate(animProgress)
                animAlpha = e
                softFocusAmount = (1f - e)
                val s = 0.94f + 0.06f * e
                animScaleX = s
                animScaleY = s
            }
            TextAnimationType.MASK_SLIDE_UP -> {
                val e = BezierEasing.EMPHASIZED.evaluate(animProgress)
                useMaskClip = true
                maskSlideDir = if (isExiting) -1f else 1f
                animOffsetY = (1f - e) * maskSlideDir
                animAlpha = (animProgress * 2.2f).coerceIn(0f, 1f)
            }
            TextAnimationType.MASK_SLIDE_DOWN -> {
                val e = BezierEasing.EMPHASIZED.evaluate(animProgress)
                useMaskClip = true
                maskSlideDir = if (isExiting) 1f else -1f
                animOffsetY = (1f - e) * maskSlideDir
                animAlpha = (animProgress * 2.2f).coerceIn(0f, 1f)
            }
            TextAnimationType.TRACKING_EXPAND -> {
                val e = BezierEasing.EASE_OUT.evaluate(animProgress)
                animAlpha = e
                animTrackingDelta = (1f - e) * 0.42f
                val s = 1.08f - 0.08f * e
                animScaleX = s
                animScaleY = s
            }
            TextAnimationType.ELASTIC_POP -> {
                val s = evaluateElastic(animProgress)
                animScaleX = s.coerceAtLeast(0.01f)
                animScaleY = s.coerceAtLeast(0.01f)
                animAlpha = (animProgress * 3.5f).coerceIn(0f, 1f)
            }
            TextAnimationType.GLITCH_RGB -> {
                val inv = 1f - animProgress
                glitchStrength = inv
                val step = (clampedLocal / 32L).toInt()
                animOffsetX = seededNoise(step * 17 + 3) * inv * 24f * unit
                animOffsetY = seededNoise(step * 31 + 7) * inv * 6f * unit
                animAlpha = if (inv > 0.72f && step % 2 == 0) 0.35f else (animProgress * 1.6f).coerceIn(0f, 1f)
            }
            TextAnimationType.ROTATE_3D_FLIP -> {
                val e = BezierEasing.EASE_OUT.evaluate(animProgress)
                flip3DAngleX = (1f - e) * (if (isExiting) -86f else 86f)
                animAlpha = (e * 1.4f).coerceIn(0f, 1f)
            }
            TextAnimationType.WHIP_ZOOM -> {
                val e = BezierEasing.OVERSHOOT.evaluate(animProgress)
                val s = if (isExiting) {
                    1f + (1f - animProgress) * 1.35f
                } else {
                    2.35f - 1.35f * e
                }
                animScaleX = s.coerceAtLeast(0.05f)
                animScaleY = s.coerceAtLeast(0.05f)
                animAlpha = (animProgress * 2.5f).coerceIn(0f, 1f)
            }
            TextAnimationType.SLIDE_LEFT -> {
                val e = BezierEasing.SNAPPY.evaluate(animProgress)
                val inv = 1f - e
                animOffsetX = (if (isExiting) -1f else 1f) * inv * canvasWidth * 0.42f
                animSkewX = (if (isExiting) 1f else -1f) * inv * 0.24f
                animAlpha = (animProgress * 2.4f).coerceIn(0f, 1f)
            }
            TextAnimationType.KINETIC_CHAR_UP,
            TextAnimationType.KINETIC_WORD_POP,
            TextAnimationType.TYPEWRITER,
            TextAnimationType.DECODE_SCRAMBLE -> Unit
        }

        var loopOffsetX = 0f
        var loopOffsetY = 0f
        var loopScale = 1f
        var loopRotDeg = 0f
        var loopAlpha = 1f
        var hueShiftDeg = 0f
        var waveCharsPhase = -1f

        when (config.loopAnimation) {
            TextLoopAnimation.NONE -> Unit
            TextLoopAnimation.FLOAT -> {
                val phase = timeSec * loopSpeed * 2.2f
                loopOffsetY = sin(phase.toDouble()).toFloat() * 10f * unit * loopIntensity
                loopRotDeg = cos((phase * 0.6f).toDouble()).toFloat() * 1.6f * loopIntensity
            }
            TextLoopAnimation.PULSE -> {
                val phase = timeSec * loopSpeed * 3.1f
                loopScale = 1f + sin(phase.toDouble()).toFloat() * 0.065f * loopIntensity
            }
            TextLoopAnimation.WAVE_CHARS -> {
                waveCharsPhase = timeSec * loopSpeed * 4.5f
            }
            TextLoopAnimation.NEON_FLICKER -> {
                val t = timeSec * loopSpeed
                val fast = sin((t * 37.0)).toFloat()
                val dipCycle = (t % 2.1f)
                val dip = when {
                    dipCycle in 0.40f..0.46f -> 0.22f
                    dipCycle in 0.50f..0.54f -> 0.48f
                    dipCycle in 1.62f..1.66f -> 0.30f
                    else -> 0.92f + 0.08f * fast
                }
                loopAlpha = (1f - (1f - dip) * loopIntensity.coerceIn(0.2f, 1.2f)).coerceIn(0.15f, 1f)
            }
            TextLoopAnimation.GLITCH_PULSE -> {
                val period = (1.85f / loopSpeed).coerceAtLeast(0.45f)
                val phase = timeSec % period
                if (phase < 0.14f) {
                    val pulse = (1f - phase / 0.14f) * loopIntensity.coerceAtMost(1.5f)
                    glitchStrength = maxOf(glitchStrength, pulse * 0.85f)
                    val step = (clampedLocal / 28L).toInt()
                    loopOffsetX = seededNoise(step * 13 + 5) * 9f * unit * pulse
                }
            }
            TextLoopAnimation.WIGGLE -> {
                val t = timeSec * loopSpeed * 3.0
                val wx = (sin(t * 1.7) * 0.6 + sin(t * 3.9 + 1.1) * 0.4).toFloat()
                val wy = (cos(t * 2.1 + 0.5) * 0.6 + sin(t * 4.3 + 2.4) * 0.4).toFloat()
                val wr = (sin(t * 1.4 + 2.0) * 0.65 + cos(t * 3.2) * 0.35).toFloat()
                loopOffsetX = wx * 8f * unit * loopIntensity
                loopOffsetY = wy * 7f * unit * loopIntensity
                loopRotDeg = wr * 3.2f * loopIntensity
            }
            TextLoopAnimation.RAINBOW_SHIFT -> {
                hueShiftDeg = (timeSec * loopSpeed * 75f) % 360f
            }
        }

        val finalAlpha = (transform.opacity * animAlpha * loopAlpha).coerceIn(0f, 1f)
        if (finalAlpha <= 0.005f) return

        val scratch = scratchThreadLocal.get()!!
        val cx = canvasWidth * (0.5f + transform.translationX)
        val cy = canvasHeight * (0.5f + transform.translationY)

        val isTextContentDynamic = activeAnim == TextAnimationType.TYPEWRITER ||
            activeAnim == TextAnimationType.DECODE_SCRAMBLE ||
            abs(animTrackingDelta) > 0.001f

        val isPerCharKinetic = (activeAnim == TextAnimationType.KINETIC_CHAR_UP || waveCharsPhase >= 0f) &&
            abs(config.curveDegrees) <= 1f && !isTextContentDynamic

        val isPerWordKinetic = activeAnim == TextAnimationType.KINETIC_WORD_POP &&
            abs(config.curveDegrees) <= 1f && !isTextContentDynamic

        if (!isTextContentDynamic && !isPerCharKinetic && !isPerWordKinetic) {
            val sprite = obtainBlockSprite(config, rawDisplay, canvasWidth, unit)
            val boxRect = scratch.rect.apply {
                set(-sprite.boxW * 0.5f, -sprite.boxH * 0.5f, sprite.boxW * 0.5f, sprite.boxH * 0.5f)
            }

            canvas.save()
            canvas.translate(cx + loopOffsetX + (if (!useMaskClip) animOffsetX else 0f), cy + loopOffsetY)
            canvas.rotate(transform.rotationDegrees + animRotDeg + loopRotDeg)

            val totalScaleX = (transform.scale * animScaleX * loopScale).coerceIn(0.05f, 6f)
            val totalScaleY = (transform.scale * animScaleY * loopScale).coerceIn(0.05f, 6f)
            canvas.scale(totalScaleX, totalScaleY)

            if (abs(animSkewX) > 0.001f) {
                canvas.skew(animSkewX, 0f)
            }
            apply3DFlipIfNeeded(canvas, scratch, flip3DAngleX)

            drawBackdropIfEnabled(canvas, scratch, config, boxRect, unit, finalAlpha)

            if (useMaskClip) {
                val expand = maxOf(config.glowRadiusDp * unit, config.strokeWidthDp * unit, 8f * unit)
                canvas.clipRect(boxRect.left - expand, boxRect.top - expand, boxRect.right + expand, boxRect.bottom + expand)
                canvas.translate(0f, animOffsetY * (sprite.boxH * 1.15f))
            }

            drawSpriteWithEffects(
                canvas = canvas,
                scratch = scratch,
                bitmap = sprite.bitmap,
                left = sprite.drawLeft,
                top = sprite.drawTop,
                width = sprite.drawW,
                height = sprite.drawH,
                alpha = finalAlpha,
                unit = unit,
                glitchStrength = glitchStrength,
                softFocusAmount = softFocusAmount,
                hueShiftDeg = hueShiftDeg
            )
            canvas.restore()
            return
        }

        val effectiveText = when (activeAnim) {
            TextAnimationType.TYPEWRITER -> {
                val count = ((rawDisplay.length * animProgress) + 0.001f).toInt().coerceIn(0, rawDisplay.length)
                val showCursor = (clampedLocal / 260L) % 2L == 0L && animProgress < 0.99f
                val sub = rawDisplay.take(count)
                if (showCursor) "$sub|" else sub
            }
            TextAnimationType.DECODE_SCRAMBLE -> {
                val lockedCount = (rawDisplay.length * animProgress).toInt().coerceIn(0, rawDisplay.length)
                val tick = (clampedLocal / 42L).toInt()
                buildString(rawDisplay.length) {
                    rawDisplay.forEachIndexed { idx, ch ->
                        if (ch.isWhitespace() || idx < lockedCount) {
                            append(ch)
                        } else {
                            val hash = abs((idx * 37 + tick * 53 + ch.code * 11))
                            append(SCRAMBLE_ALPHABET[hash % SCRAMBLE_ALPHABET.length])
                        }
                    }
                }
            }
            else -> rawDisplay
        }

        val effectiveConfig = if (abs(animTrackingDelta) > 0.001f) {
            config.copy(letterSpacingEm = (config.letterSpacingEm + animTrackingDelta).coerceIn(-0.15f, 0.9f))
        } else {
            config
        }

        val layout = resolveLayout(effectiveConfig, effectiveText.ifEmpty { " " }, canvasWidth, unit)
        val boxRect = scratch.rect.apply {
            set(-layout.boxW * 0.5f, -layout.boxH * 0.5f, layout.boxW * 0.5f, layout.boxH * 0.5f)
        }

        canvas.save()
        canvas.translate(cx + loopOffsetX + animOffsetX, cy + loopOffsetY)
        canvas.rotate(transform.rotationDegrees + animRotDeg + loopRotDeg)

        val totalScaleX = (transform.scale * animScaleX * loopScale).coerceIn(0.05f, 6f)
        val totalScaleY = (transform.scale * animScaleY * loopScale).coerceIn(0.05f, 6f)
        canvas.scale(totalScaleX, totalScaleY)

        if (abs(animSkewX) > 0.001f) {
            canvas.skew(animSkewX, 0f)
        }
        apply3DFlipIfNeeded(canvas, scratch, flip3DAngleX)

        drawBackdropIfEnabled(canvas, scratch, effectiveConfig, boxRect, unit, finalAlpha)

        val startTopY = -layout.totalTextH * 0.5f + (layout.lineStep - layout.glyphHeight) * 0.5f - layout.ascent

        if (isPerCharKinetic) {
            drawCachedKineticCharacters(
                canvas = canvas,
                scratch = scratch,
                layout = layout,
                config = effectiveConfig,
                unit = unit,
                startTopY = startTopY,
                finalAlpha = finalAlpha,
                isCharUp = activeAnim == TextAnimationType.KINETIC_CHAR_UP,
                animProgress = animProgress,
                wavePhase = waveCharsPhase,
                loopIntensity = loopIntensity,
                glitchStrength = glitchStrength,
                hueShiftDeg = hueShiftDeg
            )
        } else if (isPerWordKinetic) {
            drawCachedKineticWords(
                canvas = canvas,
                scratch = scratch,
                layout = layout,
                config = effectiveConfig,
                unit = unit,
                startTopY = startTopY,
                finalAlpha = finalAlpha,
                animProgress = animProgress,
                glitchStrength = glitchStrength,
                hueShiftDeg = hueShiftDeg
            )
        } else {
            drawDynamicGpuLines(
                canvas = canvas,
                scratch = scratch,
                layout = layout,
                config = effectiveConfig,
                unit = unit,
                startTopY = startTopY,
                finalAlpha = finalAlpha,
                boxRect = boxRect,
                glitchStrength = glitchStrength,
                hueShiftDeg = hueShiftDeg
            )
        }

        canvas.restore()
    }

    private fun obtainBlockSprite(
        config: ClipTextConfig,
        rawText: String,
        canvasWidth: Float,
        unit: Float
    ): CachedSprite {
        val unitBucket = (unit * 20f).roundToInt()
        val widthBucket = (canvasWidth / 24f).roundToInt()
        val key = buildSpriteKey(config, rawText, unitBucket, widthBucket)
        blockSpriteCache.get(key)?.let { return it }

        val layout = resolveLayout(config, rawText.ifEmpty { " " }, canvasWidth, unit)
        val extraPad = computeEffectsPadding(config, unit)
        val rawW = (layout.boxW + extraPad * 2f).coerceAtLeast(8f)
        val rawH = (layout.boxH + extraPad * 2f).coerceAtLeast(8f)
        val scaleDown = min(1f, MAX_SPRITE_EDGE_PX.toFloat() / maxOf(rawW, rawH))
        val bmpW = ceil(rawW * scaleDown).toInt().coerceIn(4, MAX_SPRITE_EDGE_PX)
        val bmpH = ceil(rawH * scaleDown).toInt().coerceIn(4, MAX_SPRITE_EDGE_PX)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val offCanvas = Canvas(bitmap)
        offCanvas.save()
        offCanvas.scale(scaleDown, scaleDown)
        offCanvas.translate(rawW * 0.5f, rawH * 0.5f)

        val basePaint = buildBasePaint(config, unit)
        val boxRect = RectF(-layout.boxW * 0.5f, -layout.boxH * 0.5f, layout.boxW * 0.5f, layout.boxH * 0.5f)
        val fillPrimary = config.textColorArgb.toInt()
        val fillSecondary = config.gradientEndColorArgb.toInt()
        val glowCol = config.glowColorArgb.toInt()

        if (abs(config.curveDegrees) > 1f) {
            drawCurvedLinesOffline(
                canvas = offCanvas,
                lines = layout.lines,
                config = config,
                basePaint = basePaint,
                unit = unit,
                fillPrimary = fillPrimary,
                fillSecondary = fillSecondary,
                glowCol = glowCol,
                boxRect = boxRect
            )
        } else {
            val startTopY = -layout.totalTextH * 0.5f + (layout.lineStep - layout.glyphHeight) * 0.5f - layout.ascent
            layout.lines.forEachIndexed { idx, line ->
                val lineW = layout.lineWidths[idx]
                val x = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth)
                val y = startTopY + idx * layout.lineStep
                applyOfflineStyledPasses(
                    config = config,
                    basePaint = basePaint,
                    unit = unit,
                    fillPrimary = fillPrimary,
                    fillSecondary = fillSecondary,
                    glowCol = glowCol,
                    boxRect = boxRect
                ) { paint, ox, oy ->
                    offCanvas.drawText(line, x + ox, y + oy, paint)
                }
            }
        }
        offCanvas.restore()

        val sprite = CachedSprite(
            bitmap = bitmap,
            boxW = layout.boxW,
            boxH = layout.boxH,
            drawLeft = -rawW * 0.5f,
            drawTop = -rawH * 0.5f,
            drawW = rawW,
            drawH = rawH
        )
        blockSpriteCache.put(key, sprite)
        return sprite
    }

    private fun obtainTokenSprite(
        config: ClipTextConfig,
        token: String,
        tokenWidth: Float,
        glyphHeight: Float,
        ascent: Float,
        unit: Float
    ): CachedTokenSprite {
        val unitBucket = (unit * 20f).roundToInt()
        val key = "tok|${buildSpriteKey(config, token, unitBucket, 0)}"
        tokenSpriteCache.get(key)?.let { return it }

        val extraPad = computeEffectsPadding(config, unit)
        val rawW = (tokenWidth + extraPad * 2f).coerceAtLeast(8f)
        val rawH = (glyphHeight + extraPad * 2f).coerceAtLeast(8f)
        val scaleDown = min(1f, 512f / maxOf(rawW, rawH))
        val bmpW = ceil(rawW * scaleDown).toInt().coerceIn(4, 512)
        val bmpH = ceil(rawH * scaleDown).toInt().coerceIn(4, 512)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val offCanvas = Canvas(bitmap)
        offCanvas.save()
        offCanvas.scale(scaleDown, scaleDown)
        val baselineInBmp = extraPad - ascent
        val basePaint = buildBasePaint(config, unit)
        val boxRect = RectF(-tokenWidth * 0.5f, -glyphHeight * 0.5f, tokenWidth * 0.5f, glyphHeight * 0.5f)
        offCanvas.translate(rawW * 0.5f, baselineInBmp)
        applyOfflineStyledPasses(
            config = config,
            basePaint = basePaint,
            unit = unit,
            fillPrimary = config.textColorArgb.toInt(),
            fillSecondary = config.gradientEndColorArgb.toInt(),
            glowCol = config.glowColorArgb.toInt(),
            boxRect = boxRect
        ) { paint, ox, oy ->
            offCanvas.drawText(token, -tokenWidth * 0.5f + ox, oy, paint)
        }
        offCanvas.restore()

        val sprite = CachedTokenSprite(
            bitmap = bitmap,
            drawLeft = -rawW * 0.5f,
            drawTop = -baselineInBmp,
            drawW = rawW,
            drawH = rawH
        )
        tokenSpriteCache.put(key, sprite)
        return sprite
    }

    private fun drawCachedKineticCharacters(
        canvas: Canvas,
        scratch: DrawScratch,
        layout: CachedLayout,
        config: ClipTextConfig,
        unit: Float,
        startTopY: Float,
        finalAlpha: Float,
        isCharUp: Boolean,
        animProgress: Float,
        wavePhase: Float,
        loopIntensity: Float,
        glitchStrength: Float,
        hueShiftDeg: Float
    ) {
        val basePaint = buildBasePaint(config, unit)
        val totalChars = layout.lines.sumOf { it.length }.coerceAtLeast(1)
        var globalIdx = 0

        layout.lines.forEachIndexed { lineIdx, line ->
            val lineW = layout.lineWidths[lineIdx]
            var cursorX = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth)
            val baseY = startTopY + lineIdx * layout.lineStep
            for (ch in line) {
                val s = ch.toString()
                val cw = basePaint.measureText(s)
                var dy = 0f
                var charScale = 1f
                var charAlpha = finalAlpha
                if (isCharUp) {
                    val staggerSpan = 0.55f
                    val delay = (globalIdx.toFloat() / totalChars.toFloat()) * staggerSpan
                    val localT = ((animProgress - delay) / (1f - staggerSpan)).coerceIn(0f, 1f)
                    val eased = BezierEasing.OVERSHOOT.evaluate(localT)
                    dy += (1f - eased) * layout.lineStep * 0.72f
                    charScale *= (0.78f + 0.22f * eased).coerceAtLeast(0.1f)
                    charAlpha *= (localT * 2.2f).coerceIn(0f, 1f)
                }
                if (wavePhase >= 0f) {
                    dy += sin((wavePhase - globalIdx * 0.55f).toDouble()).toFloat() * 9f * unit * loopIntensity
                }
                if (charAlpha > 0.01f && !ch.isWhitespace()) {
                    val tokenSprite = obtainTokenSprite(
                        config = config,
                        token = s,
                        tokenWidth = cw,
                        glyphHeight = layout.glyphHeight,
                        ascent = layout.ascent,
                        unit = unit
                    )
                    canvas.save()
                    canvas.translate(cursorX + cw * 0.5f, baseY + dy)
                    if (abs(charScale - 1f) > 0.005f) {
                        canvas.scale(charScale, charScale)
                    }
                    drawSpriteWithEffects(
                        canvas = canvas,
                        scratch = scratch,
                        bitmap = tokenSprite.bitmap,
                        left = tokenSprite.drawLeft,
                        top = tokenSprite.drawTop,
                        width = tokenSprite.drawW,
                        height = tokenSprite.drawH,
                        alpha = charAlpha,
                        unit = unit,
                        glitchStrength = glitchStrength,
                        softFocusAmount = 0f,
                        hueShiftDeg = hueShiftDeg
                    )
                    canvas.restore()
                }
                cursorX += cw
                globalIdx++
            }
        }
    }

    private fun drawCachedKineticWords(
        canvas: Canvas,
        scratch: DrawScratch,
        layout: CachedLayout,
        config: ClipTextConfig,
        unit: Float,
        startTopY: Float,
        finalAlpha: Float,
        animProgress: Float,
        glitchStrength: Float,
        hueShiftDeg: Float
    ) {
        val basePaint = buildBasePaint(config, unit)
        val tokenized = layout.lines.map { it.split(" ") }
        val totalWords = tokenized.sumOf { it.size }.coerceAtLeast(1)
        val spaceW = basePaint.measureText(" ")
        var globalWordIdx = 0

        tokenized.forEachIndexed { lineIdx, words ->
            val lineW = layout.lineWidths[lineIdx]
            var cursorX = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth)
            val baseY = startTopY + lineIdx * layout.lineStep

            words.forEachIndexed { wIdx, word ->
                val ww = basePaint.measureText(word)
                val staggerSpan = 0.58f
                val delay = (globalWordIdx.toFloat() / totalWords.toFloat()) * staggerSpan
                val localT = ((animProgress - delay) / (1f - staggerSpan)).coerceIn(0f, 1f)
                val popScale = (0.35f + 0.65f * BezierEasing.OVERSHOOT.evaluate(localT)).coerceAtLeast(0.05f)
                val wordAlpha = finalAlpha * (localT * 3f).coerceIn(0f, 1f)
                val dy = (1f - BezierEasing.EASE_OUT.evaluate(localT)) * 12f * unit

                if (wordAlpha > 0.01f && word.isNotEmpty()) {
                    val tokenSprite = obtainTokenSprite(
                        config = config,
                        token = word,
                        tokenWidth = ww,
                        glyphHeight = layout.glyphHeight,
                        ascent = layout.ascent,
                        unit = unit
                    )
                    canvas.save()
                    canvas.translate(cursorX + ww * 0.5f, baseY + dy)
                    canvas.scale(popScale, popScale)
                    drawSpriteWithEffects(
                        canvas = canvas,
                        scratch = scratch,
                        bitmap = tokenSprite.bitmap,
                        left = tokenSprite.drawLeft,
                        top = tokenSprite.drawTop,
                        width = tokenSprite.drawW,
                        height = tokenSprite.drawH,
                        alpha = wordAlpha,
                        unit = unit,
                        glitchStrength = glitchStrength,
                        softFocusAmount = 0f,
                        hueShiftDeg = hueShiftDeg
                    )
                    canvas.restore()
                }
                cursorX += ww + if (wIdx < words.lastIndex) spaceW else 0f
                globalWordIdx++
            }
        }
    }

    private fun drawDynamicGpuLines(
        canvas: Canvas,
        scratch: DrawScratch,
        layout: CachedLayout,
        config: ClipTextConfig,
        unit: Float,
        startTopY: Float,
        finalAlpha: Float,
        boxRect: RectF,
        glitchStrength: Float,
        hueShiftDeg: Float
    ) {
        val typeface = CalyFontCache.resolveTypeface(config)
        val textSizePx = config.fontSizeSp.coerceIn(14f, 180f) * unit
        val letterSpace = config.letterSpacingEm.coerceIn(-0.15f, 0.9f)
        val fillPrimary = shiftHue(config.textColorArgb.toInt(), hueShiftDeg)
        val fillSecondary = shiftHue(config.gradientEndColorArgb.toInt(), hueShiftDeg)
        val glowCol = shiftHue(config.glowColorArgb.toInt(), hueShiftDeg)

        val glowPaint = scratch.glowPaint.apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.letterSpacing = letterSpace
            this.textAlign = Paint.Align.LEFT
            clearShadowLayer()
            shader = null
            maskFilter = null
        }
        val strokePaint = scratch.strokePaint.apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.letterSpacing = letterSpace
            this.textAlign = Paint.Align.LEFT
            clearShadowLayer()
            shader = null
            maskFilter = null
        }
        val fillPaint = scratch.fillPaint.apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.letterSpacing = letterSpace
            this.textAlign = Paint.Align.LEFT
            clearShadowLayer()
            maskFilter = null
            if (config.useGradient) {
                val rad = Math.toRadians(config.gradientAngleDeg.toDouble())
                val dx = (cos(rad) * boxRect.width() * 0.5f).toFloat()
                val dy = (sin(rad) * boxRect.height() * 0.5f).toFloat()
                shader = LinearGradient(-dx, -dy, dx, dy, fillPrimary, fillSecondary, Shader.TileMode.CLAMP)
                alpha = (255f * finalAlpha).toInt().coerceIn(0, 255)
            } else {
                shader = null
                color = fillPrimary
                alpha = (Color.alpha(fillPrimary) * finalAlpha).toInt().coerceIn(0, 255)
            }
            if (config.shadowEnabled) {
                val shadowColor = Color.argb(
                    (Color.alpha(config.shadowColorArgb.toInt()) * finalAlpha).toInt().coerceIn(0, 255),
                    Color.red(config.shadowColorArgb.toInt()),
                    Color.green(config.shadowColorArgb.toInt()),
                    Color.blue(config.shadowColorArgb.toInt())
                )
                setShadowLayer(
                    (config.shadowBlurDp * unit).coerceAtLeast(0.5f),
                    config.shadowOffsetX * unit,
                    config.shadowOffsetY * unit,
                    shadowColor
                )
            }
        }

        layout.lines.forEachIndexed { idx, line ->
            val lineW = layout.lineWidths[idx]
            val x = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth)
            val y = startTopY + idx * layout.lineStep

            if (config.glowEnabled && config.glowRadiusDp > 0.5f) {
                val gInt = config.glowIntensity.coerceIn(0.1f, 2f)
                glowPaint.color = glowCol
                glowPaint.strokeWidth = (config.glowRadiusDp * 0.9f * unit).coerceAtLeast(3f)
                glowPaint.alpha = (55f * gInt * finalAlpha).toInt().coerceIn(0, 255)
                canvas.drawText(line, x, y, glowPaint)

                glowPaint.strokeWidth = (config.glowRadiusDp * 0.4f * unit).coerceAtLeast(1.8f)
                glowPaint.alpha = (110f * gInt * finalAlpha).toInt().coerceIn(0, 255)
                canvas.drawText(line, x, y, glowPaint)
            }

            if (glitchStrength > 0.04f) {
                val splitPx = glitchStrength * 11f * unit
                strokePaint.style = Paint.Style.FILL
                strokePaint.color = Color.argb((190f * glitchStrength * finalAlpha).toInt().coerceIn(0, 255), 0, 240, 255)
                canvas.drawText(line, x - splitPx, y - splitPx * 0.18f, strokePaint)
                strokePaint.color = Color.argb((190f * glitchStrength * finalAlpha).toInt().coerceIn(0, 255), 255, 30, 142)
                canvas.drawText(line, x + splitPx, y + splitPx * 0.18f, strokePaint)
                strokePaint.style = Paint.Style.STROKE
            }

            if (config.strokeWidthDp > 0.1f) {
                strokePaint.strokeWidth = config.strokeWidthDp * 2f * unit
                strokePaint.color = config.strokeColorArgb.toInt()
                strokePaint.alpha = (Color.alpha(config.strokeColorArgb.toInt()) * finalAlpha).toInt().coerceIn(0, 255)
                canvas.drawText(line, x, y, strokePaint)
            }

            canvas.drawText(line, x, y, fillPaint)
        }
    }

    private fun drawSpriteWithEffects(
        canvas: Canvas,
        scratch: DrawScratch,
        bitmap: Bitmap,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        alpha: Float,
        unit: Float,
        glitchStrength: Float,
        softFocusAmount: Float,
        hueShiftDeg: Float
    ) {
        val dst = scratch.dstRect
        val paint = scratch.bitmapPaint
        paint.colorFilter = if (abs(hueShiftDeg) > 1f) {
            buildHueColorFilter(scratch.hueMatrix, hueShiftDeg)
        } else {
            null
        }

        if (glitchStrength > 0.04f) {
            val splitPx = glitchStrength * 11f * unit
            val gPaint = scratch.glitchPaint
            gPaint.alpha = (195f * glitchStrength * alpha).toInt().coerceIn(0, 255)
            gPaint.colorFilter = cyanFilter
            dst.set(left - splitPx, top - splitPx * 0.18f, left + width - splitPx, top + height - splitPx * 0.18f)
            canvas.drawBitmap(bitmap, null, dst, gPaint)

            gPaint.colorFilter = magentaFilter
            dst.set(left + splitPx, top + splitPx * 0.18f, left + width + splitPx, top + height + splitPx * 0.18f)
            canvas.drawBitmap(bitmap, null, dst, gPaint)
        }

        if (softFocusAmount > 0.06f) {
            val haloExpand = softFocusAmount * 7f * unit
            paint.alpha = (alpha * softFocusAmount * 0.42f * 255f).toInt().coerceIn(0, 255)
            dst.set(left - haloExpand, top - haloExpand * 0.4f, left + width + haloExpand, top + height + haloExpand * 0.4f)
            canvas.drawBitmap(bitmap, null, dst, paint)
        }

        paint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        dst.set(left, top, left + width, top + height)
        canvas.drawBitmap(bitmap, null, dst, paint)
    }

    private fun drawBackdropIfEnabled(
        canvas: Canvas,
        scratch: DrawScratch,
        config: ClipTextConfig,
        boxRect: RectF,
        unit: Float,
        finalAlpha: Float
    ) {
        if (!config.bgEnabled) return
        val bgPaint = scratch.bgPaint
        bgPaint.color = config.bgColorArgb.toInt()
        bgPaint.alpha = (Color.alpha(config.bgColorArgb.toInt()) * config.bgAlpha.coerceIn(0f, 1f) * finalAlpha).toInt().coerceIn(0, 255)
        val radius = config.bgCornerRadiusDp * unit
        canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
    }

    private fun apply3DFlipIfNeeded(
        canvas: Canvas,
        scratch: DrawScratch,
        flip3DAngleX: Float
    ) {
        if (abs(flip3DAngleX) <= 0.2f) return
        val camera = scratch.camera
        val matrix = scratch.matrix
        camera.save()
        camera.rotateX(flip3DAngleX)
        camera.getMatrix(matrix)
        camera.restore()
        canvas.concat(matrix)
    }

    private fun drawCurvedLinesOffline(
        canvas: Canvas,
        lines: List<String>,
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF
    ) {
        val text = lines.joinToString(" ")
        val textW = basePaint.measureText(text).coerceAtLeast(40f * unit)
        val sweepDeg = config.curveDegrees.coerceIn(-180f, 180f)
        val sweepRad = abs(sweepDeg) * (PI / 180.0).toFloat()
        val radius = (textW / sweepRad).coerceIn(48f * unit, 2400f * unit)
        val arcPath = Path()
        if (sweepDeg > 0f) {
            val oval = RectF(-radius, -radius * 0.25f, radius, radius * 1.75f)
            arcPath.addArc(oval, -90f - sweepDeg * 0.5f, sweepDeg)
        } else {
            val absSweep = abs(sweepDeg)
            val oval = RectF(-radius, -radius * 1.75f, radius, radius * 0.25f)
            arcPath.addArc(oval, 90f + absSweep * 0.5f, -absSweep)
        }

        applyOfflineStyledPasses(
            config = config,
            basePaint = basePaint,
            unit = unit,
            fillPrimary = fillPrimary,
            fillSecondary = fillSecondary,
            glowCol = glowCol,
            boxRect = boxRect
        ) { p, ox, oy ->
            canvas.save()
            if (ox != 0f || oy != 0f) canvas.translate(ox, oy)
            p.textAlign = Paint.Align.CENTER
            canvas.drawTextOnPath(text, arcPath, 0f, 0f, p)
            canvas.restore()
        }
    }

    private fun applyOfflineStyledPasses(
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF,
        drawAction: (Paint, Float, Float) -> Unit
    ) {
        if (config.glowEnabled && config.glowRadiusDp > 0.5f) {
            val outerGlow = Paint(basePaint).apply {
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = (config.strokeWidthDp + 2f) * unit
                strokeJoin = Paint.Join.ROUND
                color = glowCol
                alpha = (165f * config.glowIntensity.coerceIn(0.1f, 2f)).toInt().coerceIn(0, 255)
                maskFilter = BlurMaskFilter((config.glowRadiusDp * unit).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            drawAction(outerGlow, 0f, 0f)

            val innerGlow = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = glowCol
                alpha = (195f * config.glowIntensity.coerceIn(0.1f, 2f)).toInt().coerceIn(0, 255)
                maskFilter = BlurMaskFilter((config.glowRadiusDp * 0.38f * unit).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            drawAction(innerGlow, 0f, 0f)
        }

        if (config.shadowEnabled) {
            val shadowPaint = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = config.shadowColorArgb.toInt()
                val blur = (config.shadowBlurDp * unit).coerceAtLeast(0.5f)
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            }
            drawAction(shadowPaint, config.shadowOffsetX * unit, config.shadowOffsetY * unit)
        }

        if (config.strokeWidthDp > 0.1f) {
            val strokePaint = Paint(basePaint).apply {
                style = Paint.Style.STROKE
                strokeWidth = config.strokeWidthDp * 2f * unit
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = config.strokeColorArgb.toInt()
            }
            drawAction(strokePaint, 0f, 0f)
        }

        val fillPaint = Paint(basePaint).apply {
            style = Paint.Style.FILL
            if (config.useGradient) {
                val rad = Math.toRadians(config.gradientAngleDeg.toDouble())
                val dx = (cos(rad) * boxRect.width() * 0.5f).toFloat()
                val dy = (sin(rad) * boxRect.height() * 0.5f).toFloat()
                shader = LinearGradient(
                    -dx,
                    -dy,
                    dx,
                    dy,
                    fillPrimary,
                    fillSecondary,
                    Shader.TileMode.CLAMP
                )
            } else {
                color = fillPrimary
            }
        }
        drawAction(fillPaint, 0f, 0f)
    }

    private fun computeEffectsPadding(config: ClipTextConfig, unit: Float): Float {
        val glowPad = if (config.glowEnabled) config.glowRadiusDp * 1.45f * unit else 0f
        val shadowPad = if (config.shadowEnabled) {
            (config.shadowBlurDp * 1.3f + maxOf(abs(config.shadowOffsetX), abs(config.shadowOffsetY))) * unit
        } else 0f
        val strokePad = config.strokeWidthDp * 1.6f * unit
        val curvePad = if (abs(config.curveDegrees) > 1f) config.fontSizeSp * 1.15f * unit else 0f
        return (maxOf(glowPad, shadowPad) + strokePad + curvePad + 10f * unit).coerceIn(8f, 180f * unit)
    }

    private fun buildSpriteKey(
        config: ClipTextConfig,
        text: String,
        unitBucket: Int,
        widthBucket: Int
    ): String = buildString(128) {
        append(text).append('|')
        append(config.fontStyle.ordinal).append('|')
        append(config.customFontPath ?: "").append('|')
        append(config.fontSizeSp.roundToInt()).append('|')
        append(config.fontWeight).append('|')
        append(config.italic).append('|')
        append((config.letterSpacingEm * 100f).roundToInt()).append('|')
        append((config.lineHeightMultiplier * 100f).roundToInt()).append('|')
        append(config.alignment.ordinal).append('|')
        append(config.textColorArgb).append('|')
        append(config.useGradient).append('|')
        append(config.gradientEndColorArgb).append('|')
        append(config.gradientAngleDeg.roundToInt()).append('|')
        append((config.strokeWidthDp * 10f).roundToInt()).append('|')
        append(config.strokeColorArgb).append('|')
        append(config.shadowEnabled).append('|')
        append(config.shadowColorArgb).append('|')
        append(config.shadowBlurDp.roundToInt()).append('|')
        append(config.shadowOffsetX.roundToInt()).append('|')
        append(config.shadowOffsetY.roundToInt()).append('|')
        append(config.glowEnabled).append('|')
        append(config.glowColorArgb).append('|')
        append(config.glowRadiusDp.roundToInt()).append('|')
        append((config.glowIntensity * 20f).roundToInt()).append('|')
        append(config.curveDegrees.roundToInt()).append('|')
        append(unitBucket).append('|')
        append(widthBucket)
    }

    private fun resolveLayout(
        config: ClipTextConfig,
        text: String,
        canvasWidth: Float,
        unit: Float
    ): CachedLayout {
        val unitBucket = (unit * 20f).roundToInt()
        val widthBucket = (canvasWidth / 24f).roundToInt()
        val key = "$text|${config.fontStyle.ordinal}|${config.customFontPath}|${config.fontSizeSp.roundToInt()}|${config.fontWeight}|${config.italic}|${(config.letterSpacingEm * 100f).roundToInt()}|${(config.lineHeightMultiplier * 100f).roundToInt()}|${config.bgEnabled}|${config.bgPaddingH.roundToInt()}|${config.bgPaddingV.roundToInt()}|$unitBucket|$widthBucket"
        layoutCache.get(key)?.let { return it }

        val paint = buildBasePaint(config, unit)
        val lines = wrapTextLines(text, paint, canvasWidth * 0.86f)
        val lineWidths = FloatArray(lines.size) { paint.measureText(lines[it]) }
        val maxLineW = lineWidths.maxOrNull() ?: (36f * unit)
        val fm = paint.fontMetrics
        val glyphHeight = fm.descent - fm.ascent
        val lineStep = glyphHeight * config.lineHeightMultiplier.coerceIn(0.8f, 2.2f)
        val totalTextH = (lineStep * lines.size).coerceAtLeast(glyphHeight)
        val padH = if (config.bgEnabled) config.bgPaddingH * unit else 12f * unit
        val padV = if (config.bgEnabled) config.bgPaddingV * unit else 8f * unit
        val boxW = (maxLineW + padH * 2f).coerceAtLeast(48f * unit)
        val boxH = (totalTextH + padV * 2f).coerceAtLeast(32f * unit)
        return CachedLayout(
            lines = lines,
            lineWidths = lineWidths,
            maxLineWidth = maxLineW,
            glyphHeight = glyphHeight,
            lineStep = lineStep,
            ascent = fm.ascent,
            totalTextH = totalTextH,
            boxW = boxW,
            boxH = boxH
        ).also { layoutCache.put(key, it) }
    }

    private fun buildHueColorFilter(matrix: ColorMatrix, deg: Float): ColorMatrixColorFilter {
        val rad = deg * (PI / 180.0)
        val cosVal = cos(rad).toFloat()
        val sinVal = sin(rad).toFloat()
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f
        matrix.set(
            floatArrayOf(
                lumR + cosVal * (1f - lumR) + sinVal * (-lumR),
                lumG + cosVal * (-lumG) + sinVal * (-lumG),
                lumB + cosVal * (-lumB) + sinVal * (1f - lumB),
                0f, 0f,
                lumR + cosVal * (-lumR) + sinVal * 0.143f,
                lumG + cosVal * (1f - lumG) + sinVal * 0.140f,
                lumB + cosVal * (-lumB) + sinVal * (-0.283f),
                0f, 0f,
                lumR + cosVal * (-lumR) + sinVal * (-(1f - lumR)),
                lumG + cosVal * (-lumG) + sinVal * lumG,
                lumB + cosVal * (1f - lumB) + sinVal * lumB,
                0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        return ColorMatrixColorFilter(matrix)
    }

    private fun buildBasePaint(config: ClipTextConfig, unit: Float): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = (config.fontSizeSp.coerceIn(14f, 180f) * unit)
            typeface = CalyFontCache.resolveTypeface(config)
            letterSpacing = config.letterSpacingEm.coerceIn(-0.15f, 0.9f)
            textAlign = Paint.Align.LEFT
        }

    private fun alignedLineStartX(alignment: TextAlignment, lineWidth: Float, maxLineWidth: Float): Float =
        when (alignment) {
            TextAlignment.LEFT -> -maxLineWidth * 0.5f
            TextAlignment.CENTER -> -lineWidth * 0.5f
            TextAlignment.RIGHT -> maxLineWidth * 0.5f - lineWidth
        }

    private fun wrapTextLines(text: String, paint: Paint, maxWidthPx: Float): List<String> {
        val result = mutableListOf<String>()
        val safeMaxW = maxWidthPx.coerceAtLeast(80f)
        text.split("\n").forEach { paragraph ->
            if (paragraph.isEmpty()) {
                result += ""
            } else if (paint.measureText(paragraph) <= safeMaxW) {
                result += paragraph
            } else {
                val words = paragraph.split(" ")
                var current = ""
                for (word in words) {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (paint.measureText(candidate) <= safeMaxW || current.isEmpty()) {
                        current = candidate
                    } else {
                        result += current
                        current = word
                    }
                }
                if (current.isNotEmpty()) result += current
            }
        }
        return result.ifEmpty { listOf(" ") }
    }

    private fun evaluateElastic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        val p = 0.36
        return (2.0.pow(-10.0 * x) * sin((x - p / 4.0) * (2.0 * PI) / p) + 1.0).toFloat()
    }

    private fun seededNoise(seed: Int): Float {
        val s = sin(seed * 12.9898 + 78.233) * 43758.5453
        return ((s - floor(s)) * 2.0 - 1.0).toFloat()
    }

    private fun shiftHue(argb: Int, shiftDeg: Float): Int {
        if (abs(shiftDeg) < 0.5f) return argb
        val a = Color.alpha(argb)
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        hsv[0] = (hsv[0] + shiftDeg) % 360f
        if (hsv[0] < 0f) hsv[0] += 360f
        return Color.HSVToColor(a, hsv)
    }
}
