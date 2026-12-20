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
        // Resolve QR and the pinned VLC artifact from the Google-hosted Central mirror first.
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
            content {
                includeGroup("com.google.zxing")
                includeModule("org.videolan.android", "libvlc-all")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "GOLDEN PLAYER VIP"
include(":app")
