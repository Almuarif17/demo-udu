import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
}

// Signing values come from key.properties ONLY if that file exists (local dev).
// release.yml (byte-identical template) instead exports STORE_FILE /
// STORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD env vars from GitHub Secrets
// and decodes the keystore to /tmp/app.jks — support both, env takes priority.
// No keystore and no key.properties are committed to git (see .gitignore).
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("key.properties")
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

fun signingValue(envName: String, propertyName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propertyName)

android {
    namespace = "com.deltadeck.demo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.deltadeck.demo"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.1"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = signingValue("STORE_FILE", "storeFile")
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
            }
            storePassword = signingValue("STORE_PASSWORD", "storePassword")
            keyAlias = signingValue("KEY_ALIAS", "keyAlias")
            keyPassword = signingValue("KEY_PASSWORD", "keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig =
                if (keystorePropertiesFile.exists() || System.getenv("STORE_FILE") != null) {
                    signingConfigs.getByName("release")
                } else {
                    null
                }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
