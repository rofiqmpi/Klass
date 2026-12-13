package com.mpi.klass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Responsive size classes for the web build (same idea as PenFight):
 * Phone < 600dp, Medium 600-1024dp, Wide > 1024dp.
 * Android always uses the Phone layout, exactly as before.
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
        val layoutClass = when {
            maxWidth > 1024.dp -> KlassLayoutClass.WIDE
            maxWidth >= 600.dp -> KlassLayoutClass.MEDIUM
            else -> KlassLayoutClass.PHONE
        }
        CompositionLocalProvider(LocalKlassLayoutClass provides layoutClass) {
            when (layoutClass) {
                KlassLayoutClass.PHONE -> content()
                KlassLayoutClass.MEDIUM -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 820.dp)
                                .fillMaxWidth()
                                .fillMaxHeight(),
                        ) { content() }
                    }
                }
                KlassLayoutClass.WIDE -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        KlassWideSidebar()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 1180.dp)
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                            ) { content() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KlassWideSidebar() {
    val cobalt = Color(0xFF2563EB)
    val deep = Color(0xFF0B1120)
    Column(
        modifier = Modifier
            .width(308.dp)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(cobalt, deep)))
            .padding(horizontal = 30.dp, vertical = 42.dp),
    ) {
        Text(
            text = "MPI Klass",
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Mymensingh Polytechnic Institute",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Est. 1963",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(38.dp))
        listOf(
            "Class routines for every department, semester, shift and group",
            "Teachers directory and BTEB books library",
            "Classroom and lab availability at a glance",
            "Zed AI academic assistant",
            "Blood donor finder for everyone",
        ).forEach { feature ->
            Row(modifier = Modifier.padding(bottom = 16.dp)) {
                Text(text = "●", color = Color(0xFF2DD4BF), fontSize = 11.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = feature,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "এসো প্রযুক্তির পথে, প্রযুক্তিতে নিয়োজিত হও",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 21.sp,
        )
    }
}
