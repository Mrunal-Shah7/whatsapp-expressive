package com.xenostar.zapfast.core.model

/** Facts about the product itself that every layer may read. Domain models join this module from item 3 on. */
object Product {
    /** The application ID, permanent once installed (PRD D-02). */
    const val APPLICATION_ID: String = "com.xenostar.zapfast"
}
