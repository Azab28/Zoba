plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.zoba.remote"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.zoba.remote"
        minSdk = 30
        targetSdk = 37
        versionCode = 6
        versionName = "0.6.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // Installed by hand on two phones, so the local debug key is enough to sign it.
            // The build itself stays non-debuggable, which matters once it holds unlock keys.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // The BIOS settings of each motherboard maker. Zoba PC reads the same file.
    sourceSets.named("main") {
        assets.directories.add("../../shared")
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
    implementation(libs.coroutines.play.services)
    implementation(libs.play.base)
    implementation(libs.play.code.scanner)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
