plugins {
    alias(libs.plugins.zapfast.android.application)
    alias(libs.plugins.zapfast.android.compose)
    alias(libs.plugins.zapfast.android.hilt)
}

android {
    namespace = "com.xenostar.zapfast"

    defaultConfig {
        // Permanent once installed (PRD D-02). ApplicationIdTest fails if this ever differs from
        // Product.APPLICATION_ID in core:model.
        applicationId = "com.xenostar.zapfast"
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:data"))
    implementation(project(":service"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:chats"))
    implementation(project(":feature:conversation"))
    implementation(project(":feature:chatinfo"))
    implementation(project(":feature:mediaviewer"))
    implementation(project(":feature:updates"))
    implementation(project(":feature:calls"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:share"))
    implementation(project(":feature:lock"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
}
