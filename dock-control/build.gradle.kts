plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.dock.control"
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        applicationId = "com.dock.control"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

// Skip standalone companion release builds during unflavored root bundleRelease (Play publishing
// only uploads :app). Explicit :dock-control:* or IDE sync requests still keep all variants enabled.
androidComponents {
    val requestedTasks = gradle.startParameter.taskNames
    val explicitCompanionOrSync =
        requestedTasks.isEmpty() ||
            requestedTasks.any {
                it.contains("dock-control", ignoreCase = true) ||
                    it.endsWith("tasks", ignoreCase = true)
            }
    beforeVariants { variantBuilder ->
        if (variantBuilder.buildType == "release" && !explicitCompanionOrSync) {
            variantBuilder.enable = false
        }
    }
}

val copyDockControlDebugApk = tasks.register<Copy>("copyDockControlDebugApk") {
    dependsOn("packageDebug")
    from(layout.buildDirectory.file("outputs/apk/debug/dock-control-debug.apk"))
    into(rootProject.layout.projectDirectory.dir(".build-outputs"))
    rename { "dock-control-debug.apk" }
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    dependsOn(copyDockControlDebugApk)
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":ui-icons"))
    implementation(project(":core-foundation"))
    implementation(project(":core-controller"))
    implementation(project(":core-link"))
    implementation(project(":core-automation"))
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
    implementation(libs.kotlinx.coroutines.android)
}
