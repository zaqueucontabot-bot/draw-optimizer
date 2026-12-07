plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.drawoptimizer"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.drawoptimizer"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "4.3"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.material:material:1.12.0")
    // Shizuku API — pareamento e execução de comandos com privilégio ADB.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    // Login opcional: Credential Manager (Google ID) + coroutines.
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    // Pareamento ADB sem fios sozinho (SPAKE2 + TLS 1.3, Android 11+):
    // libadb-android (Apache-2.0, usado no App Manager) + Conscrypt.
    // O protocolo de pareamento exige SPAKE2-Ed25519 e exportação de
    // material TLS — nada disto existe no SDK Android, por isso a
    // biblioteca é a única forma de o pareamento funcionar de verdade.
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
}
