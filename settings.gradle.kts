pluginManagement {
    includeBuild("build-logic")
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.codemc.io/repository/maven-public/") {
            content {
                includeGroup("com.github.retrooper")
            }
        }
    }
}

rootProject.name = "aphrodite"

include(
    "api",
    "core",
    "kotlin",
    "kotlin-coroutines",
    "plugin",
    "testkit",
)
