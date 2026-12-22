plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.core.foundation"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    minSdk = 29
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
}

dependencies {
  api(libs.androidx.core.ktx)
  api(libs.kotlinx.coroutines.android)
  api(libs.okhttp)
  api(libs.conscrypt.android)
  api(libs.shizuku.api)
  implementation(libs.shizuku.provider)

  testImplementation(libs.junit)
}
