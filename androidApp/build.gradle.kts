plugins {
    id("com.android.application")
    kotlin("android")
}

val kuiklyVersion: String by project

android {
    namespace = "com.wardrobe.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.wardrobe.app"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation("com.tencent.kuikly-open:core-render-android:$kuiklyVersion")
}
