package com.mpi.klass

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mpi.klass.theme.ThemeMode
import kotlinx.coroutines.launch

/**
 * Profile — one screen for teacher and admin (view and edit together).
 * Only the information the app needs: name, photo, department, shift and
 * phone. Students have no profile; they only keep four local selections.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userName: String,
    role: UserRole?,
    isDark: Boolean,
    currentThemeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
    hindSiliguri: FontFamily,
    email: String = "",
    photoUrl: String? = null,
    onUpdateProfile: ((newName: String, newPhotoUrl: String?) -> Unit)? = null,
    topContentPadding: Dp = 0.dp,
    onOpenTeachingPrefs: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val cleanEmail = email.trim().lowercase()
    var name by remember(cleanEmail, userName) { mutableStateOf(userName) }
    var currentPhotoUrl by remember(cleanEmail, photoUrl) { mutableStateOf(photoUrl) }
    var department by remember(cleanEmail) { mutableStateOf("") }
    var shift by remember(cleanEmail) { mutableStateOf(RoutineRules.SHIFT_1) }
    var phone by remember(cleanEmail) { mutableStateOf("") }
    var isLoading by remember(cleanEmail) { mutableStateOf(cleanEmail.isNotBlank()) }
    var isSaving by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var hasPassword by remember(cleanEmail) { mutableStateOf(false) }

    val launchPhotoPicker = rememberPhotoPickerLauncher { pickedUri ->
        if (pickedUri.isNotBlank()) {
            currentPhotoUrl = pickedUri
        }
    }

    LaunchedEffect(cleanEmail) {
        if (cleanEmail.isBlank()) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        try {
            val profile = RoleConfig.fetchAccountProfile(cleanEmail)
            if (profile != null) {
                if (profile.name.isNotBlank()) name = profile.name
                if (!profile.photoUrl.isNullOrBlank()) currentPhotoUrl = profile.photoUrl
                department = RoutineRules.normalizeDepartmentShort(profile.department)
                if (profile.shift.isNotBlank()) shift = RoutineRules.normalizeShift(profile.shift)
                phone = profile.phone
            }
            if (role == UserRole.TEACHER) {
                hasPassword = RoleConfig.hasPasswordSet(cleanEmail)
            }
        } finally {
            isLoading = false
        }
    }

    fun save() {
        if (cleanEmail.isBlank() || role == null) return
        if (name.isBlank()) {
            showToast("Enter your name")
            return
        }
        scope.launch {
            isSaving = true
            try {
                val profile = AccountProfile(
                    email = cleanEmail,
                    name = name.trim(),
                    photoUrl = currentPhotoUrl,
                    department = department,
                    shift = shift,
                    phone = phone.trim(),
                    contactEmail = cleanEmail,
                    profileSetupComplete = true,
                    updatedAt = getCurrentTimeMillis(),
                )
                val result = RoleConfig.saveAccountProfile(profile)
                if (result.isSuccess) {
                    showToast("Profile saved")
                    onUpdateProfile?.invoke(profile.name, profile.photoUrl)
                } else {
                    showToast("Could not save profile")
                }
            } finally {
                isSaving = false
            }
        }
    }

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        if (role == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Text(
                    text = "Sign in to see your profile",
                    fontFamily = hindSiliguri,
                    fontSize = 15.sp,
                )
                MinimalSpacer(12.dp)
                Button(onClick = onSignOut) {
                    Text("Sign in", fontFamily = hindSiliguri)
                }
            }
            return@MinimalScreenColumn
        }
        if (isLoading) {
            MinimalLoading()
            return@MinimalScreenColumn
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable { launchPhotoPicker() }
                        .testTag("profile_photo_button"),
                ) {
                    val model = resolveProfileImageModel(currentPhotoUrl)
                    if (model != null) {
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        DynamicAvatar(
                            seed = cleanEmail.ifBlank { name },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name.ifBlank { role.defaultName },
                        fontFamily = hindSiliguri,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = cleanEmail,
                        fontFamily = hindSiliguri,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name", fontFamily = hindSiliguri) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input"),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                singleLine = true,
                label = { Text("Phone", fontFamily = hindSiliguri) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_phone_input"),
            )

            Text(
                text = "Department",
                fontFamily = hindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RoutineRules.ALL_TEACHER_DEPARTMENTS.forEach { dept ->
                    MinimalChip(
                        label = dept,
                        selected = department == dept,
                        hindSiliguri = hindSiliguri,
                        onClick = { department = dept },
                    )
                }
            }
            Text(
                text = "Shift",
                fontFamily = hindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2).forEach { item ->
                    MinimalChip(
                        label = item,
                        selected = shift == item,
                        hindSiliguri = hindSiliguri,
                        onClick = { shift = item },
                    )
                }
            }

            Button(
                onClick = { save() },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_save_button"),
            ) {
                Text(if (isSaving) "Saving..." else "Save", fontFamily = hindSiliguri)
            }

            if (onOpenTeachingPrefs != null) {
                TextButton(onClick = onOpenTeachingPrefs) {
                    Text("My preferences", fontFamily = hindSiliguri)
                }
            }
            if (role == UserRole.TEACHER && cleanEmail.isNotBlank()) {
                TextButton(onClick = { showPasswordDialog = true }) {
                    Text(
                        if (hasPassword) "Change password" else "Set password",
                        fontFamily = hindSiliguri,
                    )
                }
            }
        }
    }

    if (showPasswordDialog && role == UserRole.TEACHER && cleanEmail.isNotBlank()) {
        LoginPasswordSetupDialog(
            email = cleanEmail,
            hasExistingPassword = hasPassword,
            isOnboardingPrompt = false,
            isDark = isDark,
            hindSiliguri = hindSiliguri,
            onSuccess = {
                showPasswordDialog = false
                hasPassword = true
            },
            onDismiss = { showPasswordDialog = false },
        )
    }
}

/** Set / change the teacher email-login password. */
@Composable
internal fun LoginPasswordSetupDialog(
    email: String,
    hasExistingPassword: Boolean,
    isOnboardingPrompt: Boolean,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val strength = remember(newPassword, email) {
        evaluatePasswordStrength(newPassword, email)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("password_setup_dialog"),
    ) {
        MinimalScreenColumn {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Text(
                    text = if (hasExistingPassword) "Change password" else "Set password",
                    fontFamily = hindSiliguri,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (hasExistingPassword) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = {
                            currentPassword = it
                            errorMsg = null
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        label = { Text("Current password", fontFamily = hindSiliguri) },
                        visualTransformation = if (showPasswords) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("password_setup_current_input"),
                    )
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorMsg = null
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    label = { Text("New password", fontFamily = hindSiliguri) },
                    visualTransformation = if (showPasswords) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_setup_new_input"),
                )
                if (newPassword.isNotEmpty()) {
                    Text(
                        text = when (strength.level) {
                            PasswordStrengthLevel.EMPTY -> ""
                            PasswordStrengthLevel.WEAK -> "Weak"
                            PasswordStrengthLevel.FAIR -> "Fair"
                            PasswordStrengthLevel.GOOD -> "Good"
                            PasswordStrengthLevel.STRONG -> "Strong"
                        },
                        fontFamily = hindSiliguri,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    label = { Text("Confirm password", fontFamily = hindSiliguri) },
                    visualTransformation = if (showPasswords) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_setup_confirm_input"),
                )
                TextButton(onClick = { showPasswords = !showPasswords }) {
                    Text(
                        if (showPasswords) "Hide passwords" else "Show passwords",
                        fontFamily = hindSiliguri,
                    )
                }
                errorMsg?.let { message ->
                    Text(
                        text = message,
                        fontFamily = hindSiliguri,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    enabled = !isSaving &&
                        (!hasExistingPassword || currentPassword.isNotBlank()) &&
                        validateLoginPassword(newPassword, confirmPassword, email) == null,
                    onClick = {
                        val validation = validateLoginPassword(newPassword, confirmPassword, email)
                        if (validation != null) {
                            errorMsg = validation
                            return@Button
                        }
                        isSaving = true
                        scope.launch {
                            val result = RoleConfig.saveLoginPassword(
                                email = email,
                                newPassword = newPassword,
                                currentPassword = if (hasExistingPassword) currentPassword else null,
                            )
                            isSaving = false
                            if (result.isSuccess) {
                                showToast("Password saved")
                                onSuccess()
                            } else {
                                errorMsg = result.exceptionOrNull()?.message
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "Could not save password"
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_setup_save_button"),
                ) {
                    Text(if (isSaving) "Saving..." else "Save", fontFamily = hindSiliguri)
                }
                TextButton(onClick = onDismiss, enabled = !isSaving) {
                    Text("Cancel", fontFamily = hindSiliguri)
                }
            }
        }
    }
}
