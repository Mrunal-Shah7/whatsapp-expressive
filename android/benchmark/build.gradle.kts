// Macrobenchmark and Baseline Profile generator (TRD §13). Empty until build-order item 30.
plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "com.xenostar.zapfast.benchmark"
    // Same as build-logic's ZapFastSdk (TRD T-18): Compose 1.13 needs 37.1.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 31
        targetSdk = 37
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    targetProjectPath = ":app"
}
