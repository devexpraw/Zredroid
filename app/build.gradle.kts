plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.exprawdev.zredroid"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.exprawdev.zredroid"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file(
                System.getenv("ZREDROID_RELEASE_STORE_FILE")
                    ?: "release-keystore.jks"
            )
            storePassword = System.getenv("ZREDROID_RELEASE_STORE_PASSWORD")
            keyAlias = System.getenv("ZREDROID_RELEASE_KEY_ALIAS")
            keyPassword = System.getenv("ZREDROID_RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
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
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.android.gms:play-services-auth:21.2.0")
}
