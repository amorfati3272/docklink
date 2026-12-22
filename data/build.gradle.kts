plugins {
  alias(libs.plugins.android.library)
  alias(libs.plugins.google.devtools.ksp)
}

android {
  namespace = "com.example.data"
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
  api(project(":core-foundation"))
  api(project(":core-controller"))
  api(project(":core-automation"))
  api(project(":core-remote"))
  api(libs.androidx.datastore.preferences)
  api(libs.androidx.room.runtime)
  api(libs.androidx.room.ktx)
  "ksp"(libs.androidx.room.compiler)
}
