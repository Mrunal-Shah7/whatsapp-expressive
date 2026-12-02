@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.xenostar.zapfast.core.designsystem.expressive

import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Material 3's shape-morphing loading indicator, still experimental, for screens (PRD R-7). */
@Composable
fun ZapLoadingIndicator(modifier: Modifier = Modifier, color: Color = LoadingIndicatorDefaults.indicatorColor) =
    LoadingIndicator(modifier = modifier, color = color)

/** The contained loading indicator (DESIGN §8: sync, link, the chat list's subtitle). */
@Composable
fun ZapContainedLoadingIndicator(
    modifier: Modifier = Modifier,
    containerColor: Color = LoadingIndicatorDefaults.containedContainerColor,
    indicatorColor: Color = LoadingIndicatorDefaults.containedIndicatorColor
) = ContainedLoadingIndicator(modifier = modifier, containerColor = containerColor, indicatorColor = indicatorColor)
