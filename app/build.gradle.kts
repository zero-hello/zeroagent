import com.android.build.api.dsl.Packaging
import com.android.build.api.variant.HasHostTestsBuilder
import com.android.build.api.variant.HostTestBuilder
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// `checkReleaseBuilds` (a.k.a. the lintVital pass) drags a
// `lintVitalAnalyzeRelease` run into every library subproject plus the app's
// own lintVital — measured at ~3.5 min of a ~13 min pipeline. It is the
// fast-iteration CI builds (feat/** pushes) that opt out with -PskipLintVital;
// master pushes and pull requests keep it as the release gate. `./gradlew lint`
// runs the full report locally.
val skipLintVital = providers.gradleProperty("skipLintVital").isPresent
val signAlignedApkExternally = providers.gradleProperty("zeroAgentExternalSigning").isPresent
val supportedApkAbis = listOf("arm64-v8a", "x86_64")
val requestedApkAbi = providers.gradleProperty("zeroAgentAbi").orNull
require(requestedApkAbi == null || requestedApkAbi in supportedApkAbis) {
    "zeroAgentAbi must be arm64-v8a or x86_64"
}

val localBuildProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
val googleConnectorClientId = localBuildProperties.getProperty("GOOGLE_OAUTH_CLIENT_ID", "")
val googleConnectorOverrideId = localBuildProperties.getProperty("GOOGLE_OAUTH_OVERRIDE_CLIENT_ID", "")
val googleClientIdPattern = Regex("[0-9]+-[A-Za-z0-9_-]+\\.apps\\.googleusercontent\\.com")
require(listOf(googleConnectorClientId, googleConnectorOverrideId).all { it.isEmpty() || googleClientIdPattern.matches(it) })
val googleConnectorScheme = if (googleConnectorClientId.isEmpty()) "app.zeroagent.oauth.disabled"
    else "com.googleusercontent.apps.${googleConnectorClientId.substringBefore('.')}"
val googleConnectorOverrideScheme = if (googleConnectorOverrideId.isEmpty()) googleConnectorScheme
    else "com.googleusercontent.apps.${googleConnectorOverrideId.substringBefore('.')}"

android {
    namespace = "me.rerere.zeroagent"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.zeroagent"
        minSdk = 31
        // Package all existing translations for the language selector.
        targetSdk = 37
        versionCode = 66
        versionName = "3.1.10"

        buildConfigField("String", "GOOGLE_OAUTH_CLIENT_ID", "\"$googleConnectorClientId\"")
        buildConfigField("String", "GOOGLE_OAUTH_REDIRECT_URI", "\"$googleConnectorScheme:/oauth2redirect\"")
        buildConfigField("String", "GOOGLE_OAUTH_OVERRIDE_CLIENT_ID", "\"$googleConnectorOverrideId\"")
        manifestPlaceholders["googleConnectorScheme"] = googleConnectorScheme
        manifestPlaceholders["googleConnectorOverrideScheme"] = googleConnectorOverrideScheme
        val providerOAuthProperties = listOf(
            "CODEX_OAUTH_CLIENT_ID",
            "GROK_OAUTH_CLIENT_ID",
            "GEMINI_OAUTH_CLIENT_ID",
            "GEMINI_OAUTH_CLIENT_SECRET",
        )
        providerOAuthProperties.forEach { key ->
            val value = localBuildProperties.getProperty(key, "")
            require(value.all { it.isLetterOrDigit() || it in "-_." }) { "Invalid OAuth build setting: $key" }
            buildConfigField("String", key, "\"$value\"")
        }
        requestedApkAbi?.let { ndk.abiFilters += it }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    }

    splits {
        abi {
            // AppBundle tasks usually contain "bundle" in their name
            //noinspection WrongGradleMethod
            val isBuildingBundle = gradle.startParameter.taskNames.any { it.lowercase().contains("bundle") }
            isEnable = !isBuildingBundle && requestedApkAbi == null
            reset()
            include(*(requestedApkAbi?.let(::listOf) ?: supportedApkAbis).toTypedArray())
            isUniversalApk = false
        }
    }

    signingConfigs {
        create("release") {
            val signingProperties = Properties()
            val signingPath = providers.environmentVariable("ZEROAGENT_SIGNING_PROPERTIES")
                .orElse("/run/media/zero/ZEROAGENT/AndroidTools/signing/zeroagent-signing.properties").get()
            val signingFile = rootProject.file(signingPath)
            if (signingFile.isFile) {
                signingFile.inputStream().use(signingProperties::load)
                val rawPath = signingProperties.getProperty("storeFile")
                val storePath = if (System.getProperty("os.name").lowercase().contains("win") && rawPath.startsWith("/run/media/zero/ZEROAGENT/")) {
                    rawPath.replace("/run/media/zero/ZEROAGENT/", "E:/")
                } else rawPath
                storeFile = file(storePath)
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            } else if (!signAlignedApkExternally && gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }) {
                error("ZeroAgent release signing properties are required; refusing an unsigned release")
            }
        }
    }

    buildTypes {
        release {
            if (!signAlignedApkExternally) signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = !providers.gradleProperty("zeroAgentSkipReleaseOptimization").map(String::toBoolean).getOrElse(false)
            }
            buildConfigField("String", "VERSION_NAME", "\"${android.defaultConfig.versionName}\"")
            buildConfigField("String", "VERSION_CODE", "\"${android.defaultConfig.versionCode}\"")
            buildConfigField("String", "UPDATE_API_URL", "\"\"")
            // Public binaries cannot protect a confidential OAuth client secret.
            buildConfigField("String", "GEMINI_OAUTH_CLIENT_SECRET", "\"\"")
        }
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "VERSION_NAME", "\"${android.defaultConfig.versionName}\"")
            buildConfigField("String", "VERSION_CODE", "\"${android.defaultConfig.versionCode}\"")
            buildConfigField("String", "UPDATE_API_URL", "\"\"")
        }
        // Optional optimized variant retained for compatibility with upstream build tasks.
        create("pure") {
            applicationIdSuffix = ".debug"
            // The library subprojects (:ai, :local-llm, :llama-cpp, …) only
            // publish debug/release variants, so "pure" resolves to their
            // release variant.
            matchingFallbacks += listOf("release")
            optimization {
                enable = true
            }
            buildConfigField("String", "VERSION_NAME", "\"${android.defaultConfig.versionName}\"")
            buildConfigField("String", "VERSION_CODE", "\"${android.defaultConfig.versionCode}\"")
            buildConfigField("String", "UPDATE_API_URL", "\"\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
        // agent-keyboard IPC (IKeyboardApi.aidl + EditorInfoBundle.aidl) and the Shizuku
        // user service (IShizukuUserService.aidl) both live in src/main/aidl.
        aidl = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
            providers.gradleProperty("zeroAgentScreenshotDir").orNull?.let { output ->
                it.systemProperty("zeroagent.screenshot.dir", output)
                it.systemProperty("roborazzi.test.record", "true")
            }
        }
    }
    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
    androidResources {
        // Keep native entries stored even though the installer extracts them for PRoot and SQLite.
        noCompress += "so"
        generateLocaleConfig = false // Explicit supported languages in res/xml/locales_config.xml.
    }
    bundle {
        // The in-app language picker must work offline for every supported language.
        language {
            enableSplit = false
        }
    }
    packaging {
        dex {
            useLegacyPackaging = true
        }
        jniLibs {
            // PRoot needs executable files in the package manager-owned nativeLibraryDir.
            useLegacyPackaging = true
        }
    }
    lint {
        // FullBackupContent insists every <exclude> path lives under a previously
        // <include>'d root. Our backup_rules.xml + data_extraction_rules.xml use
        // include="upload/" + explicit excludes for databases / sharedpref /
        // datastore/ / known_hosts / browser-profile/ / local-models/ as
        // belt-and-suspenders defence: if anyone later adds a broader <include>
        // (e.g. domain="root"), the excludes still keep credentials and
        // multi-GB local LLM weights off the cloud-backup path. Lint reads that
        // pattern as redundant; the runtime accepts it. Keep the rules; mute
        // the check.
        disable.add("FullBackupContent")
        // Android falls back to the default strings for incomplete locales.
        warning.add("MissingTranslation")
        // See skipLintVital above: the fast CI lane turns the release-build lint
        // pass off, everything else keeps it on.
        checkReleaseBuilds = !skipLintVital
    }
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions.optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        compilerOptions.optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
        compilerOptions.optIn.add("androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi")
        compilerOptions.optIn.add("androidx.compose.animation.ExperimentalAnimationApi")
        compilerOptions.optIn.add("androidx.compose.animation.ExperimentalSharedTransitionApi")
        compilerOptions.optIn.add("androidx.compose.foundation.ExperimentalFoundationApi")
        compilerOptions.optIn.add("androidx.compose.foundation.layout.ExperimentalLayoutApi")
        compilerOptions.optIn.add("kotlin.uuid.ExperimentalUuidApi")
        compilerOptions.optIn.add("kotlin.time.ExperimentalTime")
        compilerOptions.optIn.add("kotlinx.coroutines.ExperimentalCoroutinesApi")
        // ExperimentalNavigation3Api was renamed/removed in newer navigation3 — opt-in is
        // no longer required and the marker class no longer exists in the runtime artifact.
    }
}

// AGP 9 only creates a JVM unit-test task for the default tested build type
// (debug): `unitTestEnabled` / `enableUnitTest` are gone, and a non-default
// build type has to opt in through the host-tests API. CI ships `pure`, so run
// the unit tests against that same variant — which also means the debug variant
// (and its own copy of the llama.cpp native libs) is never built in CI.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        (variantBuilder as? HasHostTestsBuilder)?.hostTests?.get(HostTestBuilder.UNIT_TEST_TYPE)?.let { it.enable = true }
    }
    beforeVariants(selector().withBuildType("pure")) { variantBuilder ->
        (variantBuilder as? HasHostTestsBuilder)
            ?.hostTests
            ?.get(HostTestBuilder.UNIT_TEST_TYPE)
            ?.let { it.enable = true }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(
        project.layout.projectDirectory.file("compose_compiler_config.conf")
    )
}

tasks.register("buildAll") {
    dependsOn("assembleRelease", "bundleRelease")
    description = "Build both APK and AAB"
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Keep upstream TerminalEmulator Java/resources but replace both obsolete 4 KB JNI binaries.
val upstreamTerminalEmulator by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
val patchTerminalEmulator by tasks.registering(Zip::class) {
    archiveFileName.set("terminal-emulator-16kb.aar")
    destinationDirectory.set(layout.buildDirectory.dir("patched-dependencies"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    inputs.files(upstreamTerminalEmulator)
    from({ zipTree(upstreamTerminalEmulator.singleFile) }) { exclude("jni/**/libtermux.so") }
    from("src/main/cpp/termux/prebuilt") { into("jni") }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.webkit)
    add(upstreamTerminalEmulator.name, libs.termux.terminal.emulator.get().toString() + "@aar")
    implementation(files(patchTerminalEmulator))
    implementation(libs.termux.terminal.view) {
        exclude(group = "com.termux.termux-app", module = "terminal-emulator")
    }
    implementation(libs.guava.listenablefuture)

    // Compose
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation("io.github.neoruaa.glasmio:glasmio-glass:0.1.4")
    implementation("io.github.neoruaa.glasmio:glasmio-ui:0.1.4")
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.adaptive)
    implementation(libs.androidx.material3.adaptive.layout)

    // Vico — Compose-native charts for the statistics page.
    implementation(libs.vico.compose.m3)

    // Navigation 3
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.material3.adaptive.navigation3)


    // DataStore
    implementation(libs.androidx.datastore.preferences)
    implementation("com.google.crypto.tink:tink-android:1.24.0")

    // Image metadata extractor
    // https://github.com/drewnoakes/metadata-extractor
    implementation(libs.metadata.extractor)


    // koin
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.koin.androidx.workmanager)

    // jetbrains markdown parser
    implementation(libs.jetbrains.markdown)

    // okhttp
    implementation(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization.json)

    // ktor client
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    // OAuth loopback callbacks use a short-lived localhost server; this is not the product server.
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)

    // ucrop
    implementation(libs.ucrop)

    // pebble (template engine)
    implementation(libs.pebble)

    // java-diff-utils (unified diff)
    implementation(libs.diffutils)

    implementation(libs.lottie.compose)

    // coil
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.coil.okhttp)
    implementation(libs.coil.svg)
    implementation(libs.coil.cache.control)

    // serialization
    implementation(libs.kotlinx.serialization.json)

    // YAML front matter
    implementation(libs.snakeyaml)

    // zxing
    implementation(libs.zxing.core)

    // quickie (qrcode scanner)
    implementation(libs.quickie.bundled)
    implementation(libs.barcode.scanning)
    implementation(libs.androidx.camera.core)
    implementation("androidx.camera:camera-camera2:${libs.versions.cameraCore.get()}")
    implementation("androidx.camera:camera-lifecycle:${libs.versions.cameraCore.get()}")
    implementation("androidx.camera:camera-view:${libs.versions.cameraCore.get()}")

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    ksp(libs.androidx.room.compiler)

    // Paging3
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)

    // Apache Commons Text
    implementation(libs.commons.text)

    // Toast (Sonner)
    implementation(libs.sonner)

    // Reorderable (https://github.com/Calvin-LL/Reorderable/)
    implementation(libs.reorderable)

    // lucide icons
    implementation(libs.lucide.icons)

    // image viewer
    implementation(libs.image.viewer)

    // JLatexMath
    // Android math rendering library
    implementation(libs.jlatexmath)
    implementation(libs.jlatexmath.font.greek)
    implementation(libs.jlatexmath.font.cyrillic)

    // mcp
    implementation(libs.modelcontextprotocol.kotlin.sdk)

    // jmDNS (mDNS/Bonjour for .local hostname)

    // SLF4J Android binding — routes Ktor/SLF4J logs to logcat
    implementation(libs.slf4j.api)
    implementation(libs.slf4j.android)

    // sqlite-android (requery SQLite for Android)
    implementation(libs.sqlite.android)

    // Google Play Services Location (FusedLocationProvider)
    implementation(libs.play.services.location)
    // kotlinx.coroutines.tasks.await for Task<*> (was previously transitive via Firebase)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation("com.google.android.gms:play-services-auth:22.0.0")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")

    // AndroidX Biometric (BiometricPrompt)
    implementation(libs.androidx.biometric)

    // AndroidX Media — MediaSessionCompat, MediaButtonReceiver, NotificationCompat.MediaStyle
    implementation(libs.androidx.media)

    // AndroidX DocumentFile — Phase 25 SAF tree traversal for the ExternalStorage tools
    // (USB / SD / Downloads / cloud DocumentsProvider access via persisted tree grants).
    implementation(libs.androidx.documentfile)

    // modules
    implementation(project(":ai"))
    implementation(project(":local-llm"))
    implementation(project(":llama-cpp"))
    implementation(project(":document"))
    implementation(project(":highlight"))
    implementation(project(":search"))
    implementation(project(":speech"))
    implementation(project(":common"))
    implementation(project(":material3"))
    implementation(project(":workspace"))
    implementation(project(":oauth"))
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))
    implementation(kotlin("reflect"))

    // SSH client (Mwiede fork — maintained, Android-friendly)
    implementation(libs.jsch)

    // Cron utilities (expression parsing & validation)
    implementation(libs.cron.utils)

    // Shizuku client — lets shizuku_exec run a shell command with the shell UID's
    // privileges without root. :api is the client SDK; :provider ships ShizukuProvider,
    // the ContentProvider that receives the binder from the Shizuku app.
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // tests
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.roborazzi.android)
    testImplementation(libs.androidx.espresso.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.okhttp.tls)
    androidTestImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.okhttp.tls)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
