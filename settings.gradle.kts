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
        val localGeckoMaven = file("local-gecko-maven")
        if (localGeckoMaven.isDirectory) {
            maven {
                url = localGeckoMaven.toURI()
            }
        }
        google()
        mavenCentral()
        maven {
            url = uri("https://maven.mozilla.org/maven2/")
        }
    }
}

rootProject.name = "rufox-android-next"

include(
    ":app",
    ":core-model",
    ":core-storage",
    ":core-design",
    ":core-gecko",
    ":feature-home",
    ":feature-tabs",
    ":feature-browser",
    ":feature-settings"
)
