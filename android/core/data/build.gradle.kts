plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.core.data"
}

dependencies {
    implementation(project(":core:bridge"))
    implementation(project(":core:model"))
}
