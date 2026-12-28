plugins {
    id("com.android.application")
}

val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
val uploadJks = file("upload.jks")
val uploadPass = System.getenv("UPLOAD_STORE_PASSWORD") ?: ""
val hasUploadKey = uploadJks.exists() && uploadPass.isNotEmpty()

android {
    namespace = "es.almudevar.ntrip"
    compileSdk = 36

    defaultConfig {
        applicationId = "es.almudevar.ntrip"
        minSdk = 26
        targetSdk = 36
        versionCode = runNumber + 10
        versionName = "1.3.$runNumber"
        // Botón de donativo PayPal: solo en el APK de descarga directa (Google Play no permite pagos externos)
        buildConfigField("boolean", "DONATIONS", "true")
    }

    buildFeatures { buildConfig = true }

    signingConfigs {
        create("almu") {
            storeFile = file("almuntrip.jks")
            storePassword = "almuntrip"
            keyAlias = "almuntrip"
            keyPassword = "almuntrip"
        }
        // Clave de subida a Google Play (llega por los secretos de GitHub)
        create("upload") {
            if (hasUploadKey) {
                storeFile = uploadJks
                storePassword = uploadPass
                keyAlias = System.getenv("UPLOAD_KEY_ALIAS")?.ifEmpty { null } ?: "upload"
                keyPassword = uploadPass
            }
        }
    }

    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("almu") }
        getByName("release") {
            // R8 completo: reduce, optimiza y ofusca. El archivo de desofuscación va dentro del .aab.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("almu")
        }
        // Versión para Google Play (genera el .aab)
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            signingConfig = signingConfigs.getByName(if (hasUploadKey) "upload" else "almu")
            buildConfigField("boolean", "DONATIONS", "false")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = false; checkReleaseBuilds = false }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("com.github.mik3y:usb-serial-for-android:3.8.1")
}
