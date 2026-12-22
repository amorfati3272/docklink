plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.example.core.link"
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
    api(project(":core-foundation"))
    implementation(libs.play.services.nearby)
    implementation(libs.play.services.wearable)
}
