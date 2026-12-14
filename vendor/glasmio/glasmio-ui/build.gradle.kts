// Adapted for ZeroAgent from NEORUAA/Glasmio v0.1.6 (Apache-2.0).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.neoruaa.glasmio.ui"
    compileSdk = 37
    defaultConfig { minSdk = 31 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":glasmio-glass"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.reorderable)
}
