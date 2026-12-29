plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }

val releaseKeystorePath = System.getenv("ASTRAVOICE_KEYSTORE_PATH")
val releaseKeystorePassword = System.getenv("ASTRAVOICE_KEYSTORE_PASSWORD")
val releaseKeyAlias = System.getenv("ASTRAVOICE_KEY_ALIAS")
val releaseKeyPassword = System.getenv("ASTRAVOICE_KEY_PASSWORD")
val hasReleaseSigning = listOf(releaseKeystorePath, releaseKeystorePassword, releaseKeyAlias, releaseKeyPassword).all { !it.isNullOrBlank() }
val ciVersionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.let { 10000 + it } ?: 3

android {
 namespace = "com.kabifff.astravoice"
 compileSdk = 36
 defaultConfig { applicationId = "com.kabifff.astravoice"; minSdk = 29; targetSdk = 35; versionCode = ciVersionCode; versionName = "0.2.1-alpha" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures { compose = true }
 signingConfigs {
  if (hasReleaseSigning) {
   create("astravoiceRelease") {
    storeFile = file(releaseKeystorePath!!)
    storePassword = releaseKeystorePassword
    keyAlias = releaseKeyAlias
    keyPassword = releaseKeyPassword
   }
  }
 }
 buildTypes {
  getByName("release") {
   if (hasReleaseSigning) signingConfig = signingConfigs.getByName("astravoiceRelease")
  }
 }
}
dependencies {
 testImplementation("junit:junit:4.13.2")
 testImplementation("org.json:json:20240303")
 implementation(platform("androidx.compose:compose-bom:2025.08.00"))
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.foundation:foundation")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.activity:activity-compose:1.10.1")
 implementation("androidx.core:core-ktx:1.16.0")
 implementation("com.alphacephei:vosk-android:0.3.75")
}
