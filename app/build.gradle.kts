plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val buildNumber = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
val updateRepo = System.getenv("UPDATE_REPO") ?: "mansstyle59/VOoTV"

android {
    packaging { jniLibs { pickFirsts += listOf("**/libc++_shared.so") } }
    namespace = "app.tvo.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.tvo.tv"
        minSdk = 23
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }

    // Signature : jamais de mot de passe dans le code. Valeurs lues depuis les
    // variables d'environnement (CI, secrets GitHub) ou gradle.properties local (ignoré par Git).
    val tvoStoreFile = (findProperty("TVO_STORE_FILE") ?: System.getenv("TVO_STORE_FILE"))?.toString()
    val tvoStorePassword = (findProperty("TVO_STORE_PASSWORD") ?: System.getenv("TVO_STORE_PASSWORD"))?.toString()
    val tvoKeyAlias = (findProperty("TVO_KEY_ALIAS") ?: System.getenv("TVO_KEY_ALIAS"))?.toString()
    val tvoKeyPassword = (findProperty("TVO_KEY_PASSWORD") ?: System.getenv("TVO_KEY_PASSWORD"))?.toString()
    val hasTvoSigning = listOf(tvoStoreFile, tvoStorePassword, tvoKeyAlias, tvoKeyPassword).all { !it.isNullOrBlank() }

    signingConfigs {
        if (hasTvoSigning) {
            create("tvo") {
                storeFile = file(tvoStoreFile!!)
                storePassword = tvoStorePassword
                keyAlias = tvoKeyAlias
                keyPassword = tvoKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasTvoSigning) signingConfig = signingConfigs.getByName("tvo")
        }
        debug {
            if (hasTvoSigning) signingConfig = signingConfigs.getByName("tvo")
            // Version de test seulement : ajoute les bibliothèques pour la télé virtuelle (processeur de PC)
            ndk { abiFilters += listOf("x86", "x86_64") }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    // Décodeur FFmpeg (comme Nuvio) : sons AC3, EAC3, DTS, TrueHD lus même si la télé ne sait pas les décoder
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.5.1")
    implementation("org.videolan.android:libvlc-all:3.6.2")
    implementation("dev.jdtech.mpv:libmpv:0.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.zxing:core:3.5.3")
}
