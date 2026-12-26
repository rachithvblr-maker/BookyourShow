package com.doomsday.launcher.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class NebulaShader {
    private val shader = RuntimeShader(SOURCE)
    val brush = ShaderBrush(shader)

    fun setSize(width: Float, height: Float) = shader.setFloatUniform("size", width, height)

    fun setTime(seconds: Float) = shader.setFloatUniform("time", seconds)

    private companion object {
        const val SOURCE = """
            uniform float2 size;
            uniform float time;

            float hash(float2 p) {
                return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
            }
            float noise(float2 p) {
                float2 i = floor(p);
                float2 f = fract(p);
                float2 u = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
                           mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x), u.y);
            }
            float fbm(float2 p) {
                return 0.55 * noise(p) + 0.3 * noise(p * 2.1) + 0.15 * noise(p * 4.3);
            }
            half4 main(float2 p) {
                float2 uv = p / size.x;
                float2 drift = float2(sin(time * 0.05), cos(time * 0.04)) * 1.4;
                float cloud = fbm(uv * 2.4 + drift + fbm(uv * 3.0 - drift));
                float body = smoothstep(0.42, 0.95, cloud);
                float3 color = mix(float3(0.0, 0.28, 0.17), float3(0.0, 0.72, 0.4), body * body);
                float alpha = body * 0.55;
                return half4(half3(color * alpha), alpha);
            }
        """
    }
}

/** Renders a full-screen child at a fraction of the resolution, then stretches it on the GPU. */
private fun Modifier.lowResolution(factor: Int): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable = measurable.measure(Constraints.fixed(width / factor, height / factor))
    layout(width, height) {
        placeable.placeWithLayer(0, 0) {
            scaleX = factor.toFloat()
            scaleY = factor.toFloat()
            transformOrigin = TransformOrigin(0f, 0f)
            compositingStrategy = CompositingStrategy.Offscreen
        }
    }
}

/** Layer 0: drifting nebula and slow incursion rays. */
@Composable
fun DeepVoid(time: FloatState, tilt: Tilt, useShader: Boolean) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = 1.12f
                scaleY = 1.12f
                translationX = -tilt.x.floatValue * 26.dp.toPx()
                translationY = tilt.y.floatValue * 26.dp.toPx()
            }
    ) {
        if (useShader && Build.VERSION.SDK_INT >= 33) {
            Box(
                Modifier
                    .lowResolution(5)
                    .drawWithCache {
                        val shader = NebulaShader()
                        shader.setSize(size.width, size.height)
                        onDrawBehind {
                            shader.setTime(time.floatValue)
                            drawRect(shader.brush)
                        }
                    }
            )
        } else {
            Cloud(time, 0.2f, 0.22f, 0f)
            Cloud(time, 0.85f, 0.6f, 2.1f)
            Cloud(time, 0.3f, 0.85f, 4.2f)
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.43f)
                    rotationZ = sin(time.floatValue * 0.08f) * 14f
                    alpha = 0.65f + 0.35f * sin(time.floatValue * 0.5f)
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height * 0.43f)
                    val reach = size.height * 0.75f
                    val rays = Path()
                    for (i in 0 until 9) {
                        val a = i * 0.698f + 0.2f
                        val half = if (i % 3 == 0) 0.05f else 0.022f
                        rays.moveTo(center.x, center.y)
                        rays.lineTo(center.x + cos(a - half) * reach, center.y + sin(a - half) * reach)
                        rays.lineTo(center.x + cos(a + half) * reach, center.y + sin(a + half) * reach)
                        rays.close()
                    }
                    val light = Brush.radialGradient(
                        0.1f to Color(0x4000E676),
                        1f to Color.Transparent,
                        center = center,
                        radius = reach
                    )
                    onDrawBehind { drawPath(rays, light) }
                }
        )
    }
}

@Composable
private fun Cloud(time: FloatState, fx: Float, fy: Float, phase: Float) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = sin(time.floatValue * 0.09f + phase) * 40.dp.toPx()
                translationY = cos(time.floatValue * 0.07f + phase) * 40.dp.toPx()
            }
            .drawWithCache {
                val center = Offset(size.width * fx, size.height * fy)
                val radius = size.width * 0.75f
                val brush = Brush.radialGradient(
                    listOf(Color(0x3800A862), Color.Transparent),
                    center = center,
                    radius = radius
                )
                onDrawBehind { drawCircle(brush, radius, center) }
            }
    )
}
