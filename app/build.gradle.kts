import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

// Điền FRESHCUT_API_URL trong local.properties để nhiều điện thoại dùng chung backend.
val machineProperties = Properties()
rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { machineProperties.load(it) }
val apiUrl = providers.gradleProperty("FRESHCUT_API_URL")
    .orElse(machineProperties.getProperty("FRESHCUT_API_URL", "")).get().trim().trimEnd('/')
require(apiUrl.isEmpty() || apiUrl.matches(Regex("https?://[a-zA-Z0-9.-]+(:[0-9]+)?/api"))) {
    "FRESHCUT_API_URL must be an HTTP(S) URL ending in /api"
}

android {
    buildFeatures { buildConfig = true }
    namespace = "com.example.foodappproject"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.foodappproject"
        minSdk = 24
        targetSdk = 34
        resValue("string", "avatar_cloud_name", providers.gradleProperty("CLOUDINARY_CLOUD_NAME").orElse("").get())
        resValue("string", "avatar_upload_preset", providers.gradleProperty("CLOUDINARY_UPLOAD_PRESET").orElse("").get())
        resValue("string", "maps_api_key", providers.gradleProperty("MAPS_API_KEY").orElse("").get())
        buildConfigField("String", "FRESHCUT_API_URL", "\"$apiUrl\"")
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.android.gms:play-services-location:21.2.0")
    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.github.bumptech.glide:glide:4.15.1")

    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.activity:activity:1.8.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}