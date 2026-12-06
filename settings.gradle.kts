// NOTE: the VM blocks Java networking, so all dependencies were prefetched
// with curl into ~/maven-local (see tools/prefetch-deps.py). Builds run
// --offline against that file:// repo. google()/mavenCentral() stay listed
// as fallbacks for machines with network access.
pluginManagement {
    repositories {
        maven { url = uri("/home/hatch/maven-local") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("/home/hatch/maven-local") }
        google()
        mavenCentral()
    }
}
rootProject.name = "SpendMate"
include(":app")
