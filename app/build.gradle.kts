import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun git(vararg args: String): String? = try {
    val p = ProcessBuilder("git", *args).directory(rootDir).redirectErrorStream(true).start()
    val out = p.inputStream.bufferedReader().readText().trim()
    if (p.waitFor() == 0 && out.isNotEmpty()) out else null
} catch (e: Exception) {
    null
}

// Version: 7 char git commit hash; the commit count serves as monotonically increasing versionCode.
val gitHash = git("rev-parse", "--short=7", "HEAD") ?: "unknown"
val gitCount = git("rev-list", "--count", "HEAD")?.toIntOrNull() ?: 1

android {
    namespace = "com.melolina.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.melolina.app"
        minSdk = 24
        targetSdk = 34
        versionCode = gitCount
        versionName = gitHash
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
