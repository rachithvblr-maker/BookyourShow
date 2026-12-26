package com.doomsday.launcher.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ShaderBrush

/** A silver wavefront that splits into violet and emerald fringes (Android 13+). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class ChromaFlash {
    private val shader = RuntimeShader(SOURCE)
    val brush = ShaderBrush(shader)

    fun set(x: Float, y: Float, radius: Float, strength: Float) {
        shader.setFloatUniform("origin", x, y)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("strength", strength)
    }

    private companion object {
        const val SOURCE = """
            uniform float2 origin;
            uniform float radius;
            uniform float strength;

            float band(float d, float r) {
                return exp(-abs(d - r) * 0.025);
            }
            half4 main(float2 p) {
                float d = length(p - origin);
                float3 color = float3(band(d, radius * 1.08), band(d, radius), band(d, radius * 0.92));
                color = color * float3(0.75, 0.95, 1.0);
                float alpha = max(color.r, max(color.g, color.b)) * strength;
                return half4(half3(min(color * strength, float3(alpha))), alpha);
            }
        """
    }
}
