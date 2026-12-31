plugins {
    id("com.android.application")
}

android {
    namespace = "com.einnahme.tracker"
    compileSdk = 35

    defaultConfig {
        // Never change applicationId: Android would then treat the app as a different one,
        // and an update would no longer keep the saved intakes on the phone.
        applicationId = "com.einnahme.tracker"
        minSdk = 26
        targetSdk = 35
        // Must grow with every release so Android installs it as an update.
        versionCode = 10
        versionName = "1.9-vorschau"
    }

    sourceSets {
        getByName("main") {
            // The user interface is shared with the iOS app.
            assets.srcDirs("../../web")
        }
    }

    // Release APKs are signed by the GitHub workflow with key rotation (see android/signing/README.md),
    // so Gradle builds them unsigned. Debug builds use the default debug key.
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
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
