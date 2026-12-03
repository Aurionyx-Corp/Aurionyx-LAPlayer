package com.example.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppDestination
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.localization.AppStrings
import com.example.presentation.platform.platformHighTierDockBlur
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

data class BottomNavItem(
    val destination: AppDestination,
    val title: String,
    val icon: ImageVector,
    val testTag: String
)

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f
    )
}

@Composable
fun LiquidBottomNavigation(
    currentDestination: AppDestination,
    onDestinationSelected: (AppDestination) -> Unit,
    strings: AppStrings,
    advancedModeEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val navItems = remember(strings, advancedModeEnabled) {
        if (advancedModeEnabled) {
            listOf(
                BottomNavItem(
                    destination = AppDestination.LIBRARY,
                    title = strings.audioTab,
                    icon = Icons.Default.MusicNote,
                    testTag = "nav_audio_btn"
                ),
                BottomNavItem(
                    destination = AppDestination.VIDEO,
                    title = strings.videoTab,
                    icon = Icons.Default.Movie,
                    testTag = "nav_video_btn"
                ),
                BottomNavItem(
                    destination = AppDestination.RADIO,
                    title = strings.radio,
                    icon = Icons.Default.Radio,
                    testTag = "nav_radio_btn"
                ),
                BottomNavItem(
                    destination = AppDestination.SETTINGS,
                    title = strings.settings,
                    icon = Icons.Default.Settings,
                    testTag = "nav_settings_btn"
                )
            )
        } else {
            listOf(
                BottomNavItem(
                    destination = AppDestination.LIBRARY,
                    title = strings.audioTab,
                    icon = Icons.Default.MusicNote,
                    testTag = "nav_audio_btn"
                ),
                BottomNavItem(
                    destination = AppDestination.SETTINGS,
                    title = strings.settings,
                    icon = Icons.Default.Settings,
                    testTag = "nav_settings_btn"
                )
            )
        }
    }

    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    var totalHeightPx by remember { mutableFloatStateOf(0f) }

    val padXPx = with(density) { 8.dp.toPx() }
    val contentWidthPx = (totalWidthPx - 2 * padXPx).coerceAtLeast(1f)
    val tabWidthPx = contentWidthPx / navItems.size.toFloat()

    val bubbleCenterX = remember { Animatable(0f) }
    val bubbleStretch = remember { Animatable(1f) }
    var isInitialized by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var pressedTabIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(currentDestination, totalWidthPx, advancedModeEnabled) {
        if (totalWidthPx > 0f && tabWidthPx > 0f) {
            val targetIndex = navItems.indexOfFirst { it.destination == currentDestination }
                .coerceAtLeast(0)
            val targetX = padXPx + (targetIndex + 0.5f) * tabWidthPx

            if (!isInitialized) {
                bubbleCenterX.snapTo(targetX)
                isInitialized = true
            } else if (!isDragging && abs(bubbleCenterX.value - targetX) > 1f) {
                val distance = targetX - bubbleCenterX.value
                val jumpMagnitude = (abs(distance) / tabWidthPx).coerceIn(0.45f, 2.2f)

                launch {
                    bubbleCenterX.animateTo(
                        targetValue = targetX,
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }

                launch {
                    val peakStretch = 1f + 0.28f * jumpMagnitude
                    bubbleStretch.animateTo(
                        targetValue = peakStretch,
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                    bubbleStretch.animateTo(
                        targetValue = 1.0f,
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val dockShape = RoundedCornerShape(32.dp)
        val dockSubtleBorder = BorderStroke(
            1.dp,
            Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f)
        )

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(dockShape)
                .onSizeChanged { size ->
                    totalWidthPx = size.width.toFloat()
                    totalHeightPx = size.height.toFloat()
                }
                .pointerInput(navItems, totalWidthPx) {
                    if (totalWidthPx <= 0f) return@pointerInput
                    val minX = padXPx + 0.35f * tabWidthPx
                    val maxX = padXPx + (navItems.size - 0.35f) * tabWidthPx

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressedTabIndex = navItems.indices.minByOrNull { idx ->
                            abs(padXPx + (idx + 0.5f) * tabWidthPx - down.position.x)
                        } ?: -1
                        var hasDragged = false
                        var dragAccumulator = 0f
                        val touchSlop = viewConfiguration.touchSlop

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break

                                if (!change.pressed) {
                                    pressedTabIndex = -1
                                    if (hasDragged) {
                                        isDragging = false
                                        val nearestIndex = navItems.indices.minByOrNull { idx ->
                                            abs(padXPx + (idx + 0.5f) * tabWidthPx - bubbleCenterX.value)
                                        } ?: 0
                                        val targetDest = navItems[nearestIndex].destination
                                        val targetX = padXPx + (nearestIndex + 0.5f) * tabWidthPx

                                        onDestinationSelected(targetDest)

                                        coroutineScope.launch {
                                            launch {
                                                bubbleCenterX.animateTo(
                                                    targetValue = targetX,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.8f,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                            launch {
                                                bubbleStretch.animateTo(
                                                    targetValue = 1.0f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.8f,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    } else {
                                        val tapX = change.position.x
                                        val tappedIndex = navItems.indices.minByOrNull { idx ->
                                            abs(padXPx + (idx + 0.5f) * tabWidthPx - tapX)
                                        } ?: 0
                                        onDestinationSelected(navItems[tappedIndex].destination)
                                    }
                                    break
                                }

                                val deltaX = change.position.x - change.previousPosition.x
                                dragAccumulator += deltaX

                                if (!hasDragged && abs(dragAccumulator) > touchSlop) {
                                    hasDragged = true
                                    isDragging = true
                                    pressedTabIndex = -1
                                }

                                if (hasDragged) {
                                    change.consume()
                                    val nextX = (bubbleCenterX.value + deltaX).coerceIn(minX, maxX)
                                    coroutineScope.launch {
                                        bubbleCenterX.snapTo(nextX)
                                    }
                                    val dynamicDragStretch = 1f + (abs(deltaX) / 10f).coerceIn(0f, 0.28f)
                                    coroutineScope.launch {
                                        bubbleStretch.snapTo(dynamicDragStretch)
                                    }
                                }
                            }
                        } finally {
                            pressedTabIndex = -1
                            isDragging = false
                        }
                    }
                },
            shape = dockShape,
            elevation = 16.dp,
            backgroundColor = colors.surfaceGlass.copy(alpha = if (colors.isDark) 0.80f else 0.90f),
            border = dockSubtleBorder
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .platformHighTierDockBlur(perfProfile.tier == DevicePerformanceTier.HIGH)
            )

            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                if (totalWidthPx <= 0f || !isInitialized) return@Canvas

                val baseBubbleWidth = tabWidthPx - 6.dp.toPx()
                val baseBubbleHeight = 48.dp.toPx()

                val rawVelocity = bubbleCenterX.velocity
                val velocitySpeed = abs(rawVelocity)
                val velocityStretch = (velocitySpeed / 1900f).coerceIn(0f, 0.44f)
                val mercuryLean = (rawVelocity / 2200f).coerceIn(-0.42f, 0.42f)

                val effectiveStretchX = (bubbleStretch.value + velocityStretch).coerceIn(0.76f, 1.92f)
                val effectiveSquashY = (1f / sqrt(effectiveStretchX)).coerceIn(0.68f, 1.32f)

                val curW = baseBubbleWidth * effectiveStretchX
                val curH = baseBubbleHeight * effectiveSquashY
                val cx = bubbleCenterX.value
                val cy = totalHeightPx / 2f

                val hw = curW / 2f
                val hh = curH / 2f

                val refractionPath = buildMercuryBezierPath(cx, cy, hw * 1.06f, hh * 1.06f, mercuryLean * 0.9f)
                val mercuryPath = buildMercuryBezierPath(cx, cy, hw, hh, mercuryLean)
                val glowPath = buildMercuryBezierPath(
                    cx = cx,
                    cy = cy,
                    hw = hw + 7.dp.toPx(),
                    hh = hh + 5.dp.toPx(),
                    lean = mercuryLean * 0.75f
                )

                drawPath(
                    path = refractionPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.42f),
                            colors.primary.copy(alpha = if (colors.isDark) 0.14f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(cx + hw * mercuryLean * 0.2f, cy),
                        radius = hw * 1.12f
                    )
                )

                drawPath(
                    path = glowPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.16f),
                            Color.White.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = (hw + 8.dp.toPx()) * 1.2f
                    )
                )

                val bodyBrush = Brush.linearGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = if (colors.isDark) 0.28f else 0.20f),
                        Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.34f),
                        colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.14f)
                    ),
                    start = Offset(cx - hw, cy - hh),
                    end = Offset(cx + hw, cy + hh)
                )
                drawPath(
                    path = mercuryPath,
                    brush = bodyBrush
                )

                drawPath(
                    path = mercuryPath,
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.20f else 0.38f),
                            Color.Transparent
                        ),
                        center = Offset(cx + hw * mercuryLean * 0.18f, cy - hh * 0.25f),
                        radius = hw * 0.85f
                    )
                )

                val highlightW = curW * 0.68f
                val highlightH = curH * 0.24f
                val highlightTop = cy - hh + 3.dp.toPx()
                val lensPath = buildMercuryBezierPath(
                    cx = cx + hw * mercuryLean * 0.12f,
                    cy = highlightTop + highlightH / 2f,
                    hw = highlightW / 2f,
                    hh = highlightH / 2f,
                    lean = mercuryLean * 0.6f
                )
                drawPath(
                    path = lensPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.42f else 0.68f),
                            Color.White.copy(alpha = 0.02f)
                        ),
                        startY = highlightTop,
                        endY = highlightTop + highlightH
                    )
                )

                val borderBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (colors.isDark) 0.42f else 0.80f),
                        Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.30f)
                    ),
                    startY = cy - hh,
                    endY = cy + hh
                )
                drawPath(
                    path = mercuryPath,
                    brush = borderBrush,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEachIndexed { index, item ->
                    val tabCenterX = padXPx + (index + 0.5f) * tabWidthPx
                    val dist = abs(tabCenterX - bubbleCenterX.value)
                    val proximity = if (tabWidthPx > 0f) {
                        (1f - (dist / tabWidthPx)).coerceIn(0f, 1f)
                    } else {
                        if (currentDestination == item.destination) 1f else 0f
                    }

                    val targetScale = if (pressedTabIndex == index) 0.95f else (0.96f + 0.08f * proximity)
                    val itemScale by animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                        label = "nav_tab_scale_$index"
                    )
                    val textColor = lerpColor(
                        start = colors.textSecondary.copy(alpha = 0.78f),
                        end = colors.primary,
                        fraction = proximity
                    )
                    val isItemActive = proximity > 0.5f

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag(item.testTag)
                            .semantics {
                                role = Role.Tab
                                onClick {
                                    onDestinationSelected(item.destination)
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (navItems.size > 2) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                                    .scale(itemScale)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = textColor,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isItemActive) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        lineHeight = 11.sp,
                                        color = textColor
                                    ),
                                    softWrap = false,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp)
                                    .scale(itemScale)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = textColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isItemActive) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildMercuryBezierPath(
    cx: Float,
    cy: Float,
    hw: Float,
    hh: Float,
    lean: Float
): Path {
    val l = lean.coerceIn(-0.45f, 0.45f)
    val absL = abs(l)
    val dir = if (l >= 0f) 1f else -1f

    val rightExt = if (dir > 0f) hw * (1f + absL * 0.24f) else hw * (1f - absL * 0.12f)
    val leftExt = if (dir < 0f) hw * (1f + absL * 0.24f) else hw * (1f - absL * 0.12f)

    val rightHandleY = hh * (0.94f - (if (dir > 0f) absL * 0.22f else -absL * 0.06f))
    val leftHandleY = hh * (0.94f - (if (dir < 0f) absL * 0.22f else -absL * 0.06f))

    val leftX = cx - leftExt
    val rightX = cx + rightExt
    val topY = cy - hh
    val botY = cy + hh

    val topControlRightX = cx + rightExt * 0.62f
    val topControlLeftX = cx - leftExt * 0.62f

    return Path().apply {
        moveTo(cx, topY)
        cubicTo(
            topControlRightX, topY,
            rightX, cy - rightHandleY,
            rightX, cy
        )
        cubicTo(
            rightX, cy + rightHandleY,
            topControlRightX, botY,
            cx, botY
        )
        cubicTo(
            topControlLeftX, botY,
            leftX, cy + leftHandleY,
            leftX, cy
        )
        cubicTo(
            leftX, cy - leftHandleY,
            topControlLeftX, topY,
            cx, topY
        )
        close()
    }
}
