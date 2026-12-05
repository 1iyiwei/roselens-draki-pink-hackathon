package com.roselens.app.render

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import com.roselens.core.ViewMode
import com.roselens.core.ViewState
import com.roselens.core.VisionMath

/**
 * Per-pixel GPU version of [VisionMath]. Keep the two in sync: the same steps,
 * the same order (linearize, matrix, gamma encode, adjust). Matrices come from
 * the core module as uniforms, so the shader holds no vision constants.
 */
object VisionShader {

    private const val SRC = """
        uniform shader content;
        uniform int mode;
        uniform float3x3 simMatrix;
        uniform float3x3 corrMatrix;
        uniform float contrast;
        uniform float brightness;
        uniform float saturation;
        uniform float split;
        uniform float2 size;

        float3 toLinear(float3 c) {
            return mix(c / 12.92, pow((c + 0.055) / 1.055, float3(2.4)), step(float3(0.04045), c));
        }

        float3 toSrgb(float3 c) {
            c = clamp(c, 0.0, 1.0);
            return mix(c * 12.92, 1.055 * pow(c, float3(1.0 / 2.4)) - 0.055, step(float3(0.0031308), c));
        }

        float3 adjust(float3 c) {
            float luma = dot(c, float3(0.2126, 0.7152, 0.0722));
            c = mix(float3(luma), c, saturation);
            c = (c - 0.5) * contrast + 0.5 + brightness;
            return clamp(c, 0.0, 1.0);
        }

        half4 main(float2 coord) {
            float3 src = float3(content.eval(coord).rgb);
            float3 lin = toLinear(src);
            float3 simulated = toSrgb(simMatrix * lin);
            float3 corrected = adjust(toSrgb(corrMatrix * lin));

            float3 outc = src;
            if (mode == 1) {
                outc = simulated;
            } else if (mode == 2) {
                outc = corrected;
            } else if (mode == 3) {
                outc = coord.x < split * size.x ? simulated : corrected;
            }
            return half4(half3(outc), 1.0);
        }
    """

    /** Shader with uniforms unset. Call [configure] before use. */
    fun createShader(): RuntimeShader = RuntimeShader(SRC)

    fun configure(shader: RuntimeShader, state: ViewState, widthPx: Float, heightPx: Float) {
        val s = state.settings
        shader.setIntUniform("mode", state.mode.shaderCode)
        shader.setFloatUniform("simMatrix", state.deficiency.simulation.toColumnMajorFloats())
        shader.setFloatUniform(
            "corrMatrix",
            VisionMath.correctionMatrix(state.deficiency).toColumnMajorFloats(),
        )
        shader.setFloatUniform("contrast", s.contrast.toFloat())
        shader.setFloatUniform("brightness", s.brightness.toFloat())
        shader.setFloatUniform("saturation", s.saturation.toFloat())
        shader.setFloatUniform("split", state.splitPosition.toFloat())
        shader.setFloatUniform("size", widthPx, heightPx)
    }

    /** Null in Normal mode, so the preview is drawn untouched. */
    fun renderEffectFor(shader: RuntimeShader, mode: ViewMode): RenderEffect? =
        if (mode == ViewMode.NORMAL) null
        else RenderEffect.createRuntimeShaderEffect(shader, "content")
}
