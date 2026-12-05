package com.roselens.app.render

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import com.roselens.core.FocusMath
import com.roselens.core.Mat3
import com.roselens.core.ViewMode
import com.roselens.core.ViewState
import com.roselens.core.VisionMath

/**
 * Per-pixel GPU version of [VisionMath]. Keep the two in sync: the same steps,
 * the same order (linearize, matrix, gamma encode, adjust). Matrices come from
 * the core module as uniforms, so the shader holds no vision constants.
 */
object VisionShader {

    private val SRC = """
        uniform shader content;
        uniform int mode;
        uniform float3x3 simMatrix;
        uniform float3x3 corrMatrix;
        uniform float contrast;
        uniform float brightness;
        uniform float saturation;
        uniform float split;
        uniform float2 size;
        uniform int uiLayer;
        uniform int colorActive;
        uniform int focusActive;
        uniform float nearBlurPx;
        uniform float farBlurPx;
        uniform float sharpenRadius;
        uniform float sharpenAmount;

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

        // Hash noise in [0, 1), used to rotate the sample spiral per pixel so
        // sparse sampling shows up as fine grain instead of a visible lattice.
        float noise(float2 p) {
            return fract(52.9829189 * fract(dot(p, float2(0.06711056, 0.00583715))));
        }

        // Disk blur of radius r pixels (like out-of-focus light): 48 samples on a
        // golden-angle spiral.
        float3 blurAt(float2 coord, float r) {
            if (r < 0.5) {
                return float3(content.eval(coord).rgb);
            }
            float rot = 6.2831853 * noise(coord);
            float3 sum = float3(0.0);
            for (int k = 0; k < 48; k++) {
                float fk = float(k) + 0.5;
                float rad = sqrt(fk / 48.0) * r;
                float ang = fk * 2.39996323 + rot;
                float2 p = clamp(coord + rad * float2(cos(ang), sin(ang)),
                                 float2(0.0), size - float2(1.0));
                sum += float3(content.eval(p).rgb);
            }
            return sum / 48.0;
        }

        // 0 = near (bottom of the frame), 1 = far (top). Mirrors FocusMath.farness.
        float farness(float y) {
            float heightFromBottom = 1.0 - clamp(y / size.y, 0.0, 1.0);
            return smoothstep(${FocusMath.NEAR_UNTIL}, ${FocusMath.FAR_FROM}, heightFromBottom);
        }

        // Spatial effects (blur, sharpen) are skipped on the translucent controls layer,
        // where they would smear the interface. Colour effects still apply there.
        bool spatial() {
            return focusActive == 1 && uiLayer == 0;
        }

        // What the viewer sees: light is blurred by the optics first, then recoloured by
        // the retina. Either stage may be off.
        float3 simulate(float2 coord, float3 src) {
            float3 c = src;
            if (spatial()) {
                c = blurAt(coord, mix(nearBlurPx, farBlurPx, farness(coord.y)));
            }
            if (colorActive == 1) {
                c = toSrgb(simMatrix * toLinear(c));
            }
            return c;
        }

        // Pre-compensation for the viewer: sharpen first, then shift the colours they
        // cannot tell apart, then the user's contrast, brightness and saturation.
        float3 correct(float2 coord, float3 src) {
            float3 c = src;
            if (spatial()) {
                float3 soft = blurAt(coord, sharpenRadius);
                c = clamp(src + sharpenAmount * (src - soft), 0.0, 1.0);
            }
            if (colorActive == 1) {
                c = toSrgb(corrMatrix * toLinear(c));
            }
            return adjust(c);
        }

        half4 main(float2 coord) {
            half4 px = content.eval(coord);
            // The UI layer is premultiplied and partly transparent; the camera is opaque.
            float a = float(px.a);
            float3 src = a > 0.0 ? float3(px.rgb) / a : float3(0.0);
            if (mode == 0) {
                return px;
            }
            bool wantSimulated = mode == 1 || (mode == 3 && coord.x < split * size.x);
            float3 outc = wantSimulated ? simulate(coord, src) : correct(coord, src);
            return half4(half3(outc * a), half(a));
        }
    """

    /** Shader with uniforms unset. Call [configure] before use. */
    fun createShader(): RuntimeShader = RuntimeShader(SRC)

    /**
     * Writes every uniform for [state]. [uiLayer] is true when the shader is applied to
     * the translucent controls layer rather than to the camera: it then changes colours
     * only (no blur) and keeps transparency.
     */
    fun configure(
        shader: RuntimeShader,
        state: ViewState,
        widthPx: Float,
        heightPx: Float,
        uiLayer: Boolean = false,
    ) {
        val s = state.settings
        shader.setIntUniform("mode", state.mode.shaderCode)
        shader.setIntUniform("uiLayer", if (uiLayer) 1 else 0)
        val deficiency = state.deficiency
        shader.setIntUniform("colorActive", if (deficiency != null) 1 else 0)
        shader.setFloatUniform(
            "simMatrix",
            (deficiency?.simulation(state.colorSeverity) ?: Mat3.IDENTITY).toColumnMajorFloats(),
        )
        shader.setFloatUniform(
            "corrMatrix",
            (deficiency?.let { VisionMath.correctionMatrix(it, state.colorSeverity, s.strength) } ?: Mat3.IDENTITY)
                .toColumnMajorFloats(),
        )
        shader.setFloatUniform("contrast", s.contrast.toFloat())
        shader.setFloatUniform("brightness", s.brightness.toFloat())
        shader.setFloatUniform("saturation", s.saturation.toFloat())
        shader.setFloatUniform("split", state.splitPosition.toFloat())
        shader.setFloatUniform("size", widthPx, heightPx)

        val focus = state.focus
        shader.setIntUniform("focusActive", if (focus != null) 1 else 0)
        val near = if (focus != null) FocusMath.nearRadiusPx(widthPx.toDouble(), focus, state.focusSeverity) else 0.0
        val far = if (focus != null) FocusMath.farRadiusPx(widthPx.toDouble(), focus, state.focusSeverity) else 0.0
        shader.setFloatUniform("nearBlurPx", near.toFloat())
        shader.setFloatUniform("farBlurPx", far.toFloat())
        shader.setFloatUniform("sharpenRadius", FocusMath.sharpenRadiusPx(widthPx.toDouble()).toFloat())
        shader.setFloatUniform("sharpenAmount", FocusMath.SHARPEN_AMOUNT.toFloat())
    }

    /** Null in Normal mode, so the preview is drawn untouched. */
    fun renderEffectFor(shader: RuntimeShader, mode: ViewMode): RenderEffect? =
        if (mode == ViewMode.NORMAL) null
        else RenderEffect.createRuntimeShaderEffect(shader, "content")
}
