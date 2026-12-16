package com.caly.studio.desktop.engine

import com.caly.studio.core.model.BezierEasing
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipTextConfig
import com.caly.studio.core.model.TextAlignment
import com.caly.studio.core.model.TextAnimationType
import com.caly.studio.core.model.TextFontStyle
import com.caly.studio.core.model.TextLoopAnimation
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontSlant
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Typeface
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object DesktopFontCache {
    private val fileCache = ConcurrentHashMap<String, Typeface>()
    private val styleCache = ConcurrentHashMap<String, Typeface>()
    private val fontMgr = FontMgr.default

    fun resolveTypeface(config: ClipTextConfig): Typeface {
        val customPath = config.customFontPath
        if (!customPath.isNullOrBlank()) {
            fileCache[customPath]?.let { return it }
            val file = File(customPath)
            if (file.exists() && file.length() > 0L) {
                val loaded: Typeface? = runCatching { fontMgr.makeFromFile(file.absolutePath) }.getOrNull()
                if (loaded != null) {
                    fileCache[customPath] = loaded
                    return loaded
                }
            }
        }
        val clampedWeight = config.fontWeight.coerceIn(100, 900)
        val slant = if (config.italic) FontSlant.ITALIC else FontSlant.UPRIGHT
        val widthVal = if (config.fontStyle == TextFontStyle.CONDENSED_IMPACT) 3 else 5
        val key = "${config.fontStyle.name}:$clampedWeight:${config.italic}"
        return styleCache.getOrPut(key) {
            val style = FontStyle.NORMAL.withWeight(clampedWeight).withWidth(widthVal).withSlant(slant)
            val familyCandidates = when (config.fontStyle) {
                TextFontStyle.MODERN_SANS -> listOf("Segoe UI", "Inter", "Roboto", "Arial")
                TextFontStyle.BOLD_DISPLAY -> listOf("Segoe UI Black", "Arial Black", "Impact", "Segoe UI")
                TextFontStyle.CONDENSED_IMPACT -> listOf("Impact", "Bahnschrift Condensed", "Arial Narrow", "Segoe UI")
                TextFontStyle.CINEMA_SERIF -> listOf("Georgia", "Times New Roman", "Cambria")
                TextFontStyle.MONO_TECH -> listOf("Consolas", "Cascadia Mono", "Courier New")
                TextFontStyle.ROUNDED_CLEAN -> listOf("Segoe UI Variable", "Calibri", "Verdana", "Segoe UI")
                TextFontStyle.EDITORIAL_ITALIC -> listOf("Georgia", "Palatino Linotype", "Times New Roman")
                TextFontStyle.HAND_MARKER -> listOf("Segoe Print", "Comic Sans MS", "Bradley Hand ITC", "Segoe UI")
            }
            for (family in familyCandidates) {
                val tf = runCatching { fontMgr.matchFamilyStyle(family, style) }.getOrNull()
                if (tf != null) return@getOrPut tf
            }
            fontMgr.legacyMakeTypeface("", style) ?: fontMgr.matchFamilyStyle("", FontStyle.NORMAL) ?: Typeface.makeEmpty()
        }
    }
}

object DesktopTextRenderer {
    private const val SCRAMBLE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789#@%&*+=/?"

    data class TextLayoutMetrics(
        val boxWidthPx: Float,
        val boxHeightPx: Float
    )

    private data class ResolvedLayout(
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

    fun measureTextBounds(
        config: ClipTextConfig,
        canvasWidth: Float,
        canvasHeight: Float
    ): TextLayoutMetrics {
        val unit = (min(canvasWidth, canvasHeight) / 420f).coerceAtLeast(0.25f)
        val font = buildFont(config, unit)
        val layout = resolveLayout(config, config.resolvedDisplayText.ifEmpty { " " }, font, canvasWidth, unit)
        return TextLayoutMetrics(layout.boxW, layout.boxH)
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
        var blurAmount = 0f
        var animTrackingDelta = 0f
        var flip3DAngleX = 0f
        var glitchStrength = 0f
        var useMaskClip = false

        when (activeAnim) {
            TextAnimationType.NONE -> Unit
            TextAnimationType.FADE_BLUR -> {
                val e = BezierEasing.EASE_OUT.evaluate(animProgress)
                animAlpha = e
                blurAmount = (1f - e) * 14f * unit
                val s = 0.94f + 0.06f * e
                animScaleX = s
                animScaleY = s
            }
            TextAnimationType.MASK_SLIDE_UP -> {
                val e = BezierEasing.EMPHASIZED.evaluate(animProgress)
                useMaskClip = true
                val dir = if (isExiting) -1f else 1f
                animOffsetY = (1f - e) * dir
                animAlpha = (animProgress * 2.2f).coerceIn(0f, 1f)
            }
            TextAnimationType.MASK_SLIDE_DOWN -> {
                val e = BezierEasing.EMPHASIZED.evaluate(animProgress)
                useMaskClip = true
                val dir = if (isExiting) 1f else -1f
                animOffsetY = (1f - e) * dir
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
                val s = evaluateElastic(animProgress).coerceAtLeast(0.01f)
                animScaleX = s
                animScaleY = s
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
                val fast = sin(t * 37.0).toFloat()
                val dipCycle = t % 2.1f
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
                            val hash = abs(idx * 37 + tick * 53 + ch.code * 11)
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

        val font = buildFont(effectiveConfig, unit)
        val layout = resolveLayout(effectiveConfig, effectiveText.ifEmpty { " " }, font, canvasWidth, unit)
        val boxRect = Rect.makeLTRB(-layout.boxW * 0.5f, -layout.boxH * 0.5f, layout.boxW * 0.5f, layout.boxH * 0.5f)
        val cx = canvasWidth * (0.5f + transform.translationX)
        val cy = canvasHeight * (0.5f + transform.translationY)

        canvas.save()
        canvas.translate(cx + loopOffsetX + (if (!useMaskClip) animOffsetX else 0f), cy + loopOffsetY)
        canvas.rotate(transform.rotationDegrees + animRotDeg + loopRotDeg)

        val flipScaleY = if (abs(flip3DAngleX) > 0.2f) {
            cos(flip3DAngleX * PI / 180.0).toFloat().coerceIn(0.04f, 1f)
        } else {
            1f
        }
        val totalScaleX = (transform.scale * animScaleX * loopScale).coerceIn(0.05f, 6f)
        val totalScaleY = (transform.scale * animScaleY * loopScale * flipScaleY).coerceIn(0.05f, 6f)
        canvas.scale(totalScaleX, totalScaleY)

        if (abs(animSkewX) > 0.001f) {
            canvas.skew(animSkewX, 0f)
        }

        if (effectiveConfig.bgEnabled) {
            val bgPaint = Paint().apply {
                isAntiAlias = true
                mode = PaintMode.FILL
                color = applyAlpha(effectiveConfig.bgColorArgb.toInt(), effectiveConfig.bgAlpha * finalAlpha)
            }
            val radius = (effectiveConfig.bgCornerRadiusDp * unit).coerceAtLeast(0f)
            canvas.drawRRect(RRect.makeLTRB(boxRect.left, boxRect.top, boxRect.right, boxRect.bottom, radius), bgPaint)
            bgPaint.close()
        }

        if (useMaskClip) {
            val expand = maxOf(effectiveConfig.glowRadiusDp * unit, effectiveConfig.strokeWidthDp * unit, 8f * unit)
            canvas.clipRect(Rect.makeLTRB(boxRect.left - expand, boxRect.top - expand, boxRect.right + expand, boxRect.bottom + expand))
            canvas.translate(0f, animOffsetY * (layout.boxH * 1.15f))
        }

        val startTopY = -layout.totalTextH * 0.5f + (layout.lineStep - layout.glyphHeight) * 0.5f - layout.ascent
        val isPerCharKinetic = (activeAnim == TextAnimationType.KINETIC_CHAR_UP || waveCharsPhase >= 0f) &&
            abs(effectiveConfig.curveDegrees) <= 1f
        val isPerWordKinetic = activeAnim == TextAnimationType.KINETIC_WORD_POP &&
            abs(effectiveConfig.curveDegrees) <= 1f

        val hueFilter = if (abs(hueShiftDeg) > 0.5f) buildHueShiftFilter(hueShiftDeg) else null

        if (glitchStrength > 0.04f) {
            val shift = glitchStrength * 10f * unit
            drawStyledBlock(
                canvas = canvas,
                layout = layout,
                config = effectiveConfig,
                font = font,
                unit = unit,
                startTopY = startTopY,
                boxRect = boxRect,
                alpha = finalAlpha * 0.65f,
                blurSigma = blurAmount,
                tintOverrideArgb = 0xFF00F0FF.toInt(),
                offsetX = -shift,
                offsetY = 0f,
                hueFilter = null
            )
            drawStyledBlock(
                canvas = canvas,
                layout = layout,
                config = effectiveConfig,
                font = font,
                unit = unit,
                startTopY = startTopY,
                boxRect = boxRect,
                alpha = finalAlpha * 0.65f,
                blurSigma = blurAmount,
                tintOverrideArgb = 0xFFFF1E8E.toInt(),
                offsetX = shift,
                offsetY = 0f,
                hueFilter = null
            )
        }

        when {
            abs(effectiveConfig.curveDegrees) > 1f -> {
                drawCurvedLines(
                    canvas = canvas,
                    layout = layout,
                    config = effectiveConfig,
                    font = font,
                    unit = unit,
                    boxRect = boxRect,
                    alpha = finalAlpha,
                    blurSigma = blurAmount,
                    hueFilter = hueFilter
                )
            }
            isPerCharKinetic -> {
                drawKineticCharacters(
                    canvas = canvas,
                    layout = layout,
                    config = effectiveConfig,
                    font = font,
                    unit = unit,
                    startTopY = startTopY,
                    boxRect = boxRect,
                    finalAlpha = finalAlpha,
                    isCharUp = activeAnim == TextAnimationType.KINETIC_CHAR_UP,
                    animProgress = animProgress,
                    wavePhase = waveCharsPhase,
                    loopIntensity = loopIntensity,
                    hueFilter = hueFilter
                )
            }
            isPerWordKinetic -> {
                drawKineticWords(
                    canvas = canvas,
                    layout = layout,
                    config = effectiveConfig,
                    font = font,
                    unit = unit,
                    startTopY = startTopY,
                    boxRect = boxRect,
                    finalAlpha = finalAlpha,
                    animProgress = animProgress,
                    hueFilter = hueFilter
                )
            }
            else -> {
                drawStyledBlock(
                    canvas = canvas,
                    layout = layout,
                    config = effectiveConfig,
                    font = font,
                    unit = unit,
                    startTopY = startTopY,
                    boxRect = boxRect,
                    alpha = finalAlpha,
                    blurSigma = blurAmount,
                    tintOverrideArgb = null,
                    offsetX = 0f,
                    offsetY = 0f,
                    hueFilter = hueFilter
                )
            }
        }

        hueFilter?.close()
        font.close()
        canvas.restore()
    }

    private fun drawStyledBlock(
        canvas: Canvas,
        layout: ResolvedLayout,
        config: ClipTextConfig,
        font: Font,
        unit: Float,
        startTopY: Float,
        boxRect: Rect,
        alpha: Float,
        blurSigma: Float,
        tintOverrideArgb: Int?,
        offsetX: Float,
        offsetY: Float,
        hueFilter: ColorFilter?
    ) {
        val letterSpacePx = config.letterSpacingEm * font.size
        layout.lines.forEachIndexed { idx, line ->
            val lineW = layout.lineWidths[idx]
            val x = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth) + offsetX
            val y = startTopY + idx * layout.lineStep + offsetY
            drawStyledRun(
                canvas = canvas,
                text = line,
                x = x,
                y = y,
                font = font,
                letterSpacePx = letterSpacePx,
                config = config,
                unit = unit,
                boxRect = boxRect,
                alpha = alpha,
                blurSigma = blurSigma,
                tintOverrideArgb = tintOverrideArgb,
                hueFilter = hueFilter
            )
        }
    }

    private fun drawKineticCharacters(
        canvas: Canvas,
        layout: ResolvedLayout,
        config: ClipTextConfig,
        font: Font,
        unit: Float,
        startTopY: Float,
        boxRect: Rect,
        finalAlpha: Float,
        isCharUp: Boolean,
        animProgress: Float,
        wavePhase: Float,
        loopIntensity: Float,
        hueFilter: ColorFilter?
    ) {
        val letterSpacePx = config.letterSpacingEm * font.size
        val totalChars = layout.lines.sumOf { it.length }.coerceAtLeast(1)
        var globalIdx = 0
        layout.lines.forEachIndexed { lineIdx, line ->
            val lineW = layout.lineWidths[lineIdx]
            var cursorX = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth)
            val baseY = startTopY + lineIdx * layout.lineStep
            for (ch in line) {
                val s = ch.toString()
                val cw = font.measureTextWidth(s) + letterSpacePx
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
                    canvas.save()
                    canvas.translate(cursorX + cw * 0.5f, baseY + dy)
                    if (abs(charScale - 1f) > 0.005f) {
                        canvas.scale(charScale, charScale)
                    }
                    drawStyledRun(
                        canvas = canvas,
                        text = s,
                        x = -cw * 0.5f,
                        y = 0f,
                        font = font,
                        letterSpacePx = 0f,
                        config = config,
                        unit = unit,
                        boxRect = boxRect,
                        alpha = charAlpha,
                        blurSigma = 0f,
                        tintOverrideArgb = null,
                        hueFilter = hueFilter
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
        layout: ResolvedLayout,
        config: ClipTextConfig,
        font: Font,
        unit: Float,
        startTopY: Float,
        boxRect: Rect,
        finalAlpha: Float,
        animProgress: Float,
        hueFilter: ColorFilter?
    ) {
        val letterSpacePx = config.letterSpacingEm * font.size
        val tokenized = layout.lines.map { it.split(" ") }
        val totalWords = tokenized.sumOf { it.size }.coerceAtLeast(1)
        val spaceW = font.measureTextWidth(" ") + letterSpacePx
        var globalWordIdx = 0

        tokenized.forEachIndexed { lineIdx, words ->
            val lineW = layout.lineWidths[lineIdx]
            var cursorX = alignedLineStartX(config.alignment, lineW, layout.maxLineWidth)
            val baseY = startTopY + lineIdx * layout.lineStep
            words.forEachIndexed { wIdx, word ->
                val ww = measureSpacedWidth(font, word, letterSpacePx)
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
                    drawStyledRun(
                        canvas = canvas,
                        text = word,
                        x = -ww * 0.5f,
                        y = 0f,
                        font = font,
                        letterSpacePx = letterSpacePx,
                        config = config,
                        unit = unit,
                        boxRect = boxRect,
                        alpha = wordAlpha,
                        blurSigma = 0f,
                        tintOverrideArgb = null,
                        hueFilter = hueFilter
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
        layout: ResolvedLayout,
        config: ClipTextConfig,
        font: Font,
        unit: Float,
        boxRect: Rect,
        alpha: Float,
        blurSigma: Float,
        hueFilter: ColorFilter?
    ) {
        val letterSpacePx = config.letterSpacingEm * font.size
        val curveRad = (config.curveDegrees.coerceIn(-180f, 180f) * PI / 180.0).toFloat()
        val lineCount = layout.lines.size
        layout.lines.forEachIndexed { lineIdx, line ->
            val lineW = layout.lineWidths[lineIdx].coerceAtLeast(10f)
            val radius = (lineW / abs(curveRad)).coerceAtLeast(font.size * 1.4f)
            val sign = if (curveRad >= 0f) 1f else -1f
            val verticalOffset = (lineIdx - (lineCount - 1) * 0.5f) * layout.lineStep
            var cursor = -lineW * 0.5f
            for (ch in line) {
                val s = ch.toString()
                val cw = font.measureTextWidth(s) + letterSpacePx
                val charCenter = cursor + cw * 0.5f
                val theta = (charCenter / radius) * sign
                val px = sin(theta.toDouble()).toFloat() * radius
                val py = verticalOffset + sign * (radius - cos(theta.toDouble()).toFloat() * radius)
                if (!ch.isWhitespace()) {
                    canvas.save()
                    canvas.translate(px, py)
                    canvas.rotate((theta * 180.0 / PI).toFloat())
                    drawStyledRun(
                        canvas = canvas,
                        text = s,
                        x = -cw * 0.5f,
                        y = -layout.ascent * 0.35f,
                        font = font,
                        letterSpacePx = 0f,
                        config = config,
                        unit = unit,
                        boxRect = boxRect,
                        alpha = alpha,
                        blurSigma = blurSigma,
                        tintOverrideArgb = null,
                        hueFilter = hueFilter
                    )
                    canvas.restore()
                }
                cursor += cw
            }
        }
    }

    private fun drawStyledRun(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        font: Font,
        letterSpacePx: Float,
        config: ClipTextConfig,
        unit: Float,
        boxRect: Rect,
        alpha: Float,
        blurSigma: Float,
        tintOverrideArgb: Int?,
        hueFilter: ColorFilter?
    ) {
        if (tintOverrideArgb != null) {
            val paint = Paint().apply {
                isAntiAlias = true
                mode = PaintMode.FILL
                color = applyAlpha(tintOverrideArgb, alpha)
                if (blurSigma > 0.5f) {
                    maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurSigma * 0.5f)
                }
            }
            drawSpacedString(canvas, text, x, y, font, letterSpacePx, paint)
            paint.close()
            return
        }

        if (config.glowEnabled && config.glowRadiusDp > 0.5f) {
            val glowPaint = Paint().apply {
                isAntiAlias = true
                mode = PaintMode.STROKE
                strokeCap = PaintStrokeCap.ROUND
                strokeJoin = PaintStrokeJoin.ROUND
                strokeWidth = (config.glowRadiusDp * 0.45f * unit).coerceAtLeast(2f)
                color = applyAlpha(config.glowColorArgb.toInt(), (0.72f * config.glowIntensity * alpha).coerceIn(0f, 1f))
                maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, (config.glowRadiusDp * 0.65f * unit).coerceAtLeast(1f))
                if (hueFilter != null) colorFilter = hueFilter
            }
            drawSpacedString(canvas, text, x, y, font, letterSpacePx, glowPaint)
            glowPaint.close()
        }

        if (config.shadowEnabled) {
            val shadowPaint = Paint().apply {
                isAntiAlias = true
                mode = PaintMode.FILL
                color = applyAlpha(config.shadowColorArgb.toInt(), alpha)
                val sb = (config.shadowBlurDp * 0.55f * unit + blurSigma * 0.5f).coerceAtLeast(0f)
                if (sb > 0.4f) {
                    maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, sb)
                }
            }
            drawSpacedString(
                canvas = canvas,
                text = text,
                x = x + config.shadowOffsetX * unit,
                y = y + config.shadowOffsetY * unit,
                font = font,
                letterSpacePx = letterSpacePx,
                paint = shadowPaint
            )
            shadowPaint.close()
        }

        if (config.strokeWidthDp > 0.2f) {
            val strokePaint = Paint().apply {
                isAntiAlias = true
                mode = PaintMode.STROKE
                strokeCap = PaintStrokeCap.ROUND
                strokeJoin = PaintStrokeJoin.ROUND
                strokeWidth = config.strokeWidthDp * 2f * unit
                color = applyAlpha(config.strokeColorArgb.toInt(), alpha)
                if (blurSigma > 0.5f) {
                    maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurSigma * 0.5f)
                }
            }
            drawSpacedString(canvas, text, x, y, font, letterSpacePx, strokePaint)
            strokePaint.close()
        }

        val fillPaint = Paint().apply {
            isAntiAlias = true
            mode = PaintMode.FILL
            if (config.useGradient) {
                val rad = config.gradientAngleDeg * PI / 180.0
                val dx = cos(rad).toFloat() * (boxRect.width * 0.5f)
                val dy = sin(rad).toFloat() * (boxRect.height * 0.5f)
                shader = Shader.makeLinearGradient(
                    x0 = -dx,
                    y0 = -dy,
                    x1 = dx,
                    y1 = dy,
                    gradient = Gradient(
                        Gradient.Colors(
                            colors = arrayOf(
                                Color4f(applyAlpha(config.textColorArgb.toInt(), alpha)),
                                Color4f(applyAlpha(config.gradientEndColorArgb.toInt(), alpha))
                            ),
                            positions = null,
                            tileMode = FilterTileMode.CLAMP
                        )
                    )
                )
            } else {
                color = applyAlpha(config.textColorArgb.toInt(), alpha)
            }
            if (blurSigma > 0.5f) {
                maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurSigma * 0.5f)
            }
            if (hueFilter != null) {
                colorFilter = hueFilter
            }
        }
        drawSpacedString(canvas, text, x, y, font, letterSpacePx, fillPaint)
        fillPaint.close()
    }

    private fun drawSpacedString(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        font: Font,
        letterSpacePx: Float,
        paint: Paint
    ) {
        if (abs(letterSpacePx) <= 0.1f) {
            canvas.drawString(text, x, y, font, paint)
            return
        }
        var cursor = x
        for (ch in text) {
            val s = ch.toString()
            canvas.drawString(s, cursor, y, font, paint)
            cursor += font.measureTextWidth(s) + letterSpacePx
        }
    }

    private fun buildFont(config: ClipTextConfig, unit: Float): Font {
        val tf = DesktopFontCache.resolveTypeface(config)
        val sizePx = (config.fontSizeSp * unit).coerceIn(8f, 420f)
        return Font(tf, sizePx).apply {
            isSubpixel = true
        }
    }

    private fun measureSpacedWidth(font: Font, text: String, letterSpacePx: Float): Float {
        if (text.isEmpty()) return 0f
        if (abs(letterSpacePx) <= 0.1f) return font.measureTextWidth(text)
        var w = 0f
        for (i in text.indices) {
            w += font.measureTextWidth(text[i].toString())
            if (i < text.lastIndex) w += letterSpacePx
        }
        return w
    }

    private fun resolveLayout(
        config: ClipTextConfig,
        text: String,
        font: Font,
        canvasWidth: Float,
        unit: Float
    ): ResolvedLayout {
        val letterSpacePx = config.letterSpacingEm * font.size
        val maxWrapWidth = (canvasWidth * 0.86f).coerceAtLeast(80f)
        val lines = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            if (paragraph.isEmpty()) {
                lines += ""
            } else {
                val words = paragraph.split(' ')
                var current = ""
                for (w in words) {
                    val candidate = if (current.isEmpty()) w else "$current $w"
                    if (current.isNotEmpty() && measureSpacedWidth(font, candidate, letterSpacePx) > maxWrapWidth) {
                        lines += current
                        current = w
                    } else {
                        current = candidate
                    }
                }
                if (current.isNotEmpty()) lines += current
            }
        }
        if (lines.isEmpty()) lines += " "

        val widths = FloatArray(lines.size) { i -> measureSpacedWidth(font, lines[i], letterSpacePx) }
        val maxW = (widths.maxOrNull() ?: 40f).coerceAtLeast(24f)
        val metrics = font.metrics
        val glyphH = (metrics.descent - metrics.ascent).coerceAtLeast(font.size)
        val lineStep = glyphH * config.lineHeightMultiplier.coerceIn(0.8f, 2.2f)
        val totalTextH = lineStep * lines.size
        val padH = if (config.bgEnabled) config.bgPaddingH * unit else 12f * unit
        val padV = if (config.bgEnabled) config.bgPaddingV * unit else 8f * unit
        return ResolvedLayout(
            lines = lines,
            lineWidths = widths,
            maxLineWidth = maxW,
            glyphHeight = glyphH,
            lineStep = lineStep,
            ascent = metrics.ascent,
            totalTextH = totalTextH,
            boxW = maxW + padH * 2f,
            boxH = totalTextH + padV * 2f
        )
    }

    private fun alignedLineStartX(alignment: TextAlignment, lineW: Float, maxLineW: Float): Float = when (alignment) {
        TextAlignment.LEFT -> -maxLineW * 0.5f
        TextAlignment.CENTER -> -lineW * 0.5f
        TextAlignment.RIGHT -> maxLineW * 0.5f - lineW
    }

    private fun applyAlpha(argb: Int, alphaFactor: Float): Int {
        val baseA = (argb ushr 24) and 0xFF
        val outA = (baseA * alphaFactor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (outA shl 24) or (argb and 0x00FFFFFF)
    }

    private fun evaluateElastic(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        val p = 0.36
        return (2.0.pow(-10.0 * t) * sin((t - p / 4.0) * (2.0 * PI) / p) + 1.0).toFloat()
    }

    private fun seededNoise(seed: Int): Float {
        val x = sin(seed * 12.9898 + 78.233) * 43758.5453
        return ((x - kotlin.math.floor(x)) * 2.0 - 1.0).toFloat()
    }

    private fun buildHueShiftFilter(deg: Float): ColorFilter {
        val rad = deg * PI / 180.0
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val lumR = 0.213f
        val lumG = 0.715f
        val lumB = 0.072f
        val m = floatArrayOf(
            lumR + cosA * (1 - lumR) + sinA * (-lumR), lumG + cosA * (-lumG) + sinA * (-lumG), lumB + cosA * (-lumB) + sinA * (1 - lumB), 0f, 0f,
            lumR + cosA * (-lumR) + sinA * (0.143f), lumG + cosA * (1 - lumG) + sinA * (0.140f), lumB + cosA * (-lumB) + sinA * (-0.283f), 0f, 0f,
            lumR + cosA * (-lumR) + sinA * (-(1 - lumR)), lumG + cosA * (-lumG) + sinA * (lumG), lumB + cosA * (1 - lumB) + sinA * (lumB), 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        return ColorFilter.makeMatrix(ColorMatrix(m))
    }
}
