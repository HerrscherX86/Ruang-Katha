pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven(url = "https://jitpack.io")
    }
}

rootProject.name = "RuangKatha"

include(":app")

// Shared infrastructure. :core:common, :core:domain and :core:epub-parser are plain
// Kotlin/JVM modules: the PRD requires the parser (and the domain layer) to stay free of
// Android framework dependencies, so that constraint is enforced by the build itself.
include(":core:common")
include(":core:domain")
include(":core:data")
include(":core:ui")
include(":core:epub-parser")

// Feature modules. There is intentionally no :feature:sync — sync is out of scope (v1).
include(":feature:library")
include(":feature:reader")
include(":feature:tts")
include(":feature:settings")
