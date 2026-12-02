// Test doubles shared by the modules' tests (TRD §10): the fake core and the offline check. Never in the app.

plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.core.testing"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:bridge"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.junit4)
}
