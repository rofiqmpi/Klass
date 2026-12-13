package com.mpi.klass

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpi.klass.theme.BookIcon
import com.mpi.klass.theme.CalendarDaysIcon
import com.mpi.klass.theme.DownloadIcon
import com.mpi.klass.theme.HomeIcon
import com.mpi.klass.theme.LayerGroupIcon
import com.mpi.klass.theme.NotificationIcon
import com.mpi.klass.theme.PersonIcon
import com.mpi.klass.theme.UsersGroupIcon
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.imgweblt
import klass.shared.generated.resources.splash
import org.jetbrains.compose.resources.painterResource

/**
 * Responsive size classes for the web build:
 * Phone < 600dp, Medium 600-1024dp, Wide > 1024dp.
 * Android always uses the Phone layout, exactly as before.
 *
 * Web gets its own Facebook-style design (not a stretched copy of the
 * mobile app): clean white top bar (logo + search pill left, nav icons
 * centre, action circles right), left menu column with icon rows and a
 * profile row, centre content, right info cards — over a lightly hazy
 * (ঝাপসা) campus background that stays visible but never fights the text.
 */
enum class KlassLayoutClass { PHONE, MEDIUM, WIDE }

val LocalKlassLayoutClass = staticCompositionLocalOf { KlassLayoutClass.PHONE }

private val FbBlue = Color(0xFF1877F2)
private val FbInk = Color(0xFF050505)
private val FbGrey = Color(0xFF65676B)
private val FbChip = Color(0xFFE4E6EB)
private val FbHover = Color(0xFFF0F2F5)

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
        val layoutClass = when {
            screenW > 1024.dp -> KlassLayoutClass.WIDE
            screenW >= 600.dp -> KlassLayoutClass.MEDIUM
            else -> KlassLayoutClass.PHONE
        }
        val contentMaxWidth = when (layoutClass) {
            KlassLayoutClass.PHONE -> screenW
            KlassLayoutClass.MEDIUM -> 760.dp
            KlassLayoutClass.WIDE -> 880.dp
        }
        CompositionLocalProvider(LocalKlassLayoutClass provides layoutClass) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Lightly hazy campus background: visible, soft, readable.
                if (layoutClass != KlassLayoutClass.PHONE) {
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
                Column(modifier = Modifier.fillMaxSize()) {
                    KlassWebTopBar(layoutClass)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 20.dp,
                                vertical = if (layoutClass == KlassLayoutClass.PHONE) 0.dp else 18.dp,
                            ),
                    ) {
                        if (layoutClass != KlassLayoutClass.PHONE) {
                            KlassWebMenuColumn(
                                modifier = Modifier.width(
                                    if (layoutClass == KlassLayoutClass.WIDE) 300.dp else 232.dp,
                                ),
                            )
                            Spacer(modifier = Modifier.width(20.dp))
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
                            Spacer(modifier = Modifier.width(20.dp))
                            KlassWebInfoColumn(modifier = Modifier.width(320.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KlassWebTopBar(layoutClass: KlassLayoutClass) {
    val uriHandler = LocalUriHandler.current
    val session = remember { loadUserSession() }
    val displayName = session?.name?.takeIf { it.isNotBlank() } ?: "Guest"
    Surface(
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = if (layoutClass == KlassLayoutClass.PHONE) 12.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: logo + name + search pill (Facebook style)
            Image(
                painter = painterResource(Res.drawable.splash),
                contentDescription = "Klass logo",
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Klass",
                color = FbBlue,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (layoutClass != KlassLayoutClass.PHONE) {
                Spacer(modifier = Modifier.width(16.dp))
                Row(
                    modifier = Modifier
                        .widthIn(max = 240.dp)
                        .fillMaxWidth(0.6f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(FbHover)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Search Klass",
                        color = FbGrey,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            // Centre nav icons (wide only, like Facebook)
            if (layoutClass == KlassLayoutClass.WIDE) {
                KlassTopNavIcon(HomeIcon, "Home", selected = true)
                KlassTopNavIcon(CalendarDaysIcon, "Routine", selected = false)
                KlassTopNavIcon(BookIcon, "Books", selected = false)
                KlassTopNavIcon(UsersGroupIcon, "Classrooms", selected = false)
                Spacer(modifier = Modifier.weight(1f))
            }
            // Right: action circles
            KlassTopActionCircle(DownloadIcon, "Download App") {
                uriHandler.openUri("https://rofiqmpi.github.io/Klass/download/")
            }
            Spacer(modifier = Modifier.width(10.dp))
            KlassTopActionCircle(NotificationIcon, "Notifications") { }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(FbBlue),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = displayName.take(1).uppercase(),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun KlassTopNavIcon(icon: ImageVector, label: String, selected: Boolean) {
    Column(
        modifier = Modifier
            .width(112.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .clickable { },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) FbBlue else FbGrey,
                modifier = Modifier.size(27.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) FbBlue else Color.Transparent),
        )
    }
}

@Composable
private fun KlassTopActionCircle(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(FbChip)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = FbInk,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun KlassWebMenuColumn(modifier: Modifier = Modifier) {
    val session = remember { loadUserSession() }
    val displayName = session?.name?.takeIf { it.isNotBlank() } ?: "Guest User"
    val items = listOf(
        Triple("Home", HomeIcon, FbBlue),
        Triple("Menu", LayerGroupIcon, Color(0xFF7C3AED)),
        Triple("BTEB Books", BookIcon, Color(0xFFB45309)),
        Triple("Classrooms & Labs", UsersGroupIcon, Color(0xFFBE123C)),
        Triple("Notifications", NotificationIcon, Color(0xFF0F766E)),
        Triple("Profile", PersonIcon, Color(0xFF4338CA)),
    )
    Column(modifier = modifier.fillMaxHeight()) {
        // Profile row, like Facebook's left column top
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.92f))
                .border(1.dp, Color(0xFFE4E6EB), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(FbBlue),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = displayName.take(1).uppercase(),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = displayName,
                    color = FbInk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Mymensingh Polytechnic Institute",
                    color = FbGrey,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        items.forEachIndexed { index, (label, icon, tint) ->
            val selected = index == 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) Color.White.copy(alpha = 0.95f)
                        else Color.Transparent,
                    )
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, Color(0xFFE4E6EB), RoundedCornerShape(12.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(modifier = Modifier.width(13.dp))
                Text(
                    text = label,
                    color = FbInk,
                    fontSize = 15.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "এসো প্রযুক্তির পানে, প্রযুক্তিতে নিয়োজিত হও",
            color = FbGrey,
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
        KlassInfoCard(
            icon = NotificationIcon,
            tint = Color(0xFF0F766E),
            title = "Notifications",
            body = "Class reminders and institute notices appear here.",
        )
        Spacer(modifier = Modifier.height(16.dp))
        KlassInfoCard(
            icon = CalendarDaysIcon,
            tint = FbBlue,
            title = "Class Routine",
            body = "Today's classes are highlighted in the routine table. " +
                "Tap the filter pill above the table to switch department, semester or group.",
        )
        Spacer(modifier = Modifier.height(16.dp))
        KlassInfoCard(
            icon = BookIcon,
            tint = Color(0xFFB45309),
            title = "Mymensingh Polytechnic Institute",
            body = "Est. 1963 · Class routines, teachers directory, BTEB books, " +
                "classroom availability, Zed AI and blood donor finder.",
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Klass · Web + Mobile",
            color = FbGrey,
            fontSize = 12.5.sp,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

@Composable
private fun KlassInfoCard(icon: ImageVector, tint: Color, title: String, body: String) {
    Surface(
        color = Color.White.copy(alpha = 0.96f),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(11.dp))
                Text(
                    text = title,
                    color = FbInk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = body,
                color = FbGrey,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}
