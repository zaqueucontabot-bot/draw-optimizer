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
        // libadb-android (pareamento ADB sem fios) via JitPack.
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "Draw Optimizer"
include(":app")
