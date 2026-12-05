package com.mpi.klass.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.day
import klass.shared.generated.resources.img_theme_default_celestial
import klass.shared.generated.resources.night
import org.jetbrains.compose.resources.painterResource

/**
 * Pure binary Day/Night toggle helper kept for callers/tests that flip between
 * Light and Dark modes directly.
 */
fun nextThemeMode(isDark: Boolean): ThemeMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK

/**
 * Cycles across all three theme modes in order: Light -> Dark -> System Default -> Light.
 */
fun nextThemeModeCycle(current: ThemeMode): ThemeMode = when (current) {
    ThemeMode.LIGHT -> ThemeMode.DARK
    ThemeMode.DARK -> ThemeMode.DEFAULT
    ThemeMode.DEFAULT -> ThemeMode.LIGHT
}

// Sky palette sampled directly from the Light, Dark, and Default celestial artwork.
private val DaySkyTop = Color(0xFFA1D1E7)
private val DaySkyBottom = Color(0xFFB7DFF0)
private val NightSkyTop = Color(0xFF0B1C26)
private val NightSkyMid = Color(0xFF172934)
private val NightSkyBottom = Color(0xFF293A44)
private val DefaultNightTop = Color(0xFF12232E)
private val DefaultNightBottom = Color(0xFF223542)
private val CloudWhite = Color(0xFFF8FAF9)

private data class AmbientStar(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val durationMs: Int,
    val delayMs: Int,
    val sparkle: Boolean = false,
)

private val AmbientStars = listOf(
    AmbientStar(0.11f, 0.14f, 4.0f, 3200, 0, sparkle = true),
    AmbientStar(0.22f, 0.28f, 2.2f, 2700, 500),
    AmbientStar(0.86f, 0.16f, 4.2f, 3800, 300, sparkle = true),
    AmbientStar(0.76f, 0.26f, 2.0f, 3400, 900),
    AmbientStar(0.91f, 0.42f, 3.4f, 2900, 700, sparkle = true),
    AmbientStar(0.15f, 0.56f, 2.4f, 4100, 200),
    AmbientStar(0.82f, 0.62f, 2.5f, 3600, 1100),
    AmbientStar(0.32f, 0.68f, 3.2f, 3000, 400, sparkle = true),
    AmbientStar(0.66f, 0.72f, 2.0f, 4300, 800),
    AmbientStar(0.08f, 0.38f, 1.8f, 3100, 600),
    AmbientStar(0.62f, 0.12f, 2.2f, 3700, 250),
    AmbientStar(0.45f, 0.10f, 1.8f, 2800, 950),
)

/**
 * Pure scenic celestial canvas for the Appearance screen supporting Light (Sun),
 * Dark (Moon), and System Default (Sun + Moon combined) modes cleanly across both
 * portrait mobile screens and wide desktop/web viewports.
 *
 * The celestial illustrations are strictly non-interactive; theme selection happens
 * from the dedicated theme controls below.
 */
@Composable
fun DayNightScene(
    themeMode: ThemeMode,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val lightAlpha by animateFloatAsState(
        targetValue = if (themeMode == ThemeMode.LIGHT) 1f else 0f,
        animationSpec = tween(420),
        label = "SceneLightAlpha",
    )
    val darkAlpha by animateFloatAsState(
        targetValue = if (themeMode == ThemeMode.DARK) 1f else 0f,
        animationSpec = tween(420),
        label = "SceneDarkAlpha",
    )
    val defaultAlpha by animateFloatAsState(
        targetValue = if (themeMode == ThemeMode.DEFAULT) 1f else 0f,
        animationSpec = tween(420),
        label = "SceneDefaultAlpha",
    )

    val dayScale by animateFloatAsState(
        targetValue = if (themeMode == ThemeMode.LIGHT) 1.07f else 0.96f,
        animationSpec = tween(420),
        label = "SceneDayScale",
    )
    val nightScale by animateFloatAsState(
        targetValue = if (themeMode == ThemeMode.DARK) 1.07f else 0.96f,
        animationSpec = tween(420),
        label = "SceneNightScale",
    )
    val defaultScale by animateFloatAsState(
        targetValue = if (themeMode == ThemeMode.DEFAULT) 1.04f else 0.95f,
        animationSpec = tween(420),
        label = "SceneDefaultScale",
    )

    val ambientTransition = rememberInfiniteTransition(label = "DayNightAmbient")
    val haloAlpha by ambientTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.20f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "SunHaloPulse",
    )
    val cloudDrift1 by ambientTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(24000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CloudDrift1",
    )
    val cloudDrift2 by ambientTransition.animateFloat(
        initialValue = 14f,
        targetValue = -14f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CloudDrift2",
    )
    val celestialFloatDp by ambientTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CelestialFloatDp",
    )

    val starAlphas = AmbientStars.mapIndexed { idx, star ->
        ambientTransition.animateFloat(
            initialValue = 0.30f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = star.durationMs,
                    delayMillis = star.delayMs,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "AmbientStar$idx",
        ).value
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideViewport = maxWidth >= 600.dp || maxWidth > maxHeight
        val controlsReserve = if (isWideViewport) 264.dp else 286.dp
        val stageHeight = (maxHeight - controlsReserve).coerceAtLeast(180.dp)
        val artSize = minOf(maxWidth * 0.76f, stageHeight * 0.74f).coerceIn(164.dp, 320.dp)
        val artCenterY = (stageHeight * 0.54f).coerceAtLeast(artSize * 0.52f + 46.dp)

        // Full-bleed responsive atmospheric sky canvas spanning the entire mobile/web viewport.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerX = w / 2f
            val centerY = artCenterY.toPx()
            val artSizePx = artSize.toPx()

            // 1. Light Mode Sky + Floating Clouds
            if (lightAlpha > 0.01f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            DaySkyTop.copy(alpha = lightAlpha),
                            DaySkyBottom.copy(alpha = lightAlpha),
                        ),
                    ),
                )
                drawCircle(
                    color = Color.White.copy(alpha = haloAlpha * lightAlpha),
                    radius = artSizePx * 0.44f,
                    center = Offset(centerX, centerY),
                )
                drawCloud(
                    center = Offset(w * 0.15f + cloudDrift1.dp.toPx(), centerY - artSizePx * 0.28f),
                    radius = (artSizePx * 0.18f).coerceIn(28f, 68f),
                    alpha = 0.78f * lightAlpha,
                )
                drawCloud(
                    center = Offset(w * 0.86f + cloudDrift2.dp.toPx(), centerY + artSizePx * 0.22f),
                    radius = (artSizePx * 0.16f).coerceIn(26f, 62f),
                    alpha = 0.72f * lightAlpha,
                )
            }

            // 2. Dark Mode Night Sky + Ambient Stars
            if (darkAlpha > 0.01f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            NightSkyTop.copy(alpha = darkAlpha),
                            NightSkyMid.copy(alpha = darkAlpha),
                            NightSkyBottom.copy(alpha = darkAlpha),
                        ),
                    ),
                )
                drawCircle(
                    color = Color(0xFFB8D4E8).copy(alpha = haloAlpha * 0.45f * darkAlpha),
                    radius = artSizePx * 0.42f,
                    center = Offset(centerX, centerY),
                )
                AmbientStars.forEachIndexed { idx, star ->
                    val alpha = starAlphas[idx] * darkAlpha
                    val pos = Offset(w * star.xFrac, h * star.yFrac)
                    if (star.sparkle) {
                        drawSparkle(pos, star.radiusDp.dp.toPx(), Color.White.copy(alpha = alpha))
                    } else {
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = star.radiusDp.dp.toPx(),
                            center = pos,
                        )
                    }
                }
            }

            // 3. Default Mode Colinear Diagonal Sky (Day Top-Left / Night Bottom-Right)
            if (defaultAlpha > 0.01f) {
                // Line with slope -1 through (centerX, centerY): y(x) = centerY - (x - centerX)
                val yAtLeft = centerY + centerX
                val yAtRight = centerY - (w - centerX)
                val xAtTop = centerX + centerY
                val xAtBottom = centerX - (h - centerY)

                // Fill night base first so every corner has guaranteed coverage.
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            DefaultNightTop.copy(alpha = defaultAlpha),
                            DefaultNightBottom.copy(alpha = defaultAlpha),
                        ),
                    ),
                )

                // Day upper-left half-plane polygon clipped to the screen bounds.
                val dayPolygon = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(maxOf(w, xAtTop), 0f)
                    if (yAtRight > 0f) {
                        lineTo(w, yAtRight)
                    }
                    if (yAtLeft < h) {
                        lineTo(0f, yAtLeft)
                    } else {
                        lineTo(xAtBottom, h)
                        lineTo(0f, h)
                    }
                    close()
                }
                drawPath(
                    path = dayPolygon,
                    color = DaySkyTop.copy(alpha = defaultAlpha),
                )

                // Soft atmospheric sheen right along the diagonal transition.
                drawLine(
                    color = Color.White.copy(alpha = 0.14f * defaultAlpha),
                    start = Offset(0f, yAtLeft),
                    end = Offset(w, yAtRight),
                    strokeWidth = 2.dp.toPx(),
                )

                // Ambient clouds on the Day side (upper-left quadrant).
                drawCloud(
                    center = Offset(w * 0.14f + cloudDrift1.dp.toPx(), centerY * 0.56f),
                    radius = (artSizePx * 0.15f).coerceIn(24f, 56f),
                    alpha = 0.72f * defaultAlpha,
                )

                // Ambient stars on the Night side (x > centerX - (y - centerY), i.e. below the diagonal).
                AmbientStars.forEachIndexed { idx, star ->
                    val sx = w * star.xFrac
                    val sy = h * star.yFrac
                    val lineYAtSx = centerY - (sx - centerX)
                    if (sy > lineYAtSx + 12f) {
                        val alpha = starAlphas[idx] * defaultAlpha
                        val pos = Offset(sx, sy)
                        if (star.sparkle) {
                            drawSparkle(pos, star.radiusDp.dp.toPx(), Color.White.copy(alpha = alpha))
                        } else {
                            drawCircle(
                                color = Color.White.copy(alpha = alpha),
                                radius = star.radiusDp.dp.toPx(),
                                center = pos,
                            )
                        }
                    }
                }
            }
        }

        // Centered scenic illustration stage (pure artwork — zero click target on Sun or Moon).
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = artCenterY - artSize / 2f + celestialFloatDp.dp)
                .size(artSize)
                .clipToBounds()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.radialGradient(
                            0.66f to Color.Black,
                            0.97f to Color.Transparent,
                            center = center,
                            radius = size.minDimension / 2f,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (lightAlpha > 0.01f) {
                Image(
                    painter = painterResource(Res.drawable.day),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = lightAlpha
                            scaleX = dayScale
                            scaleY = dayScale
                        },
                )
            }
            if (darkAlpha > 0.01f) {
                Image(
                    painter = painterResource(Res.drawable.night),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = darkAlpha
                            scaleX = nightScale
                            scaleY = nightScale
                        },
                )
            }
            if (defaultAlpha > 0.01f) {
                Image(
                    painter = painterResource(Res.drawable.img_theme_default_celestial),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = defaultAlpha
                            scaleX = defaultScale
                            scaleY = defaultScale
                        },
                )
            }
        }
    }
}

private fun DrawScope.drawCloud(center: Offset, radius: Float, alpha: Float) {
    val c = CloudWhite.copy(alpha = alpha)
    drawCircle(c, radius = radius * 0.52f, center = center + Offset(-radius * 0.45f, radius * 0.10f))
    drawCircle(c, radius = radius * 0.60f, center = center + Offset(0f, -radius * 0.18f))
    drawCircle(c, radius = radius * 0.48f, center = center + Offset(radius * 0.50f, radius * 0.12f))
    drawOval(
        color = c,
        topLeft = Offset(center.x - radius, center.y - radius * 0.05f),
        size = Size(radius * 2f, radius * 0.62f),
    )
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val r = radius
    val k = 0.16f
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + r * k, center.y - r * k, center.x + r, center.y)
        quadraticTo(center.x + r * k, center.y + r * k, center.x, center.y + r)
        quadraticTo(center.x - r * k, center.y + r * k, center.x - r, center.y)
        quadraticTo(center.x - r * k, center.y - r * k, center.x, center.y - r)
        close()
    }
    drawPath(path, color)
}
