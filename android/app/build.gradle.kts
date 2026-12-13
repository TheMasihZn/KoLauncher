plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "io.github.themasihzn.kolauncher"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.themasihzn.kolauncher"
        minSdk = 26
        targetSdk = 35
        versionCode = runNumber
        versionName = "0.1.$runNumber"
    }

    // One fixed debug key (spec D16), committed in the repo root, so every build
    // installs over the previous one. It is a debug key only: never use it for a release.
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // JVM unit tests for the queue core (queue/QueueStore.kt, queue/QueueSync.kt); nothing ships in the APK.
    testImplementation("junit:junit:4.13.2")
}
