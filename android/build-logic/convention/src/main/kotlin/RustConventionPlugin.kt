import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Exec

/**
 * Registers `buildRustCore` (TRD §9.2): runs `scripts/wsl-build-core.ps1` on Windows or `scripts/build-core.sh`
 * on Linux and macOS. Not wired into `preBuild` yet; build-order item 3 does that, with input hashing, once the
 * app loads the library.
 */
class RustConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val repo = rootProject.projectDir.parentFile
            tasks.register("buildRustCore", Exec::class.java) {
                group = "build"
                description = "Builds libzapfast_ffi.so for arm64-v8a and x86_64 into core/bridge jniLibs."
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
        }
    }
}
