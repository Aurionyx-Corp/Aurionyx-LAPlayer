package com.example.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppLanguage
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.theme.CulturalStyle
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-bleed architectural engravings, linen weaves, porcelain glazes, and metallic inlays
 * customized per cultural theme / AppLanguage.
 *
 * Realistic tactile craftsmanship:
 * - Dual-pass chisel relief: subtle deep shadow offset (+1.2px) paired with specular rim stroke
 *   so motifs read as recessed ceramic glaze, woven textile warp/weft, or brushed brass inlays.
 * - Ultra-restrained 4.5%–9.5% opacity so text contrast remains immaculate.
 * - Baked once into an offscreen ImageBitmap per layout size/style so scrolling & redraws cost 1 drawImage call.
 */
@Composable
fun CulturalBackgroundWatermark(
    style: CulturalStyle,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val perfProfile = LocalPerformanceProfile.current
    if (!perfProfile.enableWatermarkDetail) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val widthPx = size.width.roundToInt().coerceAtLeast(1)
                val heightPx = size.height.roundToInt().coerceAtLeast(1)
                val cachedBitmap = ImageBitmap(widthPx, heightPx, ImageBitmapConfig.Argb8888)
                val canvasDrawScope = CanvasDrawScope()
                val composeCanvas = ComposeCanvas(cachedBitmap)
                val density = this

                canvasDrawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = composeCanvas,
                    size = size
                ) {
                    val w = size.width
                    val h = size.height
                    val alphaScale = if (isDark) 1.0f else 0.92f
                    val grooveShadow = if (isDark) Color.Black.copy(alpha = 0.16f) else Color(0xFF2B2118).copy(alpha = 0.06f)
                    val rimHighlight = Color.White.copy(alpha = if (isDark) 0.045f else 0.22f)

                    drawSubtleCulturalSurfaceTexture(style.language, w, h, isDark)

                    when (style.language) {
                        AppLanguage.RUSSIAN -> {
                            val primaryInk = style.motifTintPrimary.copy(alpha = 0.085f * alphaScale)
                            val frostInk = style.motifTintSecondary.copy(alpha = 0.068f * alphaScale)
                            val scroll = Path().apply {
                                moveTo(w * 0.58f, h * 0.07f)
                                cubicTo(w * 0.76f, h * 0.20f, w * 0.95f, h * 0.14f, w * 0.91f, h * 0.31f)
                                moveTo(w * 0.05f, h * 0.71f)
                                cubicTo(w * 0.19f, h * 0.67f, w * 0.25f, h * 0.85f, w * 0.36f, h * 0.93f)
                            }
                            drawEngravedPath(scroll, primaryInk, grooveShadow, 1.0.dp.toPx())
                            drawGzhelBlossomEngraving(
                                center = Offset(w * 0.87f, h * 0.165f),
                                radius = w * 0.22f,
                                ink = primaryInk,
                                innerInk = frostInk,
                                shadowInk = grooveShadow
                            )
                            drawGzhelBlossomEngraving(
                                center = Offset(w * 0.14f, h * 0.82f),
                                radius = w * 0.24f,
                                ink = primaryInk,
                                innerInk = frostInk,
                                shadowInk = grooveShadow
                            )
                        }

                        AppLanguage.BELARUSIAN -> {
                            val inkPrimary = style.motifTintPrimary.copy(alpha = 0.088f * alphaScale)
                            val inkSecondary = style.motifTintSecondary.copy(alpha = 0.07f * alphaScale)
                            drawRushnykBand(y = h * 0.105f, width = w, diamondSize = 18.dp.toPx(), primary = inkPrimary, secondary = inkSecondary, shadowInk = grooveShadow)
                            drawRushnykBand(y = h * 0.895f, width = w, diamondSize = 18.dp.toPx(), primary = inkPrimary, secondary = inkSecondary, shadowInk = grooveShadow)
                            drawRushnykDiamond(Offset(w * 0.10f, h * 0.50f), 11.dp.toPx(), inkPrimary, inkSecondary, grooveShadow)
                            drawRushnykDiamond(Offset(w * 0.90f, h * 0.50f), 11.dp.toPx(), inkPrimary, inkSecondary, grooveShadow)
                        }

                        AppLanguage.UKRAINIAN -> {
                            val blueInk = style.motifTintPrimary.copy(alpha = 0.082f * alphaScale)
                            val ochreInk = style.motifTintSecondary.copy(alpha = 0.078f * alphaScale)
                            drawPetrykivkaSwirlEngraving(Offset(w * 0.84f, h * 0.17f), 72.dp.toPx(), blueInk, ochreInk, grooveShadow)
                            drawPetrykivkaSwirlEngraving(Offset(w * 0.15f, h * 0.77f), 78.dp.toPx(), ochreInk, blueInk, grooveShadow)
                            drawPetrykivkaSwirlEngraving(Offset(w * 0.83f, h * 0.86f), 48.dp.toPx(), blueInk, ochreInk, grooveShadow)
                        }

                        AppLanguage.ENGLISH -> {
                            val tartanNavy = style.motifTintPrimary.copy(alpha = if (isDark) 0.095f else 0.055f)
                            val tartanGold = style.motifTintSecondary.copy(alpha = if (isDark) 0.065f else 0.06f)
                            val step = 60.dp.toPx()
                            var x = step * 0.5f
                            while (x < w) {
                                drawLine(tartanNavy, Offset(x - 2.5.dp.toPx(), 0f), Offset(x - 2.5.dp.toPx(), h), strokeWidth = 1.1.dp.toPx())
                                drawLine(rimHighlight, Offset(x - 1.5.dp.toPx(), 0f), Offset(x - 1.5.dp.toPx(), h), strokeWidth = 0.45.dp.toPx())
                                drawLine(tartanGold, Offset(x + 2.5.dp.toPx(), 0f), Offset(x + 2.5.dp.toPx(), h), strokeWidth = 0.7.dp.toPx())
                                x += step
                            }
                            var y = step * 0.5f
                            while (y < h) {
                                drawLine(tartanNavy, Offset(0f, y - 2.5.dp.toPx()), Offset(w, y - 2.5.dp.toPx()), strokeWidth = 1.1.dp.toPx())
                                drawLine(tartanGold, Offset(0f, y + 2.5.dp.toPx()), Offset(w, y + 2.5.dp.toPx()), strokeWidth = 0.7.dp.toPx())
                                y += step
                            }
                        }

                        AppLanguage.POLISH -> {
                            val amberInk = style.motifTintPrimary.copy(alpha = 0.088f * alphaScale)
                            val crimsonInk = style.motifTintSecondary.copy(alpha = 0.062f * alphaScale)
                            drawGeometricAmberWaves(baseY = h * 0.145f, width = w, amplitude = 15.dp.toPx(), color = amberInk, shadowInk = grooveShadow)
                            drawGeometricAmberWaves(baseY = h * 0.84f, width = w, amplitude = 16.dp.toPx(), color = amberInk, shadowInk = grooveShadow)
                            drawGeometricAmberWaves(baseY = h * 0.868f, width = w, amplitude = 10.dp.toPx(), color = crimsonInk, shadowInk = grooveShadow)
                        }

                        AppLanguage.KAZAKH -> {
                            val turqInk = style.motifTintPrimary.copy(alpha = 0.075f * alphaScale)
                            val goldInk = style.motifTintSecondary.copy(alpha = 0.09f * alphaScale)
                            drawKoshkarMuiz(Offset(w * 0.81f, h * 0.18f), 64.dp.toPx(), goldInk, 1.05.dp.toPx(), grooveShadow)
                            drawKoshkarMuiz(Offset(w * 0.19f, h * 0.81f), 72.dp.toPx(), goldInk, 1.05.dp.toPx(), grooveShadow)
                            drawKoshkarMuiz(Offset(w * 0.50f, h * 0.11f), 36.dp.toPx(), turqInk, 0.85.dp.toPx(), grooveShadow)
                        }

                        AppLanguage.BULGARIAN -> {
                            val mRed = style.motifTintPrimary.copy(alpha = 0.09f * alphaScale)
                            val mWhite = style.motifTintSecondary.copy(alpha = 0.078f * alphaScale)
                            drawMartenitsaThread(startX = w * 0.06f, endX = w * 0.94f, y = h * 0.115f, red = mRed, white = mWhite, shadowInk = grooveShadow)
                            drawMartenitsaThread(startX = w * 0.06f, endX = w * 0.94f, y = h * 0.885f, red = mRed, white = mWhite, shadowInk = grooveShadow)
                        }

                        AppLanguage.CHINESE -> {
                            val goldInk = style.motifTintPrimary.copy(alpha = 0.092f * alphaScale)
                            drawGoldenCloud(Offset(w * 0.78f, h * 0.15f), 88.dp.toPx(), goldInk, grooveShadow)
                            drawGoldenCloud(Offset(w * 0.20f, h * 0.79f), 96.dp.toPx(), goldInk, grooveShadow)
                            drawGoldenCloud(Offset(w * 0.84f, h * 0.62f), 54.dp.toPx(), goldInk.copy(alpha = goldInk.alpha * 0.75f), grooveShadow)
                        }
                    }
                }

                onDrawBehind {
                    drawImage(
                        image = cachedBitmap,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    )
                }
            }
    )
}

private fun DrawScope.drawSubtleCulturalSurfaceTexture(
    language: AppLanguage,
    w: Float,
    h: Float,
    isDark: Boolean
) {
    val grainColor = if (isDark) Color.White.copy(alpha = 0.016f) else Color(0xFF3E3024).copy(alpha = 0.018f)
    when (language) {
        AppLanguage.BELARUSIAN, AppLanguage.BULGARIAN -> {
            val spacing = 14.dp.toPx()
            var x = 0f
            while (x < w) {
                drawLine(grainColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.45.dp.toPx())
                x += spacing
            }
            var y = 0f
            while (y < h) {
                drawLine(grainColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.45.dp.toPx())
                y += spacing
            }
        }
        AppLanguage.ENGLISH -> {
            val spacing = 22.dp.toPx()
            var offset = -h
            while (offset < w + h) {
                drawLine(grainColor, Offset(offset, 0f), Offset(offset + h * 0.55f, h), strokeWidth = 0.4.dp.toPx())
                offset += spacing
            }
        }
        else -> {
            val inset = 14.dp.toPx()
            drawRoundRect(
                color = grainColor,
                topLeft = Offset(inset, inset),
                size = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = Stroke(width = 0.6.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawEngravedPath(
    path: Path,
    inkColor: Color,
    shadowColor: Color,
    strokeWidthPx: Float
) {
    translate(left = 1.0f, top = 1.2f) {
        drawPath(
            path = path,
            color = shadowColor,
            style = Stroke(width = strokeWidthPx * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
    drawPath(
        path = path,
        color = inkColor,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Draws realistic subtle surface engraving accents inside LiquidGlassCard (5-9% alpha).
 */
fun DrawScope.drawCulturalCardMotif(
    style: CulturalStyle,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val alphaFactor = if (isDark) 1.0f else 0.88f
    val cardShadow = if (isDark) Color.Black.copy(alpha = 0.14f) else Color(0xFF2B2118).copy(alpha = 0.05f)

    when (style.language) {
        AppLanguage.RUSSIAN -> {
            if (h > 48.dp.toPx()) {
                drawGzhelBlossomEngraving(
                    center = Offset(w - 18.dp.toPx(), h - 14.dp.toPx()),
                    radius = 20.dp.toPx(),
                    ink = style.motifTintPrimary.copy(alpha = 0.075f * alphaFactor),
                    innerInk = style.motifTintSecondary.copy(alpha = 0.065f * alphaFactor),
                    shadowInk = cardShadow
                )
            }
        }

        AppLanguage.BELARUSIAN -> {
            val red = style.motifTintPrimary.copy(alpha = 0.08f * alphaFactor)
            val white = style.motifTintSecondary.copy(alpha = 0.07f * alphaFactor)
            drawRushnykDiamond(Offset(w - 18.dp.toPx(), 16.dp.toPx()), 6.5.dp.toPx(), red, white, cardShadow)
        }

        AppLanguage.UKRAINIAN -> {
            if (h > 44.dp.toPx()) {
                drawPetrykivkaSwirlEngraving(
                    center = Offset(w - 20.dp.toPx(), h * 0.5f),
                    scale = 17.dp.toPx(),
                    primary = style.motifTintPrimary.copy(alpha = 0.08f * alphaFactor),
                    secondary = style.motifTintSecondary.copy(alpha = 0.075f * alphaFactor),
                    shadowInk = cardShadow
                )
            }
        }

        AppLanguage.ENGLISH -> {
            val navyLine = style.motifTintPrimary.copy(alpha = if (isDark) 0.075f else 0.05f)
            val goldThread = style.motifTintSecondary.copy(alpha = if (isDark) 0.055f else 0.06f)
            val step = 32.dp.toPx()
            var x = step * 0.5f
            while (x < w) {
                drawLine(navyLine, Offset(x, 0f), Offset(x, h), strokeWidth = 0.65.dp.toPx())
                drawLine(goldThread, Offset(x + 1.5.dp.toPx(), 0f), Offset(x + 1.5.dp.toPx(), h), strokeWidth = 0.5.dp.toPx())
                x += step
            }
            var y = step * 0.5f
            while (y < h) {
                drawLine(navyLine, Offset(0f, y), Offset(w, y), strokeWidth = 0.65.dp.toPx())
                y += step
            }
        }

        AppLanguage.POLISH -> {
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        style.motifTintSecondary.copy(alpha = 0.095f * alphaFactor),
                        style.motifTintPrimary.copy(alpha = 0.105f * alphaFactor)
                    )
                ),
                start = Offset(w * 0.36f, 1.5.dp.toPx()),
                end = Offset(w - 16.dp.toPx(), 1.5.dp.toPx()),
                strokeWidth = 0.9.dp.toPx()
            )
        }

        AppLanguage.KAZAKH -> {
            val ornamentColor = style.motifTintSecondary.copy(alpha = 0.082f * alphaFactor)
            if (h > 44.dp.toPx()) {
                drawKoshkarMuiz(
                    center = Offset(w - 26.dp.toPx(), h * 0.5f),
                    sizePx = minOf(h * 0.52f, 24.dp.toPx()),
                    color = ornamentColor,
                    strokeWidth = 0.85.dp.toPx(),
                    shadowInk = cardShadow
                )
            }
        }

        AppLanguage.BULGARIAN -> {
            drawMartenitsaThread(
                startX = 24.dp.toPx(),
                endX = w - 24.dp.toPx(),
                y = 2.dp.toPx(),
                red = style.motifTintPrimary.copy(alpha = 0.095f * alphaFactor),
                white = style.motifTintSecondary.copy(alpha = 0.085f * alphaFactor),
                shadowInk = cardShadow
            )
        }

        AppLanguage.CHINESE -> {
            if (h > 48.dp.toPx()) {
                drawGoldenCloud(
                    center = Offset(w - 28.dp.toPx(), h * 0.5f),
                    widthPx = 28.dp.toPx(),
                    color = style.motifTintPrimary.copy(alpha = 0.09f * alphaFactor),
                    shadowInk = cardShadow
                )
            }
        }
    }
}

/**
 * Refined matte Chinese Seal engraving watermark for the corner of MainPlayerScreen.
 */
@Composable
fun ChineseSealWatermark(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(42.dp)) {
        val w = size.width
        val h = size.height
        val pad = 3.dp.toPx()
        val sealRed = Color(0xFFA64242).copy(alpha = 0.18f)
        val goldTint = Color(0xFFC29548).copy(alpha = 0.14f)

        drawRoundRect(
            color = sealRed,
            topLeft = Offset(pad, pad),
            size = Size(w - 2 * pad, h - 2 * pad),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = 1.0.dp.toPx())
        )
        drawRoundRect(
            color = goldTint,
            topLeft = Offset(pad + 2.dp.toPx(), pad + 2.dp.toPx()),
            size = Size(w - 2 * pad - 4.dp.toPx(), h - 2 * pad - 4.dp.toPx()),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
            style = Stroke(width = 0.6.dp.toPx())
        )

        val cx = w / 2f
        val stroke = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Round)
        val path = Path().apply {
            moveTo(cx - 8.dp.toPx(), h * 0.28f)
            lineTo(cx + 8.dp.toPx(), h * 0.28f)
            moveTo(cx, h * 0.22f)
            lineTo(cx, h * 0.78f)
            moveTo(cx - 9.dp.toPx(), h * 0.46f)
            lineTo(cx + 9.dp.toPx(), h * 0.46f)
            moveTo(cx - 9.dp.toPx(), h * 0.46f)
            lineTo(cx - 9.dp.toPx(), h * 0.64f)
            moveTo(cx + 9.dp.toPx(), h * 0.46f)
            lineTo(cx + 9.dp.toPx(), h * 0.64f)
            moveTo(cx - 10.dp.toPx(), h * 0.76f)
            lineTo(cx - 4.dp.toPx(), h * 0.65f)
            moveTo(cx + 10.dp.toPx(), h * 0.76f)
            lineTo(cx + 4.dp.toPx(), h * 0.65f)
        }
        drawPath(path = path, color = sealRed, style = stroke)
    }
}

private fun DrawScope.drawGzhelBlossomEngraving(
    center: Offset,
    radius: Float,
    ink: Color,
    innerInk: Color,
    shadowInk: Color
) {
    val petalCount = 6
    val lineStrokePx = 0.85.dp.toPx()
    for (i in 0 until petalCount) {
        rotate(degrees = i * (360f / petalCount), pivot = center) {
            val petal = Path().apply {
                moveTo(center.x, center.y)
                cubicTo(
                    center.x - radius * 0.28f, center.y - radius * 0.45f,
                    center.x - radius * 0.22f, center.y - radius * 0.92f,
                    center.x, center.y - radius
                )
                cubicTo(
                    center.x + radius * 0.22f, center.y - radius * 0.92f,
                    center.x + radius * 0.28f, center.y - radius * 0.45f,
                    center.x, center.y
                )
                close()
            }
            drawEngravedPath(petal, ink, shadowInk, lineStrokePx)
        }
    }
    drawCircle(color = shadowInk, radius = radius * 0.14f, center = center.copy(y = center.y + 1f), style = Stroke(width = lineStrokePx))
    drawCircle(color = innerInk, radius = radius * 0.14f, center = center, style = Stroke(width = lineStrokePx))
}

private fun DrawScope.drawRushnykBand(
    y: Float,
    width: Float,
    diamondSize: Float,
    primary: Color,
    secondary: Color,
    shadowInk: Color
) {
    var x = diamondSize
    while (x < width) {
        drawRushnykDiamond(Offset(x, y), diamondSize * 0.42f, primary, secondary, shadowInk)
        x += diamondSize * 1.45f
    }
}

private fun DrawScope.drawRushnykDiamond(
    center: Offset,
    r: Float,
    primary: Color,
    secondary: Color,
    shadowInk: Color
) {
    val outer = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r, center.y)
        close()
    }
    drawEngravedPath(outer, primary, shadowInk, 0.85.dp.toPx())
    val inner = Path().apply {
        val r2 = r * 0.46f
        moveTo(center.x, center.y - r2)
        lineTo(center.x + r2, center.y)
        lineTo(center.x, center.y + r2)
        lineTo(center.x - r2, center.y)
        close()
    }
    drawEngravedPath(inner, secondary, shadowInk, 0.65.dp.toPx())
}

private fun DrawScope.drawPetrykivkaSwirlEngraving(
    center: Offset,
    scale: Float,
    primary: Color,
    secondary: Color,
    shadowInk: Color
) {
    val strokePx = 0.9.dp.toPx()
    val stem = Path().apply {
        moveTo(center.x - scale * 0.45f, center.y + scale * 0.35f)
        cubicTo(
            center.x - scale * 0.1f, center.y + scale * 0.4f,
            center.x + scale * 0.15f, center.y - scale * 0.25f,
            center.x + scale * 0.4f, center.y - scale * 0.3f
        )
    }
    drawEngravedPath(stem, primary, shadowInk, strokePx)

    val offsets = listOf(
        Offset(-0.22f, -0.18f),
        Offset(0.05f, -0.32f),
        Offset(0.24f, -0.05f),
        Offset(-0.04f, 0.08f)
    )
    offsets.forEachIndexed { idx, off ->
        val c = Offset(center.x + off.x * scale, center.y + off.y * scale)
        drawCircle(color = shadowInk, radius = scale * 0.10f, center = c.copy(y = c.y + 1f), style = Stroke(width = strokePx))
        drawCircle(
            color = if (idx % 2 == 0) secondary else primary,
            radius = scale * 0.10f,
            center = c,
            style = Stroke(width = strokePx)
        )
    }
}

private fun DrawScope.drawKoshkarMuiz(
    center: Offset,
    sizePx: Float,
    color: Color,
    strokeWidth: Float,
    shadowInk: Color
) {
    val leftHorn = Path().apply {
        moveTo(center.x, center.y + sizePx * 0.35f)
        cubicTo(
            center.x - sizePx * 0.15f, center.y - sizePx * 0.55f,
            center.x - sizePx * 0.95f, center.y - sizePx * 0.45f,
            center.x - sizePx * 0.72f, center.y + sizePx * 0.08f
        )
        cubicTo(
            center.x - sizePx * 0.55f, center.y + sizePx * 0.35f,
            center.x - sizePx * 0.32f, center.y + sizePx * 0.06f,
            center.x - sizePx * 0.48f, center.y - sizePx * 0.08f
        )
    }
    val rightHorn = Path().apply {
        moveTo(center.x, center.y + sizePx * 0.35f)
        cubicTo(
            center.x + sizePx * 0.15f, center.y - sizePx * 0.55f,
            center.x + sizePx * 0.95f, center.y - sizePx * 0.45f,
            center.x + sizePx * 0.72f, center.y + sizePx * 0.08f
        )
        cubicTo(
            center.x + sizePx * 0.55f, center.y + sizePx * 0.35f,
            center.x + sizePx * 0.32f, center.y + sizePx * 0.06f,
            center.x + sizePx * 0.48f, center.y - sizePx * 0.08f
        )
    }
    drawEngravedPath(leftHorn, color, shadowInk, strokeWidth)
    drawEngravedPath(rightHorn, color, shadowInk, strokeWidth)
}

private fun DrawScope.drawMartenitsaThread(
    startX: Float,
    endX: Float,
    y: Float,
    red: Color,
    white: Color,
    shadowInk: Color
) {
    if (endX <= startX) return
    val redPath = Path()
    val whitePath = Path()
    val step = 5f
    val amp = 1.5.dp.toPx()
    val freq = 0.08f
    var x = startX
    var first = true
    while (x <= endX) {
        val phase = (x - startX) * freq
        val y1 = y + amp * sin(phase)
        val y2 = y + amp * sin(phase + PI.toFloat())
        if (first) {
            redPath.moveTo(x, y1)
            whitePath.moveTo(x, y2)
            first = false
        } else {
            redPath.lineTo(x, y1)
            whitePath.lineTo(x, y2)
        }
        x += step
    }
    val strokePx = 0.85.dp.toPx()
    drawEngravedPath(whitePath, white, shadowInk, strokePx)
    drawEngravedPath(redPath, red, shadowInk, strokePx)
}

private fun DrawScope.drawGoldenCloud(
    center: Offset,
    widthPx: Float,
    color: Color,
    shadowInk: Color
) {
    val h = widthPx * 0.45f
    val cloudPath = Path().apply {
        moveTo(center.x - widthPx * 0.45f, center.y + h * 0.25f)
        cubicTo(
            center.x - widthPx * 0.48f, center.y - h * 0.35f,
            center.x - widthPx * 0.15f, center.y - h * 0.55f,
            center.x, center.y - h * 0.25f
        )
        cubicTo(
            center.x + widthPx * 0.12f, center.y - h * 0.65f,
            center.x + widthPx * 0.45f, center.y - h * 0.40f,
            center.x + widthPx * 0.38f, center.y + h * 0.15f
        )
        cubicTo(
            center.x + widthPx * 0.32f, center.y + h * 0.42f,
            center.x - widthPx * 0.15f, center.y + h * 0.35f,
            center.x - widthPx * 0.22f, center.y + h * 0.12f
        )
    }
    drawEngravedPath(cloudPath, color, shadowInk, 0.9.dp.toPx())
}

private fun DrawScope.drawGeometricAmberWaves(
    baseY: Float,
    width: Float,
    amplitude: Float,
    color: Color,
    shadowInk: Color
) {
    val segments = 6
    val stepX = width / segments.toFloat()
    val wavePath = Path().apply {
        moveTo(0f, baseY)
        for (i in 0 until segments) {
            val midX = (i + 0.5f) * stepX
            val endX = (i + 1f) * stepX
            val peakY = if (i % 2 == 0) baseY - amplitude else baseY + amplitude
            lineTo(midX, peakY)
            lineTo(endX, baseY)
        }
    }
    drawEngravedPath(wavePath, color, shadowInk, 0.9.dp.toPx())
}
