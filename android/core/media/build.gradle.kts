// Makes picked photos, videos and documents ready to send (change 028), with Android's own decoders and Media3 for
// video; records and plays voice notes (change 029).

plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.android.hilt)
}

android {
    namespace = "com.xenostar.zapfast.core.media"
    // The notification's words and icon.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.effect)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.transformer)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.exifinterface)
    androidTestImplementation(libs.androidx.heifwriter)
}
