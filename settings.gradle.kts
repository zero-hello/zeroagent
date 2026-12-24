pluginManagement {
    includeBuild("build-logic")

    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral { url = uri("https://repo1.maven.org/maven2") }
        gradlePluginPortal()
    }
}
// plugins {
//     id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
// }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("android\\.arch.*")
                includeGroupByRegex("com\\.google\\.android.*")
                includeGroupByRegex("com\\.google\\.firebase.*")
                includeGroupByRegex("com\\.google\\.mlkit.*")
                includeGroupByRegex("com\\.google\\.ai.*")
                includeGroupByRegex("com\\.google\\.testing.*")
            }
        }
        mavenCentral { url = uri("https://repo1.maven.org/maven2") }
        mavenCentral { content { includeGroup("io.github.nevodev"); includeGroup("top.yukonga.miuix.kmp") } }
        maven("https://jitpack.io")
    }
}

rootProject.name = "ZeroAgent"
include(":app")
include(":highlight")
include(":ai")
include(":local-llm")
include(":llama-cpp")
include(":search")
include(":speech")
include(":common")
include(":document")
include(":material3")
include(":workspace")
include(":oauth")

// Pin source alongside the app. A clean checkout never needs a neighboring clone.
for (component in listOf("core", "glass", "ui", "scaffold", "preference", "icons")) {
    val name = "glasmio-$component"
    include(":$name")
    project(":$name").apply {
        projectDir = file("vendor/glasmio/$name")
        if (component in listOf("glass", "icons")) {
            buildFileName = "../../../gradle/glasmio/$component.gradle.kts"
        }
    }
}
