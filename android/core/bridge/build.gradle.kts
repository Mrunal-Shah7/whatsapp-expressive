// The Rust bridge: libzapfast_ffi.so in src/main/jniLibs (built by `buildRustCore`, git-ignored) and, from
// build-order item 3, the UniFFI bindings and CoreBridge. Only core:data, service and core:media use it (TRD §6.2).

plugins {
    alias(libs.plugins.zapfast.android.library)
    alias(libs.plugins.zapfast.rust)
}

android {
    namespace = "com.xenostar.zapfast.core.bridge"
}
