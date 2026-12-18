package ir.zamandar.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.zamandar.core.designsystem.theme.LocalGlassTokens

/**
 * کارت شیشه‌ای: نیمه‌شفاف با گرادیان روشن از بالا به پایین، لبه باریک نورانی و سایه نرم.
 * در حالت «کاهش شفافیت» به سطح مات و خوانا تبدیل می‌شود.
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
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val dark = tokens.isDark
    val a = if (tokens.reducedTransparency) 1f else (alpha ?: tokens.glassAlpha)
    val baseTop = (tint ?: if (dark) Color(0xFF262442) else Color.White).copy(alpha = if (dark) a * 0.82f else a * 0.92f)
    val baseBottom = (tint ?: if (dark) Color(0xFF1A1930) else Color(0xFFF3F0FF)).copy(alpha = if (dark) a * 0.72f else a * 0.78f)
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "glassPress")
    val border = borderColor ?: if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.75f)
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(elevation = if (dark) 10.dp else 12.dp, shape = shape, ambientColor = tokens.accent.copy(alpha = 0.18f), spotColor = Color(0xFF2A2460).copy(alpha = 0.28f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(baseTop, baseBottom)))
            .border(BorderStroke(1.dp, Brush.verticalGradient(listOf(border, border.copy(alpha = border.alpha * 0.35f)))), shape)
            .then(if (onClick != null) Modifier.clickable(interaction, indication = null) { onClick() } else Modifier)
            .padding(contentPadding),
        content = content
    )
}

/** نوار/دکمه کپسولی شیشه‌ای */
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
    val shape = RoundedCornerShape(50)
    val bg by animateColorAsState(
        if (selected) tint else if (tokens.isDark) Color.White.copy(alpha = if (tokens.reducedTransparency) 0.14f else 0.08f) else Color.White.copy(alpha = if (tokens.reducedTransparency) 0.9f else 0.55f),
        label = "pillBg"
    )
    val borderColor = if (selected) tint.copy(alpha = 0.6f) else if (tokens.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.85f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(onClick = onClick)
            .padding(contentPadding),
        content = content
    )
}

/** دکمه اصلی گرادیانی با گوشه‌های گرد بزرگ */
@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: List<Color> = listOf(Color(0xFF7B6CF6), Color(0xFF5B8DEF)),
    height: Dp = 54.dp
) {
    val shape = RoundedCornerShape(22.dp)
    val bg = if (enabled) Brush.horizontalGradient(colors) else Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.4f), Color.Gray.copy(alpha = 0.35f)))
    Box(
        modifier = modifier
            .shadow(10.dp, shape, ambientColor = colors.first().copy(alpha = 0.45f), spotColor = colors.last().copy(alpha = 0.45f))
            .clip(shape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.height(height), contentAlignment = Alignment.Center) {
            Text(text, color = Color.White, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
        }
    }
}

/** پس‌زمینه زنده گرادیانی با دو لکه نور محو */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, colors: List<Color>, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors, Offset.Zero, Offset(1200f, 2400f)))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(colors.last().copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(200f, 300f), radius = 900f
                    )
                )
        )
        content()
    }
}

/** دکمه آیکونی گرد شیشه‌ای */
@Composable
fun GlassIconButton(modifier: Modifier = Modifier, onClick: () -> Unit, tint: Color = LocalGlassTokens.current.accent, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) { content() }
}
