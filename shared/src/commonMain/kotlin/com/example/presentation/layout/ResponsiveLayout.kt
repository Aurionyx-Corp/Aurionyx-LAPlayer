package com.example.presentation.layout

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowWidthSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

object LiquidSpacing {
    val Grid1: Dp = 8.dp
    val Grid2: Dp = 16.dp
    val Grid3: Dp = 24.dp
    val Grid4: Dp = 32.dp
    val TouchTargetMin: Dp = 48.dp
    val MaxReadableContentWidth: Dp = 640.dp
    val MaxStudioPanelWidth: Dp = 960.dp
}

fun classifyWindowWidth(maxWidth: Dp): WindowWidthSizeClass = when {
    maxWidth < 600.dp -> WindowWidthSizeClass.COMPACT
    maxWidth < 840.dp -> WindowWidthSizeClass.MEDIUM
    else -> WindowWidthSizeClass.EXPANDED
}
