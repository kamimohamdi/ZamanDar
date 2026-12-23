package ir.zamandar.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.zamandar.core.designsystem.R

/** فونت‌های همراه برنامه: فارسی وزیرمتن، لاتین Inter (به صورت سیستمی/پیش‌فرض) */
val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

/** رنگ‌ها و اندازه‌های شیشه که از تنظیمات کاربر می‌آید */
@Immutable
data class GlassTokens(
    val accent: Color,
    val glassAlpha: Float,
    val cornerRadius: Dp,
    val reducedTransparency: Boolean,
    val isDark: Boolean
)

val LocalGlassTokens = staticCompositionLocalOf { GlassTokens(Color(0xFF6C5CE7), 0.55f, 28.dp, false, false) }

/** پالت روشن و تیره با لهجه قابل شخصی‌سازی */
fun lightScheme(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.16f),
    onPrimaryContainer = Color(0xFF1C1A3A),
    secondary = Color(0xFF7C6CF0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAE5FF),
    onSecondaryContainer = Color(0xFF2A2350),
    tertiary = Color(0xFF1E9BB8),
    background = Color(0xFFF4F1FB),
    onBackground = Color(0xFF1B1A2E),
    surface = Color(0xFFFBF9FF),
    onSurface = Color(0xFF1B1A2E),
    surfaceVariant = Color(0xFFEDE8F7),
    onSurfaceVariant = Color(0xFF6A6785),
    outline = Color(0xFFB9B3D0),
    outlineVariant = Color(0xFFE2DDF0),
    error = Color(0xFFD6455D),
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E6),
    onErrorContainer = Color(0xFF5A0F1D)
)

fun darkScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = accent.copy(alpha = 0.28f),
    onPrimaryContainer = Color(0xFFF1EDFF),
    secondary = Color(0xFFA79BFF),
    onSecondary = Color(0xFF1E1A3A),
    secondaryContainer = Color(0xFF39326B),
    onSecondaryContainer = Color(0xFFEDE8FF),
    tertiary = Color(0xFF5BC8E0),
    background = Color(0xFF0F0E1A),
    onBackground = Color(0xFFECE9F8),
    surface = Color(0xFF181727),
    onSurface = Color(0xFFECE9F8),
    surfaceVariant = Color(0xFF292740),
    onSurfaceVariant = Color(0xFFA8A3C4),
    outline = Color(0xFF6A6690),
    outlineVariant = Color(0xFF322F4C),
    error = Color(0xFFFF8DA0),
    onError = Color(0xFF3A0A15),
    errorContainer = Color(0xFF5C1C2A),
    onErrorContainer = Color(0xFFFFE1E6)
)

/** رنگ‌های گرادیان پس‌زمینه زنده (متناسب با سبک انتخابی کاربر) */
fun backgroundGradient(style: Int, dark: Boolean): List<Color> = when (style) {
    1 -> if (dark) listOf(Color(0xFF1A0F1F), Color(0xFF311A38), Color(0xFF231433)) else listOf(Color(0xFFFBEFFF), Color(0xFFF3DDF5), Color(0xFFE8D9FF))
    2 -> if (dark) listOf(Color(0xFF0B1024), Color(0xFF18204A), Color(0xFF1E1840)) else listOf(Color(0xFFE9EDFF), Color(0xFFDDE3FF), Color(0xFFECE4FF))
    3 -> if (dark) listOf(Color(0xFF120F24), Color(0xFF2A1F4A), Color(0xFF1C1A44)) else listOf(Color(0xFFF1E9FF), Color(0xFFE4D8FF), Color(0xFFE4E6FF))
    else -> if (dark) listOf(Color(0xFF0D0D1C), Color(0xFF1B1740), Color(0xFF0F1E36)) else listOf(Color(0xFFF3EDFF), Color(0xFFE7E0FF), Color(0xFFD9ECFF))
}

/**
 * پالت رنگ اصلی هماهنگ با هویت بنفش زمان‌دار: فقط طیف بنفش، نیلی و ارغوانی.
 * رنگ‌های تند سبز/نارنجی/قرمز/آبی دیگر به‌عنوان رنگ اصلی انتخاب نمی‌شوند تا کل برنامه یکدست بماند.
 */
val ZamanPalette: List<Long> = listOf(
    0xFF6C5CE7, // بنفش زمان‌دار (پیش‌فرض)
    0xFF7C5CE6, // بنفش روشن
    0xFF6558D9, // نیلی بنفش
    0xFF5B63D6, // آبی-بنفش ملایم
    0xFF7561C9, // بنفش دودی
    0xFF8A63D2, // ارغوانی
    0xFF9B5FC9, // یاسی
    0xFF5966B8  // لاجوردی ملایم
)

/**
 * اگر کاربر قبلاً رنگ ناهماهنگی را در نسخه‌های قدیمی ذخیره کرده باشد، به نزدیک‌ترین رنگ پالت
 * هماهنگ نگاشت می‌شود (نارنجی/سبز/قرمز دیگر ظاهر برنامه را عوض نمی‌کنند).
 */
fun harmonizedAccent(argb: Long): Long {
    val rgb = argb and 0xFFFFFFL
    val exact = ZamanPalette.firstOrNull { (it and 0xFFFFFFL) == rgb }
    if (exact != null) return exact
    val r = ((rgb shr 16) and 0xFF).toDouble()
    val g = ((rgb shr 8) and 0xFF).toDouble()
    val b = (rgb and 0xFF).toDouble()
    var best = ZamanPalette.first()
    var bestDist = Double.MAX_VALUE
    for (cand in ZamanPalette) {
        val cr = ((cand shr 16) and 0xFF).toDouble()
        val cg = ((cand shr 8) and 0xFF).toDouble()
        val cb = (cand and 0xFF).toDouble()
        val d = (r - cr) * (r - cr) + (g - cg) * (g - cg) + (b - cb) * (b - cb)
        if (d < bestDist) { bestDist = d; best = cand }
    }
    return best
}

/** رنگ نقطه‌های رنگی تقویم و نشان‌ها (فقط برای نشان‌گذاری؛ رنگ اصلی از ZamanPalette انتخاب می‌شود) */
val AccentPalette = listOf(
    Color(0xFF6C5CE7), Color(0xFF2F80ED), Color(0xFF2E9D6A), Color(0xFFE0715A),
    Color(0xFFE0A128), Color(0xFFD6538A), Color(0xFF1E9BB8), Color(0xFF8A63D2)
)

/** فونت‌های قابل انتخاب در تنظیمات؛ «وزیرمتن» همراه برنامه است و بقیه فونت‌های سیستمی اندروید */
val AppFontOptions: List<Pair<String, String>> = listOf(
    "وزیرمتن" to "وزیرمتن",
    "سیستم" to "پیش‌فرض سیستم",
    "سریف" to "سریف",
    "مونو" to "مونو"
)

fun fontFamilyFor(id: String?): FontFamily = when (id) {
    "سیستم", "system", "sans" -> FontFamily.SansSerif
    "سریف", "serif" -> FontFamily.Serif
    "مونو", "mono", "monospace" -> FontFamily.Monospace
    else -> VazirmatnFamily
}

private fun Typography.withFamily(family: FontFamily): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family)
)

private val ZamanTypography = Typography(
    displayLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 54.sp),
    displayMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 44.sp),
    headlineLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 26.sp),
    titleSmall = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = VazirmatnFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 16.sp)
)

/**
 * قالب اصلی برنامه: ارث‌بری از Material3 با تایپوگرافی وزیرمتن و توکن‌های شیشه.
 * همه اندازه‌ها از تنظیمات کاربر (گردی گوشه، مقیاس فاصله، شفافیت) می‌آید.
 */
@Composable
fun ZamanDarTheme(
    darkTheme: Boolean,
    accentArgb: Long = 0xFF6C5CE7,
    glassAlpha: Float = 0.55f,
    cornerRadiusDp: Float = 28f,
    spacingScale: Float = 1f,
    fontScale: Float = 1f,
    reduceTransparency: Boolean = false,
    fontFamily: FontFamily = VazirmatnFamily,
    animationSpeed: Float = 1f,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val accent = Color(harmonizedAccent(accentArgb))
    val scheme = if (darkTheme) darkScheme(accent) else lightScheme(accent)
    val typography = remember(fontFamily, fontScale) {
        val base = ZamanTypography.withFamily(fontFamily)
        if (fontScale == 1f) base else base.copy(
            bodyLarge = base.bodyLarge.copy(fontSize = (16 * fontScale).sp, lineHeight = (28 * fontScale).sp),
            bodyMedium = base.bodyMedium.copy(fontSize = (14 * fontScale).sp, lineHeight = (24 * fontScale).sp),
            bodySmall = base.bodySmall.copy(fontSize = (12 * fontScale).sp, lineHeight = (20 * fontScale).sp),
            titleLarge = base.titleLarge.copy(fontSize = (18 * fontScale).sp, lineHeight = (28 * fontScale).sp),
            titleMedium = base.titleMedium.copy(fontSize = (16 * fontScale).sp, lineHeight = (26 * fontScale).sp),
            headlineMedium = base.headlineMedium.copy(fontSize = (24 * fontScale).sp, lineHeight = (34 * fontScale).sp),
            labelLarge = base.labelLarge.copy(fontSize = (14 * fontScale).sp, lineHeight = (20 * fontScale).sp),
            labelMedium = base.labelMedium.copy(fontSize = (12 * fontScale).sp, lineHeight = (18 * fontScale).sp)
        )
    }
    val tokens = remember(accent, glassAlpha, cornerRadiusDp, spacingScale, reduceTransparency, darkTheme) {
        GlassTokens(
            accent = accent,
            glassAlpha = glassAlpha,
            cornerRadius = (cornerRadiusDp * spacingScale).dp,
            reducedTransparency = reduceTransparency,
            isDark = darkTheme
        )
    }
    val motion = remember(animationSpeed, reduceMotion) { MotionTokens(speed = animationSpeed, reduced = reduceMotion) }
    CompositionLocalProvider(LocalGlassTokens provides tokens, LocalMotion provides motion) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}

/** رنگ‌های مکمل ظریف برای هدرها */
val MintAccent = Color(0xFF3DC9A0)
val WarmAccent = Color(0xFFFF9F6B)
val RoseAccent = Color(0xFFE5688F)
