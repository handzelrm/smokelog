import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.smokelog"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.smokelog"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "1.5.0"
    }

    // Release signing: put your upload key's details in keystore.properties in the project root,
    // or in ~/smokelog-keystore.properties (neither is committed):
    //   storeFile=/path/to/upload-keystore.jks
    //   storePassword=…
    //   keyAlias=upload
    //   keyPassword=…
    val keystoreProps = listOf(rootProject.file("keystore.properties"), File(System.getProperty("user.home"), "smokelog-keystore.properties"))
        .firstOrNull { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
    signingConfigs {
        if (keystoreProps != null) create("upload") {
            storeFile = file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    // Two builds of the same app. "github" is the APK on GitHub Releases, with a Buy Me a Coffee
    // link. "play" is the Google Play bundle, where tips go through Play Billing because Play
    // doesn't allow links to outside payments for the developer.
    flavorDimensions += "distribution"
    productFlavors {
        create("github") { dimension = "distribution"; isDefault = true }
        create("play") { dimension = "distribution" }
    }

    buildTypes {
        release {
            // Without keystore.properties the release build is signed with the debug key so it
            // can be tried on a phone; Google Play rejects debug-signed uploads.
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST",
                "META-INF/versions/9/previous-compilation-data.bin",
            )
        }
    }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.3")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Local storage
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Photos: loading thumbnails, and reading camera rotation
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Networking / JSON
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Traeger live data arrives over MQTT-over-WebSocket (AWS IoT), handled by
    // traeger/MqttWebSocket.kt on top of OkHttp.

    testImplementation("junit:junit:4.13.2")

    // Tip jar (Google Play build only)
    "playImplementation"("com.android.billingclient:billing-ktx:8.3.0")
    "playImplementation"("androidx.fragment:fragment:1.8.5") // billing pulls in an old one

    // AI assistant (Claude)
    implementation("com.anthropic:anthropic-java:3.3.0")
}
