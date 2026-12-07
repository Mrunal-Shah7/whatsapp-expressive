// The Rust bridge (TRD §5): libzapfast_ffi.so in src/main/jniLibs and its UniFFI bindings in src/main/uniffi, both
// built by scripts/build-core.sh and git-ignored; CoreBridge and the Keystore key store. Only core:data, service
// and core:media use it (TRD §6.2).

plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.hilt)
    alias(libs.plugins.zapfast.rust)
}

android {
    namespace = "com.xenostar.zapfast.core.bridge"
    // R8 keep rules for JNA and the UniFFI bindings, applied to the app's release build (change 008).
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
    sourceSets {
        getByName("main") {
            kotlin.directories.add("src/main/uniffi")
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.jna) { artifact { type = "aar" } }
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
