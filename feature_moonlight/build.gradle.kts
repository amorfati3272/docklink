plugins {
    alias(libs.plugins.android.dynamic.feature)
}

android {
    namespace = "com.example.feature.moonlight"
    compileSdk { version = release(37) { minorApiLevel = 0 } }

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":app"))
    implementation(libs.androidx.core.ktx)
}
