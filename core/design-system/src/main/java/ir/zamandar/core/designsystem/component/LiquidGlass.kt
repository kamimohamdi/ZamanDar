package ir.zamandar.core.designsystem.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import ir.zamandar.core.designsystem.theme.LocalGlassTokens

/**
 * افکت «لیکوئید گلس»: روی اندروید ۱۳+ یک شیدر AGSL موج نور نرم روی سطح می‌کشد
 * و در نسخه‌های قدیمی‌تر یا حالت‌های سبک، به گرادیان شفاف براق برمی‌گردد.
 */
private const val GLASS_AGSL = """
uniform float2 uSize;
uniform float uTime;
half4 main(float2 xy) {
    float2 uv = xy / max(uSize, float2(1.0, 1.0));
    float wave = 0.5 + 0.5 * sin((uv.x * 2.2 + uv.y * 1.6) * 3.14159 + uTime * 0.6);
    float edge = smoothstep(0.0, 0.85, uv.y);
    float alpha = (0.05 + 0.075 * wave) * (1.0 - 0.45 * edge);
    return half4(1.0, 1.0, 1.0, alpha);
}
"""

/** براش شیشه‌ای زنده؛ اگر AGSL در دسترس نباشد گرادیان سفید ساده برمی‌گرداند */
@Composable
fun rememberLiquidSheen(dark: Boolean): Brush {
    val tokens = LocalGlassTokens.current
    val lightBase = if (dark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.35f)
    val fallback = Brush.verticalGradient(listOf(lightBase, Color.Transparent, lightBase.copy(alpha = lightBase.alpha * 0.3f)))
    if (Build.VERSION.SDK_INT < 33 || tokens.reducedTransparency) return fallback
    return remember(dark) {
        runCatching {
            val runtime = RuntimeShader(GLASS_AGSL)
            object : ShaderBrush() {
                override fun createShader(size: Size): Shader {
                    runtime.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    runtime.setFloatUniform("uTime", 0f)
                    return runtime
                }
            }
        }.getOrNull() ?: fallback
    }
}

/** کشیدن درخشش مورب شیشه‌ای روی محتوای یک کارت (اختیاری) */
fun ContentDrawScope.drawGlassSheen(dark: Boolean) {
    val start = Offset(0f, 0f)
    val end = Offset(size.width, size.height * 0.9f)
    val sheen = Brush.linearGradient(
        colors = listOf(
            if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.30f),
            Color.Transparent,
            Color.Transparent
        ), start = start, end = end
    )
    drawRect(brush = sheen)
}
