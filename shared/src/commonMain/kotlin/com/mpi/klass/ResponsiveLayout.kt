package com.mpi.klass

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.imgweblt
import org.jetbrains.compose.resources.painterResource

/**
 * Web design = the mobile app design at mobile width, centred on larger
 * screens (user decision 2026-12-14: restore the previous mobile-width
 * design, no Facebook-style wide layout). Android is unchanged.
 * Every screen therefore always sees the PHONE layout class.
 */
enum class KlassLayoutClass { PHONE, MEDIUM, WIDE }

val LocalKlassLayoutClass = staticCompositionLocalOf { KlassLayoutClass.PHONE }

@Composable
fun KlassResponsiveShell(content: @Composable () -> Unit) {
    if (!isWebPlatform) {
        CompositionLocalProvider(LocalKlassLayoutClass provides KlassLayoutClass.PHONE) {
            content()
        }
        return
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Hoist constraints to plain locals BEFORE any nested scope.
        val screenW = maxWidth
        val isLargeScreen = screenW >= 600.dp
        CompositionLocalProvider(LocalKlassLayoutClass provides KlassLayoutClass.PHONE) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isLargeScreen) {
                    // Lightly hazy campus background around the centred
                    // mobile-width column: visible, soft, readable.
                    Image(
                        painter = painterResource(Res.drawable.imgweblt),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.5f,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.78f),
                                        Color(0xFFF0F2F5).copy(alpha = 0.88f),
                                    ),
                                ),
                            ),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF0F2F5)),
                    )
                }
                // Mobile-width column, centred on medium/wide screens.
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(),
                    ) { content() }
                }
            }
        }
    }
}
