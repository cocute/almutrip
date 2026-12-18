plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "es.almudevar.ntrip"
    compileSdk = 34

    defaultConfig {
        applicationId = "es.almudevar.ntrip"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.2"
    }

    signingConfigs {
        create("almu") {
            storeFile = file("almuntrip.jks")
            storePassword = "almuntrip"
            keyAlias = "almuntrip"
            keyPassword = "almuntrip"
        }
    }

    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("almu") }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("almu")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false; checkReleaseBuilds = false }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.github.mik3y:usb-serial-for-android:3.8.1")
}
