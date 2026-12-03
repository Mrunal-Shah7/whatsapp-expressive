// The connection service (TRD §7.2, change 006): owns the core's lifecycle, keeps the connection alive, reconnects on
// network changes, and shows the connection's state. It may call core:bridge directly (TRD §6.2 rule 2).

plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.hilt)
}

android {
    namespace = "com.xenostar.zapfast.service"
}

dependencies {
    implementation(project(":core:bridge"))
    implementation(project(":core:data"))
    implementation(project(":core:model"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    // core:testing exports Compose test libraries whose versions come from the Compose BOM (change 005).
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(project(":core:testing"))

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
