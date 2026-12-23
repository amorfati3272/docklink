plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.example.engine.moonlight"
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
    api(project(":core-controller"))
    api(project(":engine-steam"))
    testImplementation(libs.junit)
}
