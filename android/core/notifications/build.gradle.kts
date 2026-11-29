plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.core.notifications"
}

dependencies {
    implementation(project(":core:model"))
}
