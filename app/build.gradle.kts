plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android { namespace = "com.mrvisiontech.innovaacademy"; compileSdk = 35
 defaultConfig { applicationId = "com.mrvisiontech.innovaacademy"; minSdk = 26; targetSdk = 35; versionCode = 30; versionName = "1.2.9" }
 buildFeatures { compose = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0"); implementation(platform("androidx.compose:compose-bom:2024.12.01")); implementation("androidx.compose.material3:material3"); implementation("androidx.activity:activity-compose:1.9.3"); implementation("androidx.compose.ui:ui"); implementation("androidx.compose.foundation:foundation") }

dependencies { implementation("com.google.zxing:core:3.5.3") }

dependencies { implementation("androidx.compose.material:material-icons-extended") }
