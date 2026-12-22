// The design's sample chats and conversations (DESIGN §12): made-up names and words, never real chats. Tests get them
// through core:testing; the debug app's sample host uses them directly (change 023). No test library belongs here.
plugins {
    alias(libs.plugins.zapfast.android.library)
}

android {
    namespace = "com.xenostar.zapfast.core.samples"
}

dependencies {
    implementation(project(":core:model"))
    api(project(":core:data"))
}
