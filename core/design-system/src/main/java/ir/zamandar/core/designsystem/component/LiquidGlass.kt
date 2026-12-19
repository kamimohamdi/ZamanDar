package ir.zamandar.core.designsystem.component

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.LocalMotion

/**
 * افکت «لیکوئید گلس» زنده: روی اندروید ۱۳+ یک شیدر AGSL موج نور نرم و رنگی را
 * با زمان جلو می‌برد تا سطح شیشه واقعاً زنده باشد. در نسخه‌های قدیمی‌تر، حالت
 * «کاهش شفافیت» یا «کاهش حرکت» به گرادیان ثابت براق برمی‌گردد (بدون مصرف باتری).
 */
private const val GLASS_AGSL = """
uniform float2 uSize;
uniform float uTime;
half4 main(float2 xy) {
    float2 uv = xy / max(uSize, float2(1.0, 1.0));
    float w1 = sin((uv.x * 1.6 + uv.y * 1.2) * 3.14159 + uTime * 0.55);
    float w2 = sin((uv.x * 2.4 - uv.y * 1.9) * 3.14159 - uTime * 0.38 + 1.3);
    float wave = 0.5 + 0.25 * w1 + 0.25 * w2;
    float band = smoothstep(0.15, 0.6, uv.y + 0.18 * w1) * (1.0 - smoothstep(0.72, 1.0, uv.y + 0.18 * w1));
    float alpha = (0.035 + 0.085 * wave) * (0.45 + 0.55 * band);
    half3 tint = half3(0.78 + 0.22 * w2, 0.80 + 0.20 * w1, 1.0);
    return half4(tint, alpha);
}
"""

/** براش شیشه‌ای زنده؛ اگر AGSL در دسترس نباشد گرادیان سفید ساده برمی‌گرداند */
@Composable
fun rememberLiquidSheen(dark: Boolean): Brush {
    val tokens = LocalGlassTokens.current
    val motion = LocalMotion.current
    val lightBase = if (dark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.35f)
    val fallback = Brush.verticalGradient(listOf(lightBase, Color.Transparent, lightBase.copy(alpha = lightBase.alpha * 0.3f)))
    val canAnimate = Build.VERSION.SDK_INT >= 33 && !tokens.reducedTransparency && !motion.reduced
    if (!canAnimate) return fallback
    // زمان شیدر با یک ترنزیشن بی‌نهایت آرام جلو می‌رود؛ مقدار تازه در هر بازترسیم خوانده می‌شود
    val time by rememberInfiniteTransition(label = "liquidSheen").animateFloat(
        initialValue = 0f,
        targetValue = 6.2831855f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (48_000 / motion.speed.coerceIn(0.25f, 2f)).toInt().coerceAtLeast(1000), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquidSheenTime"
    )
    val timeState = rememberUpdatedState(time)
    return remember(dark, tokens.accent, tokens.glassAlpha) {
        runCatching {
            val runtime = RuntimeShader(GLASS_AGSL)
            object : ShaderBrush() {
                override fun createShader(size: Size): Shader {
                    runtime.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    runtime.setFloatUniform("uTime", timeState.value)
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
