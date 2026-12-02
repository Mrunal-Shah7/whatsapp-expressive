plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.compose)
}

android {
    namespace = "com.xenostar.zapfast.core.testing"
}

// Shared test fixtures: the screenshot helper and the Robolectric settings every module's tests use (change 005).
dependencies {
    implementation(project(":core:model"))
    api(project(":core:designsystem"))
    api(libs.roborazzi.asProvider())
    api(libs.roborazzi.compose)
    api(libs.robolectric)
    api(libs.androidx.compose.ui.test.junit4)
    api(libs.androidx.test.ext.junit)
    api(libs.junit4)
}
