# R8 rules for the app's release build (change 008, TRD §9.3). JNA finds its classes, the structures and the
# callbacks by reflection, and the UniFFI bindings are called through JNA by name.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-keep class uniffi.zapfast_ffi.** { *; }
# JNA names AWT classes, which Android does not have.
-dontwarn java.awt.**
