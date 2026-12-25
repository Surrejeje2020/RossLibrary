import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Firma di release: da keystore.properties (locale, fuori da git) o da variabili d'ambiente (GitHub Actions).
// La chiave deve restare la stessa per sempre, altrimenti Android rifiuta l'aggiornamento.
val keystoreProps = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
fun signing(key: String, env: String): String? = keystoreProps?.getProperty(key) ?: System.getenv(env)?.takeIf { it.isNotBlank() }
val releaseStoreFile = signing("storeFile", "ROSSLIBRARY_KEYSTORE")

android {
    namespace = "com.rosslibrary"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.rosslibrary"
        minSdk = 26
        targetSdk = 37
        // versionCode deve crescere sempre: serve all'aggiornamento dall'app.
        versionCode = 3
        versionName = "0.3.0"
        // Dove l'app cerca le nuove versioni (repository pubblico: nessun token).
        buildConfigField("String", "UPDATE_URL", "\"https://github.com/surrejeje2020/rosslibrary/releases/latest/download/latest.json\"")
        // Il riconoscimento del testo pesa molto per ogni architettura: solo quelle dei telefoni.
        // -PemulatorAbi=x86_64 serve per provare l'app in un emulatore.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            (project.findProperty("emulatorAbi") as String?)?.let { abiFilters += it }
        }
    }

    signingConfigs {
        create("release") {
            if (releaseStoreFile != null) {
                storeFile = file(releaseStoreFile)
                storePassword = signing("storePassword", "ROSSLIBRARY_KEYSTORE_PASSWORD")
                keyAlias = signing("keyAlias", "ROSSLIBRARY_KEY_ALIAS") ?: "rosslibrary"
                keyPassword = signing("keyPassword", "ROSSLIBRARY_KEY_PASSWORD") ?: storePassword
            }
        }
    }

    buildTypes {
        debug {
            // Identificativo separato: l'APK di prova convive con una futura versione firmata.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // L'APK di prova non si aggiorna: latest.json descrive la versione firmata.
            buildConfigField("boolean", "UPDATES_ENABLED", "false")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("boolean", "UPDATES_ENABLED", "true")
            if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.exifinterface)
    implementation(libs.mlkit.text)
    implementation(libs.mlkit.barcode)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
