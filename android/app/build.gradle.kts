plugins {
    alias(libs.plugins.zapfast.android.application)
    alias(libs.plugins.zapfast.android.compose)
    alias(libs.plugins.zapfast.android.hilt)
}

// The core submodule's commit (TRD §9.3), read from the gitlink so it works without the submodule checked out.
val coreCommit =
    providers
        .exec {
            workingDir = rootProject.projectDir.parentFile
            commandLine("git", "rev-parse", "HEAD:core/zapfast")
            isIgnoreExitValue = true
        }.standardOutput.asText
        .map { it.trim() }
        .map { if (Regex("^[0-9a-f]{40}$").matches(it)) it else "unknown" }

android {
    namespace = "com.xenostar.zapfast"

    defaultConfig {
        // Permanent once installed (PRD D-02). ApplicationIdTest fails if this ever differs from
        // Product.APPLICATION_ID in core:model.
        applicationId = "com.xenostar.zapfast"
        // From the release tag (change 008): release.yml passes both; any other build is 0.0.0-dev, code 1.
        versionCode = providers.gradleProperty("zapfast.versionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("zapfast.versionName").orNull ?: "0.0.0-dev"
        buildConfigField("String", "CORE_COMMIT", "\"${coreCommit.get()}\"")
    }

    buildTypes {
        // Debug keeps both ABIs the project builds (TRD §9.3); the filter drops JNA's other four.
        debug {
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        // Unsigned here: scripts/release-sign.sh signs it after the build, so the key is never a build input.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            ndk { abiFilters += "arm64-v8a" }
        }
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
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.coroutines.android)
    // Coil's loader, set up by the application (change 019).
    implementation(libs.coil.compose)

    // The sample host's made-up chats (change 023); debug builds only.
    debugImplementation(project(":core:samples"))

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    // core:testing exports Compose test libraries whose versions come from the Compose BOM (change 005).
    testImplementation(platform(libs.androidx.compose.bom))
}
