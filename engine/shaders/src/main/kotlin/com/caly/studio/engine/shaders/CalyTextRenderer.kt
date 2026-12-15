package com.caly.studio.engine.shaders

import android.graphics.BlurMaskFilter
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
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
        val paint = buildBasePaint(config, unit)
        val rawText = config.resolvedDisplayText.ifEmpty { " " }
        val lines = wrapTextLines(rawText, paint, canvasWidth * 0.86f)
        val fm = paint.fontMetrics
        val lineH = (fm.descent - fm.ascent) * config.lineHeightMultiplier.coerceIn(0.8f, 2.2f)
        val maxLineW = lines.maxOfOrNull { paint.measureText(it) } ?: (40f * unit)
        val padH = if (config.bgEnabled) config.bgPaddingH * unit else 12f * unit
        val padV = if (config.bgEnabled) config.bgPaddingV * unit else 8f * unit
        val totalH = (lineH * lines.size).coerceAtLeast(lineH)
        return TextLayoutMetrics(
            boxWidthPx = (maxLineW + padH * 2f).coerceAtLeast(48f * unit),
            boxHeightPx = (totalH + padV * 2f).coerceAtLeast(32f * unit)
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
        var animBlurRadius = 0f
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
                animBlurRadius = (1f - e) * 18f * unit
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

        val basePaint = buildBasePaint(effectiveConfig, unit)
        val lines = wrapTextLines(effectiveText.ifEmpty { " " }, basePaint, canvasWidth * 0.86f)
        val fm = basePaint.fontMetrics
        val glyphHeight = fm.descent - fm.ascent
        val lineStep = glyphHeight * effectiveConfig.lineHeightMultiplier.coerceIn(0.8f, 2.2f)
        val maxLineWidth = lines.maxOfOrNull { basePaint.measureText(it) } ?: (36f * unit)
        val totalTextH = (lineStep * lines.size).coerceAtLeast(glyphHeight)

        val padH = if (effectiveConfig.bgEnabled) effectiveConfig.bgPaddingH * unit else 12f * unit
        val padV = if (effectiveConfig.bgEnabled) effectiveConfig.bgPaddingV * unit else 8f * unit
        val boxW = (maxLineWidth + padH * 2f).coerceAtLeast(48f * unit)
        val boxH = (totalTextH + padV * 2f).coerceAtLeast(32f * unit)
        val boxRect = RectF(-boxW * 0.5f, -boxH * 0.5f, boxW * 0.5f, boxH * 0.5f)

        val cx = canvasWidth * (0.5f + transform.translationX)
        val cy = canvasHeight * (0.5f + transform.translationY)

        canvas.save()
        canvas.translate(cx + loopOffsetX + (if (!useMaskClip) animOffsetX else 0f), cy + loopOffsetY)
        canvas.rotate(transform.rotationDegrees + animRotDeg + loopRotDeg)

        val totalScaleX = (transform.scale * animScaleX * loopScale).coerceIn(0.05f, 6f)
        val totalScaleY = (transform.scale * animScaleY * loopScale).coerceIn(0.05f, 6f)
        canvas.scale(totalScaleX, totalScaleY)

        if (abs(animSkewX) > 0.001f) {
            canvas.skew(animSkewX, 0f)
        }

        if (abs(flip3DAngleX) > 0.2f) {
            val camera = Camera()
            val matrix = Matrix()
            camera.save()
            camera.rotateX(flip3DAngleX)
            camera.getMatrix(matrix)
            camera.restore()
            canvas.concat(matrix)
        }

        if (effectiveConfig.bgEnabled) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = effectiveConfig.bgColorArgb.toInt()
                alpha = (Color.alpha(effectiveConfig.bgColorArgb.toInt()) * effectiveConfig.bgAlpha.coerceIn(0f, 1f) * finalAlpha).toInt().coerceIn(0, 255)
            }
            val radius = effectiveConfig.bgCornerRadiusDp * unit
            canvas.drawRoundRect(boxRect, radius, radius, bgPaint)
        }

        if (useMaskClip) {
            val expand = maxOf(effectiveConfig.glowRadiusDp * unit, effectiveConfig.strokeWidthDp * unit, 8f * unit)
            canvas.clipRect(boxRect.left - expand, boxRect.top - expand, boxRect.right + expand, boxRect.bottom + expand)
            canvas.translate(0f, animOffsetY * (boxH * 1.15f))
        }

        val startTopY = -totalTextH * 0.5f + (lineStep - glyphHeight) * 0.5f - fm.ascent

        val fillPrimary = shiftHue(effectiveConfig.textColorArgb.toInt(), hueShiftDeg)
        val fillSecondary = shiftHue(effectiveConfig.gradientEndColorArgb.toInt(), hueShiftDeg)
        val glowCol = shiftHue(effectiveConfig.glowColorArgb.toInt(), hueShiftDeg)

        val usePerChar = (activeAnim == TextAnimationType.KINETIC_CHAR_UP) ||
            (waveCharsPhase >= 0f && abs(effectiveConfig.curveDegrees) <= 1f)
        val usePerWord = activeAnim == TextAnimationType.KINETIC_WORD_POP && abs(effectiveConfig.curveDegrees) <= 1f

        if (abs(effectiveConfig.curveDegrees) > 1f) {
            drawCurvedLines(
                canvas = canvas,
                lines = lines,
                config = effectiveConfig,
                basePaint = basePaint,
                unit = unit,
                finalAlpha = finalAlpha,
                fillPrimary = fillPrimary,
                fillSecondary = fillSecondary,
                glowCol = glowCol,
                boxRect = boxRect,
                animBlurRadius = animBlurRadius,
                glitchStrength = glitchStrength
            )
        } else if (usePerChar) {
            drawKineticCharacters(
                canvas = canvas,
                lines = lines,
                config = effectiveConfig,
                basePaint = basePaint,
                unit = unit,
                startTopY = startTopY,
                lineStep = lineStep,
                maxLineWidth = maxLineWidth,
                finalAlpha = finalAlpha,
                fillPrimary = fillPrimary,
                fillSecondary = fillSecondary,
                glowCol = glowCol,
                boxRect = boxRect,
                isCharUp = activeAnim == TextAnimationType.KINETIC_CHAR_UP,
                animProgress = animProgress,
                wavePhase = waveCharsPhase,
                loopIntensity = loopIntensity,
                animBlurRadius = animBlurRadius,
                glitchStrength = glitchStrength
            )
        } else if (usePerWord) {
            drawKineticWords(
                canvas = canvas,
                lines = lines,
                config = effectiveConfig,
                basePaint = basePaint,
                unit = unit,
                startTopY = startTopY,
                lineStep = lineStep,
                maxLineWidth = maxLineWidth,
                finalAlpha = finalAlpha,
                fillPrimary = fillPrimary,
                fillSecondary = fillSecondary,
                glowCol = glowCol,
                boxRect = boxRect,
                animProgress = animProgress,
                animBlurRadius = animBlurRadius,
                glitchStrength = glitchStrength
            )
        } else {
            lines.forEachIndexed { idx, line ->
                val lineW = basePaint.measureText(line)
                val x = alignedLineStartX(effectiveConfig.alignment, lineW, maxLineWidth)
                val y = startTopY + idx * lineStep
                drawStyledSegment(
                    canvas = canvas,
                    text = line,
                    x = x,
                    y = y,
                    config = effectiveConfig,
                    basePaint = basePaint,
                    unit = unit,
                    alphaFactor = finalAlpha,
                    fillPrimary = fillPrimary,
                    fillSecondary = fillSecondary,
                    glowCol = glowCol,
                    boxRect = boxRect,
                    animBlurRadius = animBlurRadius,
                    glitchStrength = glitchStrength
                )
            }
        }

        canvas.restore()
    }

    private fun drawKineticCharacters(
        canvas: Canvas,
        lines: List<String>,
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        startTopY: Float,
        lineStep: Float,
        maxLineWidth: Float,
        finalAlpha: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF,
        isCharUp: Boolean,
        animProgress: Float,
        wavePhase: Float,
        loopIntensity: Float,
        animBlurRadius: Float,
        glitchStrength: Float
    ) {
        val totalChars = lines.sumOf { it.length }.coerceAtLeast(1)
        var globalIdx = 0
        lines.forEachIndexed { lineIdx, line ->
            val lineW = basePaint.measureText(line)
            var cursorX = alignedLineStartX(config.alignment, lineW, maxLineWidth)
            val baseY = startTopY + lineIdx * lineStep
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
                    dy += (1f - eased) * lineStep * 0.72f
                    charScale *= (0.78f + 0.22f * eased).coerceAtLeast(0.1f)
                    charAlpha *= (localT * 2.2f).coerceIn(0f, 1f)
                }
                if (wavePhase >= 0f) {
                    dy += sin((wavePhase - globalIdx * 0.55f).toDouble()).toFloat() * 9f * unit * loopIntensity
                }
                if (charAlpha > 0.01f) {
                    canvas.save()
                    canvas.translate(cursorX + cw * 0.5f, baseY + dy)
                    if (abs(charScale - 1f) > 0.005f) {
                        canvas.scale(charScale, charScale)
                    }
                    drawStyledSegment(
                        canvas = canvas,
                        text = s,
                        x = -cw * 0.5f,
                        y = 0f,
                        config = config,
                        basePaint = basePaint,
                        unit = unit,
                        alphaFactor = charAlpha,
                        fillPrimary = fillPrimary,
                        fillSecondary = fillSecondary,
                        glowCol = glowCol,
                        boxRect = boxRect,
                        animBlurRadius = animBlurRadius,
                        glitchStrength = glitchStrength
                    )
                    canvas.restore()
                }
                cursorX += cw
                globalIdx++
            }
        }
    }

    private fun drawKineticWords(
        canvas: Canvas,
        lines: List<String>,
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        startTopY: Float,
        lineStep: Float,
        maxLineWidth: Float,
        finalAlpha: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF,
        animProgress: Float,
        animBlurRadius: Float,
        glitchStrength: Float
    ) {
        val tokenized = lines.map { it.split(" ") }
        val totalWords = tokenized.sumOf { it.size }.coerceAtLeast(1)
        val spaceW = basePaint.measureText(" ")
        var globalWordIdx = 0

        tokenized.forEachIndexed { lineIdx, words ->
            val lineW = basePaint.measureText(lines[lineIdx])
            var cursorX = alignedLineStartX(config.alignment, lineW, maxLineWidth)
            val baseY = startTopY + lineIdx * lineStep

            words.forEachIndexed { wIdx, word ->
                val ww = basePaint.measureText(word)
                val staggerSpan = 0.58f
                val delay = (globalWordIdx.toFloat() / totalWords.toFloat()) * staggerSpan
                val localT = ((animProgress - delay) / (1f - staggerSpan)).coerceIn(0f, 1f)
                val popScale = (0.35f + 0.65f * BezierEasing.OVERSHOOT.evaluate(localT)).coerceAtLeast(0.05f)
                val wordAlpha = finalAlpha * (localT * 3f).coerceIn(0f, 1f)
                val dy = (1f - BezierEasing.EASE_OUT.evaluate(localT)) * 12f * unit

                if (wordAlpha > 0.01f && word.isNotEmpty()) {
                    canvas.save()
                    canvas.translate(cursorX + ww * 0.5f, baseY + dy)
                    canvas.scale(popScale, popScale)
                    drawStyledSegment(
                        canvas = canvas,
                        text = word,
                        x = -ww * 0.5f,
                        y = 0f,
                        config = config,
                        basePaint = basePaint,
                        unit = unit,
                        alphaFactor = wordAlpha,
                        fillPrimary = fillPrimary,
                        fillSecondary = fillSecondary,
                        glowCol = glowCol,
                        boxRect = boxRect,
                        animBlurRadius = animBlurRadius,
                        glitchStrength = glitchStrength
                    )
                    canvas.restore()
                }
                cursorX += ww + if (wIdx < words.lastIndex) spaceW else 0f
                globalWordIdx++
            }
        }
    }

    private fun drawCurvedLines(
        canvas: Canvas,
        lines: List<String>,
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        finalAlpha: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF,
        animBlurRadius: Float,
        glitchStrength: Float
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

        val drawOnArc: (Paint, Float, Float) -> Unit = { p, ox, oy ->
            canvas.save()
            if (ox != 0f || oy != 0f) canvas.translate(ox, oy)
            p.textAlign = Paint.Align.CENTER
            canvas.drawTextOnPath(text, arcPath, 0f, 0f, p)
            canvas.restore()
        }

        applyAllStyledPasses(
            config = config,
            basePaint = basePaint,
            unit = unit,
            alphaFactor = finalAlpha,
            fillPrimary = fillPrimary,
            fillSecondary = fillSecondary,
            glowCol = glowCol,
            boxRect = boxRect,
            animBlurRadius = animBlurRadius,
            glitchStrength = glitchStrength,
            drawAction = drawOnArc
        )
    }

    private fun drawStyledSegment(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        alphaFactor: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF,
        animBlurRadius: Float,
        glitchStrength: Float
    ) {
        applyAllStyledPasses(
            config = config,
            basePaint = basePaint,
            unit = unit,
            alphaFactor = alphaFactor,
            fillPrimary = fillPrimary,
            fillSecondary = fillSecondary,
            glowCol = glowCol,
            boxRect = boxRect,
            animBlurRadius = animBlurRadius,
            glitchStrength = glitchStrength
        ) { paint, ox, oy ->
            canvas.drawText(text, x + ox, y + oy, paint)
        }
    }

    private fun applyAllStyledPasses(
        config: ClipTextConfig,
        basePaint: Paint,
        unit: Float,
        alphaFactor: Float,
        fillPrimary: Int,
        fillSecondary: Int,
        glowCol: Int,
        boxRect: RectF,
        animBlurRadius: Float,
        glitchStrength: Float,
        drawAction: (Paint, Float, Float) -> Unit
    ) {
        val clampedAlpha = alphaFactor.coerceIn(0f, 1f)

        if (config.glowEnabled && config.glowRadiusDp > 0.5f) {
            val outerGlow = Paint(basePaint).apply {
                style = Paint.Style.FILL_AND_STROKE
                strokeWidth = (config.strokeWidthDp + 2f) * unit
                strokeJoin = Paint.Join.ROUND
                color = glowCol
                alpha = (165f * config.glowIntensity.coerceIn(0.1f, 2f) * clampedAlpha).toInt().coerceIn(0, 255)
                maskFilter = BlurMaskFilter((config.glowRadiusDp * unit).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            drawAction(outerGlow, 0f, 0f)

            val innerGlow = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = glowCol
                alpha = (195f * config.glowIntensity.coerceIn(0.1f, 2f) * clampedAlpha).toInt().coerceIn(0, 255)
                maskFilter = BlurMaskFilter((config.glowRadiusDp * 0.38f * unit).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            drawAction(innerGlow, 0f, 0f)
        }

        if (config.shadowEnabled) {
            val shadowPaint = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = config.shadowColorArgb.toInt()
                alpha = (Color.alpha(config.shadowColorArgb.toInt()) * clampedAlpha).toInt().coerceIn(0, 255)
                val blur = (config.shadowBlurDp * unit + animBlurRadius).coerceAtLeast(0.5f)
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            }
            drawAction(shadowPaint, config.shadowOffsetX * unit, config.shadowOffsetY * unit)
        }

        if (glitchStrength > 0.04f) {
            val splitPx = glitchStrength * 11f * unit
            val cyanPaint = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = Color.argb((190f * glitchStrength * clampedAlpha).toInt().coerceIn(0, 255), 0, 240, 255)
            }
            val magentaPaint = Paint(basePaint).apply {
                style = Paint.Style.FILL
                color = Color.argb((190f * glitchStrength * clampedAlpha).toInt().coerceIn(0, 255), 255, 30, 142)
            }
            drawAction(cyanPaint, -splitPx, -splitPx * 0.18f)
            drawAction(magentaPaint, splitPx, splitPx * 0.18f)
        }

        if (config.strokeWidthDp > 0.1f) {
            val strokePaint = Paint(basePaint).apply {
                style = Paint.Style.STROKE
                strokeWidth = config.strokeWidthDp * 2f * unit
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = config.strokeColorArgb.toInt()
                alpha = (Color.alpha(config.strokeColorArgb.toInt()) * clampedAlpha).toInt().coerceIn(0, 255)
                if (animBlurRadius > 0.5f) {
                    maskFilter = BlurMaskFilter(animBlurRadius, BlurMaskFilter.Blur.NORMAL)
                }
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
                alpha = (255f * clampedAlpha).toInt().coerceIn(0, 255)
            } else {
                color = fillPrimary
                alpha = (Color.alpha(fillPrimary) * clampedAlpha).toInt().coerceIn(0, 255)
            }
            if (animBlurRadius > 0.5f) {
                maskFilter = BlurMaskFilter(animBlurRadius, BlurMaskFilter.Blur.NORMAL)
            }
        }
        drawAction(fillPaint, 0f, 0f)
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
        return ((s - kotlin.math.floor(s)) * 2.0 - 1.0).toFloat()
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
