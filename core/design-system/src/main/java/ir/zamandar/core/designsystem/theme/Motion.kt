package ir.zamandar.core.designsystem.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * مشخصات حرکت برنامه: فنری برای لمس‌ها و ریزحرکت‌ها، ملایم برای جابه‌جایی صفحه‌ها.
 * مقدار speed از تنظیمات کاربر می‌آید (۱ عادی) و در حالت «کاهش حرکت» صفر می‌شود.
 */
data class MotionTokens(val speed: Float = 1f, val reduced: Boolean = false) {
    fun scaled(ms: Int): Int = if (reduced) 0 else (ms / speed.coerceAtLeast(0.25f)).toInt().coerceAtLeast(1)

    fun <T> micro(): FiniteAnimationSpec<T> = tween(scaled(180))
    fun <T> page(): FiniteAnimationSpec<T> = tween(scaled(360))
    fun <T> springy(): FiniteAnimationSpec<T> = if (reduced) tween(0) else spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    val pressScale: Float = if (reduced) 1f else 0.96f
    val navScale: Float = if (reduced) 1f else 1.16f
}

val LocalMotion = staticCompositionLocalOf { MotionTokens() }
