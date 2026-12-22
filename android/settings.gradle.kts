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

rootProject.name = "zapfast"

// Module layout from TRD §3 (owner kept the full layout, TR-018).
include(":app")
include(":core:bridge")
include(":core:model")
include(":core:data")
include(":core:designsystem")
include(":core:media")
include(":core:notifications")
include(":core:security")
include(":core:samples")
include(":core:testing")
include(":feature:onboarding")
include(":feature:chats")
include(":feature:conversation")
include(":feature:chatinfo")
include(":feature:mediaviewer")
include(":feature:updates")
include(":feature:calls")
include(":feature:settings")
include(":feature:share")
include(":feature:lock")
include(":service")
include(":benchmark")
