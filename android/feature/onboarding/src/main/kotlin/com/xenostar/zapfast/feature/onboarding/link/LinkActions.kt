package com.xenostar.zapfast.feature.onboarding.link

/** The Link screen's actions. */
// One callback per control the screen has; grouping them further would only move the list.
@Suppress("LongParameterList")
class LinkActions(
    val onBack: () -> Unit = {},
    val onTab: (LinkTab) -> Unit = {},
    val onCountry: (Country) -> Unit = {},
    val onOtherCode: (String) -> Unit = {},
    val onNumber: (String) -> Unit = {},
    val onGetCode: () -> Unit = {},
    val onCopy: (String) -> Unit = {}
)
