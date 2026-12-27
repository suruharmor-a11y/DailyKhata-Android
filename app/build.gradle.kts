plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
 id("org.jetbrains.kotlin.kapt")
}
android {
 sourceSets { getByName("androidTest").assets.srcDir("$projectDir/schemas") }
 namespace = "com.dailykhata.app"
 compileSdk = 35
 defaultConfig { applicationId = "com.dailykhata.app"; minSdk = 24; targetSdk = 35; versionCode = 14; versionName = "0.5.0"; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 signingConfigs {
  create("release") {
   val storePath = System.getenv("DAILYKHATA_RELEASE_STORE_FILE")
   if (!storePath.isNullOrBlank()) {
    storeFile = file(storePath)
    storePassword = System.getenv("DAILYKHATA_RELEASE_STORE_PASSWORD")
    keyAlias = System.getenv("DAILYKHATA_RELEASE_KEY_ALIAS")
    keyPassword = System.getenv("DAILYKHATA_RELEASE_KEY_PASSWORD")
   }
  }
 }
 buildTypes {
  getByName("debug") {
   // Install beside any existing production/older debug app; never require uninstall or risk local data.
   applicationIdSuffix = ".enterprise2"
   versionNameSuffix = "-enterprise2"
  }
  getByName("release") {
   signingConfig = signingConfigs.getByName("release")
   isMinifyEnabled = false
  }
 }
 buildFeatures { compose = true }
}
dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.09.00"))
 implementation("androidx.activity:activity-compose:1.9.2")
 implementation("androidx.fragment:fragment-ktx:1.8.5")
 implementation("androidx.appcompat:appcompat:1.7.0")
 implementation("androidx.biometric:biometric:1.1.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
 implementation("androidx.room:room-runtime:2.6.1")
 implementation("androidx.room:room-ktx:2.6.1")
 kapt("androidx.room:room-compiler:2.6.1")
 implementation("com.google.code.gson:gson:2.11.0")
 testImplementation("junit:junit:4.13.2")
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
 androidTestImplementation("androidx.test:runner:1.6.2")
 androidTestImplementation("androidx.room:room-testing:2.6.1")
 androidTestImplementation("androidx.sqlite:sqlite-framework:2.4.0")
 androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
 androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.00"))
 androidTestImplementation("androidx.compose.ui:ui-test-junit4")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}
kapt {
 correctErrorTypes = true
 arguments { arg("room.schemaLocation", "$projectDir/schemas") }
}
