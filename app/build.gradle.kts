plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.plzweightme"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.plzweightme"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "1.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // The key this PC made for test builds. Good enough for your own phone, but updates
            // only install over an app signed with the same key, so keep that file.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        // Notes for library authors that an app has no use for.
        resources.excludes += setOf("META-INF/**", "kotlin/**", "**.kotlin_builtins", "*.json")
    }
}

dependencies {
    testImplementation(libs.junit)
}
