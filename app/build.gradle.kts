plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

val appVersion = rootProject.file("VERSION").readText().trim()

android {
    namespace = "com.visualc5x.langox"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.visualc5x.langox"
        minSdk = 26
        targetSdk = 35
        versionName = appVersion
        versionCode = appVersion.split(".").fold(0) { a, p -> a * 100 + p.toInt() }
        ndk { abiFilters += "arm64-v8a" }
    }
    val ks = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (!ks.isNullOrEmpty()) create("release") {
            storeFile = file(ks)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    buildTypes { release {
        isMinifyEnabled = false
        signingConfig = signingConfigs.getByName(if (ks.isNullOrEmpty()) "debug" else "release")
    } }
    // Xray runs as an executable from nativeLibraryDir, so libs must be extracted.
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("info.guardianproject:tor-android:0.4.8.16")
    implementation("info.guardianproject:jtorctl:0.4.5.7")
}
