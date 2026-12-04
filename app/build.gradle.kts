plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
val academyKey = System.getenv("INNOVA_PUBLIC_KEY").orEmpty()
require(academyKey.isEmpty() || academyKey.matches(Regex("sb_publishable_[A-Za-z0-9_-]+"))) { "Use a Supabase publishable key, not a secret key" }
android { namespace = "com.mrvisiontech.innovaacademy"; compileSdk = 35
 defaultConfig { applicationId = "com.mrvisiontech.innovaacademy"; minSdk = 26; targetSdk = 35; versionCode = 124; versionName = "2.2.9"; buildConfigField("String", "ACADEMY_PUBLIC_KEY", "\"$academyKey\"") }
 buildFeatures { compose = true; buildConfig = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0"); implementation(platform("androidx.compose:compose-bom:2024.12.01")); implementation("androidx.compose.material3:material3"); implementation("androidx.activity:activity-compose:1.9.3"); implementation("androidx.compose.ui:ui"); implementation("androidx.compose.foundation:foundation") }

dependencies { implementation("com.google.zxing:core:3.5.3") }

dependencies { implementation("androidx.compose.material:material-icons-extended") }

dependencies { implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7") }

dependencies { implementation("androidx.core:core:1.15.0") }
