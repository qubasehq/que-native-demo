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

rootProject.name = "que-native-demo"
include(":app")

// Include SDK modules directly
include(":que-core")
project(":que-core").projectDir = file("../que-mobile-sdk/que-core")

include(":que-vision")
project(":que-vision").projectDir = file("../que-mobile-sdk/que-vision")

include(":que-actions")
project(":que-actions").projectDir = file("../que-mobile-sdk/que-actions")

include(":que-llm")
project(":que-llm").projectDir = file("../que-mobile-sdk/que-llm")

include(":que-platform-android")
project(":que-platform-android").projectDir = file("../que-mobile-sdk/que-platform-android")

