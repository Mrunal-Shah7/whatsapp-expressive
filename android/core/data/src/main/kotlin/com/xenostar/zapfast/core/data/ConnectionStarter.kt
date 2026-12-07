package com.xenostar.zapfast.core.data

/** Starts the connection service for a screen that needs the core (change 007); the app module implements it. */
fun interface ConnectionStarter {
    fun startForScreen()
}
