import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion

/** SDK levels and Java target shared by every Android module (TRD T-18, PRD D-04). */
internal object ZapFastSdk {
    // TRD T-18, decided by the scaffold (TR-002): Compose 1.13 (BOM 2026.11.01) requires compiling against 37.1.
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 1
    const val MIN_SDK = 31
    const val TARGET_SDK = 37
}

internal fun CommonExtension.configureAndroidCommon() {
    compileSdk {
        version = release(ZapFastSdk.COMPILE_SDK) { minorApiLevel = ZapFastSdk.COMPILE_SDK_MINOR }
    }
    defaultConfig.minSdk = ZapFastSdk.MIN_SDK
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    compileOptions.sourceCompatibility = JavaVersion.VERSION_17
    compileOptions.targetCompatibility = JavaVersion.VERSION_17
}
