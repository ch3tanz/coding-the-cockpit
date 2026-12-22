plugins {
    id("com.android.application")
}

android {
    namespace = "com.ch3tanz.cockpitlab"
    compileSdk = 36

    // The car library ships with the SDK platform; this puts android.car.* on the compile classpath.
    useLibrary("android.car")

    defaultConfig {
        applicationId = "com.ch3tanz.cockpitlab"
        minSdk = 35
        targetSdk = 36
        // The episode that last changed the app: bump both when an episode adds a screen or a row.
        versionCode = 12
        versionName = "EP 12"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.13.0")
}
