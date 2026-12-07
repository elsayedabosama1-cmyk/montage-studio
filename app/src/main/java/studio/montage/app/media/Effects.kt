package studio.montage.app.media

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.RgbMatrix
import studio.montage.app.model.ColorAdjust
import kotlin.math.pow

/** One GLSL pass implementing every colour control. Used for both preview (ExoPlayer) and export (Transformer). */
class AdjustEffect(private val a: ColorAdjust) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = AdjustShader(a, useHdr)
    override fun isNoOp(inputWidth: Int, inputHeight: Int) = a.isNeutral
}

private class AdjustShader(private val a: ColorAdjust, useHdr: Boolean) : BaseGlShaderProgram(useHdr, 1) {
    private val program = GlProgram(VERTEX, FRAGMENT)
    private var w = 1; private var h = 1

    init {
        program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), 4)
        program.setFloatsUniform("uTransformationMatrix", GlUtil.create4x4IdentityMatrix())
        program.setFloatsUniform("uTexTransformationMatrix", GlUtil.create4x4IdentityMatrix())
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size { w = inputWidth; h = inputHeight; return Size(inputWidth, inputHeight) }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        program.use()
        program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        program.setFloatsUniform("uTexel", floatArrayOf(1f / w, 1f / h))
        program.setFloatUniform("uBrightness", a.brightness)
        program.setFloatUniform("uContrast", a.contrast)
        program.setFloatUniform("uSaturation", a.saturation)
        program.setFloatUniform("uExposure", 2f.pow(a.exposure))
        program.setFloatsUniform("uWb", floatArrayOf(1f + 0.25f * a.temperature + 0.1f * a.tint, 1f - 0.2f * a.tint, 1f - 0.25f * a.temperature + 0.1f * a.tint))
        program.setFloatUniform("uHighlights", a.highlights)
        program.setFloatUniform("uShadows", a.shadows)
        program.setFloatUniform("uSharpen", a.sharpen)
        program.setFloatUniform("uBlur", a.blur)
        program.setFloatUniform("uVignette", a.vignette)
        program.setFloatsUniform("uGradeS", floatArrayOf(a.gradeShadowR, a.gradeShadowG, a.gradeShadowB))
        program.setFloatsUniform("uGradeH", floatArrayOf(a.gradeHighR, a.gradeHighG, a.gradeHighB))
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_FAN, 0, 4)
        GlUtil.checkGlError()
    }

    override fun release() { super.release(); program.delete() }

    companion object {
        const val VERTEX = """
attribute vec4 aFramePosition;
uniform mat4 uTransformationMatrix;
uniform mat4 uTexTransformationMatrix;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = uTransformationMatrix * aFramePosition;
  vec4 p = vec4(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5, 0.0, 1.0);
  vTexSamplingCoord = (uTexTransformationMatrix * p).xy;
}"""
        const val FRAGMENT = """
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uTexel;
uniform float uBrightness, uContrast, uSaturation, uExposure, uHighlights, uShadows, uSharpen, uBlur, uVignette;
uniform vec3 uWb, uGradeS, uGradeH;
varying vec2 vTexSamplingCoord;
void main() {
  vec2 uv = vTexSamplingCoord;
  vec4 c0 = texture2D(uTexSampler, uv);
  vec3 c = c0.rgb;
  if (uBlur > 0.0) {
    vec2 r = uTexel * (1.0 + uBlur * 6.0);
    vec3 s = c * 4.0;
    s += texture2D(uTexSampler, uv + vec2(r.x, 0.0)).rgb * 2.0 + texture2D(uTexSampler, uv - vec2(r.x, 0.0)).rgb * 2.0;
    s += texture2D(uTexSampler, uv + vec2(0.0, r.y)).rgb * 2.0 + texture2D(uTexSampler, uv - vec2(0.0, r.y)).rgb * 2.0;
    s += texture2D(uTexSampler, uv + r).rgb + texture2D(uTexSampler, uv - r).rgb;
    s += texture2D(uTexSampler, uv + vec2(r.x, -r.y)).rgb + texture2D(uTexSampler, uv + vec2(-r.x, r.y)).rgb;
    c = mix(c, s / 16.0, clamp(uBlur * 1.5, 0.0, 1.0));
  }
  if (uSharpen > 0.0) {
    vec3 n = texture2D(uTexSampler, uv + vec2(uTexel.x, 0.0)).rgb + texture2D(uTexSampler, uv - vec2(uTexel.x, 0.0)).rgb
           + texture2D(uTexSampler, uv + vec2(0.0, uTexel.y)).rgb + texture2D(uTexSampler, uv - vec2(0.0, uTexel.y)).rgb;
    c += (c - n * 0.25) * uSharpen * 1.5;
  }
  c *= uExposure * uWb;
  c += uBrightness;
  c = (c - 0.5) * (1.0 + uContrast) + 0.5;
  float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
  c = mix(vec3(l), c, 1.0 + uSaturation);
  l = dot(c, vec3(0.2126, 0.7152, 0.0722));
  float sh = 1.0 - smoothstep(0.0, 0.5, l);
  float hi = smoothstep(0.5, 1.0, l);
  c += sh * uShadows * 0.35 + hi * uHighlights * 0.35;
  c += sh * uGradeS * 0.3 + hi * uGradeH * 0.3;
  if (uVignette > 0.0) {
    vec2 d = uv - 0.5;
    c *= 1.0 - uVignette * smoothstep(0.35, 0.85, length(d) * 1.414);
  }
  gl_FragColor = vec4(clamp(c, 0.0, 1.0), c0.a);
}"""
    }
}

/** Fades RGB to black at the start and end of a clip (dip-to-black transition). Presentation time is relative to the clip. */
class FadeEffect(private val durationUs: Long, private val fadeInUs: Long, private val fadeOutUs: Long) : RgbMatrix {
    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        var g = 1f
        if (fadeInUs > 0 && presentationTimeUs < fadeInUs) g = presentationTimeUs.toFloat() / fadeInUs
        if (fadeOutUs > 0 && presentationTimeUs > durationUs - fadeOutUs) g = minOf(g, ((durationUs - presentationTimeUs).toFloat() / fadeOutUs).coerceIn(0f, 1f))
        g = g.coerceIn(0f, 1f)
        return floatArrayOf(g, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, g, 0f, 0f, 0f, 0f, 1f)
    }
    override fun isNoOp(inputWidth: Int, inputHeight: Int) = fadeInUs <= 0 && fadeOutUs <= 0
}
