// The media viewer and video player (change 019): photos zoomed, GIFs looped, videos with their controls.
plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.compose)
    alias(libs.plugins.zapfast.android.hilt)
}

android {
    namespace = "com.xenostar.zapfast.feature.mediaviewer"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:data"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui.compose)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    // core:testing exports Compose test libraries whose versions come from the Compose BOM (change 005).
    testImplementation(platform(libs.androidx.compose.bom))
}
