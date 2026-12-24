plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}
android { namespace = "io.github.neoruaa.glasmio.glass" }
dependencies {
    api(platform("androidx.compose:compose-bom:2026.09.00"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation:1.12.1")
    api("androidx.compose.material3:material3:1.4.0")
    testImplementation("junit:junit:4.13.2")
    api(project(":glasmio-core"))
    api(project(":glasmio-icons"))
    api("io.github.kyant0:shapes:1.2.1")
}

android {
    ndkVersion = "28.2.13676358"
    providers.gradleProperty("zeroAgentNdkPath").orNull?.let { ndkPath = it }
    defaultConfig.ndk.abiFilters += providers.gradleProperty("zeroAgentAbi").orNull?.let(::listOf)
        ?: listOf("arm64-v8a", "x86_64")
    externalNativeBuild.ndkBuild { path = rootProject.file("gradle/glasmio/Android.mk") }
    defaultConfig { consumerProguardFiles("consumer-rules.pro") }
}
