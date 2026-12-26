package com.doomsday.launcher.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ShaderBrush

/** Volumetric emerald rim light; the newest touch ripple bends it (Android 13+). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class RimShader {
    private val shader = RuntimeShader(SOURCE)
    val brush = ShaderBrush(shader)

    fun setGeometry(centerX: Float, centerY: Float, radius: Float) {
        shader.setFloatUniform("center", centerX, centerY)
        shader.setFloatUniform("radius", radius)
    }

    fun setFrame(seconds: Float, touchX: Float, touchY: Float, age: Float) {
        shader.setFloatUniform("time", seconds)
        shader.setFloatUniform("touch", touchX, touchY, age)
    }

    private companion object {
        const val SOURCE = """
            uniform float2 center;
            uniform float radius;
            uniform float time;
            uniform float3 touch;

            half4 main(float2 p) {
                if (touch.z < 1.0) {
                    float2 away = p - touch.xy;
                    float dist = max(length(away), 1.0);
                    float front = dist - touch.z * radius * 4.0;
                    float wave = sin(front * 0.06) * exp(-abs(front) * 0.014) * (1.0 - touch.z);
                    p += away / dist * wave * radius * 0.11;
                }
                float2 d = p - center;
                float r = length(d) / radius;
                float a = atan(d.y, d.x);
                float wave = 0.6 + 0.25 * sin(a * 3.0 + time * 0.9) + 0.2 * sin(a * 7.0 - time * 1.3);
                float rim = exp(-abs(r - 1.03) * 9.0) * wave;
                float edge = exp(-abs(r - 1.012) * 110.0);
                float magnet = exp(-abs(r - 1.09 - 0.025 * sin(a * 9.0 + time * 2.0)) * 70.0)
                    * smoothstep(0.2, 1.0, sin(a * 2.0 - time * 0.7));
                float halo = exp(-max(r - 1.0, 0.0) * 2.2) * 0.2 * (0.65 + 0.35 * sin(r * 13.0 - time * 1.6));
                float flare = pow(max(0.0, cos(a - time * 0.5)), 24.0) * exp(-max(r - 1.0, 0.0) * 3.5) * 0.7;
                float fade = 1.0 - smoothstep(1.8, 2.35, r);
                float glow = (rim * 0.75 + halo + magnet * 0.6 + flare) * smoothstep(0.98, 1.01, r);
                float alpha = clamp((glow + edge) * fade, 0.0, 1.0);
                float3 color = mix(float3(0.0, 0.9, 0.46), float3(0.82, 1.0, 0.91), edge * 0.7);
                return half4(half3(color) * alpha, alpha);
            }
        """
    }
}
