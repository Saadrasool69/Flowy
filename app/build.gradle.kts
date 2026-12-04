plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.saadrasool69.flow"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.saadrasool69.flow"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0"
        // Target the 64-bit Infinix Hot 50i and avoid packaging unused ABIs.
        ndk { abiFilters += "arm64-v8a" }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    // NewTube online service core: catalogue, account and stream metadata APIs.
    implementation(project(":youtubeapi"))
    // These are implementation dependencies inside upstream youtubeapi, but Flow adapters
    // intentionally use their public interfaces and preference initialization directly.
    implementation(project(":mediaserviceinterfaces"))
    implementation(project(":sharedutils"))
    implementation("io.reactivex.rxjava3:rxjava:3.1.12")
    implementation("io.reactivex.rxjava3:rxandroid:3.0.2")
    implementation("androidx.work:work-runtime-ktx:2.11.2")
    implementation("com.squareup.okhttp3:okhttp:5.4.0")
    // NewTube-aligned playback foundation: Media3 / ExoPlayer.
    implementation("androidx.media3:media3-exoplayer:1.10.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.10.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.10.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.10.1")
    implementation("androidx.media3:media3-ui:1.10.1")
    implementation("androidx.media3:media3-session:1.10.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
