package com.example.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text as semanticsText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

suspend fun streamTypewriterCharacters(
    targetText: String,
    charDelayMs: Long = 24L,
    onRevealChar: (Char) -> Unit
) {
    val safeDelay = charDelayMs.coerceIn(20L, 30L)
    for (ch in targetText) {
        onRevealChar(ch)
        delay(safeDelay)
    }
}

@Composable
fun HarmonyTypewriterText(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    charDelayMs: Long = 24L,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current
) {
    var visibleCount by remember(text, enabled) {
        mutableIntStateOf(if (!enabled) text.length else 0)
    }

    LaunchedEffect(text, enabled, charDelayMs) {
        if (!enabled) {
            visibleCount = text.length
            return@LaunchedEffect
        }
        val safeDelay = charDelayMs.coerceIn(20L, 30L)
        visibleCount = 0
        for (i in 1..text.length) {
            delay(safeDelay)
            visibleCount = i
        }
    }

    val safeCount = visibleCount.coerceIn(0, text.length)
    val revealedText = text.take(safeCount)

    if (!enabled || safeCount == 0) {
        Box(
            modifier = modifier.clearAndSetSemantics {
                this.semanticsText = AnnotatedString(revealedText)
            }
        ) {
            Text(
                text = revealedText,
                color = color,
                style = style
            )
        }
        return
    }

    val tokens = remember(revealedText) { tokenizeWordsWithSpaces(revealedText) }
    val activeWindowStart = (safeCount - 4).coerceAtLeast(0)

    HarmonyFlowRow(
        modifier = modifier.clearAndSetSemantics {
            this.semanticsText = AnnotatedString(revealedText)
        }
    ) {
        var cursorOffset = 0
        tokens.forEach { token ->
            val tokenStart = cursorOffset
            val tokenEnd = tokenStart + token.length
            cursorOffset = tokenEnd

            if (tokenEnd <= activeWindowStart) {
                Text(
                    text = token,
                    color = color,
                    style = style
                )
            } else {
                Row {
                    token.forEachIndexed { localIdx, ch ->
                        val globalIdx = tokenStart + localIdx
                        if (globalIdx < activeWindowStart) {
                            Text(
                                text = ch.toString(),
                                color = color,
                                style = style
                            )
                        } else {
                            AnimatedSpringGlyph(
                                glyph = ch.toString(),
                                globalIndex = globalIdx,
                                animationEpoch = text,
                                color = color,
                                style = style
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedSpringGlyph(
    glyph: String,
    globalIndex: Int,
    animationEpoch: String,
    color: Color,
    style: TextStyle
) {
    val alphaAnim = remember(animationEpoch, globalIndex) { Animatable(0f) }
    val scaleAnim = remember(animationEpoch, globalIndex) { Animatable(0.8f) }

    LaunchedEffect(animationEpoch, globalIndex) {
        val springSpec = spring<Float>(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        )
        launch { alphaAnim.animateTo(1f, animationSpec = springSpec) }
        scaleAnim.animateTo(1f, animationSpec = springSpec)
    }

    Text(
        text = glyph,
        color = color,
        style = style,
        modifier = Modifier.graphicsLayer {
            alpha = alphaAnim.value
            scaleX = scaleAnim.value
            scaleY = scaleAnim.value
        }
    )
}

private fun tokenizeWordsWithSpaces(input: String): List<String> {
    if (input.isEmpty()) return emptyList()
    val result = ArrayList<String>()
    val current = StringBuilder()
    for (ch in input) {
        current.append(ch)
        if (ch == ' ' || ch == '\n') {
            result.add(current.toString())
            current.setLength(0)
        }
    }
    if (current.isNotEmpty()) {
        result.add(current.toString())
    }
    return result
}

@Composable
fun HarmonyFlowRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 0.dp,
    verticalSpacing: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val hGap = horizontalSpacing.roundToPx()
        val vGap = verticalSpacing.roundToPx()
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }

        val rows = mutableListOf<List<Placeable>>()
        var currentRow = mutableListOf<Placeable>()
        var currentRowWidth = 0

        for (placeable in placeables) {
            val neededWidth = if (currentRow.isEmpty()) placeable.width else currentRowWidth + hGap + placeable.width
            if (currentRow.isNotEmpty() && neededWidth > maxWidth) {
                rows.add(currentRow)
                currentRow = mutableListOf(placeable)
                currentRowWidth = placeable.width
            } else {
                currentRow.add(placeable)
                currentRowWidth = neededWidth
            }
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }

        val totalWidth = if (constraints.hasFixedWidth) {
            constraints.maxWidth
        } else {
            val widest = rows.maxOfOrNull { row ->
                row.sumOf { it.width } + (row.size - 1).coerceAtLeast(0) * hGap
            } ?: 0
            widest.coerceIn(constraints.minWidth, constraints.maxWidth)
        }

        val rowHeights = rows.map { row -> row.maxOfOrNull { it.height } ?: 0 }
        val rawHeight = rowHeights.sum() + (rows.size - 1).coerceAtLeast(0) * vGap
        val totalHeight = rawHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(totalWidth, totalHeight) {
            var y = 0
            rows.forEachIndexed { rowIdx, row ->
                var x = 0
                val rowHeight = rowHeights[rowIdx]
                for (placeable in row) {
                    val yOffset = (rowHeight - placeable.height) / 2
                    placeable.placeRelative(x, y + yOffset)
                    x += placeable.width + hGap
                }
                y += rowHeight + vGap
            }
        }
    }
}
