import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val googleClientId = localProps.getProperty("GOOGLE_CLIENT_ID", "")
val googleAndroidClientId = localProps.getProperty("GOOGLE_ANDROID_CLIENT_ID", "")
val googleClientSecret = localProps.getProperty("GOOGLE_CLIENT_SECRET", "")
val apiBaseUrlEmulator = localProps.getProperty("API_BASE_URL_EMULATOR", "http://10.0.2.2:8000")
val apiBaseUrlLan = localProps.getProperty("API_BASE_URL_LAN", "http://192.168.18.23:8000")
val midtransClientKey = localProps.getProperty("MIDTRANS_CLIENT_KEY", "")
val openwaBotNumber = localProps.getProperty("OPENWA_BOT_NUMBER", "6285133230617")

android {
    namespace = "com.example.pppbdapp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.pppbdapp"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"$googleClientId\"")
        buildConfigField("String", "GOOGLE_ANDROID_CLIENT_ID", "\"$googleAndroidClientId\"")
        buildConfigField("String", "GOOGLE_CLIENT_SECRET", "\"$googleClientSecret\"")
        buildConfigField("String", "API_BASE_URL_EMULATOR", "\"$apiBaseUrlEmulator\"")
        buildConfigField("String", "API_BASE_URL_LAN", "\"$apiBaseUrlLan\"")
        buildConfigField("String", "MIDTRANS_CLIENT_KEY", "\"$midtransClientKey\"")
        buildConfigField("String", "OPENWA_BOT_NUMBER", "\"$openwaBotNumber\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.play.services.auth)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
