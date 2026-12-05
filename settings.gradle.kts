pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RoseLens"

// core: platform-independent vision math (pure Kotlin, no Android deps).
// app:  Android frontend (Compose + CameraX + AGSL shader).
include(":core", ":app")
