pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // NewTube's service modules declare their own repository requirements.
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "Flow"

// Match the exact pinned NewTube service-module layout. These are source
// submodules, not Maven artifacts, so their project graph must be included here.
val sharedModulesRoot = file("SharedModules")
gradle.extensions.extraProperties["sharedModulesRoot"] = sharedModulesRoot
gradle.extensions.extraProperties["sharedModulesConstants"] = sharedModulesRoot.resolve("constants.gradle")
apply(from = sharedModulesRoot.resolve("core_settings.gradle"))

val mediaServiceCoreRoot = file("MediaServiceCore")
gradle.extensions.extraProperties["mediaServiceCoreRoot"] = mediaServiceCoreRoot
apply(from = mediaServiceCoreRoot.resolve("core_settings.gradle"))

include(":app")
