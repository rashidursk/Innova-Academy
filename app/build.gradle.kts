plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "com.mrvisiontech.smartnotes"
 compileSdk = 35
 defaultConfig { applicationId = "com.mrvisiontech.smartnotes"; minSdk = 26; targetSdk = 35; versionCode = 86; versionName = "4.0.2" }
 val releaseKey = System.getenv("MR_KEYSTORE_PATH")
 signingConfigs {
  if (!releaseKey.isNullOrBlank()) {
   create("mrRelease") {
    storeFile = file(releaseKey)
    storePassword = System.getenv("MR_KEYSTORE_PASSWORD")
    keyAlias = System.getenv("MR_KEY_ALIAS")
    keyPassword = System.getenv("MR_KEY_PASSWORD")
   }
  }
 }
 buildTypes { getByName("release") { signingConfigs.findByName("mrRelease")?.let { signingConfig = it } } }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 // OpenCV and Tesseract may both bundle the C++ runtime.
 packaging { jniLibs { pickFirsts += "**/libc++_shared.so" } }
}
dependencies { implementation("com.google.android.material:material:1.12.0"); implementation("androidx.appcompat:appcompat:1.7.0"); implementation("androidx.core:core-splashscreen:1.0.1") }

dependencies { implementation("com.tom-roush:pdfbox-android:2.0.27.0"); implementation("com.google.mlkit:text-recognition:16.0.1"); implementation("com.google.mlkit:text-recognition-devanagari:16.0.1") }

dependencies { implementation("cz.adaptech.tesseract4android:tesseract4android:4.7.0") }

dependencies { implementation("androidx.biometric:biometric:1.1.0") }

dependencies { implementation("androidx.work:work-runtime-ktx:2.9.1") }

dependencies { implementation("androidx.camera:camera-camera2:1.4.2"); implementation("androidx.camera:camera-lifecycle:1.4.2"); implementation("androidx.camera:camera-view:1.4.2") }

dependencies { implementation("androidx.viewpager2:viewpager2:1.1.0") }

 dependencies { implementation("org.opencv:opencv:4.10.0") }
