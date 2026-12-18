plugins {
    id("com.android.application") version "8.13.2" apply false
    id("com.android.library") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false
}

// نسخه‌های موجود در کش محلی را تثبیت می‌کنیم تا بیلد آفلاین/شبکه‌ناپایدار همیشه سبز بماند.
subprojects {
    configurations.configureEach {
        resolutionStrategy {
            force("androidx.profileinstaller:profileinstaller:1.4.0")
        }
    }
}
