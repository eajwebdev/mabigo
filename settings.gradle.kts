pluginManagement {
    includeBuild("build-logic")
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

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "MabiGo"

// Apps
include(":app-passenger")
include(":app-driver")

// Shared core modules
include(":core:model")
include(":core:network")
include(":core:realtime")
include(":core:location")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")
include(":core:map")
include(":core:ui")

// Baseline Profile generator (targets :app-passenger)
include(":baselineprofile")
