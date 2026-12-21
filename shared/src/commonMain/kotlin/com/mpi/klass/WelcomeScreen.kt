package com.mpi.klass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mpi.klass.theme.AutoModeIcon
import com.mpi.klass.theme.AwardIcon
import com.mpi.klass.theme.BookIcon
import com.mpi.klass.theme.ChevronRightIcon
import com.mpi.klass.theme.CloseIcon
import com.mpi.klass.theme.CrownIcon
import com.mpi.klass.theme.DarkModeIcon
import com.mpi.klass.theme.EnvelopeSolidIcon
import com.mpi.klass.theme.EyeIcon
import com.mpi.klass.theme.EyeOffIcon
import com.mpi.klass.theme.GraduationCapIcon
import com.mpi.klass.theme.HelpCircleIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.LightModeIcon
import com.mpi.klass.theme.LockIcon
import com.mpi.klass.theme.LoginDoorIcon
import com.mpi.klass.theme.LoginIcon
import com.mpi.klass.theme.NotificationIcon
import com.mpi.klass.theme.PaletteIcon
import com.mpi.klass.theme.PersonIcon
import com.mpi.klass.theme.RightArrowIcon
import com.mpi.klass.theme.ShieldIcon
import com.mpi.klass.theme.ThemeMode
import com.mpi.klass.theme.getHindSiliguriFontFamily
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.imgdk
import klass.shared.generated.resources.imglt
import klass.shared.generated.resources.imgwebdk
import klass.shared.generated.resources.imgweblt
import klass.shared.generated.resources.login_bg_dark
import klass.shared.generated.resources.login_bg_light
import klass.shared.generated.resources.login_bg_web_dark
import klass.shared.generated.resources.login_bg_web_light
import klass.shared.generated.resources.policy
import klass.shared.generated.resources.splash
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun WelcomeScreen(
    currentThemeMode: ThemeMode = ThemeMode.DEFAULT,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    currentLanguage: AppLanguage = AppLanguage.BENGALI,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onSignInClick: () -> Unit = {},
    onCloseApp: () -> Unit = {},
) {
    val systemInDark = isSystemInDarkTheme()
    val isDark = when (currentThemeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.DEFAULT -> systemInDark
    }

    // Backgrounds follow the device size class, not just the platform:
    // phone-width web gets the mobile app's portrait backgrounds exactly like
    // Android; medium/wide web gets the wide backgrounds. Android/iOS unchanged.
    val useWideBackgrounds =
        isWebPlatform && LocalKlassLayoutClass.current != KlassLayoutClass.PHONE
    val welcomeBackgroundImage = when {
        useWideBackgrounds && isDark -> Res.drawable.imgwebdk
        useWideBackgrounds -> Res.drawable.imgweblt
        isDark -> Res.drawable.imgdk
        else -> Res.drawable.imglt
    }
    val loginBackgroundImage = when {
        useWideBackgrounds && isDark -> Res.drawable.login_bg_web_dark
        useWideBackgrounds -> Res.drawable.login_bg_web_light
        isDark -> Res.drawable.login_bg_dark
        else -> Res.drawable.login_bg_light
    }

    val hindSiliguri = getHindSiliguriFontFamily()

    val supportBtnInteractionSource = remember { MutableInteractionSource() }
    val isSupportBtnPressed by supportBtnInteractionSource.collectIsPressedAsState()

    val startInteractionSource = remember { MutableInteractionSource() }
    val isStartPressed by startInteractionSource.collectIsPressedAsState()

    val themeBtnInteractionSource = remember { MutableInteractionSource() }
    val isThemeBtnPressed by themeBtnInteractionSource.collectIsPressedAsState()

    val loginCloseBtnInteractionSource = remember { MutableInteractionSource() }
    val isLoginCloseBtnPressed by loginCloseBtnInteractionSource.collectIsPressedAsState()

    var isThemeExpanded by remember { mutableStateOf(value = false) }
    var showTermsDialog by remember { mutableStateOf(value = false) }
    var showSupportDialog by remember { mutableStateOf(value = false) }
    val activeBackgroundImage = welcomeBackgroundImage

    var lastBackPressTime by remember { mutableStateOf(0L) }

    AppBackHandler(enabled = true) {
        when {
            showTermsDialog -> showTermsDialog = false
            showSupportDialog -> showSupportDialog = false
            isThemeExpanded -> isThemeExpanded = false
            else -> {
                val now = getCurrentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    onCloseApp()
                } else {
                    lastBackPressTime = now
                    showToast("অ্যাপ থেকে বের হতে আবার ব্যাক প্রেস করুন".localized(currentLanguage))
                }
            }
        }
    }

    val themeCardWidth by animateDpAsState(
        targetValue = if (isThemeExpanded) 135.dp else 36.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
    )
    val themeCardHeight by animateDpAsState(
        targetValue = if (isThemeExpanded) 185.dp else 36.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
    )

    val loginBtnWidth = 36.dp

    val buttonHorizontalPadding = 36.dp

    // Corner shape for Theme Button / Card:
    val themeShape = RoundedCornerShape(
        topStart = 10.dp,
        bottomStart = 10.dp,
        topEnd = 0.dp,
        bottomEnd = if (isThemeExpanded) 10.dp else 0.dp,
    )

    // Corner shape for Login / Close Top-Right Button:
    val loginShape = RoundedCornerShape(
        topStart = 0.dp,
        bottomStart = 0.dp,
        topEnd = 10.dp,
        bottomEnd = 10.dp,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                isThemeExpanded = false
            },
    ) {
        // Fullscreen Background Image (crossfades smoothly between Welcome & Login backgrounds)
        Crossfade(
            targetState = activeBackgroundImage,
            animationSpec = tween(durationMillis = 320),
            label = "welcome_login_background",
            modifier = Modifier.fillMaxSize(),
        ) { targetRes ->
            Image(
                painter = painterResource(targetRes),
                contentDescription = "Welcome Background".localized(),
                // Web renders exactly like Android: sharp background, no blur.
                modifier = Modifier.fillMaxSize(),
                contentScale = if (useWideBackgrounds) ContentScale.Crop else ContentScale.FillBounds,
                alpha = 1f,
            )
        }


        // Background Backdrop for collapsing theme menu when clicking outside
        if (isThemeExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(5f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        isThemeExpanded = false
                    },
            )
        }

        // Top Content: 3D Logo (72dp) and College Name (stationary regardless of keyboard state)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 3D Circular Logo
            Box(
                modifier = Modifier.size(width = 72.dp, height = 74.5.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                // 3D Base Circle (#1D4ED8)
                Box(
                    modifier = Modifier
                        .offset(y = 2.5.dp)
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )

                // Foreground Circular Image
                Image(
                    painter = painterResource(Res.drawable.splash),
                    contentDescription = "App Logo".localized(),
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "ময়মনসিংহ সরকারি\nপলিটেকনিক ইনস্টিটিউট".localized(),
                style = MaterialTheme.typography.headlineSmall,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = hindSiliguri,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                lineHeight = 30.sp,
            )
        }

        // Bottom Section: Transitions between Initial Mode, Role Selection Mode, and Email Login Mode
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 0.dp)
                .widthIn(max = if (isWebPlatform) 560.dp else 10000.dp)
                .fillMaxWidth()
                .zIndex(20f),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AnimatedContent(
                targetState = true,
                label = "WelcomeStageTransition",
            ) { _ ->
                if (true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = buttonHorizontalPadding)
                            .padding(bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Motivational Quote
                        Text(
                            text = AppStrings.quote(currentLanguage),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraLight,
                            fontFamily = hindSiliguri,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp,
                        )

                        Spacer(modifier = Modifier.height(60.dp))

                        // 3D Buttons Container (Support & Get Started)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.84f)
                                .height(51.dp)
                                .zIndex(25f),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(51.dp),
                                horizontalArrangement = Arrangement.spacedBy(1.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                // 3D Support Button
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(51.dp)
                                        .zIndex(30f),
                                    contentAlignment = Alignment.BottomStart,
                                ) {
                                    // 3D Shadow Base (#94A3B8)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 12.dp,
                                                    bottomStart = 12.dp,
                                                    topEnd = 0.dp,
                                                    bottomEnd = 0.dp,
                                                )
                                            )
                                            .background(Color(0xFF94A3B8)),
                                    )

                                    // Foreground 3D Surface Card
                                    Surface(
                                        onClick = {
                                            isThemeExpanded = false
                                            showTermsDialog = false
                                            showSupportDialog = true
                                        },
                                        interactionSource = supportBtnInteractionSource,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(bottom = if (isSupportBtnPressed) 0.dp else 3.dp)
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("welcome_support_button"),
                                        shape = RoundedCornerShape(
                                            topStart = 12.dp,
                                            bottomStart = 12.dp,
                                            topEnd = 0.dp,
                                            bottomEnd = 0.dp,
                                        ),
                                        border = BorderStroke(0.5.dp, Color(0xFF94A3B8)),
                                        color = MaterialTheme.colorScheme.surface,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = HelpCircleIcon,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = AppStrings.supportBtn(currentLanguage),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = hindSiliguri,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                }

                                // 3D Get Started Button (শুরু করুন)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(51.dp),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    // 3D Shadow underneath (#8E7864)
                                    Box(
                                        modifier = Modifier
                                            .offset(y = 3.dp)
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 0.dp,
                                                    bottomStart = 0.dp,
                                                    topEnd = 12.dp,
                                                    bottomEnd = 12.dp,
                                                ),
                                            )
                                            .background(Color(0xFF8E7864)),
                                    )

                                    // Foreground Button (#8CB9D9)
                                    Button(
                                        onClick = {
                                            isThemeExpanded = false
                                            onSignInClick()
                                        },
                                        interactionSource = startInteractionSource,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .offset(y = if (isStartPressed) 3.dp else 0.dp)
                                            .testTag("welcome_start_button"),
                                        shape = RoundedCornerShape(
                                            topStart = 0.dp,
                                            bottomStart = 0.dp,
                                            topEnd = 12.dp,
                                            bottomEnd = 12.dp,
                                        ),
                                        border = BorderStroke(0.5.dp, Color(0xFF8E7864)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF8CB9D9),
                                            contentColor = Color(0xFF1E293B),
                                        ),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = AppStrings.registrationBtn(currentLanguage),
                                                fontSize = if (currentLanguage == AppLanguage.ENGLISH) 13.5.sp else 14.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = hindSiliguri,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Icon(
                                                imageVector = RightArrowIcon,
                                                contentDescription = null,
                                                tint = Color(0xFF1E293B),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = AppStrings.termsAndConditions(currentLanguage),
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = hindSiliguri,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                            textDecoration = TextDecoration.Underline,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clickable {
                                isThemeExpanded = false
                                showTermsDialog = !showTermsDialog
                            },
                        )
                    }
                }
            }
        }

        // Top Right Corner 3D Header Layer (Fixed right edge, zIndex 10f)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 28.dp, end = 16.dp)
                .zIndex(10f),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Theme 3D Button (Expands leftwards & downwards without covering the Login/Close button!)
            Box(
                modifier = Modifier
                    .width(themeCardWidth)
                    .height(themeCardHeight + 3.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                // 3D Base Shape
                Box(
                    modifier = Modifier
                        .offset(y = 3.dp)
                        .width(themeCardWidth)
                        .height(themeCardHeight)
                        .clip(themeShape)
                        .background(Color(0xFF94A3B8)),
                )

                // Foreground Animated 3D Surface Card
                Surface(
                    onClick = {
                        if (!isThemeExpanded) {
                            showTermsDialog = false
                            showSupportDialog = false
                            isThemeExpanded = true
                        }
                    },
                    interactionSource = themeBtnInteractionSource,
                    modifier = Modifier
                        .width(themeCardWidth)
                        .height(themeCardHeight)
                        .offset(y = if (isThemeBtnPressed && !isThemeExpanded) 3.dp else 0.dp),
                    shape = themeShape,
                    border = BorderStroke(0.5.dp, Color(0xFF94A3B8)),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    if (!isThemeExpanded) {
                        // Compact 1:1 Square Vector Palette Icon
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = PaletteIcon,
                                contentDescription = "Theme".localized(),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        // Expanded Theme Options Menu
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "থিম নির্বাচন করুন".localized(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = hindSiliguri,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    val isSelected = mode == currentThemeMode
                                    val modeIcon = when (mode) {
                                        ThemeMode.LIGHT -> LightModeIcon
                                        ThemeMode.DARK -> DarkModeIcon
                                        ThemeMode.DEFAULT -> AutoModeIcon
                                    }

                                    Surface(
                                        onClick = {
                                            onThemeModeChange(mode)
                                            isThemeExpanded = false
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            Color.Transparent
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = modeIcon,
                                                contentDescription = mode.getDisplayName().localized(),
                                                tint = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                modifier = Modifier.size(15.dp),
                                            )

                                            Text(
                                                text = mode.getDisplayName().localized(),
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontFamily = hindSiliguri,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right: 3D Login Button (Turns into Close button when Login screen is open)
            Box(
                modifier = Modifier
                    .width(loginBtnWidth)
                    .height(39.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                // 3D Base Shape (#8E7864)
                Box(
                    modifier = Modifier
                        .offset(y = 3.dp)
                        .width(loginBtnWidth)
                        .height(36.dp)
                        .clip(loginShape)
                        .background(Color(0xFF8E7864)),
                )

                // Foreground Animated 3D Surface Card (#8CB9D9)
                Surface(
                    onClick = {
                        isThemeExpanded = false
                        showTermsDialog = false
                        showSupportDialog = false
                        onSignInClick()
                    },
                    interactionSource = loginCloseBtnInteractionSource,
                    modifier = Modifier
                        .width(loginBtnWidth)
                        .height(36.dp)
                        .offset(y = if (isLoginCloseBtnPressed) 3.dp else 0.dp)
                        .testTag("welcome_login_button"),
                    shape = loginShape,
                    border = BorderStroke(0.5.dp, Color(0xFF8E7864)),
                    color = Color(0xFF8CB9D9),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = false,
                            label = "welcome_login_icon_morph",
                        ) { _ ->
                            Icon(
                                imageVector = LoginDoorIcon,
                                contentDescription = AppStrings.loginBtn(currentLanguage),
                                tint = Color(0xFF1E293B),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Help & Support Modal
        if (showSupportDialog) {
            val supportAccent = KlassFeaturePalette.routine(isDark).primary
            val cardSurface = MaterialTheme.colorScheme.surfaceContainerLow
            val headerSurface = MaterialTheme.colorScheme.surfaceContainerLow
            val borderSubtle = MaterialTheme.colorScheme.outlineVariant
            val uriHandler = LocalUriHandler.current

            val supportGuides = remember {
                listOf(
                    Triple(
                        LoginIcon,
                        supportAccent,
                        "লগইন" to "'শুরু করুন' অথবা উপরের লগইন বাটন থেকে অনুমোদিত Google অ্যাকাউন্ট দিয়ে প্রবেশ করুন।",
                    ),
                    Triple(
                        LockIcon,
                        supportAccent,
                        "নিরাপদ প্রবেশ" to "শুধুমাত্র ডাটাবেসে অনুমোদিত অ্যাকাউন্ট দিয়েই এই অ্যাপে প্রবেশ করা যাবে।",
                    ),
                    Triple(
                        CrownIcon,
                        supportAccent,
                        "ক্যাম্পাস পোর্টাল (mpi.politech.gov.bd)" to "ইনস্টিটিউটের অফিসিয়াল নোটিশ, ফলাফল ও একাডেমিক আপডেটের জন্য ক্লিক করে ওয়েবসাইট ভিজিট করুন।",
                    ),
                )
            }

            val features = remember {
                listOf(
                    Triple(CrownIcon, supportAccent, "নিরাপদ প্রবেশ" to "অনুমোদিত Google অ্যাকাউন্ট দিয়ে নিরাপদে প্রবেশ।"),
                    Triple(BookIcon, supportAccent, "স্মার্ট ক্লাস রুটিন" to "সেমিস্টার, শিফট, ডিপার্টমেন্ট ও সেকশন অনুযায়ী সম্পূর্ণ ক্লাস রুটিন টেবিল এক নজরে দেখার সুবিধা।"),
                    Triple(NotificationIcon, supportAccent, "নোটিশ বোর্ড ও নোটিফিকেশন" to "ইনস্টিটিউট ও ডিপার্টমেন্টের জরুরি নোটিশ, পরীক্ষার সময়সূচি ও আপডেট রিয়েল-টাইমে জানা।"),
                    Triple(GraduationCapIcon, supportAccent, "বুকস লাইব্রেরি ও ক্লাসরুম" to "সেমিস্টার ভিত্তিক পাঠ্যবই, লেকচার নোট ও অনলাইন ক্লাসরুম সংক্রান্ত প্রয়োজনীয় তথ্য।"),
                    Triple(PersonIcon, supportAccent, "শিক্ষকবৃন্দের ডিরেক্টরি" to "ডিপার্টমেন্টের সম্মানিত শিক্ষকগণের তালিকা এবং প্রয়োজনীয় যোগাযোগের তথ্য।"),
                    Triple(ShieldIcon, supportAccent, "প্রোফাইল ও ব্লাড ডোনার তথ্য" to "প্রোফাইল ছবি আপলোড, নাম ও যোগাযোগ সংরক্ষণ এবং গোপনীয়তা নিয়ন্ত্রণ সুবিধা।"),
                    Triple(AwardIcon, supportAccent, "রুটিন তৈরি" to "রুম, ল্যাব ও শিক্ষকদের তথ্য থেকে দ্রুত সব ক্লাস রুটিন তৈরি ও প্রকাশ।"),
                    Triple(PaletteIcon, supportAccent, "স্মার্ট থিম সুবিধা" to "লাইট, ডার্ক ও সিস্টেম ডিফল্ট থিম ব্যবহারের সুবিধা।"),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(100f)
                    .flatScreenBackground(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                ) {
                    // Top Bar with Close Button
                    Surface(
                        color = headerSurface,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = supportAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, supportAccent.copy(alpha = 0.36f)),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = HelpCircleIcon,
                                            contentDescription = "হেল্প ও সাপোর্ট".localized(),
                                            tint = supportAccent,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "হেল্প ও সাপোর্ট".localized(),
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = hindSiliguri,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "MPI Klass • ${"সহায়তা ও তথ্য কেন্দ্র".localized()}",
                                        fontSize = 12.sp,
                                        fontFamily = hindSiliguri,
                                        color = supportAccent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            Surface(
                                onClick = { showSupportDialog = false },
                                shape = CircleShape,
                                color = supportAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, supportAccent.copy(alpha = 0.36f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .testTag("support_close_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = CloseIcon,
                                        contentDescription = "বন্ধ করুন".localized(),
                                        tint = supportAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Scrollable Full-Screen Help & Support + Features Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Hero Institute Summary Card
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "ময়মনসিংহ সরকারি পলিটেকনিক ইনস্টিটিউট".localized(),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = hindSiliguri,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = "ক্লাস রুটিন তৈরির সকল একাডেমিক কার্যক্রম সহজ, দ্রুত ও ডিজিটাল করার জন্য নির্মিত স্মার্ট প্ল্যাটফর্ম।".localized(),
                                    fontSize = 13.sp,
                                    fontFamily = hindSiliguri,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 19.sp,
                                )
                            }
                        }

                        // Support & Quick Help Cards
                        Text(
                            text = "সহায়তা ও তথ্য কেন্দ্র".localized(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = hindSiliguri,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                        )

                        supportGuides.forEachIndexed { idx, (icon, accent, titleDesc) ->
                            val (guideTitle, guideDesc) = titleDesc
                            val isPortal = idx == 2
                            Surface(
                                onClick = {
                                    if (isPortal) {
                                        try {
                                            uriHandler.openUri("https://mpi.politech.gov.bd")
                                        } catch (_: Exception) {}
                                    }
                                },
                                enabled = isPortal,
                                shape = RoundedCornerShape(12.dp),
                                color = cardSurface,
                                border = BorderStroke(1.dp, borderSubtle),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = accent.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = guideTitle.localized(),
                                                tint = accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = guideTitle.localized(),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = hindSiliguri,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = guideDesc.localized(),
                                            fontSize = 12.5.sp,
                                            fontFamily = hindSiliguri,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                            lineHeight = 18.sp,
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "অ্যাপের সকল ফিচারসমূহ".localized(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = hindSiliguri,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                        )

                        features.forEach { (icon, accent, titleDesc) ->
                            val (featureTitle, featureDesc) = titleDesc
                            val localizedTitle = featureTitle.localized()
                            val localizedDesc = featureDesc.localized()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardSurface,
                                border = BorderStroke(1.dp, borderSubtle),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = accent.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = localizedTitle,
                                                tint = accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = localizedTitle,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = hindSiliguri,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = localizedDesc,
                                            fontSize = 12.5.sp,
                                            fontFamily = hindSiliguri,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                            lineHeight = 18.sp,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        KlassPrimaryButton(
                            text = "বন্ধ করুন".localized(),
                            hindSiliguri = hindSiliguri,
                            isDark = isDark,
                            customPrimaryColor = supportAccent,
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { showSupportDialog = false },
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        // Terms & Conditions Full-Screen Sub-Screen (No Popup)
        if (showTermsDialog) {
            val termsAccent = MaterialTheme.colorScheme.primary
            val cardSurface = MaterialTheme.colorScheme.surfaceContainerLow
            val borderSubtle = MaterialTheme.colorScheme.outlineVariant
            val points = remember {
                listOf(
                    "গোপনীয়তা ও সুরক্ষা" to "সকল তথ্য এবং ব্যক্তিগত গোপনীয়তা সম্পূর্ণ সুরক্ষিত রাখা হয়।",
                    "নিরাপদ অথেনটিকেশন" to "ডাটাবেসে অনুমোদিত অ্যাকাউন্টের জন্য Google অথেনটিকেশন ব্যবস্থা রয়েছে।",
                    "অফিশিয়াল নোটিশ ও রুটিন" to "প্রতিষ্ঠান ও ডিপার্টমেন্টের জরুরি নোটিশ এবং ক্লাস রুটিন নিয়মিত আপডেট করা হয়।",
                    "নিয়মাবলী ও শৃঙ্খলা" to "অ্যাপ ব্যবহারের সময় প্রাতিষ্ঠানিক নিয়মকানুন ও শালীনতা বজায় রাখা বাধ্যতামূলক।",
                    "সেবা আপডেট" to "প্রয়োজনে অ্যাপে নতুন ফিচার ও আপডেট যুক্ত করা হবে।"
                )
            }

            Box(modifier = Modifier.fillMaxSize().zIndex(100f)) {
                MinimalFullScreenSheet(
                    title = "সেবার শর্তাবলী ও প্রাইভেসি পলিসি".localized(),
                    subtitle = "দয়া করে নিচের নিয়মগুলো দেখে নিন:".localized(),
                    icon = ShieldIcon,
                    accent = termsAccent,
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                    navigationIcon = CloseIcon,
                    closeTestTag = "terms_close_button",
                    onDismiss = { showTermsDialog = false },
                    maxContentWidth = 680.dp,
                    headerActions = {
                        HeaderSavePillButton(
                            text = "ঠিক আছে".localized(),
                            accent = termsAccent,
                            isDark = isDark,
                            hindSiliguri = hindSiliguri,
                            onClick = { showTermsDialog = false },
                        )
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cardSurface,
                            border = BorderStroke(1.dp, termsAccent.copy(alpha = 0.28f)),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Image(
                                painter = painterResource(Res.drawable.policy),
                                contentDescription = "Policy Illustration".localized(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit,
                            )
                        }

                        points.forEachIndexed { index, (title, desc) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardSurface,
                                border = BorderStroke(1.dp, borderSubtle),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = termsAccent.copy(alpha = if (isDark) 0.22f else 0.12f),
                                        border = BorderStroke(1.dp, termsAccent.copy(alpha = 0.35f)),
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Text(
                                                text = "${index + 1}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = hindSiliguri,
                                                color = termsAccent,
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = title.localized(),
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = hindSiliguri,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = desc.localized(),
                                            fontSize = 13.sp,
                                            fontFamily = hindSiliguri,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                            lineHeight = 19.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    }
}

@Composable
internal fun RoleButton(
    text: String,
    painter: DrawableResource,
    isDark: Boolean,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    accentColor: Color? = null,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val resolvedAccent = accentColor ?: MaterialTheme.colorScheme.primary
    val borderColor = if (isDark) resolvedAccent.copy(alpha = 0.42f) else resolvedAccent.copy(alpha = 0.34f)
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLow
    val textColor = MaterialTheme.colorScheme.onSurface
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        color = bgColor,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(resolvedAccent.copy(alpha = if (isDark) 0.08f else 0.05f))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = resolvedAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(painter),
                            contentDescription = text,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Text(
                    text = text,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    color = textColor,
                )
            }

            Icon(
                imageVector = ChevronRightIcon,
                contentDescription = null,
                tint = resolvedAccent,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun countDisplayGlyphs(text: String): Int {
    var count = 0
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
            i += 2
        } else {
            i += 1
        }
        if (c != '\uFE0F' && c != '\uFE0E' && c != '\u200D') {
            count++
        }
    }
    return count
}

private val DeepBowArchShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height

    moveTo(0f, h)
    lineTo(w, h)
    quadraticTo(
        x1 = w / 2f,
        y1 = -h * 0.85f,
        x2 = 0f,
        y2 = h,
    )
    close()
}

