plugins {
    id("com.android.application")
}

android {
    namespace = "com.einnahme.tracker"
    compileSdk = 35

    defaultConfig {
        // Never change applicationId or the signing key: Android would then treat the app as a
        // different one, and an update would no longer keep the saved intakes on the phone.
        applicationId = "com.einnahme.tracker"
        minSdk = 26
        targetSdk = 35
        // Must grow with every release so Android installs it as an update.
        versionCode = 3
        versionName = "1.2"
    }

    sourceSets {
        getByName("main") {
            // The user interface is shared with the iOS app.
            assets.srcDirs("../../web")
        }
    }

    // Same key as every APK installed so far, so new builds install as updates and keep the data.
    signingConfigs {
        create("einnahme") {
            storeFile = rootProject.file("release.keystore")
            storePassword = "einnahme"
            keyAlias = "einnahme"
            keyPassword = "einnahme"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("einnahme")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("einnahme")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}
