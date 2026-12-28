plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.secrets)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.docklink.v7k2mx"
    minSdk = 24
    targetSdk = 37
    versionCode = 49
    versionName = "49.0"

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

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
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
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  bundle {
    abi {
      enableSplit = true
    }
    density {
      enableSplit = true
    }
    language {
      enableSplit = true
    }
  }
}

// Skip building the GitHub flavor during unflavored root tasks (such as AI Studio's assembleDebug /
// bundleRelease) so bundling only compiles and packages Google Play (com.aistudio.docklink.v7k2mx)
// instead of timing out building duplicate flavors. Explicit github* or IDE sync requests still
// keep all variants enabled.
androidComponents {
  val requestedTasks = gradle.startParameter.taskNames
  val enableGithubVariant =
    requestedTasks.isEmpty() ||
      requestedTasks.any {
        it.contains("github", ignoreCase = true) ||
          it.endsWith("tasks", ignoreCase = true)
      }
  beforeVariants { variantBuilder ->
    if (variantBuilder.flavorName == "github" && !enableGithubVariant) {
      variantBuilder.enable = false
    }
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

// Mirror the Google Play release AAB to the standard unflavored bundle path expected by publishing
// while preserving distribution product flavors and CI workflows.
val copyGooglePlayReleaseBundle = tasks.register<Copy>("copyGooglePlayReleaseBundle") {
  dependsOn("signGooglePlayReleaseBundle")
  from(layout.buildDirectory.file("outputs/bundle/googlePlayRelease/app-googlePlay-release.aab"))
  into(layout.buildDirectory.dir("outputs/bundle/release"))
  rename { "app-release.aab" }
}

val copyGooglePlayReleaseBundleToBuildOutputs =
  tasks.register("copyGooglePlayReleaseBundleToBuildOutputs") {
    dependsOn("signGooglePlayReleaseBundle")
    val sourceBundle =
      layout.buildDirectory.file("outputs/bundle/googlePlayRelease/app-googlePlay-release.aab")
    val destBundle = rootProject.layout.projectDirectory.file(".build-outputs/app-release.aab")
    inputs.file(sourceBundle)
    outputs.file(destBundle)
    doLast {
      val target = destBundle.asFile
      target.parentFile?.mkdirs()
      sourceBundle.get().asFile.copyTo(target, overwrite = true)
    }
  }

tasks.matching { it.name == "bundleGooglePlayRelease" }.configureEach {
  dependsOn(copyGooglePlayReleaseBundle, copyGooglePlayReleaseBundleToBuildOutputs)
}

// Mirror the Google Play debug APK to the standard unflavored debug paths expected by the preview
// emulator so it never falls back to a stale pre-flavor APK while preserving product flavors.
val copyGooglePlayDebugApk = tasks.register<Copy>("copyGooglePlayDebugApk") {
  dependsOn("packageGooglePlayDebug")
  from(layout.buildDirectory.file("outputs/apk/googlePlay/debug/app-googlePlay-debug.apk"))
  into(layout.buildDirectory.dir("outputs/apk/debug"))
  rename { "app-debug.apk" }
}

val copyGooglePlayDebugMetadata = tasks.register<Copy>("copyGooglePlayDebugMetadata") {
  dependsOn("packageGooglePlayDebug")
  from(layout.buildDirectory.file("outputs/apk/googlePlay/debug/output-metadata.json"))
  into(layout.buildDirectory.dir("outputs/apk/debug"))
  filter { line ->
    line
      .replace("\"outputFile\": \"app-googlePlay-debug.apk\"", "\"outputFile\": \"app-debug.apk\"")
      .replace("\"variantName\": \"googlePlayDebug\"", "\"variantName\": \"debug\"")
  }
}

val copyGooglePlayDebugApkToBuildOutputs =
  tasks.register<Copy>("copyGooglePlayDebugApkToBuildOutputs") {
    dependsOn("packageGooglePlayDebug")
    from(layout.buildDirectory.file("outputs/apk/googlePlay/debug/app-googlePlay-debug.apk"))
    into(rootProject.layout.projectDirectory.dir(".build-outputs"))
    rename { "app-debug.apk" }
  }

tasks.matching { it.name == "assembleGooglePlayDebug" }.configureEach {
  dependsOn(copyGooglePlayDebugApk, copyGooglePlayDebugMetadata, copyGooglePlayDebugApkToBuildOutputs)
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(project(":ui-icons"))
  implementation(project(":core-foundation"))
  implementation(project(":core-link"))
  implementation(project(":core-controller"))
  implementation(project(":core-automation"))
  implementation(project(":core-remote"))
  implementation(project(":data"))
  implementation(project(":engine-moonlight"))
  implementation(project(":engine-tailnet"))
  implementation(project(":engine-steam"))
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  // Replaced by local extracted icons under ui/icons/ (saves ~84 MB from R8 input):
  // implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  // Unused (no @Preview composables in app/src/main):
  // implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // Exported via api() from :data:
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  // Exported via api() from :data:
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  // Pulled transitively by kotlinx-coroutines-android:
  // implementation(libs.kotlinx.coroutines.core)
  // Required for Conscrypt.exportKeyingMaterial() in Android 11+ Wireless Debugging pairing.
  // Exported via api() from :core-foundation:
  // implementation(libs.conscrypt.android)
  // Replaced by lightweight built-in SelfSignedX509Generator:
  // implementation(libs.bouncycastle.bcpkix)
  // implementation(libs.bouncycastle.bcprov)
  // implementation(libs.shizuku.api)
  // implementation(libs.shizuku.provider)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  implementation(libs.play.services.nearby)
  implementation(libs.play.services.wearable)
  // Moved to :wear standalone application module:
  // implementation(libs.androidx.wear.tiles)
  // implementation(libs.androidx.wear.protolayout)
  // implementation(libs.androidx.wear.protolayout.material)
  // implementation(libs.androidx.wear.protolayout.expression)
  implementation(libs.androidx.wear.remote.interactions)
  // implementation(libs.androidx.concurrent.futures.ktx)
  // implementation(libs.guava.listenablefuture)
  implementation(libs.androidx.webkit)
  // Embedded directly inside :app (dynamic feature splits removed for faster builds):
  // implementation(libs.play.feature.delivery)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  // debugImplementation(libs.androidx.compose.ui.tooling)
  // KSP and Room compiler now live inside :data so UI edits skip KSP in :app.
  // "ksp"(libs.moshi.kotlin.codegen)
}
