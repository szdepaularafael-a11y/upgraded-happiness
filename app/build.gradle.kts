plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Assinatura release: somente por variáveis de ambiente. Nenhum segredo fica no repositório.
val ksFile: String? = System.getenv("NEXUS_KEYSTORE_FILE")

android {
    namespace = "br.nexus.superphone"
    compileSdk = 34

    defaultConfig {
        applicationId = "br.nexus.superphone"
        minSdk = 26          // Android 8.0: TYPE_APPLICATION_OVERLAY e canais de notificação
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        if (ksFile != null) {
            create("release") {
                storeFile = file(ksFile!!)
                storePassword = System.getenv("NEXUS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NEXUS_KEY_ALIAS")
                keyPassword = System.getenv("NEXUS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (ksFile != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    testOptions { unitTests.isReturnDefaultValues = true }
    lint { abortOnError = false }
}

dependencies {
    // Nenhuma biblioteca de runtime além do Kotlin stdlib: só APIs da plataforma Android.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
