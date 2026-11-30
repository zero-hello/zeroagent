plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "me.rerere.llamacpp"
    compileSdk = 37
    ndkVersion = "28.2.13676358"

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            val requestedAbi = providers.gradleProperty("zeroAgentAbi").orNull
            abiFilters += requestedAbi?.let(::listOf) ?: listOf("arm64-v8a", "x86_64")
        }

        // externalNativeBuild {
        //     cmake {
        //         // C++17 and RTTI/exceptions are required: common links nlohmann/json
        //         // and a Jinja implementation, both of which throw.
        //         cppFlags += listOf("-std=c++17", "-fexceptions", "-frtti")
        //         arguments += listOf(
        //             "-DANDROID_STL=c++_shared",
        //             "-DCMAKE_JOB_POOLS=compile_pool=1;link_pool=1",
        //             "-DCMAKE_JOB_POOL_COMPILE=compile_pool",
        //             "-DCMAKE_JOB_POOL_LINK=link_pool",
        //             "-DLLAMAJNI_ENABLE_OPENCL=OFF",
        //         )
        //     }
        // }
    }

    // externalNativeBuild {
    //     cmake {
    //         path = file("src/main/cpp/CMakeLists.txt")
    //         version = "3.22.1"
    //     }
    // }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        // llama.cpp ships its own copies for tooling; keep only ours.
        jniLibs.pickFirsts += "**/libc++_shared.so"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":ai"))
    implementation(project(":local-llm"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    // Real org.json impl for JVM unit tests: the stub android.jar throws "not mocked" on
    // every JSONObject call, and ChatRequestMapper builds its request with org.json to
    // keep one JSON object model in that file.
    testImplementation(libs.json)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
