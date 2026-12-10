plugins { id("com.android.application") }

android {
    namespace = "com.mason.maremote"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mason.maremote"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.car.app:app:1.7.0")
}
