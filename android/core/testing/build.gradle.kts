plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.core.testing"
}

dependencies {
    implementation(project(":core:model"))
}
