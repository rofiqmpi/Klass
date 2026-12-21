package com.mpi.klass

import androidx.compose.animation.AnimatedContent
import com.mpi.klass.theme.minimalScreenTransform
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mpi.klass.theme.AppTheme
import com.mpi.klass.theme.CheckIcon
import com.mpi.klass.theme.CloseIcon
import com.mpi.klass.theme.InfoCircleIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.ShieldIcon
import com.mpi.klass.theme.ThemeMode
import com.mpi.klass.theme.getHindSiliguriFontFamily
import com.mpi.klass.theme.getPlatformAppFontFamily
import com.mpi.klass.theme.loadThemeMode
import com.mpi.klass.theme.saveThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import klass.shared.generated.resources.Res
import klass.shared.generated.resources.error404
import klass.shared.generated.resources.timeouterror
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

sealed interface AppScreen {
    data class Welcome(
        val openLogin: Boolean = false,
        val category: UserRole = UserRole.STUDENT,
    ) : AppScreen

    /** A passwordless sign-in link was emailed; waiting for the tap. */
    data class EmailLinkSent(val email: String, val category: UserRole) : AppScreen

    data class RoleHome(
        val role: UserRole = UserRole.ADMIN,
        val email: String,
        val name: String,
        val photoUrl: String? = null,
        // Initial tab to show on entry ("home" or "profile")
        val initialTab: String = "home",
        /** Guest: limited Home (Subjects, Rooms, Notice, Appearance). */
        val isGuest: Boolean = false,
    ) : AppScreen
    data class ProfileSetup(
        val role: UserRole,
        val email: String,
        val name: String,
        val photoUrl: String?,
        val profile: AccountProfile,
        val studentSetup: StudentLocalSetup? = null,
        /** Student setup: only the four class selections (doc + device). */
        val localStudentSetup: Boolean = false,
    ) : AppScreen
}

enum class ErrorImageType {
    NO_INTERNET,      // error404.webp (No Internet / Network Error)
    GENERAL_ERROR,   // timeouterror.webp (Auth failure, wrong email, timeout, or server error)
    CONFIGURATION_ERROR,
    SIGN_IN_DISABLED,  // Sign-in is disabled by admin
    ADMIN_NOT_AUTHORIZED,
    ADMIN_REQUEST_PENDING,
    ADMIN_REQUEST_DECLINED,
    ROLE_MISMATCH,
}

@Composable
fun App(
    onLaunchGoogleSignIn: (callback: (email: String?, name: String?, photoUrl: String?, errorMsg: String?) -> Unit) -> Unit = {},
    onSignOutGoogle: () -> Unit = {},
    onCloseApp: () -> Unit = {},
) {
    var themeMode by remember { mutableStateOf(loadThemeMode()) }
    val systemInDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.DEFAULT -> systemInDark
    }

    // Flavor apps fix the role before App() runs (KlassAppRole); null on web.
    val fixedRole = KlassAppRole.fixedRole
    var isResendingLink by remember { mutableStateOf(false) }

    var currentScreen by remember {
        mutableStateOf<AppScreen>(
            try {
                val session = loadUserSession()
                val sessionRole = session?.let { UserRole.fromRaw(it.role) }
                when {
                    session == null || sessionRole == null -> {
                        clearUserSession()
                        AppScreen.Welcome()
                    }
                    // A session from another category never enters a
                    // fixed-role flavor app.
                    fixedRole != null && sessionRole != fixedRole -> {
                        clearUserSession()
                        AppScreen.Welcome()
                    }
                    else -> AppScreen.RoleHome(
                        role = sessionRole,
                        email = session.email,
                        name = session.name,
                        photoUrl = session.photoUrl,
                    )
                }
            } catch (_: Exception) {
                AppScreen.Welcome()
            }
        )
    }
    val activeLanguage = if (currentScreen is AppScreen.Welcome || currentScreen is AppScreen.EmailLinkSent) {
        AppLanguage.BENGALI
    } else {
        AppLanguage.ENGLISH
    }
    SideEffect { AppStrings.updateLanguageState(activeLanguage) }
    var activeErrorType by remember { mutableStateOf<ErrorImageType?>(null) }
    var lastErrorType by remember { mutableStateOf(ErrorImageType.GENERAL_ERROR) }
    var lastErrorDetail by remember { mutableStateOf<String?>(null) }
    var isLoadingOverlay by remember { mutableStateOf(value = false) }

    val coroutineScope = rememberCoroutineScope()
    val hindSiliguri = getPlatformAppFontFamily()
    val welcomeBengaliFont = getHindSiliguriFontFamily()

    var pendingWelcomePush by remember { mutableStateOf<Pair<String, String>?>(null) }
    val requestNotificationPermission = rememberNotificationPermissionLauncher { granted ->
        val pending = pendingWelcomePush
        if (granted && pending != null) {
            sendWelcomePushNotification(pending.first, pending.second)
            pendingWelcomePush = null
        }
    }

    fun triggerWelcomePush(userName: String, roleLabel: String) {
        if (hasNotificationPermission()) {
            sendWelcomePushNotification(userName, roleLabel)
            pendingWelcomePush = null
        } else {
            pendingWelcomePush = userName to roleLabel
            requestNotificationPermission()
        }
    }

    fun showError(type: ErrorImageType, detail: String? = null) {
        lastErrorType = type
        lastErrorDetail = detail?.takeIf { it.isNotBlank() }
        activeErrorType = type
    }

    /**
     * Admin home entry: the admin's auth is already verified by this point.
     * Admin setup is only name + phone (the email is the auth email), so if
     * the phone is missing the admin is sent to the short admin setup first.
     * Declared before openAuthenticatedScreen, which calls it (local
     * functions cannot be forward-referenced).
     */
    fun openAdminHome(
        email: String,
        name: String,
        photoUrl: String?,
    ) {
        coroutineScope.launch {
            val adminProfile = RoleConfig.fetchAccountProfile(email)
            if (adminProfile?.phone.isNullOrBlank()) {
                val setupProfile = adminProfile ?: AccountProfile(
                    email = email.trim().lowercase(),
                    name = name,
                    photoUrl = photoUrl,
                    profileSetupComplete = false,
                )
                currentScreen = AppScreen.ProfileSetup(
                    role = UserRole.ADMIN,
                    email = email,
                    name = setupProfile.name.ifBlank { name },
                    photoUrl = setupProfile.photoUrl ?: photoUrl,
                    profile = setupProfile,
                )
            } else {
                currentScreen = AppScreen.RoleHome(
                    role = UserRole.ADMIN,
                    email = email,
                    name = name,
                    photoUrl = photoUrl,
                    initialTab = "home",
                )
            }
            isLoadingOverlay = false
        }
    }

    fun openAuthenticatedScreen(
        role: UserRole,
        email: String,
        name: String,
        photoUrl: String?,
    ) {
        // Admins need only name + phone on top of their auth email: if the
        // phone is missing, route them to the short admin setup instead.
        if (role == UserRole.ADMIN) {
            openAdminHome(email, name, photoUrl)
            return
        }
        coroutineScope.launch {
            val profile = RoleConfig.fetchAccountProfile(email)
            if (role == UserRole.STUDENT) {
                // Student setup is complete once the four selections are on
                // the users document; mirror them locally for the routine.
                val docSetup = profile?.let {
                    StudentLocalSetup(
                        department = it.department,
                        semester = it.semester,
                        shift = it.shift,
                        section = it.section,
                    )
                }
                if (docSetup != null && docSetup.isComplete) {
                    saveStudentLocalSetup(docSetup)
                    currentScreen = AppScreen.RoleHome(
                        role = role,
                        email = email,
                        name = name,
                        photoUrl = photoUrl,
                        initialTab = "home",
                    )
                } else {
                    currentScreen = AppScreen.ProfileSetup(
                        role = role,
                        email = email,
                        name = name,
                        photoUrl = photoUrl,
                        profile = profile ?: AccountProfile(
                            email = email.trim().lowercase(),
                            name = name,
                            photoUrl = photoUrl,
                        ),
                        // Pre-fill from the document, or from a legacy
                        // on-device setup made before student sign-in.
                        studentSetup = docSetup?.takeIf {
                            it.department.isNotBlank() || it.semester.isNotBlank() ||
                                it.shift.isNotBlank() || it.section.isNotBlank()
                        } ?: loadStudentLocalSetup(),
                        localStudentSetup = true,
                    )
                }
                isLoadingOverlay = false
                return@launch
            }
            if (profile?.profileSetupComplete != true) {
                val setupProfile = profile ?: AccountProfile(
                    email = email.trim().lowercase(),
                    name = name,
                    photoUrl = photoUrl,
                    profileSetupComplete = false,
                )
                currentScreen = AppScreen.ProfileSetup(
                    role = role,
                    email = email,
                    name = setupProfile.name.ifBlank { name },
                    photoUrl = setupProfile.photoUrl ?: photoUrl,
                    profile = setupProfile,
                )
                isLoadingOverlay = false
                return@launch
            }

            currentScreen = AppScreen.RoleHome(
                role = role,
                email = email,
                name = name,
                photoUrl = photoUrl,
                initialTab = "home",
            )
            isLoadingOverlay = false
        }
    }

    /**
     * Unified passwordless sign-in resolution, shared by students and
     * teachers for both Google and email-link authentication. Existing
     * accounts always sign in; a new users document is created only when
     * registration is open for the chosen category; an email belonging to
     * another category is rejected (1 email = 1 category).
     */
    fun handleUnifiedAuthSuccess(
        email: String,
        name: String,
        photoUrl: String?,
        provider: String,
        chosenRole: UserRole?,
    ) {
        isLoadingOverlay = true
        coroutineScope.launch {
            val cleanEmail = email.trim().lowercase()
            // A fixed-role flavor app only ever resolves its own category.
            val effectiveChosen = fixedRole?.takeIf { it != UserRole.ADMIN } ?: chosenRole
            when (val outcome = RoleConfig.resolveUnifiedSignIn(
                email = cleanEmail,
                name = name,
                photoUrl = photoUrl,
                provider = provider,
                chosenRole = effectiveChosen,
            )) {
                is UnifiedAuthOutcome.Ready -> {
                    RoleConfig.clearPendingCategory()
                    val displayName = name.ifBlank {
                        RoleConfig.fetchLocalProfile(cleanEmail)?.name?.ifBlank { null }
                            ?: if (outcome.role == UserRole.STUDENT) {
                                "শিক্ষার্থী"
                            } else {
                                cleanEmail.substringBefore("@")
                            }
                    }
                    saveUserSession(
                        UserSession(
                            role = outcome.role.name,
                            email = cleanEmail,
                            name = displayName,
                            photoUrl = photoUrl,
                        )
                    )
                    triggerWelcomePush(
                        displayName,
                        if (outcome.role == UserRole.TEACHER) "Teacher" else "Student",
                    )
                    openAuthenticatedScreen(
                        role = outcome.role,
                        email = cleanEmail,
                        name = displayName,
                        photoUrl = photoUrl,
                    )
                }
                is UnifiedAuthOutcome.CategoryMismatch -> {
                    isLoadingOverlay = false
                    onSignOutGoogle()
                    val existingLabel = when (outcome.existingRole) {
                        UserRole.ADMIN -> "এডমিন (Admin)"
                        UserRole.TEACHER -> "শিক্ষক (Teacher)"
                        UserRole.STUDENT -> "শিক্ষার্থী (Student)"
                    }
                    showError(
                        ErrorImageType.ROLE_MISMATCH,
                        "এই ইমেইলটি ($cleanEmail) ইতোমধ্যেই $existingLabel হিসেবে নিবন্ধিত। প্রতিটি ইমেইল দিয়ে শুধুমাত্র একটি ক্যাটাগরিতেই সাইন-ইন করা যাবে।",
                    )
                }
                is UnifiedAuthOutcome.RegistrationClosed -> {
                    isLoadingOverlay = false
                    onSignOutGoogle()
                    val roleLabel = if (outcome.role == UserRole.TEACHER) "শিক্ষক" else "শিক্ষার্থী"
                    showError(
                        ErrorImageType.SIGN_IN_DISABLED,
                        "নতুন $roleLabel নিবন্ধন এখন বন্ধ আছে। আগে থেকে অ্যাকাউন্ট থাকলে সেই ইমেইল দিয়ে সাইন ইন করুন।",
                    )
                }
                UnifiedAuthOutcome.CategoryUnknown -> {
                    isLoadingOverlay = false
                    onSignOutGoogle()
                    showError(
                        ErrorImageType.GENERAL_ERROR,
                        "শিক্ষার্থী নাকি শিক্ষক — ক্যাটাগরি বেছে আবার সাইন ইন করুন।",
                    )
                }
            }
        }
    }

    /** Google sign-in (primary) for the chosen student/teacher category. */
    fun launchGoogleUnifiedSignIn(category: UserRole) {
        isLoadingOverlay = true
        onLaunchGoogleSignIn { email, name, photoUrl, errorMsg ->
            when {
                errorMsg != null -> {
                    isLoadingOverlay = false
                    onSignOutGoogle()
                    showError(ErrorImageType.GENERAL_ERROR, "Google সাইন ইন এখন চালু নেই। ইমেইলে সাইন-ইন লিংক পাঠিয়ে প্রবেশ করুন।")
                }
                email != null -> handleUnifiedAuthSuccess(
                    email = email,
                    name = name ?: "",
                    photoUrl = photoUrl,
                    provider = "google",
                    chosenRole = category,
                )
                else -> isLoadingOverlay = false
            }
        }
    }

    /** Email a passwordless sign-in link for the chosen category. */
    fun launchSendEmailLink(emailInput: String, category: UserRole, isResend: Boolean = false) {
        if (isResend) isResendingLink = true else isLoadingOverlay = true
        coroutineScope.launch {
            val result = RoleConfig.sendEmailLink(emailInput, category)
            isLoadingOverlay = false
            isResendingLink = false
            if (result.success) {
                currentScreen = AppScreen.EmailLinkSent(
                    email = emailInput.trim().lowercase(),
                    category = category,
                )
                if (isResend) showToast("সাইন-ইন লিংক আবার পাঠানো হয়েছে")
            } else {
                showError(ErrorImageType.GENERAL_ERROR, result.message)
            }
        }
    }

    // Complete an email-link sign-in if present, verify the saved session,
    // and initialize the online dynamic language dictionary on startup.
    LaunchedEffect(Unit) {
        AppStrings.preloadCacheSync()
        coroutineScope.launch {
            AppStrings.initializeOnlineDictionary()
        }
        // Opened from an email sign-in link? Finish that sign-in first; the
        // category chosen before sending was remembered on this device.
        when (val linkResult = RoleConfig.completeEmailLinkSignIn()) {
            is AuthLoginResult.Success -> {
                handleUnifiedAuthSuccess(
                    email = linkResult.email,
                    name = linkResult.name,
                    photoUrl = linkResult.photoUrl,
                    provider = linkResult.provider.ifBlank { "email_link" },
                    chosenRole = RoleConfig.pendingAuthCategory(),
                )
                return@LaunchedEffect
            }
            is AuthLoginResult.Error -> {
                showError(linkResult.errorType, linkResult.detail)
                return@LaunchedEffect
            }
            null -> Unit
        }
        val session = loadUserSession()
        val sessionRole = session?.let { UserRole.fromRaw(it.role) }
        if (session == null || sessionRole == null) {
            return@LaunchedEffect
        }
        if (fixedRole != null && sessionRole != fixedRole) {
            clearUserSession()
            currentScreen = AppScreen.Welcome()
            return@LaunchedEffect
        }
        if (sessionRole == UserRole.STUDENT) {
            // Returning student with an unfinished class setup goes back to
            // the four selections; a complete document restores them.
            val profile = RoleConfig.fetchAccountProfile(session.email)
            val docSetup = profile?.let {
                StudentLocalSetup(it.department, it.semester, it.shift, it.section)
            }
            if (docSetup != null && docSetup.isComplete) {
                saveStudentLocalSetup(docSetup)
            } else if (currentScreen is AppScreen.RoleHome) {
                currentScreen = AppScreen.ProfileSetup(
                    role = sessionRole,
                    email = session.email,
                    name = session.name,
                    photoUrl = session.photoUrl,
                    profile = profile ?: AccountProfile(
                        email = session.email.trim().lowercase(),
                        name = session.name,
                        photoUrl = session.photoUrl,
                    ),
                    studentSetup = docSetup?.takeIf {
                        it.department.isNotBlank() || it.semester.isNotBlank() ||
                            it.shift.isNotBlank() || it.section.isNotBlank()
                    } ?: loadStudentLocalSetup(),
                    localStudentSetup = true,
                )
            }
        } else if (sessionRole == UserRole.TEACHER) {
            val profile = RoleConfig.fetchAccountProfile(session.email)
            if (profile?.profileSetupComplete != true) {
                val setupProfile = profile ?: AccountProfile(
                    email = session.email.trim().lowercase(),
                    name = session.name,
                    photoUrl = session.photoUrl,
                    profileSetupComplete = false,
                )
                currentScreen = AppScreen.ProfileSetup(
                    role = sessionRole,
                    email = session.email,
                    name = setupProfile.name.ifBlank { session.name },
                    photoUrl = setupProfile.photoUrl ?: session.photoUrl,
                    profile = setupProfile,
                )
            }
        }
        if (!hasNotificationPermission()) {
            requestNotificationPermission()
        }
        try {
            val isAdmin = sessionRole == UserRole.ADMIN
            if (isAdmin && isNetworkAvailable()) {
                val adminStatus = RoleConfig.getAdminStatusFromFirestore(session.email)
                if (adminStatus == AdminStatus.DECLINED) {
                    clearUserSession()
                    currentScreen = AppScreen.Welcome()
                } else {
                    // Admin setup is only name + phone: prompt for the phone
                    // when a returning admin has not set one yet.
                    val adminProfile = RoleConfig.fetchAccountProfile(session.email)
                    if (adminProfile?.phone.isNullOrBlank()) {
                        currentScreen = AppScreen.ProfileSetup(
                            role = UserRole.ADMIN,
                            email = session.email,
                            name = session.name,
                            photoUrl = session.photoUrl,
                            profile = adminProfile ?: AccountProfile(
                                email = session.email.trim().lowercase(),
                                name = session.name,
                                photoUrl = session.photoUrl,
                                profileSetupComplete = false,
                            ),
                        )
                    }
                }
            }
        } catch (_: Exception) {}
    }

    /**
     * Admin sign-in: Google only, and only for an email already approved
     * manually in the database (users document, category ADMIN, APPROVED).
     */
    fun launchRoleSignIn(targetRole: UserRole) {
        if (targetRole != UserRole.ADMIN) {
            return
        }
        if (fixedRole != null && fixedRole != UserRole.ADMIN) {
            return
        }
        isLoadingOverlay = true
        onLaunchGoogleSignIn { email, name, photoUrl, errorMsg ->
            when {
                errorMsg != null -> {
                    isLoadingOverlay = false
                    onSignOutGoogle()
                    showError(ErrorImageType.GENERAL_ERROR, "Google সাইন ইন এখন চালু নেই। ইমেইলে সাইন-ইন লিংক পাঠিয়ে প্রবেশ করুন।")
                }

                email != null -> {
                    coroutineScope.launch {
                        val cleanEmail = email.trim().lowercase()

                        // Strict 1-Email = 1-Role category lock
                        val existingRegisteredRole = RoleConfig.resolveRegisteredRole(cleanEmail)
                        if (existingRegisteredRole != null && existingRegisteredRole != UserRole.ADMIN) {
                            val existingLabel = when (existingRegisteredRole) {
                                UserRole.ADMIN -> "এডমিন (Admin)"
                                UserRole.TEACHER -> "শিক্ষক (Teacher)"
                                UserRole.STUDENT -> "শিক্ষার্থী (Student)"
                            }
                            isLoadingOverlay = false
                            onSignOutGoogle()
                            showError(
                                ErrorImageType.ROLE_MISMATCH,
                                "এই ইমেইলটি ($cleanEmail) ইতোমধ্যেই $existingLabel হিসেবে নিবন্ধিত। প্রতিটি ইমেইল দিয়ে শুধুমাত্র একটি ক্যাটাগরিতেই সাইন-ইন করা যাবে।",
                            )
                            return@launch
                        }

                        val localAdminProf = RoleConfig.fetchLocalProfile(cleanEmail)
                        val remoteAdminProf = RoleConfig.fetchRemoteUserProfile(cleanEmail)
                        val savedAdminName = localAdminProf?.name?.ifBlank { null }
                            ?: remoteAdminProf?.name?.ifBlank { null }
                        val adminPhotoCandidates = listOfNotNull(
                            localAdminProf?.photoUrl?.ifBlank { null },
                            remoteAdminProf?.photoUrl?.ifBlank { null },
                        )
                        val savedAdminPhoto = adminPhotoCandidates.firstOrNull { it.startsWith("data:image") }
                            ?: adminPhotoCandidates.firstOrNull()

                        val userName = savedAdminName ?: name ?: cleanEmail.substringBefore("@")
                        val finalAdminPhoto = savedAdminPhoto ?: photoUrl
                        val adminStatus = RoleConfig.getAdminStatusFromFirestore(cleanEmail)
                        when (adminStatus) {
                            AdminStatus.APPROVED -> {
                                RoleConfig.saveAdminEmail(cleanEmail, userName, finalAdminPhoto)
                                RoleConfig.saveUserProfile(cleanEmail, userName, finalAdminPhoto, "google", UserRole.ADMIN.name)
                                saveUserSession(UserSession(role = UserRole.ADMIN.name, email = cleanEmail, name = userName, photoUrl = finalAdminPhoto))
                                triggerWelcomePush(userName, "Admin")
                                // Admin setup is only name + phone: if the
                                // phone is missing, the short admin setup
                                // runs first (openAdminHome clears the
                                // loading overlay when it navigates).
                                openAdminHome(cleanEmail, userName, finalAdminPhoto)
                            }
                            AdminStatus.DECLINED -> {
                                isLoadingOverlay = false
                                onSignOutGoogle()
                                showError(ErrorImageType.ADMIN_REQUEST_DECLINED)
                            }
                            AdminStatus.PENDING, AdminStatus.NOT_REQUESTED -> {
                                // Zero self-request: Admin must already exist in Firestore /users
                                // with category = ADMIN and status = APPROVED.
                                isLoadingOverlay = false
                                onSignOutGoogle()
                                showError(ErrorImageType.ADMIN_NOT_AUTHORIZED)
                            }
                        }
                    }
                }

                else -> {
                    isLoadingOverlay = false
                }
            }
        }
    }

    fun launchStudentSetup() {
        val setup = loadStudentLocalSetup()
        currentScreen = if (setup != null && setup.isComplete) {
            AppScreen.RoleHome(role = UserRole.STUDENT, email = "", name = "শিক্ষার্থী", photoUrl = null)
        } else {
            AppScreen.ProfileSetup(
                role = UserRole.STUDENT, email = "", name = "শিক্ষার্থী", photoUrl = null,
                profile = AccountProfile(), studentSetup = setup, localStudentSetup = true,
            )
        }
    }

    fun launchGuestMode() {
        // Guest mode is available in every app (admin/teacher/student).
        isLoadingOverlay = true
        coroutineScope.launch {
            clearUserSession()
            cancelAllClassPushNotifications()
            triggerWelcomePush("Guest", "Guest")
            currentScreen = AppScreen.RoleHome(
                role = fixedRole ?: UserRole.STUDENT,
                email = "",
                name = "Guest",
                photoUrl = null,
                isGuest = true,
            )
            isLoadingOverlay = false
        }
    }



    // Signing out is a purely local action; it must not require internet.
    // The student's four selections stay on their users document and are
    // restored on the next sign-in; only the local mirror is forgotten.
    fun signOutAndReturnToWelcome() {
        clearUserSession()
        clearStudentLocalSetup()
        cancelAllClassPushNotifications()
        onSignOutGoogle()
        currentScreen = AppScreen.Welcome()
    }

    fun navigateBackToWelcomeWithoutSignOut() {
        currentScreen = AppScreen.Welcome()
    }

    AppTheme(themeMode = themeMode) {
        CompositionLocalProvider(LocalAppLanguage provides activeLanguage) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                color = MaterialTheme.colorScheme.background,
            ) {
            KlassResponsiveShell {
            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = currentScreen,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = { minimalScreenTransform(targetState !is AppScreen.Welcome) },
                ) { screen ->
                    when (screen) {
                        is AppScreen.Welcome -> {
                            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.BENGALI) {
                                WelcomeScreen(
                                    currentThemeMode = themeMode,
                                    onThemeModeChange = { newMode ->
                                        themeMode = newMode
                                        saveThemeMode(newMode)
                                    },
                                    currentLanguage = AppLanguage.BENGALI,
                                    onLanguageChange = {},
                                    initialLoginStage = screen.openLogin,
                                    initialCategory = screen.category,
                                    onGuestClick = { launchGuestMode() },
                                    onStudentSetupClick = { launchStudentSetup() },
                                    onAdminClick = { launchRoleSignIn(UserRole.ADMIN) },
                                    onGoogleSignIn = { category ->
                                        launchGoogleUnifiedSignIn(category)
                                    },
                                    onSendEmailLink = { emailInput, category ->
                                        launchSendEmailLink(emailInput, category)
                                    },
                                    onCloseApp = onCloseApp,
                                )
                            }
                        }

                        is AppScreen.EmailLinkSent -> {
                            CompositionLocalProvider(
                                LocalAppLanguage provides AppLanguage.BENGALI,
                                LocalKlassMinimal provides true,
                            ) {
                                UnifiedEmailLinkSentScreen(
                                    email = screen.email,
                                    category = screen.category,
                                    hindSiliguri = welcomeBengaliFont,
                                    isDark = isDark,
                                    isResending = isResendingLink,
                                    onResendLink = {
                                        launchSendEmailLink(
                                            screen.email,
                                            screen.category,
                                            isResend = true,
                                        )
                                    },
                                    onBackToWelcome = {
                                        currentScreen = AppScreen.Welcome(
                                            openLogin = true,
                                            category = screen.category,
                                        )
                                    },
                                )
                            }
                        }

                        is AppScreen.ProfileSetup -> {
                            CompositionLocalProvider(
                                LocalAppLanguage provides AppLanguage.ENGLISH,
                                LocalKlassMinimal provides true,
                            ) {
                                ProfileSetupScreen(
                                    role = screen.role,
                                    initialProfile = screen.profile,
                                    initialStudentSetup = screen.studentSetup,
                                    hindSiliguri = hindSiliguri,
                                    isDark = isDark,
                                    localOnly = screen.localStudentSetup,
                                    onSaveAccount = { updatedProfile ->
                                        val defaultProvider = "google"
                                        val provider = RoleConfig.fetchUserProfile(screen.email)
                                            ?.provider?.ifBlank { defaultProvider } ?: defaultProvider
                                        val userResult = RoleConfig.saveUserProfile(
                                            email = screen.email,
                                            name = updatedProfile.name,
                                            photoUrl = updatedProfile.photoUrl,
                                            provider = provider,
                                            category = screen.role.name,
                                        )
                                        if (userResult.isFailure) {
                                            userResult
                                        } else {
                                            RoleConfig.saveAccountProfile(updatedProfile)
                                        }
                                    },
                                    onSaveStudentSetup = { setup ->
                                        // Four selections: users document + device.
                                        coroutineScope.launch {
                                            RoleConfig.saveStudentClassSelections(
                                                screen.email,
                                                setup,
                                            )
                                        }
                                    },
                                    onComplete = { completedProfile ->
                                        val completedName = completedProfile?.name
                                            ?.ifBlank { null } ?: screen.name
                                        val completedPhoto = completedProfile?.photoUrl
                                            ?: screen.photoUrl
                                        if (screen.email.isNotBlank()) {
                                            saveUserSession(
                                                UserSession(
                                                    role = screen.role.name,
                                                    email = screen.email,
                                                    name = completedName,
                                                    photoUrl = completedPhoto,
                                                )
                                            )
                                        }
                                        currentScreen = AppScreen.RoleHome(
                                            role = screen.role,
                                            email = screen.email,
                                            name = completedName.ifBlank {
                                                if (screen.localStudentSetup) "শিক্ষার্থী" else ""
                                            },
                                            photoUrl = completedPhoto,
                                            initialTab = if (
                                                !screen.localStudentSetup &&
                                                screen.role == UserRole.TEACHER
                                            ) {
                                                "teacher_prefs"
                                            } else {
                                                "home"
                                            },
                                        )
                                    },
                                )
                            }
                        }

                        is AppScreen.RoleHome -> {
                            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                                RoleHomeScreen(
                                    role = screen.role,
                                    userName = screen.name,
                                    photoUrl = screen.photoUrl,
                                    email = screen.email,
                                    currentThemeMode = themeMode,
                                    onThemeModeChange = { newMode ->
                                        themeMode = newMode
                                        saveThemeMode(newMode)
                                    },
                                    onSignOut = { signOutAndReturnToWelcome() },
                                    onCloseApp = onCloseApp,
                                    onBackToWelcome = { navigateBackToWelcomeWithoutSignOut() },
                                    onProfileUpdated = { newName, newPhotoUrl ->
                                        currentScreen = screen.copy(name = newName, photoUrl = newPhotoUrl)
                                    },
                                    onEditStudentClass = { currentStudentSetup ->
                                        // Student changes their class: same
                                        // four-selection setup, pre-filled.
                                        currentScreen = AppScreen.ProfileSetup(
                                            role = UserRole.STUDENT,
                                            email = screen.email,
                                            name = screen.name,
                                            photoUrl = screen.photoUrl,
                                            profile = AccountProfile(),
                                            studentSetup = currentStudentSetup
                                                ?: loadStudentLocalSetup(),
                                            localStudentSetup = true,
                                        )
                                    },
                                    initialTab = screen.initialTab,
                                    isGuest = screen.isGuest,
                                )
                            }
                        }
                    }
                }

                // Ultra-Crisp Floating 3 Mechanical Gears Loader
                AnimatedVisibility(
                    visible = isLoadingOverlay,
                    enter = fadeIn(animationSpec = tween(300)),
                    exit = fadeOut(animationSpec = tween(300)),
                    modifier = Modifier.zIndex(100f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(115.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(rotationZ = 45f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(rotationZ = -45f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SmartMechanicalGearsLoader(isDark = isDark)
                                }
                            }
                        }
                    }
                }

                // Error Popup Card Overlay (modal card with scrim)
                AnimatedVisibility(
                    visible = activeErrorType != null,
                    enter = fadeIn(animationSpec = tween(200)) + scaleIn(
                        initialScale = 0.92f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
                    ),
                    exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                        targetScale = 0.94f,
                        animationSpec = tween(160),
                    ),
                    modifier = Modifier.zIndex(100f),
                ) {
                    CompositionLocalProvider(LocalAppLanguage provides activeLanguage) {
                        ErrorImagePopup(
                            errorType = activeErrorType ?: lastErrorType,
                            errorDetail = lastErrorDetail,
                            isDark = isDark,
                            fontFamily = if (currentScreen is AppScreen.Welcome || currentScreen is AppScreen.EmailLinkSent) welcomeBengaliFont else hindSiliguri,
                            onDismiss = {
                                activeErrorType = null
                                lastErrorDetail = null
                            },
                        )
                    }
                }

                // Designed Floating Toast Overlay
                AppToastHost(
                    isDark = isDark,
                    hindSiliguri = if (currentScreen is AppScreen.Welcome || currentScreen is AppScreen.EmailLinkSent) welcomeBengaliFont else hindSiliguri,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(120f),
                )
            }
            }
        }
    }
}
}

@Composable
private fun AppToastHost(
    isDark: Boolean,
    hindSiliguri: androidx.compose.ui.text.font.FontFamily,
    modifier: Modifier = Modifier,
) {
    val activeToast = AppToastState.currentToast
    var lastToast by remember { mutableStateOf<AppToastMessage?>(null) }
    if (activeToast != null) {
        lastToast = activeToast
    }

    LaunchedEffect(activeToast?.id) {
        val currentId = activeToast?.id ?: return@LaunchedEffect
        delay(2400L)
        AppToastState.dismiss(currentId)
    }

    AnimatedVisibility(
        visible = activeToast != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        val display = activeToast ?: lastToast ?: return@AnimatedVisibility
        val accent = when (display.tone) {
            AppToastTone.SUCCESS -> KlassFeaturePalette.success(isDark).primary
            AppToastTone.ERROR -> KlassFeaturePalette.error(isDark).primary
            AppToastTone.INFO -> KlassFeaturePalette.routine(isDark).primary
        }
        val icon = when (display.tone) {
            AppToastTone.SUCCESS -> CheckIcon
            AppToastTone.ERROR -> ShieldIcon
            AppToastTone.INFO -> InfoCircleIcon
        }
        val surfaceBg = if (isDark) Color(0xFF151F32).copy(alpha = 0.96f) else Color(0xFFFFFFFF).copy(alpha = 0.97f)
        val textColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.55f else 0.40f)),
            shadowElevation = 0.dp,
            onClick = { AppToastState.dismiss(display.id) },
            modifier = Modifier
                .padding(bottom = 52.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.24f else 0.14f),
                    modifier = Modifier.size(26.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    text = display.message,
                    color = textColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = hindSiliguri,
                    maxLines = 2,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
        }
    }
}



// ─── Error Popup ─────────────────────────────────────────────────────────────

@Composable
fun ErrorImagePopup(
    errorType: ErrorImageType,
    errorDetail: String? = null,
    isDark: Boolean,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
    onDismiss: () -> Unit,
) {
    val drawableRes = when (errorType) {
        ErrorImageType.NO_INTERNET -> Res.drawable.error404
        ErrorImageType.GENERAL_ERROR -> Res.drawable.timeouterror
        ErrorImageType.CONFIGURATION_ERROR -> Res.drawable.timeouterror
        ErrorImageType.SIGN_IN_DISABLED -> Res.drawable.timeouterror
        ErrorImageType.ADMIN_NOT_AUTHORIZED -> Res.drawable.timeouterror
        ErrorImageType.ADMIN_REQUEST_PENDING -> Res.drawable.timeouterror
        ErrorImageType.ADMIN_REQUEST_DECLINED -> Res.drawable.timeouterror
        ErrorImageType.ROLE_MISMATCH -> Res.drawable.timeouterror
    }

    val title = when (errorType) {
        ErrorImageType.NO_INTERNET -> "ইন্টারনেট সংযোগ নেই!"
        ErrorImageType.GENERAL_ERROR -> "অনুরোধ সম্পূর্ণ করা যায়নি!"
        ErrorImageType.CONFIGURATION_ERROR -> "ওয়েব সেটআপ সম্পূর্ণ হয়নি"
        ErrorImageType.SIGN_IN_DISABLED -> "সাইন ইন বন্ধ আছে"
        ErrorImageType.ADMIN_NOT_AUTHORIZED -> "এই Google অ্যাকাউন্ট অনুমোদিত নয়"
        ErrorImageType.ADMIN_REQUEST_PENDING -> "এডমিন রিকোয়েস্ট পেন্ডিং রয়েছে"
        ErrorImageType.ADMIN_REQUEST_DECLINED -> "এডমিন রিকোয়েস্ট প্রত্যাখ্যাত হয়েছে"
        ErrorImageType.ROLE_MISMATCH -> "ভুল ক্যাটাগরি নির্বাচন"
    }

    val description = when (errorType) {
        ErrorImageType.NO_INTERNET -> "আপনার ডিভাইসে সক্রিয় ইন্টারনেট সংযোগ পাওয়া যায়নি। অ্যাপটির সমস্ত সুবিধা পেতে ইন্টারনেট কানেকশন প্রয়োজন।"
        ErrorImageType.GENERAL_ERROR -> if (!errorDetail.isNullOrBlank()) {
            if (LocalAppLanguage.current == AppLanguage.BENGALI) {
                "সাইন-ইন সম্পন্ন করা সম্ভব হয়নি: $errorDetail"
            } else {
                "Could not complete sign-in: $errorDetail"
            }
        } else {
            "আপনার অনুরোধটি সম্পূর্ণ করা সম্ভব হয়নি। প্রবেশকৃত জিমেইল অ্যাকাউন্টে সমস্যা থাকতে পারে অথবা নেটওয়ার্ক ও সার্ভার সংযোগে বিলম্ব হচ্ছে।"
        }
        ErrorImageType.CONFIGURATION_ERROR -> "Firebase কনফিগারেশন চেক করুন। Google sign-in provider এবং নেটওয়ার্ক সেটিংস যাচাই করুন।"
        ErrorImageType.SIGN_IN_DISABLED -> "এডমিন এই ধরনের সাইন ইন সাময়িকভাবে বন্ধ রেখেছেন। পরে আবার চেষ্টা করুন অথবা এডমিনের সাথে যোগাযোগ করুন।"
        ErrorImageType.ADMIN_NOT_AUTHORIZED -> "এই অ্যাকাউন্টটি ডাটাবেসে অনুমোদিত এডমিন হিসেবে সংরক্ষিত নয়।"
        ErrorImageType.ADMIN_REQUEST_PENDING -> "আপনার এডমিন অ্যাক্সেস এখনো অনুমোদিত (APPROVED) হয়নি।"
        ErrorImageType.ADMIN_REQUEST_DECLINED -> "আপনার এডমিন অ্যাক্সেস অনুমোদন বাতিল বা প্রত্যাখ্যান করা হয়েছে।"
        ErrorImageType.ROLE_MISMATCH -> errorDetail?.takeIf { it.isNotBlank() }
            ?: "এই ইমেইলটি ইতোমধ্যেই অন্য একটি ক্যাটাগরিতে নিবন্ধিত রয়েছে। এক ইমেইল দিয়ে একাধিক ক্যাটাগরিতে প্রবেশ করা সম্ভব নয়।"
    }

    val steps = when (errorType) {
        ErrorImageType.NO_INTERNET -> listOf(
            "আপনার ডিভাইসের Wi-Fi অথবা মোবাইল ডাটা চালু আছে কিনা চেক করুন।",
            "ইন্টারনেট সংযোগ সক্রিয় করে পুনরায় চেষ্টা করুন।",
        )
        ErrorImageType.GENERAL_ERROR -> listOf(
            "আপনার জিমেইল অ্যাকাউন্টটি সঠিক এবং নিবন্ধিত কিনা নিশ্চিত করুন।",
            "নেটওয়ার্ক সংযোগ পরীক্ষা করে কিছুক্ষণ পর পুনরায় চেষ্টা করুন।",
        )
        ErrorImageType.CONFIGURATION_ERROR -> listOf(
            "Firebase Project settings থেকে Web App config কপি করুন।",
            "Authentication-এ Google provider এবং Hosting domain অনুমোদন করুন।",
            "পরিবর্তনের পর ওয়েব অ্যাপটি আবার build ও deploy করুন।",
        )
        ErrorImageType.SIGN_IN_DISABLED -> listOf(
            "এডমিন এই রোলের সাইন ইন অনুমতি বন্ধ রেখেছেন।",
            "এডমিনের সাথে যোগাযোগ করুন এবং সাইন ইন চালু করতে অনুরোধ করুন।",
        )
        ErrorImageType.ADMIN_NOT_AUTHORIZED -> listOf(
            "Firebase Firestore-এর users কালেকশনে আপনার email ডকুমেন্ট হিসেবে category ADMIN এবং status APPROVED সহ আগে থেকে সংরক্ষিত থাকতে হবে।",
            "ডাটাবেসে অনুমোদিত Google ইমেইল দিয়ে পুনরায় চেষ্টা করুন।",
        )
        ErrorImageType.ADMIN_REQUEST_PENDING -> listOf(
            "Firebase Firestore-এর users কালেকশনে আপনার অ্যাকাউন্টের status = APPROVED নিশ্চিত করুন।",
        )
        ErrorImageType.ADMIN_REQUEST_DECLINED -> listOf(
            "প্রয়োজনে বিদ্যমান অনুমোদিত এডমিনের সাথে কথা বলুন।",
        )
        ErrorImageType.ROLE_MISMATCH -> listOf(
            "যে ক্যাটাগরিতে আপনার অ্যাকাউন্ট খোলা আছে, ঠিক সেই ক্যাটাগরি দিয়ে সাইন-ইন করুন।",
            "অথবা নতুন ক্যাটাগরির জন্য ভিন্ন একটি ইমেইল ব্যবহার করুন।",
        )
    }

    val titleColor = when (errorType) {
        ErrorImageType.NO_INTERNET, ErrorImageType.GENERAL_ERROR ->
            if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        ErrorImageType.SIGN_IN_DISABLED, ErrorImageType.ADMIN_REQUEST_PENDING, ErrorImageType.ADMIN_REQUEST_DECLINED, ErrorImageType.ADMIN_NOT_AUTHORIZED, ErrorImageType.ROLE_MISMATCH ->
            if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        else ->
            if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    }

    val cardBgColor = if (isDark) Color(0xFF131D31) else Color.White
    val borderColor = titleColor.copy(alpha = if (isDark) 0.35f else 0.22f)
    val stepsBgColor = titleColor.copy(alpha = if (isDark) 0.10f else 0.05f)
    val stepsBorderColor = titleColor.copy(alpha = if (isDark) 0.22f else 0.14f)

    val textColorPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textColorSecondary = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val fontBengali = fontFamily

    AppBackHandler(enabled = true) { onDismiss() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
            .background(Color.Black.copy(alpha = if (isDark) 0.62f else 0.44f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBgColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .heightIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("error_popup_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(drawableRes),
                        contentDescription = "Error Illustration".localized(),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .height(92.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit,
                    )
                    androidx.compose.material3.IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(36.dp)
                            .testTag("error_screen_close_button"),
                    ) {
                        Icon(
                            imageVector = CloseIcon,
                            contentDescription = "Close".localized(),
                            tint = textColorSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Text(
                    text = title.localized(),
                    fontFamily = fontBengali,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = titleColor,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = description.localized(),
                    fontFamily = fontBengali,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.5.sp,
                    color = textColorSecondary,
                    lineHeight = 19.5.sp,
                    textAlign = TextAlign.Center,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = stepsBgColor,
                    border = BorderStroke(0.75.dp, stepsBorderColor),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "করণীয়:".localized(),
                            fontFamily = fontBengali,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = textColorPrimary,
                        )
                        steps.forEach { stepText ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "• ".localized(),
                                    fontFamily = fontBengali,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = titleColor,
                                )
                                Text(
                                    text = stepText.localized(),
                                    fontFamily = fontBengali,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    color = textColorSecondary,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                }

                KlassPrimaryButton(
                    text = "ঠিক আছে".localized(),
                    hindSiliguri = fontBengali,
                    isDark = isDark,
                    customPrimaryColor = titleColor,
                    height = 48.dp,
                    cornerRadius = 24.dp,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun SmartMechanicalGearsLoader(
    modifier: Modifier = Modifier,
    isDark: Boolean = false,
    primaryColor: Color = if (isDark) Color(0xFF38BDF8) else Color(0xFF1D4ED8),
    secondaryColor: Color = Color(0xFFF59E0B),
    tertiaryColor: Color = Color(0xFF10B981),
) {
    val infiniteTransition = rememberInfiniteTransition(label = "SmartGearsRotation")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "GearAngle",
    )

    val cutoutColor = Color.Black.copy(alpha = 0.65f)

    Canvas(
        modifier = modifier.size(84.dp),
    ) {
        val w = size.width
        val h = size.height

        drawSmartGear(
            center = Offset(w * 0.46f, h * 0.56f),
            radius = 22.dp.toPx(),
            teethCount = 10,
            rotationDegrees = rotationAngle,
            gearColor = primaryColor,
            accentColor = Color.White,
            cutoutColor = cutoutColor,
        )

        drawSmartGear(
            center = Offset(w * 0.76f, h * 0.30f),
            radius = 15.dp.toPx(),
            teethCount = 8,
            rotationDegrees = (-rotationAngle * 1.25f) + 14f,
            gearColor = secondaryColor,
            accentColor = Color.White,
            cutoutColor = cutoutColor,
        )

        drawSmartGear(
            center = Offset(w * 0.20f, h * 0.34f),
            radius = 12.dp.toPx(),
            teethCount = 6,
            rotationDegrees = (-rotationAngle * 1.66f) + 8f,
            gearColor = tertiaryColor,
            accentColor = Color.White,
            cutoutColor = cutoutColor,
        )
    }
}

private fun DrawScope.drawSmartGear(
    center: Offset,
    radius: Float,
    teethCount: Int,
    rotationDegrees: Float,
    gearColor: Color,
    accentColor: Color,
    cutoutColor: Color,
) {
    val pitchRadius = radius * 0.82f
    val innerRadius = radius * 0.70f
    val holeRadius = radius * 0.28f
    val totalSteps = teethCount * 4

    val path = Path()
    for (i in 0 until totalSteps) {
        val angleRad = (((rotationDegrees + ((i * 360f) / totalSteps)) * PI) / 180.0).toFloat()
        val r = when (i % 4) {
            0, 1 -> radius
            else -> innerRadius
        }
        val px = center.x + (r * cos(angleRad))
        val py = center.y + (r * sin(angleRad))
        if (i == 0) path.moveTo(x = px, y = py)
        else path.lineTo(x = px, y = py)
    }
    path.close()

    drawPath(path = path, color = gearColor)

    drawCircle(
        color = accentColor.copy(alpha = 0.5f),
        radius = pitchRadius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx()),
    )

    drawCircle(
        color = cutoutColor,
        radius = holeRadius,
        center = center,
    )

    drawCircle(
        color = gearColor,
        radius = holeRadius * 0.5f,
        center = center,
    )

    val holeCount = 4
    val holeDistance = (innerRadius + holeRadius) / 2f
    val weightHoleRadius = (innerRadius - holeRadius) / 2.6f
    for (h in 0 until holeCount) {
        val holeAngleRad = (((((rotationDegrees + ((h * 360f) / holeCount) + 45f) * PI)) / 180.0)).toFloat()
        val hx = center.x + (holeDistance * cos(holeAngleRad))
        val hy = center.y + (holeDistance * sin(holeAngleRad))
        drawCircle(
            color = cutoutColor,
            radius = weightHoleRadius,
            center = Offset(hx, hy),
        )
    }
}
