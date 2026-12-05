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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "nestscout-a2ui"

include(":shared:a2ui-contract")
include(":server")
include(":android:core:security")
include(":android:core:network")
include(":android:core:a2ui-catalog")
include(":android:feature:search")
include(":android:app")
include(":android:benchmark")
