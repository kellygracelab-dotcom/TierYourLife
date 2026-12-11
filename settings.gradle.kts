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
        mavenCentral()
        gradlePluginPortal()
    }
}
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "TierYourLife"
include(":app")
include(":baselineprofile")
include(":core:logging")
include(":core:network")
include(":core:settings")
include(":core:testing")
include(":core:theme")
include(":core:usage")
include(":navigation")
include(":feature:tier:domain")
include(":feature:tier:data")
include(":feature:tier:board")
include(":feature:tier:presentation")
include(":feature:account:domain")
include(":feature:account:data")
include(":feature:account:presentation")
include(":feature:aistudio:domain")
include(":feature:aistudio:data")
include(":feature:aistudio:presentation")
include(":feature:community:domain")
include(":feature:community:data")
include(":feature:community:presentation")
include(":feature:play:domain")
include(":feature:play:data")
include(":feature:push:domain")
include(":feature:push:data")
include(":feature:play:presentation")
include(":feature:settings:presentation")
include(":e2e")
