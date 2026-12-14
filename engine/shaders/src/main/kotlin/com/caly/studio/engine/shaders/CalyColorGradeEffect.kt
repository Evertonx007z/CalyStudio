package com.caly.studio.engine.shaders

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.caly.studio.core.model.Clip
import com.caly.studio.core.model.ClipColorGrade

@UnstableApi
class CalyColorGradeEffect(
    private val colorGrade: ClipColorGrade,
    private val opacity: Float = 1f,
    private val animatedClip: Clip? = null
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return CalyColorGradeShaderProgram(colorGrade, opacity, animatedClip, useHdr)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        val hasAnimatedColorOrOpacity = animatedClip != null && (
            animatedClip.hasColorKeyframes || animatedClip.hasTransformKeyframes
            )
        if (hasAnimatedColorOrOpacity) return false
        return colorGrade.isNeutral && opacity >= 0.999f
    }
}

@UnstableApi
private class CalyColorGradeShaderProgram(
    private val colorGrade: ClipColorGrade,
    private val opacity: Float,
    private val animatedClip: Clip?,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private val glProgram: GlProgram

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        glProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
        glProgram.setFloatsUniform("uTexTransformationMatrix", GlUtil.create4x4IdentityMatrix())
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val localMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
            val grade = animatedClip?.evaluateColorGradeAt(localMs) ?: colorGrade
            val activeOpacity = animatedClip?.evaluateTransformAt(localMs)?.opacity ?: opacity
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatUniform("uExposure", grade.exposure)
            glProgram.setFloatUniform("uContrast", grade.contrast)
            glProgram.setFloatUniform("uSaturation", grade.saturation)
            glProgram.setFloatUniform("uTemperature", grade.temperature)
            glProgram.setFloatUniform("uVignette", grade.vignette)
            glProgram.setFloatUniform("uOpacity", activeOpacity.coerceIn(0f, 1f))
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            uniform mat4 uTexTransformationMatrix;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vec4 texCoord = vec4(aFramePosition.xy * 0.5 + 0.5, 0.0, 1.0);
                vTexSamplingCoord = (uTexTransformationMatrix * texCoord).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uExposure;
            uniform float uContrast;
            uniform float uSaturation;
            uniform float uTemperature;
            uniform float uVignette;
            uniform float uOpacity;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 tex = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 color = tex.rgb;
                color *= pow(2.0, uExposure * 1.4);
                color = (color - 0.5) * (1.0 + uContrast * 0.85) + 0.5;
                float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
                color = mix(vec3(luma), color, 1.0 + uSaturation);
                color.r += uTemperature * 0.12;
                color.b -= uTemperature * 0.12;
                if (uVignette > 0.001) {
                    vec2 centered = vTexSamplingCoord - vec2(0.5);
                    float dist = length(centered) * 1.4142;
                    float vig = smoothstep(1.15 - uVignette * 0.55, 0.25, dist);
                    color *= mix(1.0, vig, uVignette);
                }
                color = clamp(color, 0.0, 1.0) * uOpacity;
                gl_FragColor = vec4(color, tex.a * uOpacity);
            }
        """
    }
}
