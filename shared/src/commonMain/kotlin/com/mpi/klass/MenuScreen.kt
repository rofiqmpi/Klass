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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpi.klass.theme.AutoModeIcon
import com.mpi.klass.theme.BackArrowIcon
import com.mpi.klass.theme.MinimalMenuList
import com.mpi.klass.theme.MinimalMenuItemSpec
import com.mpi.klass.theme.BookIcon
import com.mpi.klass.theme.CalendarDaysIcon
import com.mpi.klass.theme.DarkModeIcon
import com.mpi.klass.theme.DayNightScene
import com.mpi.klass.theme.DoorOpenIcon
import com.mpi.klass.theme.FeatureAccent
import com.mpi.klass.theme.GraduationCapIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.LightModeIcon
import com.mpi.klass.theme.LoginIcon
import com.mpi.klass.theme.LogoutIcon
import com.mpi.klass.theme.NotificationIcon
import com.mpi.klass.theme.PaletteIcon
import com.mpi.klass.theme.PersonIcon
import com.mpi.klass.theme.ShieldIcon
import com.mpi.klass.theme.ThemeMode
import com.mpi.klass.theme.TrashCanIcon
import com.mpi.klass.theme.UsersGroupIcon
import kotlinx.coroutines.launch

private data class MenuTileSpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val accent: FeatureAccent,
    val onClick: () -> Unit,
)

/**
 * Menu — few plain rows, no subtitle text. Guest (role = null) sees only
 * Subjects, Rooms, Notice and Appearance.
 */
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
    onRoomsClick: () -> Unit = {},
    onSubjectsClick: () -> Unit = {},
    onTeachersClick: () -> Unit = {},
    onRoutineManagerClick: () -> Unit = {},
    onTeacherPreferencesClick: () -> Unit = {},
    onAppearanceClick: () -> Unit = {},
    onAdminSettingsClick: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    topContentPadding: Dp = 0.dp,
) {
    val tiles = remember(role, isDark) {
        buildList {
            if (role == UserRole.ADMIN) {
                add(
                    MenuTileSpec(
                        id = "routine_manager",
                        title = "Routine Generator",
                        icon = CalendarDaysIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onRoutineManagerClick,
                    )
                )
            }
            if (role == UserRole.TEACHER) {
                add(
                    MenuTileSpec(
                        id = "teacher_prefs",
                        title = "My Preferences",
                        icon = GraduationCapIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onTeacherPreferencesClick,
                    )
                )
            }
            add(
                MenuTileSpec(
                    id = "subjects",
                    title = "Subjects",
                    icon = BookIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onSubjectsClick,
                )
            )
            if (role != null) {
                add(
                    MenuTileSpec(
                        id = "teachers",
                        title = "Teachers",
                        icon = UsersGroupIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onTeachersClick,
                    )
                )
            }
            add(
                MenuTileSpec(
                    id = "rooms",
                    title = "Rooms",
                    icon = DoorOpenIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onRoomsClick,
                )
            )
            add(
                MenuTileSpec(
                    id = "notice",
                    title = "Notice",
                    icon = NotificationIcon,
                    accent = KlassFeaturePalette.routine(isDark),
                    onClick = onNoticeClick,
                )
            )
            if (role == UserRole.STUDENT) {
                add(
                    MenuTileSpec(
                        id = "student_class",
                        title = "My Class",
                        icon = GraduationCapIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onStudentClassClick,
                    )
                )
            } else if (role != null) {
                add(
                    MenuTileSpec(
                        id = "profile",
                        title = "Profile",
                        icon = PersonIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onProfileClick,
                    )
                )
            }
            if (role == UserRole.ADMIN) {
                add(
                    MenuTileSpec(
                        id = "admin_settings",
                        title = "Settings",
                        icon = ShieldIcon,
                        accent = KlassFeaturePalette.routine(isDark),
                        onClick = onAdminSettingsClick,
                    )
                )
            }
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

                MinimalMenuList(
                    items = tiles.map { tile ->
                        MinimalMenuItemSpec(
                            icon = tile.icon,
                            label = tile.title,
                            accent = tile.accent.primary,
                            testTag = "menu_tile_${tile.id}",
                            onClick = tile.onClick,
                        )
                    },
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                )

                SocialSectionDividerBand(isDark = isDark, height = 6.dp)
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp)),
            ) {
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
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onThemeModeChange(spec.mode) },
                            )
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
                                color = if (selected) cs.surface else spec.accent.softTint,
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
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Admin Settings — registration on/off only.
 *
 * Two switches: teacher registration and admin registration. Login for
 * existing accounts always stays open. Rules enforcement is Batch 4; this
 * screen reads and writes the config now.
 */
@Composable
fun AdminSettingsScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(RegistrationControlConfig()) }
    var isLoading by remember { mutableStateOf(true) }
    var isUpdating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            config = RoleConfig.fetchRegistrationControl()
        } finally {
            isLoading = false
        }
    }

    fun update(updated: RegistrationControlConfig) {
        config = updated
        isUpdating = true
        scope.launch {
            try {
                val result = RoleConfig.saveRegistrationControl(updated)
                if (result.isFailure) {
                    showToast("Could not save settings")
                }
            } finally {
                isUpdating = false
            }
        }
    }

    MinimalFullScreenSheet(
        title = "Settings",
        subtitle = "Registration",
        levelLabel = "Menu",
        icon = ShieldIcon,
        accent = KlassFeaturePalette.routine(isDark).primary,
        isDark = isDark,
        hindSiliguri = hindSiliguri,
        onDismiss = onBack,
        closeTestTag = "admin_settings_back_button",
    ) {
        if (isLoading) {
            MinimalLoading()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                RegistrationToggleRow(
                    title = "Teacher registration",
                    checked = config.teacherRegistrationEnabled,
                    enabled = !isUpdating,
                    hindSiliguri = hindSiliguri,
                    testTag = "teacher_registration_toggle",
                    onToggle = { update(config.copy(teacherRegistrationEnabled = it)) },
                )
                RegistrationToggleRow(
                    title = "Admin registration",
                    checked = config.adminRegistrationEnabled,
                    enabled = !isUpdating,
                    hindSiliguri = hindSiliguri,
                    testTag = "admin_registration_toggle",
                    onToggle = { update(config.copy(adminRegistrationEnabled = it)) },
                )
                Text(
                    text = "Login always stays open for existing accounts.",
                    fontFamily = hindSiliguri,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun RegistrationToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    hindSiliguri: FontFamily,
    testTag: String,
    onToggle: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
    ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = title,
            fontFamily = hindSiliguri,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag(testTag),
        )
    }
    }
}
