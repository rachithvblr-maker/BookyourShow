package com.doomsday.launcher.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ShaderBrush

/** Volumetric emerald rim light with slow energy waves (Android 13+). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class RimShader {
    private val shader = RuntimeShader(SOURCE)
    val brush = ShaderBrush(shader)

    fun setGeometry(centerX: Float, centerY: Float, radius: Float) {
        shader.setFloatUniform("center", centerX, centerY)
        shader.setFloatUniform("radius", radius)
    }

    fun setTime(seconds: Float) {
        shader.setFloatUniform("time", seconds)
    }

    private companion object {
        const val SOURCE = """
            uniform float2 center;
            uniform float radius;
            uniform float time;

            half4 main(float2 p) {
                float2 d = p - center;
                float r = length(d) / radius;
                float a = atan(d.y, d.x);
                float wave = 0.55 + 0.25 * sin(a * 3.0 + time * 0.6) + 0.20 * sin(a * 5.0 - time * 0.4);
                float rim = exp(-abs(r - 1.02) * 7.0) * wave;
                float halo = exp(-max(r - 1.0, 0.0) * 2.4) * 0.16 * (0.65 + 0.35 * sin(r * 11.0 - time * 1.1));
                float fade = 1.0 - smoothstep(1.7, 2.3, r);
                float alpha = clamp((rim * 0.7 + halo) * smoothstep(0.97, 1.01, r) * fade, 0.0, 1.0);
                return half4(half3(0.0, 0.90, 0.46) * alpha, alpha);
            }
        """
    }
}
