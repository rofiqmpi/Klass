package com.mpi.klass

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.splash
import org.jetbrains.compose.resources.painterResource

/**
 * Responsive size classes for the web build:
 * Phone < 600dp, Medium 600-1024dp, Wide > 1024dp.
 * Android always uses the Phone layout, exactly as before.
 *
 * Web gets its own design (not a stretched copy of the mobile app):
 * a slim top header bar at every size (no left sidebar), content in a
 * centred column with a sensible max width on medium/wide screens.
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
        val contentMaxWidth = when (layoutClass) {
            KlassLayoutClass.PHONE -> maxWidth
            KlassLayoutClass.MEDIUM -> 820.dp
            KlassLayoutClass.WIDE -> 900.dp
        }
        CompositionLocalProvider(LocalKlassLayoutClass provides layoutClass) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceContainerLowest,
                                MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ),
                    ),
            ) {
                KlassWebHeader(layoutClass)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 18.dp,
                            vertical = if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 16.dp,
                        ),
                ) {
                    if (layoutClass != KlassLayoutClass.PHONE) {
                        KlassWebMenuColumn(
                            modifier = Modifier.width(
                                if (layoutClass == KlassLayoutClass.WIDE) 272.dp else 216.dp,
                            ),
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = contentMaxWidth)
                                .fillMaxWidth()
                                .fillMaxHeight(),
                        ) { content() }
                    }
                    if (layoutClass == KlassLayoutClass.WIDE) {
                        Spacer(modifier = Modifier.width(18.dp))
                        KlassWebInfoColumn(modifier = Modifier.width(312.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun KlassWebHeader(layoutClass: KlassLayoutClass) {
    val cobalt = Color(0xFF2563EB)
    val deep = Color(0xFF0B2A6B)
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(Brush.horizontalGradient(listOf(deep, cobalt)))
            .padding(horizontal = if (layoutClass == KlassLayoutClass.PHONE) 14.dp else 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(Res.drawable.splash),
            contentDescription = "MPI Klass logo",
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = "MPI Klass",
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 21.sp,
            )
            if (layoutClass != KlassLayoutClass.PHONE) {
                Text(
                    text = "Mymensingh Polytechnic Institute",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 14.sp,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (layoutClass == KlassLayoutClass.WIDE) {
            Text(
                text = "এসো প্রযুক্তির পানে, প্রযুক্তিতে নিয়োজিত হও",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(22.dp))
        }
        Surface(
            onClick = { uriHandler.openUri("https://rofiqmpi.github.io/Klass/download/") },
            shape = RoundedCornerShape(999.dp),
            color = Color.White,
        ) {
            Text(
                text = "Download App",
                color = deep,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun KlassWebMenuColumn(modifier: Modifier = Modifier) {
    val items = listOf(
        "Home" to Color(0xFF2563EB),
        "Menu" to Color(0xFF7C3AED),
        "BTEB Books" to Color(0xFFB45309),
        "Classrooms & Labs" to Color(0xFFBE123C),
        "Notifications" to Color(0xFF0F766E),
        "Profile" to Color(0xFF4338CA),
    )
    Column(modifier = modifier.fillMaxHeight()) {
        items.forEach { (label, dot) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dot),
                )
                Spacer(modifier = Modifier.width(13.dp))
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "এসো প্রযুক্তির পানে, প্রযুক্তিতে নিয়োজিত হও",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
    }
}

@Composable
private fun KlassWebInfoColumn(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(18.dp),
        ) {
            Text(
                text = "Notifications",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Class reminders and institute notices appear here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(18.dp),
        ) {
            Text(
                text = "Mymensingh Polytechnic Institute",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Est. 1963 · Class routines, teachers directory, BTEB books, " +
                    "classroom availability, Zed AI and blood donor finder.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}
