import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Exec

/**
 * For `core:bridge` (TRD §9.2). Registers `buildRustCore`, which runs `scripts/wsl-build-core.ps1` on Windows or
 * `scripts/build-core.sh` on Linux and macOS, and stays manual: CI's `android` job has no WSL or NDK and takes the
 * library and bindings from the `rust` job (change 004). `checkCoreBuilt` runs before every build instead and stops
 * it with a clear message when the library or the bindings are missing.
 */
class RustConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val repo = rootProject.projectDir.parentFile
            tasks.register("buildRustCore", Exec::class.java) {
                group = "build"
                description = "Builds libzapfast_ffi.so (arm64-v8a, x86_64) and its Kotlin bindings into core/bridge."
                workingDir = repo
                if (System.getProperty("os.name").startsWith("Windows")) {
                    commandLine(
                        "powershell",
                        "-NoProfile",
                        "-ExecutionPolicy",
                        "Bypass",
                        "-File",
                        "scripts/wsl-build-core.ps1",
                        "-WithX86"
                    )
                } else {
                    commandLine("bash", "scripts/build-core.sh", "--with-x86")
                }
            }

            val jniLibs = file("src/main/jniLibs")
            val bindings = file("src/main/uniffi")
            val checkCoreBuilt =
                tasks.register("checkCoreBuilt") {
                    group = "verification"
                    description = "Fails when the core library or its Kotlin bindings have not been built."
                    doLast {
                        val missing =
                            listOf(jniLibs, bindings).filter { dir -> dir.walkTopDown().none { it.isFile } }
                        if (missing.isNotEmpty()) {
                            throw GradleException(
                                "The core is not built. Run .\\scripts\\wsl-build-core.ps1 -WithX86 (WSL) first."
                            )
                        }
                    }
                }
            tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(checkCoreBuilt) }
        }
    }
}
