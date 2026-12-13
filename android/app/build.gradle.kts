plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.euganeo"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.euganeo.casa"
        minSdk = 26
        targetSdk = 35
        // Sulla Action il numero di build cresce a ogni esecuzione: serve a capire quale APK è più recente.
        val build = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = build
        versionName = "1.0.$build"
    }

    // Chiave fissa e non segreta: l'APK non va sugli store, ma deve poter
    // aggiornare l'installazione precedente invece di richiedere di disinstallare.
    signingConfigs {
        create("fissa") {
            storeFile = file("euganeo.keystore")
            storePassword = "euganeo-casa"
            keyAlias = "euganeo"
            keyPassword = "euganeo-casa"
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("fissa") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fissa")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
