plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "hk.michi.preview"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.kaionmantatoolo.michi.auto"
        minSdk = 28
        targetSdk = 35
        versionCode = 6
        versionName = "0.0.6"
    }
    sourceSets["main"].assets.srcDir("../app/src/main/assets")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("com.google.android.material:material:1.14.0-rc01")
    implementation("androidx.car.app:app:1.7.0")
    implementation("androidx.car.app:app-projected:1.7.0")
    implementation("androidx.lifecycle:lifecycle-common-java8:2.8.7")
    testImplementation("junit:junit:4.13.2")
}
