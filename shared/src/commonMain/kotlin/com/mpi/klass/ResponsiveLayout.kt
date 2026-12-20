package com.mpi.klass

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Web design = exactly the mobile app design at mobile width, centred on
 * larger screens. No background image, no transparency/blur effects on
 * web: outside the mobile-width column is a plain solid colour only, and
 * inside it renders exactly like Android. Android is unchanged.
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
        CompositionLocalProvider(LocalKlassLayoutClass provides KlassLayoutClass.PHONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF0F2F5)),
                contentAlignment = Alignment.TopCenter,
            ) {
                // Mobile-width column, centred; same design as Android.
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
