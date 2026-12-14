package com.caly.studio.engine.shaders

import android.graphics.Matrix
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.Presentation
import com.caly.studio.core.model.AspectRatio
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.VideoScaleMode

@UnstableApi
object CalyEffectFactory {
    fun buildVideoEffects(
        clip: Clip,
        aspectRatio: AspectRatio,
        targetShortEdgePx: Int,
        includePresentation: Boolean = true
    ): List<Effect> {
        val effects = mutableListOf<Effect>()
        if (includePresentation) {
            val (outWidth, outHeight) = aspectRatio.resolveDimensions(targetShortEdgePx)
            val alreadyMatches = clip.width == outWidth && clip.height == outHeight
            if (!alreadyMatches || !clip.transform.isIdentity || !clip.colorGrade.isNeutral || clip.hasAnyKeyframes) {
                val layoutMode = when (clip.transform.scaleMode) {
                    VideoScaleMode.FIT -> Presentation.LAYOUT_SCALE_TO_FIT
                    VideoScaleMode.FILL -> Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                }
                effects += Presentation.createForWidthAndHeight(
                    outWidth,
                    outHeight,
                    layoutMode
                )
            }
        }
        if (!clip.transform.isIdentity || clip.hasTransformKeyframes) {
            effects += MatrixTransformation { presentationTimeUs ->
                val localMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                val t = clip.evaluateTransformAt(localMs)
                Matrix().apply {
                    postScale(t.scale, t.scale)
                    postRotate(-t.rotationDegrees)
                    postTranslate(t.translationX * 2f, -t.translationY * 2f)
                }
            }
        }
        if (!clip.colorGrade.isNeutral || clip.transform.opacity < 0.999f || clip.hasColorKeyframes || clip.hasTransformKeyframes) {
            effects += CalyColorGradeEffect(
                colorGrade = clip.colorGrade,
                opacity = clip.transform.opacity,
                animatedClip = if (clip.hasAnyKeyframes) clip else null
            )
        }
        return effects
    }
}
