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
rootProject.name = "Hatirlatici"
include(":core")
// CORE_ONLY=1 builds only the pure-Kotlin domain module (for machines without Google Maven access).
if (System.getenv("CORE_ONLY") == null) include(":app")
