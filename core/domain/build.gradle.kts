import java.io.File

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}
val installedBuildTools: String? = System.getenv("ANDROID_HOME")?.let { home ->
    File(home, "build-tools").listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name }?.name
}
android {
    namespace = "ir.zamandar.core.domain"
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
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
