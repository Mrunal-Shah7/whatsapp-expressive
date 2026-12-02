package com.xenostar.zapfast.core.testing

/** The looks a screenshot is recorded in (spec 005, "Screenshot tests"); the suffix ends the image's file name. */
enum class Variant(val suffix: String) {
    Dark("dark"),
    Light("light"),
    Amoled("amoled"),
    DarkLargeFont("dark-font200"),
    DarkRtl("dark-rtl")
}
