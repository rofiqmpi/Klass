package com.mpi.klass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpi.klass.theme.BackArrowIcon
import com.mpi.klass.theme.EnvelopeSolidIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.SendIcon

/**
 * Unified sign-up / sign-in confirmation, shared by students and teachers.
 *
 * There is no separate sign-up wizard and no password: both categories use
 * the same panel on the Welcome screen (Google, or an email sign-in link).
 * After a link is emailed this screen tells the user to open it; tapping
 * the link completes sign-in and the account document is created then if
 * registration is open for the chosen category.
 */
@Composable
fun UnifiedEmailLinkSentScreen(
    email: String,
    category: UserRole,
    hindSiliguri: FontFamily,
    isDark: Boolean = isSystemInDarkTheme(),
    isResending: Boolean = false,
    onResendLink: () -> Unit,
    onBackToWelcome: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val accent = KlassFeaturePalette.routine(isDark).primary
    val categoryLabel = when (category) {
        UserRole.TEACHER -> "শিক্ষক"
        UserRole.STUDENT -> "শিক্ষার্থী"
        UserRole.ADMIN -> "এডমিন"
    }

    AppBackHandler(enabled = true) { onBackToWelcome() }

    MinimalBackdrop(
        isDark = isDark,
        focusAccent = accent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onBackToWelcome,
                    shape = CircleShape,
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, cs.outlineVariant),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("email_link_sent_back_button"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = BackArrowIcon,
                            contentDescription = "পেছনে",
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Text(
                    text = "$categoryLabel সাইন ইন",
                    color = cs.onSurface,
                    fontFamily = hindSiliguri,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.22f else 0.13f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.36f)),
                    modifier = Modifier.size(84.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = EnvelopeSolidIcon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "সাইন-ইন লিংক পাঠানো হয়েছে",
                    color = cs.onSurface,
                    fontFamily = hindSiliguri,
                    fontSize = 22.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "$email ঠিকানায় একটি সাইন-ইন লিংক পাঠানো হয়েছে। " +
                        "ইমেইলটি খুলে লিংকে চাপ দিলেই $categoryLabel হিসেবে সাইন ইন সম্পন্ন হবে। " +
                        "কোনো পাসওয়ার্ড লাগবে না।",
                    color = cs.onSurfaceVariant,
                    fontFamily = hindSiliguri,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center,
                )
            }

            KlassPrimaryButton(
                text = if (isResending) "আবার পাঠানো হচ্ছে…" else "লিংক আবার পাঠান",
                icon = SendIcon,
                customPrimaryColor = accent,
                isDark = isDark,
                isLoading = isResending,
                enabled = !isResending,
                hindSiliguri = hindSiliguri,
                height = 52.dp,
                cornerRadius = 12.dp,
                testTag = "email_link_resend_button",
                modifier = Modifier.fillMaxWidth(),
                onClick = onResendLink,
            )
            Spacer(Modifier.height(10.dp))
            KlassPrimaryButton(
                text = "পেছনে যান",
                isPrimaryAccent = false,
                isDark = isDark,
                hindSiliguri = hindSiliguri,
                height = 52.dp,
                cornerRadius = 12.dp,
                testTag = "email_link_sent_done_button",
                modifier = Modifier.fillMaxWidth(),
                onClick = onBackToWelcome,
            )
        }
    }
}
