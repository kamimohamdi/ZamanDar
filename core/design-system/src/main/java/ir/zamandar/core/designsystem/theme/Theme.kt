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
import kotlin.math.roundToInt

/** فونت‌های همراه برنامه: فارسی وزیرمتن، لاتین Inter (به صورت سیستمی/پیش‌فرض) */
val VazirmatnFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

/** رنگ‌ها و اندازه‌های پوسته که از تنظیمات کاربر می‌آید */
@Immutable
data class GlassTokens(
    val accent: Color,
    val glassAlpha: Float,
    val cornerRadius: Dp,
    val reducedTransparency: Boolean,
    val isDark: Boolean
)

val LocalGlassTokens = staticCompositionLocalOf { GlassTokens(Color(0xFF6C5CE7), 0.55f, 28.dp, false, false) }

/* --------------------------- ابزار رنگ‌های مات --------------------------- */

/** آمیختن دو رنگ مات؛ خروجی همیشه کانال آلفای کامل دارد تا هیچ وصلهٔ نیمه‌شفافی روی GPU ساخته نشود. */
fun blendColors(base: Color, tint: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = base.red + (tint.red - base.red) * f,
        green = base.green + (tint.green - base.green) * f,
        blue = base.blue + (tint.blue - base.blue) * f,
        alpha = 1f
    )
}

/** نشستن یک رنگ (حتی نیمه‌شفاف) روی زمینه و حاصل‌کردن یک رنگ کاملاً مات. */
fun opaqueMix(base: Color, overlay: Color): Color {
    val a = overlay.alpha.coerceIn(0f, 1f)
    return blendColors(base, overlay.copy(alpha = 1f), a)
}

/** سطح رنگی مات و ملایم برای کارت‌های دسته‌بندی‌شده (صورتی/یاسی/نعنایی...) */
fun tintedSurface(tint: Color, dark: Boolean, emphasis: Float = 1f): Color {
    val base = if (dark) Color(0xFF171925) else Color(0xFFFFFEFC)
    val tinted = blendColors(base, tint.copy(alpha = 1f), if (dark) 0.16f else 0.085f)
    return if (emphasis == 1f) tinted else blendColors(base, tinted, emphasis.coerceIn(0f, 1f))
}

/** رنگ خوانا از همان هویت رنگی برای متن و آیکون روی سطح مات */
fun readableTint(tint: Color, dark: Boolean): Color {
    val solid = tint.copy(alpha = 1f)
    return if (dark) blendColors(solid, Color.White, 0.34f) else blendColors(solid, Color(0xFF151225), 0.22f)
}

/** پالت روشن: کاغذ گرم با سطوح مات و کنتراست بالا */
fun lightScheme(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = tintedSurface(accent, false, 1.4f),
    onPrimaryContainer = Color(0xFF272046),
    secondary = Color(0xFF6558C9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE8F8),
    onSecondaryContainer = Color(0xFF2A2350),
    tertiary = Color(0xFF167F78),
    background = Color(0xFFF6F4F1),
    onBackground = Color(0xFF211F2B),
    surface = Color(0xFFFFFEFC),
    onSurface = Color(0xFF211F2B),
    surfaceVariant = Color(0xFFEFEBF3),
    onSurfaceVariant = Color(0xFF635F74),
    outline = Color(0xFF9993A8),
    outlineVariant = Color(0xFFE3DEE9),
    error = Color(0xFFBC2945),
    onError = Color.White,
    errorContainer = Color(0xFFFCE3E7),
    onErrorContainer = Color(0xFF571321)
)

/** پالت تیره: سرمه‌ای مرکب، سطوح مات لایه‌ای و لهجه‌های آرام */
fun darkScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    primaryContainer = tintedSurface(accent, true, 1.5f),
    onPrimaryContainer = Color(0xFFEDE9FF),
    secondary = Color(0xFFB2A8F5),
    onSecondary = Color(0xFF201A3D),
    secondaryContainer = Color(0xFF282A3D),
    onSecondaryContainer = Color(0xFFE9E7F5),
    tertiary = Color(0xFF73C9C1),
    background = Color(0xFF0C0E15),
    onBackground = Color(0xFFF0EFF5),
    surface = Color(0xFF171925),
    onSurface = Color(0xFFF0EFF5),
    surfaceVariant = Color(0xFF202331),
    onSurfaceVariant = Color(0xFFAAAEC0),
    outline = Color(0xFF616579),
    outlineVariant = Color(0xFF2B2E40),
    error = Color(0xFFFF9BAA),
    onError = Color(0xFF450912),
    errorContainer = Color(0xFF351A20),
    onErrorContainer = Color(0xFFFFDDE2)
)

/**
 * پالت‌های پس‌زمینه (سبک ۰ تا ۳). هر سه رنگ در پیش‌نمایش تنظیمات دیده می‌شوند؛
 * پس‌زمینهٔ اصلی از این پالت یکدست و مات ساخته می‌شود و اشکال هندسی ظریفی روی آن می‌نشیند.
 */
fun backgroundGradient(style: Int, dark: Boolean): List<Color> = when (style) {
    1 -> if (dark) listOf(Color(0xFF110D15), Color(0xFF1B1220), Color(0xFF231827)) else listOf(Color(0xFFFBF5F6), Color(0xFFF7EAF0), Color(0xFFF0E3EA))
    2 -> if (dark) listOf(Color(0xFF0B1017), Color(0xFF101A24), Color(0xFF15232E)) else listOf(Color(0xFFF3F8FB), Color(0xFFE8F2F8), Color(0xFFE4EEF3))
    3 -> if (dark) listOf(Color(0xFF0B1212), Color(0xFF101C1B), Color(0xFF172826)) else listOf(Color(0xFFF3F9F5), Color(0xFFE8F2EC), Color(0xFFE2EEE8))
    else -> if (dark) listOf(Color(0xFF0C0E15), Color(0xFF111521), Color(0xFF181C2C)) else listOf(Color(0xFFF8F6FB), Color(0xFFF1EFF8), Color(0xFFEFEAF5))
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
 * قالب اصلی برنامه: تایپوگرافی وزیرمتن، سطوح مات و پالت روشن/تیرهٔ آرام.
 * تنظیمات ظاهری (لهجه، گردی گوشه، مقیاس فونت و سرعت انیمیشن) همچنان اعمال می‌شوند.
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
