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
            // کتابخانه biometric قدیمی، fragment 1.2.5 را می‌کشد؛ آن نسخه هر requestCode بالای ۶۵۵۳۵ را
            // رد می‌کند و ActivityResult API مدرن همیشه کد بزرگ‌تر می‌سازد → همه پنجره‌های انتخاب فایل می‌شکستند.
            force("androidx.fragment:fragment:1.8.5")
            force("androidx.fragment:fragment-ktx:1.8.5")
        }
    }
}
