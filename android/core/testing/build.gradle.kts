plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.compose)
}

android {
    namespace = "com.xenostar.zapfast.core.testing"
}

// Shared test fixtures for JVM tests: the screenshot helper and the Robolectric settings every module's tests use
// (change 005), and the fake core (change 006). Never in the app or an instrumented test APK.
dependencies {
    implementation(project(":core:model"))
    api(project(":core:designsystem"))
    api(project(":core:samples"))
    api(libs.roborazzi.asProvider())
    api(libs.roborazzi.compose)
    api(libs.robolectric)
    api(libs.androidx.compose.ui.test.junit4)
    api(libs.androidx.test.ext.junit)
    api(libs.junit4)
    implementation(project(":core:bridge"))
    implementation(project(":core:data"))
    implementation(project(":core:media"))
    implementation(libs.kotlinx.coroutines.android)
    api(libs.kotlinx.coroutines.test)
}
