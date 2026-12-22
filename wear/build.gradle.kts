plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.wear"
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        minSdk = 29
        targetSdk = 37
        versionCode = 26
        versionName = "26.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("googlePlay") {
            dimension = "distribution"
            applicationId = "com.aistudio.docklink.v7k2mx"
        }
        create("github") {
            dimension = "distribution"
            applicationId = "com.dock.link"
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
            storeFile = file(keystorePath)
            storePassword = System.getenv("STORE_PASSWORD")
            keyAlias = "upload"
            keyPassword = System.getenv("KEY_PASSWORD")
        }
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

// :wear is a standalone Wear OS app (not embedded inside :app) with R8 enabled on release builds.
// Skip :wear variants during unflavored root assemble/bundle runs to prevent duplicate R8 passes
// and gateway timeouts during phone bundling, while keeping explicit :wear:* CI tasks intact.
androidComponents {
  val requestedTasks = gradle.startParameter.taskNames
  val wearRequested =
    requestedTasks.isEmpty() ||
      requestedTasks.any {
        it.contains("wear", ignoreCase = true) ||
          it.endsWith("tasks", ignoreCase = true) ||
          it.equals("check", ignoreCase = true) ||
          it.startsWith("test", ignoreCase = true)
      }
  val githubRequested =
    requestedTasks.isEmpty() ||
      requestedTasks.any {
        it.contains("github", ignoreCase = true) ||
          it.endsWith("tasks", ignoreCase = true)
      }
  beforeVariants { variantBuilder ->
    if (!wearRequested) {
      variantBuilder.enable = false
    } else if (variantBuilder.flavorName == "github" && !githubRequested) {
      variantBuilder.enable = false
    }
  }
}

dependencies {
    implementation(project(":ui-icons"))
    implementation(project(":core-foundation"))
    implementation(project(":core-controller"))
    implementation(project(":core-automation"))
    implementation(project(":core-link"))
    implementation(project(":data"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.play.services.wearable)
    implementation(libs.androidx.wear.tiles)
    implementation(libs.androidx.wear.protolayout)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.androidx.concurrent.futures.ktx)
    implementation(libs.guava.listenablefuture)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
