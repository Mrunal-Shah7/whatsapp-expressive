plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.core.media"
}

dependencies {
    implementation(project(":core:bridge"))
    implementation(project(":core:model"))
}
