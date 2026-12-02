plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
    alias(libs.plugins.roborazzi) apply false
}

// Formatting: ktlint through Spotless, for Kotlin sources and Gradle Kotlin scripts (TRD §6.1).
spotless {
    val ktlintVersion = libs.versions.ktlint.get()
    kotlin {
        target("**/*.kt")
        // Generated UniFFI bindings (TRD §5.6) are not ours to format.
        targetExclude("**/build/**", "**/src/main/uniffi/**")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
    }
}

// Static analysis: detekt on every module with Kotlin sources.
val detektKotlin = libs.versions.detektKotlin.get()
allprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")
    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.files("config/detekt/detekt.yml"))
        source.setFrom(files("src/main/kotlin", "src/debug/kotlin", "src/test/kotlin", "src/androidTest/kotlin"))
    }
    // Generated Kotlin (design-system colours and icons, change 005) is not ours to lint.
    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
        exclude("**/generated/**")
    }
    // detekt 1.23.8 runs its own Kotlin 2.0.21 compiler; keep the project's newer Kotlin off its classpath.
    configurations.matching { it.name == "detekt" }.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") useVersion(detektKotlin)
        }
    }
}

// Only core:designsystem may use Material 3's experimental Expressive APIs (PRD R-7, DESIGN §1.3 rule 7, spec 005).
// A text check rather than detekt's ForbiddenImport, so a fully qualified opt-in or a compiler flag is caught too.
val androidRoot: File = projectDir
val expressiveOptInCheck =
    tasks.register("expressiveOptInCheck") {
        val sources =
            fileTree(androidRoot) {
                include("**/src/**/*.kt", "**/*.gradle.kts")
                exclude("**/build/**", "core/designsystem/**", "build.gradle.kts")
            }
        inputs.files(sources)
        val forbidden =
            Regex(
                """(?<![A-Za-z0-9_])(ExperimentalMaterial3ExpressiveApi|MaterialShapes|LoadingIndicator\w*|""" +
                    """ContainedLoadingIndicator\w*)\b|material3\.toShape"""
            )
        doLast {
            val hits = sources.files.filter { forbidden.containsMatchIn(it.readText()) }
            if (hits.isNotEmpty()) {
                throw GradleException(
                    "Only core:designsystem may use the experimental Expressive APIs; found in: " +
                        hits.joinToString { it.relativeTo(androidRoot).path }
                )
            }
        }
    }
tasks.named("detekt") { dependsOn(expressiveOptInCheck) }
