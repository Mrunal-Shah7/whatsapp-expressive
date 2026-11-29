plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.compose)
}

android {
    namespace = "com.xenostar.zapfast.feature.conversation"
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:data"))
}
