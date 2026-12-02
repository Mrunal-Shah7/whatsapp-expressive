plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.hilt)
}

android {
    namespace = "com.xenostar.zapfast.core.data"
}

dependencies {
    implementation(project(":core:bridge"))
    api(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(project(":core:testing"))
}
