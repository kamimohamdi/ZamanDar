package ir.zamandar.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.zamandar.core.designsystem.theme.LocalGlassTokens
import ir.zamandar.core.designsystem.theme.LocalMotion
import ir.zamandar.core.designsystem.theme.blendColors
import ir.zamandar.core.designsystem.theme.opaqueMix
import ir.zamandar.core.designsystem.theme.readableTint
import ir.zamandar.core.designsystem.theme.tintedSurface
import androidx.compose.foundation.layout.size

/**
 * کارت اصلی زمان‌دار: سطح همیشه مات با رنگ زمینهٔ تمیز، حاشیهٔ باریک و گوشه‌های گرد.
 * خبری از شیشهٔ نیمه‌شفاف، گرادیان، سایهٔ لایه‌ای یا graphicsLayer نیست؛ به همین دلیل روی
 * پردازنده‌های گرافیکی ضعیف هم وصله‌های مستطیلی رنگی دیده نمی‌شود. پارامترهای قبلی
 * ([alpha]، [liveSheen]، [tint]، [borderColor]، [glassAlpha]) برای سازگاری حفظ شده‌اند؛
 * [tint] به یک سطح پاستلی/تیرهٔ مات تبدیل می‌شود و فشردن کارت فقط رنگ مات آن را کمی عمیق‌تر می‌کند.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalGlassTokens.current.cornerRadius,
    alpha: Float? = null,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    liveSheen: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val motion = LocalMotion.current
    val dark = tokens.isDark
    val surface = if (dark) Color(0xFF171925) else Color(0xFFFFFEFC)
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val normal = if (tint != null) tintedSurface(tint, dark) else surface
    val pressedColor = if (dark) Color(0xFF232638) else Color(0xFFF0ECF8)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(
        targetValue = if (onClick != null && pressed) pressedColor else normal,
        animationSpec = motion.micro(),
        label = "cardBg"
    )
    val borderBase = if (borderColor != null) opaqueMix(normal, borderColor) else if (tint != null) tintedSurface(tint, dark, 1.8f) else if (dark) Color(0xFF2A2D40) else Color(0xFFE5E0EB)
    val border = if (borderColor != null) blendColors(normal, borderBase, if (dark) 0.55f else 0.7f) else borderBase
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, border), shape)
            .then(if (onClick != null) Modifier.clickable(interaction, indication = null) { onClick() } else Modifier)
            .padding(contentPadding),
        content = content
    )
}

/** قرص/چیپ کپسولی مات؛ انتخاب‌شده با لهجهٔ اصلی و انتخاب‌نشده با سطح روشن یا تیرهٔ واضح */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    tint: Color = LocalGlassTokens.current.accent,
    onClick: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val dark = tokens.isDark
    val shape = RoundedCornerShape(50)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val solidTint = tint.copy(alpha = 1f)
    val normal = when {
        selected -> solidTint
        dark -> Color(0xFF202331)
        else -> Color(0xFFFFFEFC)
    }
    val pressedColor = when {
        selected -> blendColors(solidTint, Color.Black, if (dark) 0.08f else 0.14f)
        dark -> Color(0xFF2B2F43)
        else -> Color(0xFFF0EBF7)
    }
    val bg by animateColorAsState(if (pressed) pressedColor else normal, label = "pillBg")
    val borderColor = when {
        selected -> solidTint
        dark -> Color(0xFF303348)
        else -> Color(0xFFE2DDEB)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(contentPadding),
        content = content
    )
}

/** دکمهٔ اصلی تمام‌رنگ و مات؛ در حالت غیرفعال خاکستری مات و خوانا می‌ماند */
@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: List<Color> = listOf(Color(0xFF7B6CF6), Color(0xFF5B8DEF)),
    height: Dp = 54.dp
) {
    val dark = LocalGlassTokens.current.isDark
    val shape = RoundedCornerShape(22.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val first = (colors.firstOrNull() ?: Color(0xFF6C5CE7)).copy(alpha = 1f)
    val normal = when {
        !enabled -> if (dark) Color(0xFF2B2E40) else Color(0xFFD8D4E1)
        else -> first
    }
    val pressedColor = if (enabled) blendColors(first, Color.Black, 0.12f) else normal
    val bg by animateColorAsState(if (pressed) pressedColor else normal, label = "buttonBg")
    val labelColor = if (enabled) Color.White else if (dark) Color(0xFF8E91A6) else Color(0xFF6F6B80)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(
                if (enabled) Modifier.border(1.dp, blendColors(first, Color.White, if (dark) 0.16f else 0.12f), shape) else Modifier
            )
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.height(height), contentAlignment = Alignment.Center) {
            Text(text, color = labelColor, style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        }
    }
}

/**
 * پس‌زمینهٔ یکدست و مات با چند شکل هندسی ظریف: حلقه‌های هم‌مرکز، لوزی‌های باریک و نقطه‌چین.
 * در تم تیره سرمه‌ای آرام با خطوط بسیار کم‌رنگ و در تم روشن کاغذ گرم با نقش‌های محو.
 * هیچ انیمیشن یا گرادیانی در کار نیست؛ بنابراین ثابت و سبک است.
 */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, colors: List<Color>, content: @Composable BoxScope.() -> Unit) {
    val tokens = LocalGlassTokens.current
    val dark = tokens.isDark
    val base = colors.firstOrNull()?.copy(alpha = 1f) ?: if (dark) Color(0xFF0C0E15) else Color(0xFFF8F6FB)
    val accent = tokens.accent.copy(alpha = 1f)
    val line = blendColors(base, accent, if (dark) 0.23f else 0.20f)
    val lineSoft = blendColors(base, accent, if (dark) 0.13f else 0.11f)
    val warm = blendColors(base, if (dark) Color(0xFF8EB7D9) else Color(0xFFFFFFFF), if (dark) 0.10f else 0.45f)
    Box(modifier = modifier.fillMaxSize().background(base)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stroke = 1.2.dp.toPx()
            val dotR = 2.2.dp.toPx()
            // حلقه‌های بزرگ دور از مرکز، بالای سمت شروع صفحه
            val topCenter = Offset(w * 0.10f, h * 0.10f)
            drawCircle(lineSoft, radius = w * 0.46f, center = topCenter, style = Stroke(stroke))
            drawCircle(line, radius = w * 0.32f, center = topCenter, style = Stroke(stroke * 1.15f))
            drawCircle(line, radius = dotR * 1.4f, center = Offset(topCenter.x + w * 0.32f, topCenter.y))
            // لوزی باریک شناور در سمت دیگر و پایین‌تر
            val diamondCenter = Offset(w * 0.88f, h * 0.30f)
            rotate(degrees = -16f, pivot = diamondCenter) {
                val d = w * 0.12f
                drawRoundRect(
                    color = line,
                    topLeft = Offset(diamondCenter.x - d, diamondCenter.y - d),
                    size = Size(d * 2f, d * 2f),
                    cornerRadius = CornerRadius(d * 0.24f, d * 0.24f),
                    style = Stroke(stroke)
                )
                drawRoundRect(
                    color = lineSoft,
                    topLeft = Offset(diamondCenter.x - d * 0.56f, diamondCenter.y - d * 0.56f),
                    size = Size(d * 1.12f, d * 1.12f),
                    cornerRadius = CornerRadius(d * 0.16f, d * 0.16f),
                    style = Stroke(stroke)
                )
            }
            // خط عمودی نازک و نقطه‌های منظم نزدیک لبهٔ پایین
            drawLine(color = lineSoft, start = Offset(w * 0.135f, h * 0.18f), end = Offset(w * 0.135f, h * 0.42f), strokeWidth = stroke)
            val gridStart = Offset(w * 0.10f, h * 0.80f)
            val gap = 15.dp.toPx()
            for (row in 0..2) for (col in 0..3) {
                val fade = (1f - (row + col) * 0.11f).coerceAtLeast(0.35f)
                drawCircle(
                    color = blendColors(base, line, fade),
                    radius = dotR * (0.72f + 0.10f * (2 - row)),
                    center = Offset(gridStart.x + col * gap, gridStart.y + row * gap)
                )
            }
            // کمان پایین سمت مقابل؛ فقط بخشی از یک دایرهٔ بزرگ
            drawArc(
                color = lineSoft,
                startAngle = 188f,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = Offset(w * 0.46f, h * 0.70f),
                size = Size(w * 0.95f, w * 0.95f),
                style = Stroke(stroke * 1.2f)
            )
            // نقطه‌های روشن/تیرهٔ هندسی برای عمق ملایم
            drawCircle(warm, radius = dotR * 0.85f, center = Offset(w * 0.17f, h * 0.55f))
            drawCircle(warm, radius = dotR * 0.65f, center = Offset(w * 0.80f, h * 0.61f))
        }
        content()
    }
}

/** دکمهٔ آیکونی مات با زمینهٔ رنگی بسیار ملایم و بازخورد فشردن از طریق تغییر رنگ */
@Composable
fun GlassIconButton(modifier: Modifier = Modifier, onClick: () -> Unit, tint: Color = LocalGlassTokens.current.accent, content: @Composable () -> Unit) {
    val tokens = LocalGlassTokens.current
    val dark = tokens.isDark
    val shape = RoundedCornerShape(18.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val solidTint = tint.copy(alpha = 1f)
    val surface = if (dark) Color(0xFF1D2030) else Color(0xFFFFFEFC)
    val normal = blendColors(surface, solidTint, if (dark) 0.07f else 0.085f)
    val pressedColor = blendColors(surface, solidTint, if (dark) 0.17f else 0.19f)
    val bg by animateColorAsState(if (pressed) pressedColor else normal, label = "iconBg")
    val border = blendColors(surface, solidTint, if (dark) 0.24f else 0.22f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) { content() }
}
