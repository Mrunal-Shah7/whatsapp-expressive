plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.compose)
}

android {
    namespace = "com.xenostar.zapfast.core.designsystem"
}

dependencies {
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // Only theme/VividScheme.kt uses it (change 024).
    implementation(libs.material.color.utilities)
    // For the content icons (change 016): the model is plain Kotlin.
    implementation(project(":core:model"))
}
