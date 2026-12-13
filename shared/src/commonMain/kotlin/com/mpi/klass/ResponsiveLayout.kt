package com.mpi.klass

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * Web has its own minimal, clean design (not a stretched copy of mobile),
 * modelled on Facebook's web layout: a slim top header, and on wide screens
 * a three-column grid — left menu column, centre content, right
 * notifications/info column. Medium keeps the left menu; phone is a single
 * column with header navigation. No mobile-style bottom bar on web.
 */
enum class KlassLayoutClass { PHONE, MEDIUM, WIDE }

val LocalKlassLayoutClass = staticCompositionLocalOf { KlassLayoutClass.PHONE }

/** Web shell navigation request (route name), consumed by the home screens. */
val LocalKlassWebNavRequest = staticCompositionLocalOf<MutableState<String?>> {
    mutableStateOf<String?>(null)
}

@Composable
fun KlassResponsiveShell(content: @Composable () -> Unit) {
    if (!isWebPlatform) {
        CompositionLocalProvider(LocalKlassLayoutClass provides KlassLayoutClass.PHONE) {
            content()
        }
        return
    }
    val navRequest = remember { mutableStateOf<String?>(null) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layoutClass = when {
            maxWidth > 1024.dp -> KlassLayoutClass.WIDE
            maxWidth >= 600.dp -> KlassLayoutClass.MEDIUM
            else -> KlassLayoutClass.PHONE
        }
        CompositionLocalProvider(
            LocalKlassLayoutClass provides layoutClass,
            LocalKlassWebNavRequest provides navRequest,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                KlassWebHeader(layoutClass) { navRequest.value = it }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 18.dp,
                            vertical = if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 16.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(
                        if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 18.dp,
                    ),
                ) {
                    if (layoutClass != KlassLayoutClass.PHONE) {
                        KlassWebMenuColumn(
                            modifier = Modifier.width(
                                if (layoutClass == KlassLayoutClass.WIDE) 272.dp else 216.dp,
                            ),
                        ) { navRequest.value = it }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(
                                    max = when (layoutClass) {
                                        KlassLayoutClass.PHONE -> maxWidth
                                        KlassLayoutClass.MEDIUM -> 820.dp
                                        KlassLayoutClass.WIDE -> 900.dp
                                    },
                                )
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .then(
                                    if (layoutClass == KlassLayoutClass.PHONE) {
                                        Modifier
                                    } else {
                                        Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(16.dp),
                                            )
                                    },
                                ),
                        ) { content() }
                    }
                    if (layoutClass == KlassLayoutClass.WIDE) {
                        KlassWebInfoColumn(
                            modifier = Modifier.width(312.dp),
                        ) { navRequest.value = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun KlassWebHeader(
    layoutClass: KlassLayoutClass,
    onNavigate: (String) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = if (layoutClass == KlassLayoutClass.PHONE) 14.dp else 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(Res.drawable.splash),
            contentDescription = "MPI Klass logo",
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.width(11.dp))
        Column {
            Text(
                text = "MPI Klass",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 20.sp,
            )
            if (layoutClass != KlassLayoutClass.PHONE) {
                Text(
                    text = "Mymensingh Polytechnic Institute",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 13.sp,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (layoutClass == KlassLayoutClass.PHONE) {
            HeaderNavButton("Home") { onNavigate("home") }
            Spacer(modifier = Modifier.width(8.dp))
            HeaderNavButton("Menu") { onNavigate("menu") }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Surface(
            onClick = { uriHandler.openUri("https://rofiqmpi.github.io/Klass/download/") },
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFF2563EB),
        ) {
            Text(
                text = "Download App",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun HeaderNavButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
        )
    }
}

private data class WebMenuItem(val label: String, val route: String, val dot: Color)

@Composable
private fun KlassWebMenuColumn(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit,
) {
    val items = listOf(
        WebMenuItem("Home", "home", Color(0xFF2563EB)),
        WebMenuItem("Menu", "menu", Color(0xFF7C3AED)),
        WebMenuItem("BTEB Books", "books", Color(0xFFB45309)),
        WebMenuItem("Classrooms & Labs", "classrooms", Color(0xFFBE123C)),
        WebMenuItem("Notifications", "notification", Color(0xFF0F766E)),
        WebMenuItem("Profile", "profile", Color(0xFF4338CA)),
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
    ) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onNavigate(item.route) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(item.dot),
                )
                Spacer(modifier = Modifier.width(13.dp))
                Text(
                    text = item.label,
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
private fun KlassWebInfoColumn(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        InfoCard(title = "Notifications") {
            Text(
                text = "Class reminders and institute notices appear here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                onClick = { onNavigate("notification") },
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF2563EB),
            ) {
                Text(
                    text = "Open notifications",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                )
            }
        }
        InfoCard(title = "Mymensingh Polytechnic Institute") {
            Text(
                text = "Est. 1963 · Class routines for every department, semester, shift and group, " +
                    "teachers directory, BTEB books library, classroom availability, " +
                    "Zed AI assistant and blood donor finder.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(18.dp),
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}
