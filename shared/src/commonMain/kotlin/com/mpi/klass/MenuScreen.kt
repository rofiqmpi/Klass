package com.mpi.klass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpi.klass.theme.AutoModeIcon
import com.mpi.klass.theme.BackArrowIcon
import com.mpi.klass.theme.ProSectionLabel
import com.mpi.klass.theme.MinimalMenuList
import com.mpi.klass.theme.MinimalMenuItemSpec
import com.mpi.klass.theme.BookIcon
import com.mpi.klass.theme.CalendarDaysIcon
import com.mpi.klass.theme.CheckIcon
import com.mpi.klass.theme.ChevronRightIcon
import com.mpi.klass.theme.CloseIcon
import com.mpi.klass.theme.DarkModeIcon
import com.mpi.klass.theme.DayNightScene
import com.mpi.klass.theme.DoorOpenIcon
import com.mpi.klass.theme.DownloadIcon
import com.mpi.klass.theme.FeatureAccent
import com.mpi.klass.theme.GraduationCapIcon
import com.mpi.klass.theme.InfoCircleIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.LightModeIcon
import com.mpi.klass.theme.LocationDotIcon
import com.mpi.klass.theme.LoginIcon
import com.mpi.klass.theme.LogoutIcon
import com.mpi.klass.theme.MessageBubbleIcon
import com.mpi.klass.theme.NotificationIcon
import com.mpi.klass.theme.PaletteIcon
import com.mpi.klass.theme.PersonIcon
import com.mpi.klass.theme.ShieldIcon
import com.mpi.klass.theme.TelegramAnimatedIcon
import com.mpi.klass.theme.ThemeMode
import com.mpi.klass.theme.TrashCanIcon
import com.mpi.klass.theme.UsersGroupIcon
import kotlinx.coroutines.launch

private data class MenuTileSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: FeatureAccent,
    val badgeText: String? = null,
    val onClick: () -> Unit,
)

@Composable
fun MenuScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    role: UserRole? = null,
    currentThemeMode: ThemeMode = ThemeMode.DEFAULT,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onStudentClassClick: () -> Unit = {},
    onNoticeClick: () -> Unit = {},
    onClassroomClick: () -> Unit = {},
    onBooksClick: () -> Unit = {},
    onTeachersClick: () -> Unit = {},
    onRoutineManagerClick: () -> Unit = {},
    onTeacherPreferencesClick: () -> Unit = {},
    onAppearanceClick: () -> Unit = {},
    onSignInControlClick: () -> Unit = {},
    onAdminApprovalsClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    topContentPadding: Dp = 0.dp,
) {
    val currentLang = LocalAppLanguage.current
    val academicTiles = remember(role, isDark, currentLang) {
        buildList {
            if (role == UserRole.ADMIN) {
                add(
                    MenuTileSpec(
                        id = "routine_manager",
                        title = "Zed engine".localized(currentLang),
                        subtitle = "Generate, edit & publish schedules".localized(currentLang),
                        icon = CalendarDaysIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        badgeText = "Engine",
                        onClick = onRoutineManagerClick,
                    )
                )
            } else if (role == UserRole.TEACHER) {
                add(
                    MenuTileSpec(
                        id = "teacher_prefs",
                        title = "Teaching Subjects".localized(currentLang),
                        subtitle = "Department, shift & subject choices".localized(currentLang),
                        icon = GraduationCapIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        badgeText = "Setup",
                        onClick = onTeacherPreferencesClick,
                    )
                )
            }
            add(
                MenuTileSpec(
                    id = "books",
                    title = "Books library".localized(currentLang),
                    subtitle = "Subject syllabus, codes & credits".localized(currentLang),
                    icon = BookIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onBooksClick,
                )
            )
            if (role != null) {
                add(
                    MenuTileSpec(
                        id = "teachers",
                        title = "Teachers".localized(currentLang),
                        subtitle = "Faculty members & teaching subjects".localized(currentLang),
                        icon = GraduationCapIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onTeachersClick,
                    )
                )
            }
            add(
                MenuTileSpec(
                    id = "classrooms",
                    title = "Classrooms".localized(currentLang),
                    subtitle = "Room schedule & live availability".localized(currentLang),
                    icon = DoorOpenIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onClassroomClick,
                )
            )
        }
    }

    val campusServicesTiles = remember(isDark, role, currentLang) {
        buildList {
            add(
                MenuTileSpec(
                    id = "notices",
                    title = "Notifications".localized(currentLang),
                    subtitle = "Class reminders & campus updates".localized(currentLang),
                    icon = NotificationIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onNoticeClick,
                )
            )
            if (role == UserRole.STUDENT) {
                // Students have no profile: they change their class instead.
                add(
                    MenuTileSpec(
                        id = "student_class",
                        title = "My class".localized(currentLang),
                        subtitle = "Department, semester, shift & group".localized(currentLang),
                        icon = GraduationCapIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onStudentClassClick,
                    )
                )
            } else {
                add(
                    MenuTileSpec(
                        id = "profile",
                        title = "Profile".localized(currentLang),
                        subtitle = "Academic info & profile overview".localized(currentLang),
                        icon = PersonIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onProfileClick,
                    )
                )
            }
        }
    }

    val adminTiles = remember(role, isDark, currentLang) {
        if (role != UserRole.ADMIN) {
            emptyList()
        } else {
            listOf(
                MenuTileSpec(
                    id = "admin_signin_control",
                    title = "Sign-in Controls".localized(currentLang),
                    subtitle = "Teacher sign-in & sign-up permission".localized(currentLang),
                    icon = ShieldIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onSignInControlClick,
                ),
            )
        }
    }

    val themeLabel = when (currentThemeMode) {
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
        ThemeMode.DEFAULT -> "System"
    }

    MinimalBackdrop(isDark = isDark) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                if (topContentPadding > 0.dp) {
                    Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                    Spacer(modifier = Modifier.height(topContentPadding))
                }

                ProSectionLabel(
                    title = "Academic & Schedule".localized(),
                    accent = KlassFeaturePalette.routine(isDark).primary,
                    hindSiliguri = hindSiliguri,
                )
                MinimalMenuList(
                    items = academicTiles.map { tile ->
                        MinimalMenuItemSpec(
                            icon = tile.icon,
                            label = tile.title,
                            subtitle = tile.subtitle,
                            accent = tile.accent.primary,
                            badgeText = tile.badgeText,
                            testTag = "menu_tile_${tile.id}",
                            onClick = tile.onClick,
                        )
                    },
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                )

                SocialSectionDividerBand(isDark = isDark, height = 6.dp)
                ProSectionLabel(
                    title = "Campus & Tools".localized(),
                    accent = KlassFeaturePalette.routine(isDark).primary,
                    hindSiliguri = hindSiliguri,
                )
                MinimalMenuList(
                    items = campusServicesTiles.map { tile ->
                        MinimalMenuItemSpec(
                            icon = tile.icon,
                            label = tile.title,
                            subtitle = tile.subtitle,
                            accent = tile.accent.primary,
                            badgeText = tile.badgeText,
                            testTag = "menu_tile_${tile.id}",
                            onClick = tile.onClick,
                        )
                    },
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                )

                if (adminTiles.isNotEmpty()) {
                    SocialSectionDividerBand(isDark = isDark, height = 6.dp)
                    ProSectionLabel(
                        title = "Administration".localized(),
                        accent = KlassFeaturePalette.routine(isDark).primary,
                        hindSiliguri = hindSiliguri,
                    )
                    MinimalMenuList(
                        items = adminTiles.map { tile ->
                            MinimalMenuItemSpec(
                                icon = tile.icon,
                                label = tile.title,
                            subtitle = tile.subtitle,
                                accent = tile.accent.primary,
                                badgeText = tile.badgeText,
                                testTag = "menu_tile_${tile.id}",
                                onClick = tile.onClick,
                            )
                        },
                        isDark = isDark,
                        hindSiliguri = hindSiliguri,
                    )
                }

                SocialSectionDividerBand(isDark = isDark, height = 6.dp)
                ProSectionLabel(
                    title = "Preferences".localized(),
                    accent = KlassFeaturePalette.routine(isDark).primary,
                    hindSiliguri = hindSiliguri,
                )
                MinimalMenuList(
                    items = listOf(
                        MinimalMenuItemSpec(
                            icon = PaletteIcon,
                            label = "Appearance",
                            accent = KlassFeaturePalette.routine(isDark).primary,
                            badgeText = themeLabel,
                            testTag = "menu_tile_appearance",
                            onClick = onAppearanceClick,
                        ),
                    ),
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                )

                SocialSectionDividerBand(isDark = isDark, height = 6.dp)
                ProSectionLabel(
                    title = "Account",
                    accent = if (role != null) {
                        KlassFeaturePalette.routine(isDark).primary
                    } else {
                        KlassFeaturePalette.routine(isDark).primary
                    },
                    hindSiliguri = hindSiliguri,
                )
                MinimalMenuList(
                    items = when (role) {
                        UserRole.STUDENT -> listOf(
                            MinimalMenuItemSpec(
                                icon = LogoutIcon,
                                label = "Exit Student Mode",
                                accent = KlassFeaturePalette.routine(isDark).primary,
                                testTag = "menu_logout_button",
                                onClick = onSignOutClick,
                            ),
                        )
                        UserRole.TEACHER, UserRole.ADMIN -> listOf(
                            MinimalMenuItemSpec(
                                icon = LogoutIcon,
                                label = "Sign Out",
                                accent = KlassFeaturePalette.routine(isDark).primary,
                                testTag = "menu_logout_button",
                                onClick = onSignOutClick,
                            ),
                            MinimalMenuItemSpec(
                                icon = TrashCanIcon,
                                label = "Delete Account",
                                accent = KlassFeaturePalette.error(isDark).primary,
                                testTag = "menu_delete_account_button",
                                onClick = onDeleteAccountClick,
                            ),
                        )
                        null -> listOf(
                            MinimalMenuItemSpec(
                                icon = LoginIcon,
                                label = "Sign In",
                                accent = KlassFeaturePalette.routine(isDark).primary,
                                testTag = "menu_sign_in_button",
                                onClick = onSignInClick,
                            ),
                        )
                    },
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                )
            }
        }
    }
}

@Composable
fun AppearanceSubScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    currentThemeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    onNotifications: () -> Unit,
) {
    AppBackHandler(enabled = true) { onBack() }

    val cs = MaterialTheme.colorScheme
    val topControlBg = cs.surface.copy(alpha = 0.80f)
    val cardBg = cs.surface.copy(alpha = 0.96f)
    val subtleBorder = cs.outlineVariant.copy(alpha = 0.55f)
    val isBengali = LocalAppLanguage.current == AppLanguage.BENGALI

    val lightAccent = KlassFeaturePalette.books(isDark)
    val darkAccent = KlassFeaturePalette.profile(isDark)
    val defaultAccent = KlassFeaturePalette.teaching(isDark)

    data class ThemeOptionRowSpec(
        val mode: ThemeMode,
        val title: String,
        val subtitle: String,
        val icon: ImageVector,
        val accent: FeatureAccent,
        val tag: String,
    )

    val options = listOf(
        ThemeOptionRowSpec(
            mode = ThemeMode.LIGHT,
            title = if (isBengali) "লাইট মোড" else "Light Mode",
            subtitle = "উজ্জ্বল ও পরিষ্কার পেস্টেল ক্যানভাস".localized(),
            icon = LightModeIcon,
            accent = lightAccent,
            tag = "appearance_mode_light",
        ),
        ThemeOptionRowSpec(
            mode = ThemeMode.DARK,
            title = if (isBengali) "ডার্ক মোড" else "Dark Mode",
            subtitle = "গাঢ় অরোরা স্লেট কন্ট্রাস্ট".localized(),
            icon = DarkModeIcon,
            accent = darkAccent,
            tag = "appearance_mode_dark",
        ),
        ThemeOptionRowSpec(
            mode = ThemeMode.DEFAULT,
            title = if (isBengali) "সিস্টেম ডিফল্ট" else "System Default",
            subtitle = "ডিভাইসের ব্রাইটনেস সেটিং অনুযায়ী".localized(),
            icon = AutoModeIcon,
            accent = defaultAccent,
            tag = "appearance_mode_default",
        ),
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Consume taps on empty sky/illustration so touches never fall through to Menu/Home underneath.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        val bottomDockPadding = if (maxHeight > 660.dp) 24.dp else 14.dp
        val rowMinHeight = if (maxHeight > 640.dp) 70.dp else 56.dp

        // Non-interactive celestial sky & illustration (Light = Sun, Dark = Moon, Default = Sun + Moon).
        DayNightScene(
            themeMode = currentThemeMode,
            isDark = isDark,
            modifier = Modifier.fillMaxSize(),
        )

        // Minimal floating Back & Notification icons at the top corners.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .widthIn(max = 900.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = topControlBg,
                border = BorderStroke(1.dp, subtleBorder),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("appearance_back_button"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = BackArrowIcon,
                        contentDescription = "Back",
                        tint = cs.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                onClick = onNotifications,
                shape = CircleShape,
                color = topControlBg,
                border = BorderStroke(1.dp, subtleBorder),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("appearance_notifications_button"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = NotificationIcon,
                        contentDescription = "Notifications",
                        tint = cs.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Bottom 3-row radio theme selector card matching reference design cleanly on Mobile & Web.
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cardBg,
            border = BorderStroke(1.dp, subtleBorder),
            tonalElevation = 4.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomDockPadding)
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, spec ->
                    val selected = spec.mode == currentThemeMode
                    val rowBg by animateColorAsState(
                        targetValue = if (selected) spec.accent.softTint else Color.Transparent,
                        animationSpec = tween(220),
                        label = "ThemeRowBg_${spec.mode.name}",
                    )
                    val titleColor by animateColorAsState(
                        targetValue = if (selected) spec.accent.primary else cs.onSurface,
                        animationSpec = tween(220),
                        label = "ThemeRowTitle_${spec.mode.name}",
                    )
                    val radioRingColor by animateColorAsState(
                        targetValue = if (selected) spec.accent.primary else cs.onSurfaceVariant.copy(alpha = 0.65f),
                        animationSpec = tween(220),
                        label = "ThemeRowRadio_${spec.mode.name}",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = rowMinHeight)
                            .background(rowBg)
                            .clickable { onThemeModeChange(spec.mode) }
                            .testTag(spec.tag),
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 6.dp)
                                    .width(3.dp)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(spec.accent.primary.copy(alpha = 0.45f)),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = spec.accent.softTint,
                                border = BorderStroke(1.dp, spec.accent.borderTint),
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = spec.icon,
                                        contentDescription = null,
                                        tint = spec.accent.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = spec.title,
                                    fontFamily = hindSiliguri,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = spec.subtitle,
                                    fontFamily = hindSiliguri,
                                    fontSize = 13.sp,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .border(width = 2.dp, color = radioRingColor, shape = CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(spec.accent.primary),
                                    )
                                }
                            }
                        }
                    }

                    if (index < options.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = cs.outlineVariant.copy(alpha = 0.50f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SignInControlSubScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    onBack: () -> Unit,
) {
    val adminAccent = KlassFeaturePalette.routine(isDark)
    val coroutineScope = rememberCoroutineScope()
    var signInControl by remember { mutableStateOf(SignInControlConfig()) }
    var isLoading by remember { mutableStateOf(true) }
    var isUpdating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            signInControl = RoleConfig.fetchSignInControl()
        } finally {
            isLoading = false
        }
    }

    fun updateControl(updated: SignInControlConfig) {
        signInControl = updated
        isUpdating = true
        coroutineScope.launch {
            try {
                RoleConfig.saveSignInControl(updated)
            } finally {
                isUpdating = false
            }
        }
    }

    MinimalFullScreenSheet(
        title = "Sign-in Controls".localized(),
        subtitle = "Teacher access switch".localized(),
        levelLabel = "Menu › Admin",
        icon = ShieldIcon,
        accent = adminAccent.primary,
        isDark = isDark,
        hindSiliguri = hindSiliguri,
        onDismiss = onBack,
        closeTestTag = "signin_control_back_button",
    ) {
        if (isLoading) {
            KlassHeroAndToggleListSkeleton(
                isDark = isDark,
                rowCount = 1,
                showSwitchPills = true,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                ProSectionLabel(
                    title = "Teacher Access".localized(),
                    accent = adminAccent.primary,
                    hindSiliguri = hindSiliguri,
                )
                SocialSurfaceBlock(isDark = isDark, showTopHairline = true, showBottomHairline = true) {
                    SignInToggleRow(
                        title = "Teacher Sign-In & Sign-Up".localized(),
                        subtitle = "Allow new teachers to sign up; existing teachers can always sign in.".localized(),
                        icon = GraduationCapIcon,
                        accent = KlassFeaturePalette.routine(isDark).primary,
                        isDark = isDark,
                        checked = signInControl.teacherSignInEnabled,
                        enabled = !isUpdating,
                        hindSiliguri = hindSiliguri,
                        onToggle = { updateControl(signInControl.copy(teacherSignInEnabled = it)) },
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SignInToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isDark: Boolean,
    checked: Boolean,
    enabled: Boolean,
    hindSiliguri: FontFamily,
    onToggle: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = if (isDark) 0.22f else 0.12f),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                TelegramAnimatedIcon(
                    icon = icon,
                    contentDescription = null,
                    tint = accent,
                    size = 19.dp,
                    triggerKey = if (checked) 1 else 0,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = hindSiliguri,
                color = cs.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = hindSiliguri),
                color = cs.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
            ),
        )
    }
}

@Composable
fun AppUpdateManagerSubScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val currentLang = LocalAppLanguage.current
    val updateAccent = KlassFeaturePalette.routine(isDark)
    val coroutineScope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(true) }
    var latestVersion by remember { mutableStateOf("") }
    var apkUrl by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val loaded = RoleConfig.fetchAppUpdateConfig()
            enabled = loaded.enabled
            latestVersion = loaded.latestVersion
            apkUrl = loaded.apkUrl
            notes = loaded.notes
        } finally {
            isLoading = false
        }
    }

    fun saveConfig() {
        val cleanVersion = latestVersion.trim().removePrefix("v").removePrefix("V").trim()
        val normalizedUrl = KlassUpdateUtils.normalizeApkDownloadUrl(apkUrl)
        if (enabled && (cleanVersion.isBlank() || normalizedUrl.isBlank())) {
            showToast("Please enter both a version and an APK download link.")
            return
        }
        if (normalizedUrl.isNotBlank() && !normalizedUrl.startsWith("https://", ignoreCase = true)) {
            showToast("Please enter a valid https:// APK download link.")
            return
        }
        isSaving = true
        coroutineScope.launch {
            try {
                val res = RoleConfig.saveAppUpdateConfig(
                    AppUpdateConfig(
                        enabled = enabled,
                        latestVersion = cleanVersion,
                        apkUrl = normalizedUrl,
                        notes = notes.trim(),
                        force = true,
                    ),
                )
                if (res.isSuccess) {
                    apkUrl = normalizedUrl
                    latestVersion = cleanVersion
                    showToast("App update configuration saved successfully!")
                } else {
                    showToast(
                        res.exceptionOrNull()?.message
                            ?: "Could not save to Firestore.",
                    )
                }
            } finally {
                isSaving = false
            }
        }
    }

    MinimalFullScreenSheet(
        title = "App Updates".localized(),
        subtitle = KlassRuntimeConfig.installedVersionName.ifBlank { null }?.let { "Installed: v$it" }
            ?: "Firebase remote update feed",
        levelLabel = "Menu › Admin",
        icon = DownloadIcon,
        accent = updateAccent.primary,
        isDark = isDark,
        hindSiliguri = hindSiliguri,
        onDismiss = onBack,
        closeTestTag = "app_update_manager_back_button",
        headerActions = {
            HeaderSavePillButton(
                text = "Publish".localized(),
                accent = updateAccent.primary,
                isDark = isDark,
                hindSiliguri = hindSiliguri,
                isLoading = isSaving,
                enabled = !isLoading && !isSaving,
                onClick = { saveConfig() },
            )
        },
    ) {
        if (isLoading) {
            KlassHeroAndToggleListSkeleton(
                isDark = isDark,
                rowCount = 3,
                showSwitchPills = true,
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                ProSectionLabel(
                    title = "Private Repo Safe Update Channel".localized(),
                    accent = updateAccent.primary,
                    hindSiliguri = hindSiliguri,
                )
                SocialSurfaceBlock(isDark = isDark, showTopHairline = true, showBottomHairline = true) {
                    SignInToggleRow(
                        title = "Enable In-App Update".localized(),
                        subtitle = "Prompt users automatically when a newer version is set".localized(),
                        icon = DownloadIcon,
                        accent = updateAccent.primary,
                        isDark = isDark,
                        checked = enabled,
                        enabled = !isSaving,
                        hindSiliguri = hindSiliguri,
                        onToggle = { enabled = it },
                    )
                    SocialInsetDivider(startIndent = 72.dp)
                    SignInToggleRow(
                        title = "Mandatory update",
                        subtitle = "Users must install the update to continue using the app.",
                        icon = ShieldIcon,
                        accent = KlassFeaturePalette.routine(isDark).primary,
                        isDark = isDark,
                        checked = true,
                        enabled = false,
                        hindSiliguri = hindSiliguri,
                        onToggle = {},
                    )
                }

                SocialSectionDividerBand(isDark = isDark, height = 6.dp)
                ProSectionLabel(
                    title = "Release Details (Firestore)".localized(),
                    accent = updateAccent.primary,
                    hindSiliguri = hindSiliguri,
                )
                SocialSurfaceBlock(isDark = isDark, showTopHairline = true, showBottomHairline = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = latestVersion,
                            onValueChange = { latestVersion = it },
                            label = { Text("Latest Version (e.g. 1.0.12)".localized(), fontFamily = hindSiliguri) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = updateAccent.primary,
                                focusedLabelColor = updateAccent.primary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_update_version_input"),
                        )

                        OutlinedTextField(
                            value = apkUrl,
                            onValueChange = { apkUrl = it },
                            label = { Text("Public APK URL (Public Releases Repo / Drive)".localized(), fontFamily = hindSiliguri) },
                            placeholder = { Text("https://github.com/user/Klass-Releases/releases/download/v1.0.12/Klass-release.apk".localized(), fontSize = 12.sp) },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = updateAccent.primary,
                                focusedLabelColor = updateAccent.primary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_update_url_input"),
                        )

                        Text(
                            text = "নোট: প্রাইভেট GitHub রিপোর লিংক ইউজারদের ফোনে কাজ করে না। কোড প্রাইভেট রেখেই একটি পাবলিক শুধু-রিলিজ রিপো (যেমন Klass-Releases) অথবা Google Drive ('Anyone with link')-এ APK দিয়ে লিংকটি এখানে দিন।".localized(),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            fontFamily = hindSiliguri,
                            color = cs.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("What's New (Optional)".localized(), fontFamily = hindSiliguri) },
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = updateAccent.primary,
                                focusedLabelColor = updateAccent.primary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_update_notes_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            KlassTonalButton(
                                text = "Test Update Check".localized(),
                                accent = KlassFeaturePalette.routine(isDark).primary,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                                modifier = Modifier.weight(1f),
                                onClick = { KlassRuntimeConfig.onManualCheckForUpdate?.invoke() },
                            )
                        }
                    }
                }
            }
        }
    }
}
