plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
 namespace = "com.kabifff.astravoice"
 compileSdk = 36
 defaultConfig { applicationId = "com.kabifff.astravoice"; minSdk = 29; targetSdk = 35; versionCode = 3; versionName = "0.2.1-alpha" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures { compose = true }
}
dependencies {
 // Keep Compose/AndroidX compatible with AGP 8.13 and API 36.
 implementation(platform("androidx.compose:compose-bom:2025.08.00"))
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.foundation:foundation")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.activity:activity-compose:1.10.1")
 implementation("androidx.core:core-ktx:1.16.0")
 // Vosk 0.3.47 and its old JNA binaries were not 16 KB page-size aligned.
 // Vosk 0.3.75 declares JNA 5.18.1. Verify the final APK's ELF alignment on CI/device.
 implementation("com.alphacephei:vosk-android:0.3.75")
}
