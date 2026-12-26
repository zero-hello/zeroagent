plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}
val src = rootProject.file("vendor/mochi-compose/mochi-compose/src")
extensions.configure<com.android.build.api.dsl.LibraryExtension> {
    namespace = "ui.feice.mochi"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig { minSdk = 31 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main") {
        kotlin.srcDirs(src.resolve("commonMain/kotlin"), src.resolve("androidMain/kotlin"))
        manifest.srcFile(src.resolve("androidMain/AndroidManifest.xml"))
        res.srcDir(src.resolve("androidMain/res"))
        resources.srcDir(src.resolve("androidMain/resources"))
    }
}
kotlin {

    compilerOptions {
        freeCompilerArgs.addAll("-Xmulti-platform", "-Xexpect-actual-classes", "-Xcommon-sources=" + fileTree(src.resolve("commonMain/kotlin")).matching { include("**/*.kt") }.files.joinToString(",") { it.absolutePath })
    }
}
dependencies {
    implementation("io.github.kyant0:backdrop:1.0.6")
    implementation("io.github.kyant0:capsule:2.1.3")
    api(platform("androidx.compose:compose-bom:2026.08.00"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.ui:ui-graphics")
    api("androidx.compose.foundation:foundation")
    api("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2")
    implementation("androidx.graphics:graphics-shapes:1.1.0")
    implementation("com.materialkolor:material-color-utilities:4.1.1")
    implementation("androidx.activity:activity-compose:1.13.0")
}
