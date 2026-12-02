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
        maven("https://mirrors.tencent.com/nexus/repository/maven-tencent/") {
            content { includeGroup("com.tencent.kuikly-open") }
        }
    }
}

rootProject.name = "wardrobe"
include(":androidApp", ":shared")
