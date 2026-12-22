plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.core.remote"
  sourceSets.getByName("main").jniLibs.srcDir(rootProject.file(".gradle/docklink-rdp/jniLibs"))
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
  api(project(":engine-moonlight"))
  api(project(":engine-tailnet"))
  api(project(":engine-steam"))
  implementation(libs.jsch)
  testImplementation(libs.junit)
}
