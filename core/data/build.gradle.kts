import java.io.File

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}
// اگر فقط یک نسخه build-tools نصب باشد از همان استفاده می‌شود (محیط‌های محدود/آفلاین).
val installedBuildTools: String? = System.getenv("ANDROID_HOME")?.let { home ->
    File(home, "build-tools").listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name }?.name
}
android {
    namespace = "ir.zamandar.core.data"
    compileSdk = 36
    if (installedBuildTools != null) buildToolsVersion = installedBuildTools
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    api(project(":core:domain"))
    implementation("net.zetetic:sqlcipher-android:4.9.0")
    // sqlcipher-android کلاس‌های SupportSQLite را به‌صورت runtime اعلام می‌کند؛ برای کامپایل صریح لازم است.
    implementation("androidx.sqlite:sqlite:2.2.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
