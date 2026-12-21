package com.mpi.klass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpi.klass.theme.BackArrowIcon
import com.mpi.klass.theme.CheckIcon
import com.mpi.klass.theme.EnvelopeSolidIcon
import com.mpi.klass.theme.EyeIcon
import com.mpi.klass.theme.EyeOffIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.LockIcon
import com.mpi.klass.theme.PersonIcon
import com.mpi.klass.theme.RightArrowIcon
import com.mpi.klass.theme.ShieldIcon
import kotlinx.coroutines.launch

private enum class TeacherSignUpStep(
    val numberBadge: String,
    val title: String,
    val hint: String,
) {
    NAME(
        numberBadge = "01",
        title = "আপনার পুরো নাম কী?",
        hint = "ক্লাস রুটিন ও শিক্ষক ডিরেক্টরিতে আপনার এই নাম প্রদর্শিত হবে।",
    ),
    EMAIL(
        numberBadge = "02",
        title = "আপনার ইমেইল ঠিকানা কী?",
        hint = "এই ইমেইল দিয়েই আপনি পরবর্তীতে শিক্ষক অ্যাকাউন্টে লগইন করবেন।",
    ),
    PASSWORD(
        numberBadge = "03",
        title = "একটি শক্তিশালী পাসওয়ার্ড তৈরি করুন",
        hint = "কমপক্ষে ৮ অক্ষর, বড় ও ছোট হাতের অক্ষর, সংখ্যা ও বিশেষ চিহ্ন ব্যবহার করুন।",
    ),
    CONFIRM_PASSWORD(
        numberBadge = "04",
        title = "পাসওয়ার্ডটি নিশ্চিত করুন",
        hint = "নিরাপত্তার জন্য একই পাসওয়ার্ডটি পুনরায় লিখে অ্যাকাউন্ট তৈরি সম্পন্ন করুন।",
    ),
}

/**
 * Facebook-style one-step-per-screen Teacher Sign Up wizard.
 * Kept completely distinct from the Welcome Login screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherSignUpScreen(
    hindSiliguri: FontFamily,
    isDark: Boolean = isSystemInDarkTheme(),
    onSubmit: suspend (name: String, email: String, password: String, confirmPassword: String) -> EmailPasswordLoginResult,
    onSuccess: (EmailPasswordLoginResult.Success) -> Unit,
    onAuthFailure: (ErrorImageType, String?) -> Unit,
    onAlreadyHaveAccount: () -> Unit,
    onBackToWelcome: () -> Unit,
) {
    val steps = remember { TeacherSignUpStep.entries }
    var stepIndex by remember { mutableStateOf(0) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val cs = MaterialTheme.colorScheme
    val step = steps[stepIndex]

    val stepAccent = when (step) {
        TeacherSignUpStep.NAME -> KlassFeaturePalette.routine(isDark).primary
        TeacherSignUpStep.EMAIL -> KlassFeaturePalette.books(isDark).primary
        TeacherSignUpStep.PASSWORD -> KlassFeaturePalette.teaching(isDark).primary
        TeacherSignUpStep.CONFIRM_PASSWORD -> KlassFeaturePalette.success(isDark).primary
    }

    val stepIcon = when (step) {
        TeacherSignUpStep.NAME -> PersonIcon
        TeacherSignUpStep.EMAIL -> EnvelopeSolidIcon
        TeacherSignUpStep.PASSWORD -> LockIcon
        TeacherSignUpStep.CONFIRM_PASSWORD -> ShieldIcon
    }

    fun handleBackNavigation() {
        if (isSubmitting) return
        focusManager.clearFocus(force = true)
        errorMessage = null
        if (stepIndex > 0) {
            stepIndex--
        } else {
            onBackToWelcome()
        }
    }

    fun submitAccountCreation() {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        val pwdErr = validateLoginPassword(password, confirmPassword, cleanEmail)
        if (pwdErr != null) {
            errorMessage = pwdErr
            return
        }
        focusManager.clearFocus(force = true)
        isSubmitting = true
        errorMessage = null
        scope.launch {
            val result = runCatching {
                onSubmit(cleanName, cleanEmail, password, confirmPassword)
            }.getOrElse { err ->
                EmailPasswordLoginResult.Error(ErrorImageType.GENERAL_ERROR, err.message)
            }
            isSubmitting = false
            when (result) {
                is EmailPasswordLoginResult.Success -> onSuccess(result)
                is EmailPasswordLoginResult.Error -> {
                    val detail = result.detail?.takeIf { it.isNotBlank() }
                    errorMessage = detail
                    onAuthFailure(result.errorType, detail)
                }
            }
        }
    }

    fun advanceOrSubmit() {
        if (isSubmitting) return
        focusManager.clearFocus(force = true)
        when (step) {
            TeacherSignUpStep.NAME -> {
                val cleanName = fullName.trim()
                if (cleanName.length < 2) {
                    errorMessage = "অনুগ্রহ করে কমপক্ষে ২ অক্ষরের পূর্ণ নাম লিখুন"
                    return
                }
                errorMessage = null
                stepIndex++
            }
            TeacherSignUpStep.EMAIL -> {
                val cleanEmail = email.trim().lowercase()
                if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                    errorMessage = "সঠিক ইমেইল ঠিকানা লিখুন"
                    return
                }
                errorMessage = null
                stepIndex++
            }
            TeacherSignUpStep.PASSWORD -> {
                val pwdErr = validateLoginPassword(password, email = email.trim().lowercase())
                if (pwdErr != null) {
                    errorMessage = pwdErr
                    return
                }
                errorMessage = null
                stepIndex++
            }
            TeacherSignUpStep.CONFIRM_PASSWORD -> {
                submitAccountCreation()
            }
        }
    }

    AppBackHandler(enabled = !isSubmitting) {
        handleBackNavigation()
    }

    MinimalBackdrop(
        isDark = isDark,
        focusAccent = stepAccent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { focusManager.clearFocus(force = true) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // Top bar: Back icon, Title, and Step Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = ::handleBackNavigation,
                        enabled = !isSubmitting,
                        shape = CircleShape,
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, cs.outlineVariant),
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("teacher_signup_back_button"),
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
                        text = "শিক্ষক সাইন আপ",
                        color = cs.onSurface,
                        fontFamily = hindSiliguri,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = stepAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    border = BorderStroke(0.75.dp, stepAccent.copy(alpha = 0.35f)),
                ) {
                    Text(
                        text = "${stepIndex + 1} / ${steps.size}",
                        color = stepAccent,
                        fontFamily = hindSiliguri,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { (stepIndex + 1).toFloat() / steps.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = stepAccent,
                trackColor = cs.surfaceVariant.copy(alpha = 0.65f),
            )

            AnimatedContent(
                targetState = stepIndex,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState >= initialState
                    (slideInHorizontally(animationSpec = tween(260)) { if (forward) it / 3 else -it / 3 } +
                        fadeIn(animationSpec = tween(220))) togetherWith
                        (slideOutHorizontally(animationSpec = tween(220)) { if (forward) -it / 3 else it / 3 } +
                            fadeOut(animationSpec = tween(180)))
                },
                label = "teacher_signup_step_transition",
            ) { visibleIdx ->
                val visibleStep = steps[visibleIdx]
                val visAccent = when (visibleStep) {
                    TeacherSignUpStep.NAME -> KlassFeaturePalette.routine(isDark).primary
                    TeacherSignUpStep.EMAIL -> KlassFeaturePalette.books(isDark).primary
                    TeacherSignUpStep.PASSWORD -> KlassFeaturePalette.teaching(isDark).primary
                    TeacherSignUpStep.CONFIRM_PASSWORD -> KlassFeaturePalette.success(isDark).primary
                }
                val visIcon = when (visibleStep) {
                    TeacherSignUpStep.NAME -> PersonIcon
                    TeacherSignUpStep.EMAIL -> EnvelopeSolidIcon
                    TeacherSignUpStep.PASSWORD -> LockIcon
                    TeacherSignUpStep.CONFIRM_PASSWORD -> ShieldIcon
                }
                val surfaceBg = cs.surfaceContainerLow

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 28.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Surface(
                        modifier = Modifier.padding(bottom = 18.dp),
                        shape = CircleShape,
                        color = visAccent.copy(alpha = if (isDark) 0.22f else 0.13f),
                        border = BorderStroke(0.75.dp, visAccent.copy(alpha = 0.36f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = visIcon,
                                contentDescription = null,
                                tint = visAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = visibleStep.numberBadge,
                                color = visAccent,
                                fontFamily = hindSiliguri,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Text(
                        text = visibleStep.title,
                        color = cs.onSurface,
                        fontFamily = hindSiliguri,
                        fontSize = 22.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = visibleStep.hint,
                        color = cs.onSurfaceVariant,
                        fontFamily = hindSiliguri,
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                    )
                    Spacer(Modifier.height(24.dp))

                    when (visibleStep) {
                        TeacherSignUpStep.NAME -> {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_signup_name_input"),
                                placeholder = {
                                    Text(
                                        text = "যেমন: মো. রফিকুল ইসলাম",
                                        fontFamily = hindSiliguri,
                                        color = cs.onSurfaceVariant,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = PersonIcon,
                                        contentDescription = null,
                                        tint = visAccent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 16.5.sp,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurface,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(onNext = { advanceOrSubmit() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = visAccent,
                                    unfocusedBorderColor = cs.outlineVariant,
                                    focusedContainerColor = surfaceBg,
                                    unfocusedContainerColor = surfaceBg,
                                ),
                            )
                        }

                        TeacherSignUpStep.EMAIL -> {
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_signup_email_input"),
                                placeholder = {
                                    Text(
                                        text = "teacher@example.com",
                                        fontFamily = hindSiliguri,
                                        color = cs.onSurfaceVariant,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = EnvelopeSolidIcon,
                                        contentDescription = null,
                                        tint = visAccent,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 16.5.sp,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurface,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(onNext = { advanceOrSubmit() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = visAccent,
                                    unfocusedBorderColor = cs.outlineVariant,
                                    focusedContainerColor = surfaceBg,
                                    unfocusedContainerColor = surfaceBg,
                                ),
                            )
                        }

                        TeacherSignUpStep.PASSWORD -> {
                            val cleanEmail = email.trim().lowercase()
                            val strengthEval = remember(password, cleanEmail) {
                                evaluatePasswordStrength(password, cleanEmail)
                            }
                            val strengthTargetColor = when (strengthEval.level) {
                                PasswordStrengthLevel.EMPTY -> cs.onSurfaceVariant.copy(alpha = 0.45f)
                                PasswordStrengthLevel.WEAK -> Color(0xFFEF4444)
                                PasswordStrengthLevel.FAIR -> Color(0xFFF59E0B)
                                PasswordStrengthLevel.GOOD -> Color(0xFF3B82F6)
                                PasswordStrengthLevel.STRONG -> Color(0xFF10B981)
                            }
                            val strengthColor by animateColorAsState(
                                targetValue = strengthTargetColor,
                                animationSpec = tween(220),
                                label = "signup_pw_strength_color",
                            )
                            val strengthLabel = when (strengthEval.level) {
                                PasswordStrengthLevel.EMPTY -> "খুবই দুর্বল"
                                PasswordStrengthLevel.WEAK -> "দুর্বল"
                                PasswordStrengthLevel.FAIR -> "মাঝারি"
                                PasswordStrengthLevel.GOOD -> "ভালো"
                                PasswordStrengthLevel.STRONG -> "শক্তিশালী"
                            }

                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_signup_password_input"),
                                placeholder = {
                                    Text(
                                        text = "শক্তিশালী পাসওয়ার্ড লিখুন",
                                        fontFamily = hindSiliguri,
                                        color = cs.onSurfaceVariant,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LockIcon,
                                        contentDescription = null,
                                        tint = visAccent,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPassword = !showPassword },
                                        modifier = Modifier.testTag("teacher_signup_password_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = if (showPassword) EyeOffIcon else EyeIcon,
                                            contentDescription = if (showPassword) "পাসওয়ার্ড লুকান" else "পাসওয়ার্ড দেখুন",
                                            tint = visAccent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 16.5.sp,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurface,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(onNext = { advanceOrSubmit() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = visAccent,
                                    unfocusedBorderColor = cs.outlineVariant,
                                    focusedContainerColor = surfaceBg,
                                    unfocusedContainerColor = surfaceBg,
                                ),
                            )

                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "পাসওয়ার্ডের শক্তি",
                                    fontFamily = hindSiliguri,
                                    fontSize = 13.sp,
                                    color = cs.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = strengthLabel,
                                    fontFamily = hindSiliguri,
                                    fontSize = 13.sp,
                                    color = strengthColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            LinearProgressIndicator(
                                progress = {
                                    when (strengthEval.level) {
                                        PasswordStrengthLevel.EMPTY -> 0f
                                        PasswordStrengthLevel.WEAK -> 0.25f
                                        PasswordStrengthLevel.FAIR -> 0.5f
                                        PasswordStrengthLevel.GOOD -> 0.78f
                                        PasswordStrengthLevel.STRONG -> 1f
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = strengthColor,
                                trackColor = cs.surfaceVariant.copy(alpha = 0.6f),
                            )

                            Spacer(Modifier.height(14.dp))

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PasswordRequirementChip("৮+ অক্ষর", strengthEval.hasMinLength, visAccent, isDark, hindSiliguri)
                                PasswordRequirementChip("A-Z ও a-z", strengthEval.hasUppercase && strengthEval.hasLowercase, visAccent, isDark, hindSiliguri)
                                PasswordRequirementChip("০-৯ সংখ্যা", strengthEval.hasDigit, visAccent, isDark, hindSiliguri)
                                PasswordRequirementChip("@#$ চিহ্ন", strengthEval.hasSpecialChar, visAccent, isDark, hindSiliguri)
                            }
                        }

                        TeacherSignUpStep.CONFIRM_PASSWORD -> {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("teacher_signup_confirm_input"),
                                placeholder = {
                                    Text(
                                        text = "একই পাসওয়ার্ড আবার লিখুন",
                                        fontFamily = hindSiliguri,
                                        color = cs.onSurfaceVariant,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = ShieldIcon,
                                        contentDescription = null,
                                        tint = visAccent,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showConfirmPassword = !showConfirmPassword },
                                        modifier = Modifier.testTag("teacher_signup_confirm_toggle"),
                                    ) {
                                        Icon(
                                            imageVector = if (showConfirmPassword) EyeOffIcon else EyeIcon,
                                            contentDescription = if (showConfirmPassword) "পাসওয়ার্ড লুকান" else "পাসওয়ার্ড দেখুন",
                                            tint = visAccent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                                visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 16.5.sp,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurface,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { advanceOrSubmit() }),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = visAccent,
                                    unfocusedBorderColor = cs.outlineVariant,
                                    focusedContainerColor = surfaceBg,
                                    unfocusedContainerColor = surfaceBg,
                                ),
                            )

                            if (confirmPassword.isNotEmpty()) {
                                val matched = password == confirmPassword
                                val matchColor = if (matched) Color(0xFF10B981) else Color(0xFFEF4444)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (matched) "পাসওয়ার্ড মিলেছে" else "পাসওয়ার্ড মিলছে না",
                                    fontFamily = hindSiliguri,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = matchColor,
                                )
                            }

                            Spacer(Modifier.height(20.dp))

                            // Clean summary card of details entered in earlier steps
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = surfaceBg,
                                border = BorderStroke(0.75.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "অ্যাকাউন্ট তথ্য যাচাই",
                                        fontFamily = hindSiliguri,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = visAccent,
                                    )
                                    Text(
                                        text = "নাম: ${fullName.trim()}",
                                        fontFamily = hindSiliguri,
                                        fontSize = 14.sp,
                                        color = cs.onSurface,
                                    )
                                    Text(
                                        text = "ইমেইল: ${email.trim().lowercase()}",
                                        fontFamily = hindSiliguri,
                                        fontSize = 14.sp,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    color = cs.error,
                    fontFamily = hindSiliguri,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Start,
                )
            }

            if (stepIndex == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "আগে থেকেই অ্যাকাউন্ট আছে? লগইন করুন",
                        fontFamily = hindSiliguri,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = stepAccent,
                        modifier = Modifier
                            .clickable(enabled = !isSubmitting) { onAlreadyHaveAccount() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("teacher_signup_goto_login_link"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (stepIndex > 0) {
                    KlassPrimaryButton(
                        text = "পেছনে",
                        isPrimaryAccent = false,
                        isDark = isDark,
                        hindSiliguri = hindSiliguri,
                        enabled = !isSubmitting,
                        height = 52.dp,
                        cornerRadius = 12.dp,
                        testTag = "teacher_signup_prev_button",
                        modifier = Modifier.weight(0.85f),
                        onClick = ::handleBackNavigation,
                    )
                }

                val isLastStep = stepIndex == steps.lastIndex
                KlassPrimaryButton(
                    text = when {
                        isSubmitting -> "অ্যাকাউন্ট তৈরি হচ্ছে…"
                        isLastStep -> "সাইন আপ সম্পন্ন করুন"
                        else -> "পরবর্তী"
                    },
                    icon = if (isLastStep) CheckIcon else RightArrowIcon,
                    customPrimaryColor = stepAccent,
                    isDark = isDark,
                    isLoading = isSubmitting,
                    enabled = !isSubmitting,
                    hindSiliguri = hindSiliguri,
                    height = 52.dp,
                    cornerRadius = 12.dp,
                    testTag = if (isLastStep) "teacher_signup_submit_button" else "teacher_signup_next_button",
                    modifier = Modifier.weight(1.25f),
                    onClick = ::advanceOrSubmit,
                )
            }
        }
    }
}

@Composable
private fun PasswordRequirementChip(
    label: String,
    satisfied: Boolean,
    accent: Color,
    isDark: Boolean,
    hindSiliguri: FontFamily,
) {
    val cs = MaterialTheme.colorScheme
    val okColor = Color(0xFF10B981)
    Surface(
        shape = CircleShape,
        color = if (satisfied) okColor.copy(alpha = if (isDark) 0.22f else 0.13f) else cs.surfaceContainerLow,
        border = BorderStroke(
            0.75.dp,
            if (satisfied) okColor.copy(alpha = 0.6f) else cs.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (satisfied) {
                Icon(
                    imageVector = CheckIcon,
                    contentDescription = null,
                    tint = okColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = label,
                fontFamily = hindSiliguri,
                fontSize = 12.5.sp,
                fontWeight = if (satisfied) FontWeight.Bold else FontWeight.Medium,
                color = if (satisfied) okColor else cs.onSurfaceVariant,
            )
        }
    }
}
