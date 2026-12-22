plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.example.core.controller"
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
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    api(project(":core-foundation"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
