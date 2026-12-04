package com.mpi.klass.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.day
import klass.shared.generated.resources.night
import org.jetbrains.compose.resources.painterResource

/**
 * Pure toggle logic for the Day/Night appearance screen: the effective theme
 * flips Day <-> Night.
 */
fun nextThemeMode(isDark: Boolean): ThemeMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK

// Geometry measured from the user's 612x424 artwork, cropped to 306x290 halves
// (the "DAY"/"NIGHT" text strip at the bottom is cropped out). Fractions are
// relative to one half (306 wide, 290 tall).
private const val CropAspect = 290f / 306f
private const val DiscCenterYFrac = 0.482f // disc center height within the crop
private const val SunCenterXFrac = 0.503f
private const val SunDiameterFrac = 0.389f
private const val MoonCenterXFrac = 0.529f
private const val MoonDiameterFrac = 0.340f

// Sky colors sampled from the artwork itself.
private val DaySky = Color(0xFFA1D1E7) // flat: the extension blends invisibly
private val NightSkyTop = Color(0xFF0B1C26)
private val NightSkyBottom = Color(0xFF293A44)
private val CloudWhite = Color(0xFFF8FAF9)

/** A twinkling star overlaid at one of the artwork's own star positions. */
private data class StarOverlay(
    val xFrac: Float, // of screen width (= of the image-half width)
    val yFrac: Float, // of crop height
    val radiusDp: Float,
    val twinkleDurationMs: Int,
    val twinkleDelayMs: Int = 0,
    val sparkle: Boolean = false,
)

private val StarOverlays = listOf(
    StarOverlay(0.261f, 0.321f, 4f, 3000, 0, sparkle = true),
    StarOverlay(0.905f, 0.169f, 4f, 4000, 400, sparkle = true),
    StarOverlay(0.954f, 0.490f, 2f, 2500, 800),
    StarOverlay(0.206f, 0.676f, 2f, 4500, 600),
    StarOverlay(0.876f, 0.393f, 1.5f, 3500, 200),
    StarOverlay(0.925f, 0.614f, 2f, 3800, 1000),
    StarOverlay(0.167f, 0.093f, 2.5f, 2800, 1200, sparkle = true),
    StarOverlay(0.307f, 0.445f, 2f, 3200, 300),
)

/**
 * The Day/Night appearance scene, drawn from the user's exact artwork.
 *
 * The day and night halves of the artwork are shown full-screen (scaled to the
 * screen width, sun/moon disc center at ~32% of screen height); the flat day
 * sky / night gradient sampled from the artwork fills the remaining space.
 * Only the sun (day) / moon (night) disc is a tap target — tapping anywhere
 * else does nothing. Animations are subtle overlays only: a soft pulsing halo
 * over the sun, slowly drifting clouds in the artwork's own cloud style, and
 * stars twinkling at the artwork's own star positions.
 */
@Composable
fun DayNightScene(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayAlpha by animateFloatAsState(
        targetValue = if (isDark) 0f else 1f,
        animationSpec = tween(350),
        label = "DayNightDayAlpha",
    )
    val nightAlpha = 1f - dayAlpha
    val skyTop by animateColorAsState(
        targetValue = if (isDark) NightSkyTop else DaySky,
        animationSpec = tween(350),
        label = "DayNightSkyTop",
    )
    val skyBottom by animateColorAsState(
        targetValue = if (isDark) NightSkyBottom else DaySky,
        animationSpec = tween(350),
        label = "DayNightSkyBottom",
    )

    // Soft pulsing halo over the sun (day only).
    val haloTransition = rememberInfiniteTransition(label = "DayNightHalo")
    val haloAlpha by haloTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "SunHaloPulse",
    )
    // Slow cloud drift (day only).
    val cloudTransition = rememberInfiniteTransition(label = "DayNightClouds")
    val cloudDrift1 by cloudTransition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(42000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CloudDrift1",
    )
    val cloudDrift2 by cloudTransition.animateFloat(
        initialValue = 14f,
        targetValue = -14f,
        animationSpec = infiniteRepeatable(
            animation = tween(36000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CloudDrift2",
    )
    // Star twinkle (night only), one animated alpha per overlaid star.
    val starTransition = rememberInfiniteTransition(label = "DayNightStars")
    val twinkleAlphas = StarOverlays.mapIndexed { idx, star ->
        starTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = star.twinkleDurationMs,
                    delayMillis = star.twinkleDelayMs,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "StarTwinkle$idx",
        ).value
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val imageH = maxWidth * CropAspect
        // Place the artwork so the sun/moon disc center sits at ~32% of screen height.
        val imageTop = (maxHeight * 0.32f - imageH * DiscCenterYFrac)
            .coerceAtLeast(-imageH * 0.25f)
        val discCenterXFrac = if (isDark) MoonCenterXFrac else SunCenterXFrac
        val discDiameter = maxWidth * if (isDark) MoonDiameterFrac else SunDiameterFrac
        val discCenterY = imageTop + imageH * DiscCenterYFrac

        // Sky fill behind the artwork (day sky is flat, so the extension is
        // invisible; the night gradient matches the artwork's own edge colors).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(skyTop, skyBottom))),
        )
        // The user's exact artwork, crossfading day <-> night.
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(Res.drawable.day),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = imageTop)
                    .graphicsLayer { alpha = dayAlpha },
            )
            Image(
                painter = painterResource(Res.drawable.night),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = imageTop)
                    .graphicsLayer { alpha = nightAlpha },
            )
        }
        // Animated overlays drawn on top of the exact artwork.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val imageTopPx = size.height * 0.32f - (w * CropAspect) * DiscCenterYFrac
            val imageHPx = w * CropAspect
            fun pxX(frac: Float) = w * frac
            fun pxY(frac: Float) = imageTopPx + imageHPx * frac

            if (dayAlpha > 0.01f) {
                val sunR = w * SunDiameterFrac / 2f
                val sunCenter = Offset(pxX(SunCenterXFrac), pxY(DiscCenterYFrac))
                drawCircle(
                    color = Color.White.copy(alpha = haloAlpha * dayAlpha),
                    radius = sunR * 1.35f,
                    center = sunCenter,
                )
                drawCloud(
                    center = Offset(
                        pxX(0.288f) + cloudDrift1.dp.toPx(),
                        pxY(0.641f),
                    ),
                    radius = w * 0.343f * 0.85f / 2f,
                    alpha = 0.92f * dayAlpha,
                )
                drawCloud(
                    center = Offset(
                        pxX(0.765f) + cloudDrift2.dp.toPx(),
                        pxY(0.738f),
                    ),
                    radius = w * 0.317f * 0.85f / 2f,
                    alpha = 0.92f * dayAlpha,
                )
            }
            if (nightAlpha > 0.01f) {
                StarOverlays.forEachIndexed { idx, star ->
                    val a = twinkleAlphas[idx] * nightAlpha
                    val center = Offset(pxX(star.xFrac), pxY(star.yFrac))
                    if (star.sparkle) {
                        drawSparkle(center, star.radiusDp.dp.toPx(), Color.White.copy(alpha = a))
                    } else {
                        drawCircle(
                            color = Color.White.copy(alpha = a),
                            radius = star.radiusDp.dp.toPx(),
                            center = center,
                        )
                    }
                }
            }
        }
        // The ONLY tap target: the sun / moon disc itself.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(
                    x = maxWidth * discCenterXFrac - discDiameter / 2f,
                    y = discCenterY - discDiameter / 2f,
                )
                .size(discDiameter)
                .clip(CircleShape)
                .clickable { onToggleTheme() }
                .testTag(if (isDark) "appearance_toggle_moon" else "appearance_toggle_sun"),
        )
    }
}

/** A cloud in the artwork's own style: overlapping white ovals, flat-ish base. */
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

/** A four-point sparkle (like the artwork's stars). */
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
