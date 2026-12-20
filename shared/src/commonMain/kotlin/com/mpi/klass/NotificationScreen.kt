package com.mpi.klass

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private data class NoticeItem(
    val id: String,
    val title: String,
    val detail: String,
    val onClick: (() -> Unit)? = null,
)

/**
 * Notice — one single list: things that need the user's action first, then
 * upcoming class reminders. No separate detail screens.
 */
@Composable
fun NoticeScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    topContentPadding: Dp = 0.dp,
    role: UserRole? = null,
    email: String = "",
    studentSetup: StudentLocalSetup? = null,
    teacherPref: TeacherSchedulingPref? = null,
    publishedPlan: RoutinePlan? = null,
    onNavigateToRoute: (String) -> Unit = {},
    onFullScreenOverlayChange: (Boolean) -> Unit = {},
) {
    var activePlan by remember(publishedPlan) { mutableStateOf(publishedPlan) }
    var isLoading by remember { mutableStateOf(publishedPlan == null) }
    var permissionGranted by remember { mutableStateOf(hasNotificationPermission()) }
    var alerts by remember { mutableStateOf<List<ScheduledClassAlert>>(emptyList()) }

    val permissionLauncher = rememberNotificationPermissionLauncher { granted ->
        permissionGranted = granted
        if (granted) {
            sendInstantTestPushNotification(
                title = "Notifications on",
                body = "You will get a reminder before each class.",
            )
            showToast("Notifications enabled")
        } else {
            showToast("Allow notifications in Settings to get class reminders.")
        }
    }

    LaunchedEffect(email, role, publishedPlan) {
        isLoading = true
        try {
            if (activePlan == null) {
                activePlan = fetchRoutinePlanFromFirestore("master_6m_published")
            }
            permissionGranted = hasNotificationPermission()
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(activePlan, role, email, studentSetup, permissionGranted) {
        val plan = activePlan
        if (plan == null) {
            alerts = emptyList()
            return@LaunchedEffect
        }
        val userEntries = PushScheduleMath.filterUserEntriesForAlerts(
            plan = plan,
            role = role,
            email = email,
            studentSetup = studentSetup,
        )
        alerts = if (userEntries.isEmpty()) {
            cancelAllClassPushNotifications()
            emptyList()
        } else {
            syncAutomaticClassPushNotifications(
                entries = userEntries,
                config = plan.config,
                role = role,
                prefs = getNotificationPrefs(),
            )
        }
    }

    val notices = remember(role, studentSetup, teacherPref, activePlan, permissionGranted, alerts) {
        buildList {
            if (role == UserRole.STUDENT &&
                (studentSetup == null || !studentSetup.isComplete)
            ) {
                add(
                    NoticeItem(
                        id = "action_complete_profile",
                        title = "Set your class",
                        detail = "Department, semester, shift and group",
                        onClick = { onNavigateToRoute("student_class") },
                    )
                )
            }
            if (role == UserRole.TEACHER &&
                (teacherPref == null || !teacherPref.schedulingSetupComplete)
            ) {
                add(
                    NoticeItem(
                        id = "action_teacher_prefs",
                        title = "Set your teaching subjects",
                        detail = "My preferences",
                        onClick = { onNavigateToRoute("teacher_prefs") },
                    )
                )
            }
            if (role == UserRole.ADMIN && activePlan == null) {
                add(
                    NoticeItem(
                        id = "action_admin_publish",
                        title = "No routine published",
                        detail = "Routine generator",
                        onClick = { onNavigateToRoute("routine_manager") },
                    )
                )
            }
            if (!permissionGranted) {
                add(
                    NoticeItem(
                        id = "action_enable_push",
                        title = "Turn on notifications",
                        detail = "Class reminders",
                        onClick = { permissionLauncher() },
                    )
                )
            }
            if (role == null) {
                add(
                    NoticeItem(
                        id = "action_guest_signin",
                        title = "Teacher / Admin sign in",
                        detail = "",
                        onClick = { onNavigateToRoute("sign_in") },
                    )
                )
            }
            alerts.forEach { alert ->
                add(
                    NoticeItem(
                        id = alert.id,
                        title = alert.subjectTitle.ifBlank { alert.subjectCode },
                        detail = "${alert.day}  •  ${alert.classTimeRange}" +
                            if (alert.roomNumber.isNotBlank()) "  •  Room ${alert.roomNumber}" else "",
                    )
                )
            }
        }
    }

    LaunchedEffect(notices) {
        NotificationSeenStore.setActiveIds(notices.map { it.id })
    }

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        when {
            isLoading && notices.isEmpty() -> MinimalLoading()
            notices.isEmpty() -> MinimalEmptyText("No notices", hindSiliguri)
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(notices, key = { it.id }) { notice ->
                    MinimalListRow(
                        title = notice.title,
                        leadingText = "!", 
                        detail = notice.detail,
                        hindSiliguri = hindSiliguri,
                        onClick = notice.onClick,
                    )
                }
            }
        }
    }
}
