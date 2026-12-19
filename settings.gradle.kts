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
        // Keep the QR dependency available during Maven Central rate limiting.
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content { includeGroup("com.google.zxing") }
        }
        mavenCentral()
    }
}

rootProject.name = "GOLDEN PLAYER VIP"
include(":app")
