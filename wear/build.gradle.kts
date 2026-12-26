plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.wear"
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        minSdk = 26
        targetSdk = 37
        versionCode = 10033
        versionName = "33.0"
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
            isCrunchPngs = false
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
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
    }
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

// Keep :wear's googlePlay debug flavor enabled on unflavored root debug builds so Wear OS debug
// APKs stay paired with phone builds, while skipping :wear release bundles during unflavored root
// bundleRelease (Play publishing uploads :app only). Explicit :wear:* or github* CI requests keep
// all requested variants enabled.
androidComponents {
  val requestedTasks = gradle.startParameter.taskNames
  val githubRequested =
    requestedTasks.isEmpty() ||
      requestedTasks.any {
        it.contains("github", ignoreCase = true) ||
          it.endsWith("tasks", ignoreCase = true)
      }
  val explicitWearRelease =
    requestedTasks.isEmpty() ||
      requestedTasks.any {
        it.contains("wear", ignoreCase = true) ||
          it.contains("github", ignoreCase = true) ||
          it.endsWith("tasks", ignoreCase = true)
      }
  beforeVariants { variantBuilder ->
    if (variantBuilder.flavorName == "github" && !githubRequested) {
      variantBuilder.enable = false
    }
    if (variantBuilder.buildType == "release" && !explicitWearRelease) {
      variantBuilder.enable = false
    }
  }
}

val copyWearGooglePlayReleaseBundle = tasks.register<Copy>("copyWearGooglePlayReleaseBundle") {
    dependsOn("signGooglePlayReleaseBundle")
    from(layout.buildDirectory.file("outputs/bundle/googlePlayRelease/wear-googlePlay-release.aab"))
    into(layout.buildDirectory.dir("outputs/bundle/release"))
    rename { "wear-release.aab" }
}

val copyWearGooglePlayReleaseBundleToBuildOutputs =
    tasks.register<Copy>("copyWearGooglePlayReleaseBundleToBuildOutputs") {
        dependsOn("signGooglePlayReleaseBundle")
        from(layout.buildDirectory.file("outputs/bundle/googlePlayRelease/wear-googlePlay-release.aab"))
        into(rootProject.layout.projectDirectory.dir(".build-outputs"))
        rename { "wear-release.aab" }
    }

tasks.matching { it.name == "bundleGooglePlayRelease" }.configureEach {
    dependsOn(copyWearGooglePlayReleaseBundle, copyWearGooglePlayReleaseBundleToBuildOutputs)
}

val copyWearGooglePlayDebugApk = tasks.register<Copy>("copyWearGooglePlayDebugApk") {
    dependsOn("packageGooglePlayDebug")
    from(layout.buildDirectory.file("outputs/apk/googlePlay/debug/wear-googlePlay-debug.apk"))
    into(layout.buildDirectory.dir("outputs/apk/debug"))
    rename { "wear-debug.apk" }
}

val copyWearGooglePlayDebugApkToBuildOutputs =
    tasks.register<Copy>("copyWearGooglePlayDebugApkToBuildOutputs") {
        dependsOn("packageGooglePlayDebug")
        from(layout.buildDirectory.file("outputs/apk/googlePlay/debug/wear-googlePlay-debug.apk"))
        into(rootProject.layout.projectDirectory.dir(".build-outputs"))
        rename { "wear-debug.apk" }
    }

tasks.matching { it.name == "assembleGooglePlayDebug" }.configureEach {
    dependsOn(copyWearGooglePlayDebugApk, copyWearGooglePlayDebugApkToBuildOutputs)
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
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
