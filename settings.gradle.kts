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

rootProject.name = "VIRALCUT-AI-ANDROID"

include(":app")
include(":core:common")
include(":core:designsystem")
include(":core:database")
include(":core:storage")
include(":core:network")
include(":core:media")
include(":core:ai")
include(":core:modelmanager")
include(":core:permissions")
include(":feature:home")
include(":feature:create")
include(":feature:projects")
include(":feature:editor")
include(":feature:captions")
include(":feature:models")
include(":feature:settings")
