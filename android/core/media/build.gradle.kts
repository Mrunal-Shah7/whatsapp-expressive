// Makes picked photos, videos and documents ready to send (change 028). Android's own decoders, and Media3 for video.

plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.hilt)
}

android {
    namespace = "com.xenostar.zapfast.core.media"
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.effect)
    implementation(libs.androidx.media3.transformer)

    testImplementation(libs.junit4)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.exifinterface)
    androidTestImplementation(libs.androidx.heifwriter)
}
