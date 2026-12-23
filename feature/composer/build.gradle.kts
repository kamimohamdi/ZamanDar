import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// در محیط‌های محدود که فقط یک نسخه build-tools نصب است، همان نسخه نصب‌شده استفاده می‌شود.
val installedBuildTools: String? = System.getenv("ANDROID_HOME")?.let { home ->
    File(home, "build-tools").listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name }?.name
}

android {
    namespace = "ir.zamandar.feature.composer"
    compileSdk = 36
    if (installedBuildTools != null) buildToolsVersion = installedBuildTools
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:design-system"))
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    // FileProvider برای باز کردن پیوست‌ها با برنامه‌های گوشی
    implementation("androidx.core:core-ktx:1.17.0")
}
