# R8 rules for the app's release build (change 008, TRD §9.3). JNA finds its classes, the structures and the
# callbacks by reflection, and the UniFFI bindings are called through JNA by name.
# JNA names AWT classes, which Android does not have.
-dontwarn java.awt.**
# PROBE (AC-5): keep rules removed on purpose; reverted in the next commit.
