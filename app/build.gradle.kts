import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.melolina.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.melolina.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // Register your app at https://developer.spotify.com/dashboard and paste the Client ID here.
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"a938acdc324e428cadffbeef2097e08e\"")
    }
    signingConfigs {
        create("release") {
            localProps.getProperty("release.storeFile")?.let { storeFile = file(it) }
            storePassword = localProps.getProperty("release.storePassword")
            keyAlias = localProps.getProperty("release.keyAlias")
            keyPassword = localProps.getProperty("release.keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Spotify App Remote SDK: download the .aar from
    // https://github.com/spotify/android-sdk/releases and put it in app/libs/
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))
    implementation("com.google.code.gson:gson:2.10.1") // required by the Spotify SDK
}
