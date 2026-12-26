plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val xovaKeystoreFile = file("xova-upload-key.jks")
val xovaStorePassword = System.getenv("XOVA_STORE_PASSWORD")
val xovaKeyAlias = System.getenv("XOVA_KEY_ALIAS")
val xovaKeyPassword = System.getenv("XOVA_KEY_PASSWORD")

android {
    namespace = "com.xova.store"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.xova.store"
        minSdk = 24
        targetSdk = 36
        versionCode = 4
        versionName = "1.3"
        buildConfigField("String", "SUPABASE_URL", "\"https://lgncfjgqvztwzuytwsic.supabase.co\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"sb_publishable_SWUUMCthJZ6BJRFXWEQqmA_XVYZoMH-\"")
    }

    signingConfigs {
        create("release") {
            if (!xovaKeystoreFile.exists() || xovaStorePassword.isNullOrBlank() ||
                xovaKeyAlias.isNullOrBlank() || xovaKeyPassword.isNullOrBlank()
            ) {
                throw GradleException("XOVA release signing is not configured. Add the permanent XOVA signing key and GitHub Actions secrets before building a release APK.")
            }
            storeFile = xovaKeystoreFile
            storeType = "PKCS12"
            storePassword = xovaStorePassword
            keyAlias = xovaKeyAlias
            keyPassword = xovaKeyPassword
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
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

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
