plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.ui.icons"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    minSdk = 24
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
  implementation(platform(libs.androidx.compose.bom))
  api(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.material.icons.core)
}
