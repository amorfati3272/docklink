plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}
android {
    namespace = "com.example.experimental.dock22"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.example.experimental.dock22"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
    }
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:${libs.versions.composeBom.get()}"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:${libs.versions.activityCompose.get()}")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation(libs.okhttp)
}
