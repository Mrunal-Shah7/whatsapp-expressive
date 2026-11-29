plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.service"
}

dependencies {
    implementation(project(":core:bridge"))
    implementation(project(":core:data"))
    implementation(project(":core:model"))
}
