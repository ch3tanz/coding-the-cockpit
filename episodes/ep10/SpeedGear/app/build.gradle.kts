plugins {
    id("com.android.application")
}

android {
    namespace = "com.ch3tanz.speedgear"
    compileSdk = 36

    // The car library ships with the SDK platform; this puts android.car.* on the compile classpath.
    useLibrary("android.car")

    defaultConfig {
        applicationId = "com.ch3tanz.speedgear"
        minSdk = 35
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.13.0")
}
