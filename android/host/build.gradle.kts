// The app for a second phone that stays at home. docs/host.md says what it does.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.zoba.host"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.zoba.host"
        minSdk = 30
        targetSdk = 37
        versionCode = 3
        versionName = "0.6.0"
    }

    buildTypes {
        release {
            // Installed by hand, like Zoba Remote.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // Lets the phone's settings offer every language that has a strings.xml.
    androidResources {
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":home"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    // Draws the pairing code.
    implementation(libs.zxing.core)
}
