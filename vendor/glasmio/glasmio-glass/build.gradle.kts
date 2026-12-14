// Adapted for ZeroAgent from NEORUAA/Glasmio v0.1.6 (Apache-2.0).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

val nativeAbis = providers.gradleProperty("zeroAgentAbi").orNull?.let(::listOf) ?: listOf("arm64-v8a", "x86_64")

android {
    namespace = "io.github.neoruaa.glasmio.glass"
    compileSdk = 37
    defaultConfig { minSdk = 31 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    ndkVersion = "28.2.13676358"
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
        ndk {
            abiFilters += nativeAbis
        }
    }
    providers.gradleProperty("zeroAgentNdkPath").orNull?.let { ndkPath = it }
    externalNativeBuild.ndkBuild { path = file("src/main/cpp/Android.mk") }
}

dependencies {
    api(project(":glasmio-core"))
    api("io.github.neoruaa.glasmio:glasmio-icons:0.1.4")
    api("io.github.kyant0:shapes:1.2.1")
}
