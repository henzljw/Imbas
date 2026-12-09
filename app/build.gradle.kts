import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    // Code package (unchanged). The app's identity on phones and Google Play is applicationId below.
    namespace = "com.example.qrscanner"
    compileSdk = 36

    defaultConfig {
        // Permanent once published on Google Play
        applicationId = "com.henzljw.imbas"
        minSdk = 26
        // Google Play requires Android 16 (API 36) for new apps and updates since 31 Aug 2026
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    // Release signing: reads keystore.properties (kept out of git). Without it, release builds
    // are unsigned and Android Studio's "Generate Signed App Bundle / APK" wizard signs them.
    val keystoreFile = rootProject.file("keystore.properties")
    val releaseSigning = if (keystoreFile.exists()) {
        val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = rootProject.file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else null

    buildTypes {
        debug {
            // Lets the test build sit next to the Play version on the same phone
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            releaseSigning?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Lists the app's languages for the per-app language setting (Android 13+);
    // it updates itself when translations (values-ms/, values-zh/, …) are added
    androidResources {
        generateLocaleConfig = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    // Installs the ready-made startup profiles that Compose and other AndroidX libraries ship,
    // so the app starts and scrolls faster from the first launch (biggest gain on budget phones)
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Camera
    val cameraX = "1.4.1"
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")

    // QR decoding — bundled model, works fully offline
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    // Reading handwriting/printed text in snapped notes — bundled Latin model, offline
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Document scanner UI with automatic page-edge detection (via Google Play services)
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    // Checks whether Google Play services is on the phone (custom ROMs may not have it)
    implementation("com.google.android.gms:play-services-base:18.5.0")
    // Reads photo orientation when importing images
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // History
    val room = "2.8.4"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    // Settings
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
