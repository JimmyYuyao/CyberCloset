plugins {
    id("com.android.application")
    kotlin("android")
    id("com.google.devtools.ksp")
}

val kuiklyVersion: String by project

android {
    namespace = "com.wardrobe.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.wardrobe.app"
        minSdk = 23
        targetSdk = 34
        versionCode = 12
        versionName = "0.7.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.getByName("androidTest").assets.srcDir("schemas")
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared"))
    implementation("com.tencent.kuikly-open:core-render-android:$kuiklyVersion")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("com.ibm.icu:icu4j:76.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test:runner:1.5.2")
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }
