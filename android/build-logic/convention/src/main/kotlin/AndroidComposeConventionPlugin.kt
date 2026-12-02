import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType

/**
 * Jetpack Compose for an app or library module: the Compose compiler plugin and the BOM (TRD T-06), and screenshot
 * tests with Roborazzi on Robolectric for every such module (change 005): a test needs only `core:testing`'s helper.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("io.github.takahirom.roborazzi")
            extensions.getByType(CommonExtension::class.java).apply {
                buildFeatures.compose = true
                testOptions.unitTests.isIncludeAndroidResources = true
            }
            // Robolectric draws with the real Android graphics stack, so the images match a device's.
            val snapshots = fileTree("src/test/snapshots")
            tasks.withType<Test>().configureEach {
                systemProperty("robolectric.graphicsMode", "NATIVE")
                systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                // The tests compare against these images: a changed image must rerun them, not reuse a cached pass.
                inputs.files(snapshots).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("snapshots")
            }

            val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
            dependencies {
                val bom = platform(libs.findLibrary("androidx-compose-bom").get())
                add("implementation", bom)
                add("implementation", libs.findLibrary("androidx-compose-ui").get())
                add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
                add("implementation", libs.findLibrary("androidx-compose-material3").get())
                add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())
                // The activity that Compose UI tests host their content in.
                add("debugImplementation", libs.findLibrary("androidx-compose-ui-test-manifest").get())
                if (path != ":core:testing") add("testImplementation", project(":core:testing"))
            }
        }
    }
}
