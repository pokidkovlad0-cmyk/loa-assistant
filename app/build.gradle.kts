import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseStoreFile = System.getenv("LOA_KEYSTORE_BASE64")?.let { encoded ->
    val file = layout.buildDirectory.file("release/loa-release.jks").get().asFile
    file.parentFile.mkdirs()
    file.writeBytes(Base64.getDecoder().decode(encoded))
    file
}
val releaseStorePassword = System.getenv("LOA_STORE_PASSWORD")
val releaseKeyAlias = System.getenv("LOA_KEY_ALIAS")
val releaseKeyPassword = System.getenv("LOA_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "ru.loaassistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "ru.loaassistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "0.5.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
