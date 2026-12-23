import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply { if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) } }
fun secret(name: String, fallback: String? = null): String? = System.getenv(name) ?: fallback

// در محیط‌های محدود که فقط یک نسخه build-tools نصب است، همان نسخه نصب‌شده استفاده می‌شود.
val installedBuildTools: String? = System.getenv("ANDROID_HOME")?.let { home ->
    File(home, "build-tools").listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name }?.name
}

android {
    namespace = "ir.zamandar.app"
    compileSdk = 36
    if (installedBuildTools != null) buildToolsVersion = installedBuildTools

    defaultConfig {
        applicationId = "ir.zamandar.app"
        minSdk = 26
        targetSdk = 36
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 15
        versionName = "1.2.2"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        create("release") {
            val storePath = secret("ZAMANDAR_KEYSTORE_PATH", keystoreProps.getProperty("storeFile"))
            if (!storePath.isNullOrBlank() && file(storePath).exists()) {
                storeFile = file(storePath)
                storePassword = secret("ZAMANDAR_KEYSTORE_PASSWORD", keystoreProps.getProperty("storePassword"))
                keyAlias = secret("ZAMANDAR_KEY_ALIAS", keystoreProps.getProperty("keyAlias"))
                keyPassword = secret("ZAMANDAR_KEY_PASSWORD", keystoreProps.getProperty("keyPassword"))
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else signingConfigs.getByName("debug")
        }
        debug { }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources { excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES") } }
    // در محیط کم‌حافظه (۸ گیگ) lint در بیلد release اجرا نمی‌شود؛ نسخه release بدون minify ساخته می‌شود.
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:design-system"))
    implementation(project(":feature:home"))
    implementation(project(":feature:composer"))
    implementation(project(":feature:ledgers"))
    implementation(project(":feature:calendar"))
    implementation(project(":feature:reminders"))
    implementation(project(":feature:settings"))
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
