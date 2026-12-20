package com.mpi.klass


private const val PW_MAX_FAILED_ATTEMPTS = 5
private const val PW_LOCKOUT_DURATION_MS = 60_000L

private fun localDbKey(cleanEmail: String, field: String): String =
    "klass_local_${cleanEmail}_$field"



actual fun saveLocalProfile(
    email: String,
    name: String,
    photoUrl: String?,
    provider: String,
    category: String,
) {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return
    jsStorageSet(localDbKey(cleanEmail, "provider"), provider)
    jsStorageSet(localDbKey(cleanEmail, "category"), category)
    jsStorageSet(localDbKey(cleanEmail, "time"), jsNowMillis().toLong().toString())
    if (name.isNotBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "name"), name)
    }
    if (!photoUrl.isNullOrBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "photo"), photoUrl)
    }
}

actual fun fetchLocalProfile(email: String): UserProfile? {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return null
    val name = jsStorageGet(localDbKey(cleanEmail, "name")) ?: return null
    val photoUrl = jsStorageGet(localDbKey(cleanEmail, "photo"))?.ifBlank { null }
    val provider = jsStorageGet(localDbKey(cleanEmail, "provider")) ?: ""
    val category = jsStorageGet(localDbKey(cleanEmail, "category")) ?: "STUDENT"
    val time = jsStorageGet(localDbKey(cleanEmail, "time"))?.toLongOrNull() ?: 0L
    return UserProfile(
        email = cleanEmail,
        name = name,
        photoUrl = photoUrl,
        provider = provider,
        category = category,
        registeredAt = time,
        updatedAt = time,
    )
}


actual fun fetchLocalAccountProfile(email: String): AccountProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()
    val name = jsStorageGet(localDbKey(cleanEmail, "student_name"))?.ifBlank { null }
        ?: jsStorageGet(localDbKey(cleanEmail, "name")) ?: ""
    val photo = jsStorageGet(localDbKey(cleanEmail, "student_photo"))?.ifBlank { null }
        ?: jsStorageGet(localDbKey(cleanEmail, "photo"))?.ifBlank { null }
    val department = jsStorageGet(localDbKey(cleanEmail, "student_department")) ?: ""
    val shift = jsStorageGet(localDbKey(cleanEmail, "student_shift")) ?: ""
    val phone = jsStorageGet(localDbKey(cleanEmail, "student_phone")) ?: ""
    val contactEmail = jsStorageGet(localDbKey(cleanEmail, "student_contact_email")) ?: ""
    val complete = jsStorageGet(localDbKey(cleanEmail, "student_complete")) == "true"
    val updatedAt = jsStorageGet(localDbKey(cleanEmail, "student_time"))?.toLongOrNull() ?: 0L
    if (!complete && name.isBlank() && photo.isNullOrBlank() && phone.isBlank() && department.isBlank()) return null
    return AccountProfile(cleanEmail, name, photo, department, shift, phone, contactEmail, complete, 0L, updatedAt)
}

actual fun deleteLocalProfile(email: String) {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return
    val fields = listOf(
        "name", "photo", "provider", "category", "time",
        "student_name", "student_bio", "student_photo", "student_cover_photo",
        "student_semester", "student_shift", "student_department", "student_section",
        "student_phone", "student_blood", "student_address", "student_roll",
        "student_father", "student_mother", "student_dob", "student_religion",
        "student_gender", "student_marital", "student_contact_email",
        "student_permanent_address", "student_registration", "student_field_privacy",
        "student_complete", "student_time",
        "pw_salt", "pw_hash", "pw_algo", "has_pw", "pw_fail_count", "pw_lock_until",
    )
    fields.forEach { jsStorageRemove(localDbKey(cleanEmail, it)) }
}

actual fun updateLocalCategory(email: String, category: String) {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return
    jsStorageSet(localDbKey(cleanEmail, "category"), category)
}

// ─── Password Auth Helpers ─────────────────────────────────────────

private fun getLockoutRemainingSeconds(cleanEmail: String): Long {
    val lockUntil = jsStorageGet(localDbKey(cleanEmail, "pw_lock_until"))?.toLongOrNull() ?: 0L
    val remainingMs = lockUntil - jsNowMillis().toLong()
    return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L) else 0L
}

private fun recordFailedPasswordAttempt(cleanEmail: String): Long {
    val nextCount = (jsStorageGet(localDbKey(cleanEmail, "pw_fail_count"))?.toIntOrNull() ?: 0) + 1
    return if (nextCount >= PW_MAX_FAILED_ATTEMPTS) {
        val lockUntil = jsNowMillis().toLong() + PW_LOCKOUT_DURATION_MS
        jsStorageSet(localDbKey(cleanEmail, "pw_fail_count"), "0")
        jsStorageSet(localDbKey(cleanEmail, "pw_lock_until"), lockUntil.toString())
        PW_LOCKOUT_DURATION_MS / 1000L
    } else {
        jsStorageSet(localDbKey(cleanEmail, "pw_fail_count"), nextCount.toString())
        0L
    }
}

private fun resetPasswordAttemptCounter(cleanEmail: String) {
    jsStorageRemove(localDbKey(cleanEmail, "pw_fail_count"))
    jsStorageRemove(localDbKey(cleanEmail, "pw_lock_until"))
}

private suspend fun fetchTeacherCredentialDoc(cleanEmail: String): JValue.JObj? =
    WebFirebaseBridge.getDoc("teacher_credentials", cleanEmail, tryAllDbs = true)

private suspend fun saveTeacherCredentialDoc(
    cleanEmail: String,
    name: String,
    saltHex: String,
    hashHex: String,
): Result<Unit> {
    jsStorageSet(localDbKey(cleanEmail, "pw_salt"), saltHex)
    jsStorageSet(localDbKey(cleanEmail, "pw_hash"), hashHex)
    jsStorageSet(localDbKey(cleanEmail, "pw_algo"), PasswordCrypto.ALGO_PBKDF2_SHA256)
    jsStorageSet(localDbKey(cleanEmail, "has_pw"), "true")

    val now = jsNowMillis().toLong()
    val payload = jObj {
        put("email", cleanEmail)
        put("password_salt", saltHex)
        put("password_hash", hashHex)
        put("password_algo", PasswordCrypto.ALGO_PBKDF2_SHA256)
        put("updated_at", now)
        if (name.isNotBlank()) put("name", name)
    }
    val res = WebFirebaseBridge.setDoc("teacher_credentials", cleanEmail, payload, merge = true, writeAllDbs = false)
    return if (res.isSuccess) {
        Result.success(Unit)
    } else if (!jsIsOnline()) {
        Result.failure(Exception("ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।"))
    } else {
        Result.failure(res.exceptionOrNull() ?: Exception("সার্ভারে পাসওয়ার্ড সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।"))
    }
}

actual suspend fun setOrUpdateLoginPassword(
    email: String,
    newPassword: String,
    currentPassword: String?,
): Result<Unit> {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return Result.failure(Exception("সঠিক ইমেইল পাওয়া যায়নি"))

    val lockoutSecs = getLockoutRemainingSeconds(cleanEmail)
    if (lockoutSecs > 0L) {
        return Result.failure(Exception("অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। $lockoutSecs সেকেন্ড পর আবার চেষ্টা করুন।"))
    }

    val existingRole = resolveRegisteredRoleFromFirestore(cleanEmail)
        ?: UserRole.fromRaw(fetchLocalProfile(cleanEmail)?.category)
    if (existingRole == UserRole.ADMIN) {
        return Result.failure(Exception("এডমিন অ্যাকাউন্টের জন্য পাসওয়ার্ড ব্যবহার করা হয় না।"))
    }

    val validationErr = validateLoginPassword(newPassword, email = cleanEmail)
    if (validationErr != null) return Result.failure(Exception(validationErr))

    val hasExisting = checkHasLoginPassword(cleanEmail)
    if (hasExisting) {
        if (currentPassword.isNullOrBlank()) {
            return Result.failure(Exception("বর্তমান পাসওয়ার্ডটি লিখুন"))
        }
        if (currentPassword == newPassword) {
            return Result.failure(Exception("নতুন পাসওয়ার্ডটি বর্তমান পাসওয়ার্ড থেকে ভিন্ন হতে হবে"))
        }
        val remoteCred = if (jsIsOnline()) fetchTeacherCredentialDoc(cleanEmail) else null
        val salt = remoteCred?.optStr("password_salt")?.ifBlank { null }
            ?: jsStorageGet(localDbKey(cleanEmail, "pw_salt"))?.ifBlank { null }
            ?: ""
        val hash = remoteCred?.optStr("password_hash")?.ifBlank { null }
            ?: jsStorageGet(localDbKey(cleanEmail, "pw_hash"))?.ifBlank { null }
            ?: ""
        if (!PasswordCrypto.verifyPassword(currentPassword, salt, hash)) {
            val lockAfterFail = recordFailedPasswordAttempt(cleanEmail)
            return if (lockAfterFail > 0L) {
                Result.failure(Exception("অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। $lockAfterFail সেকেন্ড পর আবার চেষ্টা করুন।"))
            } else {
                Result.failure(Exception("বর্তমান পাসওয়ার্ডটি সঠিক নয়"))
            }
        }
        resetPasswordAttemptCounter(cleanEmail)
    }

    val newSalt = generateRandomSaltHex(16)
    val newHash = PasswordCrypto.pbkdf2HmacSha256(newPassword, newSalt)
    val teacherName = fetchLocalProfile(cleanEmail)?.name ?: ""
    return saveTeacherCredentialDoc(cleanEmail, teacherName, newSalt, newHash)
}

actual suspend fun checkHasLoginPassword(email: String): Boolean {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return false
    if (jsStorageGet(localDbKey(cleanEmail, "category"))?.trim()?.uppercase() == UserRole.ADMIN.name) {
        return false
    }
    if (jsStorageGet(localDbKey(cleanEmail, "has_pw")) == "true" &&
        !jsStorageGet(localDbKey(cleanEmail, "pw_hash")).isNullOrBlank()
    ) {
        return true
    }
    if (jsIsOnline()) {
        val remoteCred = fetchTeacherCredentialDoc(cleanEmail)
        val hash = remoteCred?.optStr("password_hash").orEmpty()
        val salt = remoteCred?.optStr("password_salt").orEmpty()
        if (hash.isNotBlank() && salt.isNotBlank()) {
            jsStorageSet(localDbKey(cleanEmail, "pw_salt"), salt)
            jsStorageSet(localDbKey(cleanEmail, "pw_hash"), hash)
            jsStorageSet(localDbKey(cleanEmail, "pw_algo"), PasswordCrypto.ALGO_PBKDF2_SHA256)
            jsStorageSet(localDbKey(cleanEmail, "has_pw"), "true")
            return true
        }
    }
    return false
}

actual suspend fun registerTeacherAccount(
    name: String,
    email: String,
    password: String,
    confirmPassword: String,
): EmailPasswordLoginResult {
    val cleanName = name.trim()
    val cleanEmail = email.trim().lowercase()
    if (cleanName.isBlank()) {
        return EmailPasswordLoginResult.Error(ErrorImageType.GENERAL_ERROR, "অনুগ্রহ করে আপনার নাম লিখুন")
    }
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
        return EmailPasswordLoginResult.Error(ErrorImageType.GENERAL_ERROR, "সঠিক ইমেইল ঠিকানা লিখুন")
    }
    val validationErr = validateLoginPassword(password, confirmPassword, cleanEmail)
    if (validationErr != null) {
        return EmailPasswordLoginResult.Error(ErrorImageType.GENERAL_ERROR, validationErr)
    }
    if (!jsIsOnline()) {
        return EmailPasswordLoginResult.Error(ErrorImageType.NO_INTERNET)
    }

    val control = fetchRegistrationControlFromFirestore()
    if (!control.teacherRegistrationEnabled) {
        return EmailPasswordLoginResult.Error(ErrorImageType.SIGN_IN_DISABLED)
    }

    val existingUser = fetchUserFromFirestore(cleanEmail)
    if (existingUser != null) {
        val existingRole = UserRole.fromRaw(existingUser.category)
        if (existingRole == UserRole.ADMIN) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.ROLE_MISMATCH,
                "এই ইমেইলটি ($cleanEmail) এডমিন হিসেবে সংরক্ষিত। শিক্ষক হিসেবে ব্যবহার করা যাবে না।",
            )
        }
        val existingCred = fetchTeacherCredentialDoc(cleanEmail)
        if (existingRole == UserRole.TEACHER && existingCred != null) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.GENERAL_ERROR,
                "এই ইমেইল দিয়ে ইতোমধ্যেই শিক্ষক অ্যাকাউন্ট নিবন্ধিত রয়েছে। দয়া করে সাইন ইন করুন।",
            )
        }
        if (existingRole == UserRole.STUDENT) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.ROLE_MISMATCH,
                "এই ইমেইলটি ($cleanEmail) অন্য একটি ক্যাটাগরিতে নিবন্ধিত রয়েছে।",
            )
        }
    } else {
        val existingCred = fetchTeacherCredentialDoc(cleanEmail)
        if (existingCred != null) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.GENERAL_ERROR,
                "এই ইমেইল দিয়ে ইতোমধ্যেই শিক্ষক অ্যাকাউন্ট নিবন্ধিত রয়েছে। দয়া করে সাইন ইন করুন।",
            )
        }
    }

    val salt = generateRandomSaltHex(16)
    val hash = PasswordCrypto.pbkdf2HmacSha256(password, salt)

    val now = jsNowMillis().toLong()
    val userPayload = jObj {
        put("email", cleanEmail)
        put("name", cleanName)
        put("provider", "teacher_account")
        put("category", UserRole.TEACHER.name)
        put("role", UserRole.TEACHER.name)
        put("registered_at", now)
        put("updated_at", now)
    }
    val userRes = WebFirebaseBridge.setDoc("users", cleanEmail, userPayload, merge = true, writeAllDbs = false)
    if (userRes.isFailure) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            userRes.exceptionOrNull()?.message ?: "শিক্ষক অ্যাকাউন্ট তৈরি করা যায়নি। আবার চেষ্টা করুন।",
        )
    }

    val credRes = saveTeacherCredentialDoc(cleanEmail, cleanName, salt, hash)
    if (credRes.isFailure) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            credRes.exceptionOrNull()?.message ?: "পাসওয়ার্ড সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।",
        )
    }

    saveLocalProfile(cleanEmail, cleanName, null, "teacher_account", UserRole.TEACHER.name)
    return EmailPasswordLoginResult.Success(
        role = UserRole.TEACHER,
        email = cleanEmail,
        name = cleanName,
        photoUrl = null,
    )
}

actual suspend fun signInWithEmailAndPasswordAccount(
    email: String,
    password: String,
): EmailPasswordLoginResult {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "সঠিক ইমেইল ঠিকানা লিখুন",
        )
    }
    if (password.isBlank()) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "অনুগ্রহ করে আপনার পাসওয়ার্ড লিখুন",
        )
    }

    val lockoutRemaining = getLockoutRemainingSeconds(cleanEmail)
    if (lockoutRemaining > 0L) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। $lockoutRemaining সেকেন্ড পর আবার চেষ্টা করুন।",
        )
    }

    val online = jsIsOnline()
    if (online) {
        val remoteRole = resolveRegisteredRoleFromFirestore(cleanEmail)
        if (remoteRole == UserRole.ADMIN || getAdminStatusFromFirestore(cleanEmail) == AdminStatus.APPROVED) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.ROLE_MISMATCH,
                "এডমিন অ্যাকাউন্টে ইমেইল/পাসওয়ার্ড দিয়ে সাইন-ইন করা যায় না। এডমিন বাটন থেকে Google Auth দিয়ে প্রবেশ করুন।",
            )
        }
        if (remoteRole != null && remoteRole != UserRole.TEACHER) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.ROLE_MISMATCH,
                "এই ইমেইলটি শুধুমাত্র শিক্ষক সাইন-ইনের জন্য প্রযোজ্য।",
            )
        }

        val remoteCred = fetchTeacherCredentialDoc(cleanEmail)
        if (remoteCred == null) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.GENERAL_ERROR,
                "এই ইমেইলে কোনো শিক্ষক অ্যাকাউন্ট পাওয়া যায়নি। নতুন হলে সাইন আপ করুন।",
            )
        }
        val salt = remoteCred.optStr("password_salt")
        val expectedHash = remoteCred.optStr("password_hash")
        if (!PasswordCrypto.verifyPassword(password, salt, expectedHash)) {
            val lockSecs = recordFailedPasswordAttempt(cleanEmail)
            return if (lockSecs > 0L) {
                EmailPasswordLoginResult.Error(
                    ErrorImageType.GENERAL_ERROR,
                    "অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। $lockSecs সেকেন্ড পর আবার চেষ্টা করুন।",
                )
            } else {
                EmailPasswordLoginResult.Error(
                    ErrorImageType.GENERAL_ERROR,
                    "ইমেইল অথবা পাসওয়ার্ড সঠিক নয়।",
                )
            }
        }
        resetPasswordAttemptCounter(cleanEmail)
        jsStorageSet(localDbKey(cleanEmail, "pw_salt"), salt)
        jsStorageSet(localDbKey(cleanEmail, "pw_hash"), expectedHash)
        jsStorageSet(localDbKey(cleanEmail, "pw_algo"), PasswordCrypto.ALGO_PBKDF2_SHA256)
        jsStorageSet(localDbKey(cleanEmail, "has_pw"), "true")

    } else {
        val localCat = jsStorageGet(localDbKey(cleanEmail, "category"))?.trim()?.uppercase()
        if (localCat == UserRole.ADMIN.name) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.ROLE_MISMATCH,
                "এডমিন অ্যাকাউন্টে ইমেইল/পাসওয়ার্ড দিয়ে সাইন-ইন করা যায় না।",
            )
        }
        val localSalt = jsStorageGet(localDbKey(cleanEmail, "pw_salt")).orEmpty()
        val localHash = jsStorageGet(localDbKey(cleanEmail, "pw_hash")).orEmpty()
        if (localSalt.isBlank() || localHash.isBlank()) {
            return EmailPasswordLoginResult.Error(ErrorImageType.NO_INTERNET)
        }
        if (!PasswordCrypto.verifyPassword(password, localSalt, localHash)) {
            val lockSecs = recordFailedPasswordAttempt(cleanEmail)
            return if (lockSecs > 0L) {
                EmailPasswordLoginResult.Error(
                    ErrorImageType.GENERAL_ERROR,
                    "অনেকবার ভুল পাসওয়ার্ড দেওয়া হয়েছে। $lockSecs সেকেন্ড পর আবার চেষ্টা করুন।",
                )
            } else {
                EmailPasswordLoginResult.Error(
                    ErrorImageType.GENERAL_ERROR,
                    "ইমেইল অথবা পাসওয়ার্ড সঠিক নয়।",
                )
            }
        }
        resetPasswordAttemptCounter(cleanEmail)
    }

    val localProf = fetchLocalProfile(cleanEmail)
    val remoteProf = if (online) RoleConfig.fetchUserProfile(cleanEmail) else null
    val mergedProf = remoteProf ?: localProf
    val teacherDetails = RoleConfig.fetchAccountProfile(cleanEmail)

    val finalName = mergedProf?.name?.ifBlank { null }
        ?: teacherDetails?.name?.ifBlank { null }
        ?: cleanEmail.substringBefore("@")
    val finalPhoto = listOfNotNull(
        mergedProf?.photoUrl?.ifBlank { null },
        teacherDetails?.photoUrl?.ifBlank { null },
    ).firstOrNull { it.startsWith("data:image") }
        ?: mergedProf?.photoUrl?.ifBlank { null }
        ?: teacherDetails?.photoUrl?.ifBlank { null }

    saveLocalProfile(cleanEmail, finalName, finalPhoto, mergedProf?.provider ?: "teacher_account", UserRole.TEACHER.name)
    return EmailPasswordLoginResult.Success(
        role = UserRole.TEACHER,
        email = cleanEmail,
        name = finalName,
        photoUrl = finalPhoto,
    )
}
    
// ─── Admin Authorization & User Collections ──────────────────────────────────


actual suspend fun saveAccountProfileDataInFirestore(profile: AccountProfile): Result<Unit> {
    if (profile.email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = profile.email.trim().lowercase()
    val now = jsNowMillis().toLong()
    val category = jsStorageGet(localDbKey(cleanEmail, "category"))?.trim()?.uppercase()?.ifBlank { null }
        ?: resolveRegisteredRoleFromFirestore(cleanEmail)?.name ?: UserRole.TEACHER.name
    jsStorageSet(localDbKey(cleanEmail, "student_shift"), profile.shift)
    jsStorageSet(localDbKey(cleanEmail, "student_department"), profile.department)
    jsStorageSet(localDbKey(cleanEmail, "student_phone"), profile.phone)
    jsStorageSet(localDbKey(cleanEmail, "student_contact_email"), profile.contactEmail)
    jsStorageSet(localDbKey(cleanEmail, "student_complete"), profile.profileSetupComplete.toString())
    jsStorageSet(localDbKey(cleanEmail, "student_time"), now.toString())
    if (profile.name.isNotBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "name"), profile.name)
        jsStorageSet(localDbKey(cleanEmail, "student_name"), profile.name)
    }
    if (!profile.photoUrl.isNullOrBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "photo"), profile.photoUrl)
        jsStorageSet(localDbKey(cleanEmail, "student_photo"), profile.photoUrl)
    }
    if (category == UserRole.ADMIN.name && jsIsOnline() && !WebFirebaseBridge.isSignedIn()) {
        return Result.failure(Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে Google Auth দিয়ে পুনরায় সাইন-ইন করুন।"))
    }
    val data = jObj {
        put("email", cleanEmail)
        put("name", profile.name)
        put("category", category)
        put("role", category)
        put("shift", profile.shift)
        put("department", profile.department)
        put("phone", profile.phone)
        put("contact_email", profile.contactEmail)
        put("profile_setup_complete", profile.profileSetupComplete)
        put("updated_at", now)
        if (!profile.photoUrl.isNullOrBlank()) put("photo_url", profile.photoUrl)
    }
    val res = WebFirebaseBridge.setDoc("users", cleanEmail, data, merge = true, writeAllDbs = false)
    return if (res.isSuccess || !jsIsOnline()) Result.success(Unit) else res
}

actual suspend fun fetchAccountProfileDataFromFirestore(email: String): AccountProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()
    val local = fetchLocalAccountProfile(cleanEmail)
    val doc = WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)
        ?: return local ?: fetchLocalProfile(cleanEmail)?.let {
            AccountProfile(email = cleanEmail, name = it.name, photoUrl = it.photoUrl)
        }
    val merged = AccountProfile(
        email = doc.optStr("email").ifBlank { cleanEmail },
        name = doc.optStr("name").ifBlank { local?.name ?: "" },
        photoUrl = doc.optNullableStr("photo_url") ?: local?.photoUrl,
        department = doc.optStr("department").ifBlank { local?.department ?: "" },
        shift = doc.optStr("shift").ifBlank { local?.shift ?: "" },
        phone = doc.optStr("phone").ifBlank { local?.phone ?: "" },
        contactEmail = doc.optStr("contact_email").ifBlank { local?.contactEmail ?: "" },
        profileSetupComplete = doc.optBool("profile_setup_complete", false) ||
            (local?.profileSetupComplete == true),
        registeredAt = doc.optLong("registered_at", 0L),
        updatedAt = doc.optLong("updated_at", 0L),
    )
    jsStorageSet(localDbKey(cleanEmail, "student_department"), merged.department)
    jsStorageSet(localDbKey(cleanEmail, "student_shift"), merged.shift)
    jsStorageSet(localDbKey(cleanEmail, "student_phone"), merged.phone)
    jsStorageSet(localDbKey(cleanEmail, "student_contact_email"), merged.contactEmail)
    jsStorageSet(localDbKey(cleanEmail, "student_complete"), merged.profileSetupComplete.toString())
    jsStorageSet(localDbKey(cleanEmail, "student_time"), maxOf(local?.updatedAt ?: 0L, merged.updatedAt).toString())
    if (merged.name.isNotBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "name"), merged.name)
        jsStorageSet(localDbKey(cleanEmail, "student_name"), merged.name)
    }
    if (!merged.photoUrl.isNullOrBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "photo"), merged.photoUrl)
        jsStorageSet(localDbKey(cleanEmail, "student_photo"), merged.photoUrl)
    }
    return merged
}

actual suspend fun saveUserInFirestore(
    email: String,
    name: String,
    photoUrl: String?,
    provider: String,
    category: String,
): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val now = jsNowMillis().toLong()
    val data = jObj {
        put("email", cleanEmail)
        put("name", name)
        put("provider", provider)
        put("category", category)
        put("role", category)
        put("updated_at", now)
        if (!photoUrl.isNullOrBlank()) put("photo_url", photoUrl)
    }
    val res = WebFirebaseBridge.setDoc("users", cleanEmail, data, merge = true, writeAllDbs = false)
    return if (res.isSuccess || !jsIsOnline()) Result.success(Unit) else res
}

actual suspend fun fetchUserFromFirestore(email: String): UserProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()

    // Single source of truth: the 'users' collection. Every user (teacher,
    // student, admin) lives here, distinguished by category.
    WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)?.let { d ->
        val category = d.optStr("category").ifBlank { d.optStr("role") }.ifBlank { "STUDENT" }.uppercase()
        // A declined admin request is not a usable profile.
        if (category == "ADMIN" && d.optStr("status").trim().uppercase() == "DECLINED") {
            return null
        }
        return UserProfile(
            email = d.optStr("email").ifBlank { cleanEmail },
            name = d.optStr("name"),
            photoUrl = d.optNullableStr("photo_url"),
            provider = d.optStr("provider"),
            category = category,
            registeredAt = d.optLong("registered_at", 0L),
            updatedAt = d.optLong("updated_at", 0L),
        )
    }
    return null
}

actual suspend fun deleteUserFromFirestore(email: String, role: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    if (role.equals(UserRole.TEACHER.name, ignoreCase = true)) {
        WebFirebaseBridge.deleteDoc("teacher_credentials", cleanEmail, writeAllDbs = true)
    }
    WebFirebaseBridge.deleteDoc("users", cleanEmail, writeAllDbs = true)
    if (role.equals(UserRole.ADMIN.name, ignoreCase = true)) {
        WebFirebaseBridge.deleteCurrentAuthUser()
    }
    return Result.success(Unit)
}

// ─── Config & Admin Controls ─────────────────────────────────────────────────


actual suspend fun fetchRegistrationControlFromFirestore(): RegistrationControlConfig {
    val doc = WebFirebaseBridge.getDoc("config", "signin_control", tryAllDbs = true)
        ?: return RegistrationControlConfig()
    // optBool cannot distinguish missing from false; entries check enables
    // migration from the old teacherSignInEnabled field.
    val hasNew = doc.entries.containsKey("teacherRegistrationEnabled")
    return RegistrationControlConfig(
        teacherRegistrationEnabled = if (hasNew) {
            doc.optBool("teacherRegistrationEnabled", true)
        } else {
            doc.optBool("teacherSignInEnabled", true)
        },
        adminRegistrationEnabled = doc.optBool("adminRegistrationEnabled", false),
    )
}

actual suspend fun saveRegistrationControlInFirestore(config: RegistrationControlConfig): Result<Unit> {
    val data = jObj {
        put("teacherRegistrationEnabled", config.teacherRegistrationEnabled)
        put("adminRegistrationEnabled", config.adminRegistrationEnabled)
        put("updatedAt", jsNowMillis().toLong())
    }
    return WebFirebaseBridge.setDoc("config", "signin_control", data, merge = true, writeAllDbs = true)
}

actual suspend fun getAdminStatusFromFirestore(email: String): AdminStatus {
    if (email.isBlank()) return AdminStatus.NOT_REQUESTED
    val cleanEmail = email.trim().lowercase()

    fun parseStatus(d: JValue.JObj): AdminStatus {
        val st = d.optStr("status").trim().uppercase()
        val enabled = d.optBool("enabled", true)
        val category = d.optStr("category").ifBlank { d.optStr("role") }.trim().uppercase()
        return when {
            category != UserRole.ADMIN.name -> AdminStatus.NOT_REQUESTED
            !enabled -> AdminStatus.DECLINED
            st == "DECLINED" -> AdminStatus.DECLINED
            st == "PENDING" -> AdminStatus.PENDING
            st == "APPROVED" -> AdminStatus.APPROVED
            else -> AdminStatus.NOT_REQUESTED
        }
    }

    WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)?.let { return parseStatus(it) }
    val queried = WebFirebaseBridge.queryEquals("users", "email", cleanEmail, mergeAllDbs = true)
    queried.firstOrNull()?.let { return parseStatus(it.data) }
    return AdminStatus.NOT_REQUESTED
}



actual suspend fun fetchLoggedInTeachersFromFirestore(): List<TeacherDirectoryItem> {
    val teacherMap = linkedMapOf<String, TeacherDirectoryItem>()

    fun mergeIntoMap(email: String, incoming: TeacherDirectoryItem) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) return
        val existing = teacherMap[cleanEmail]
        if (existing == null) {
            teacherMap[cleanEmail] = incoming.copy(email = cleanEmail)
        } else {
            val mergedPhoto = when {
                !incoming.photoUrl.isNullOrBlank() && incoming.photoUrl.startsWith("data:image", ignoreCase = true) -> incoming.photoUrl
                !existing.photoUrl.isNullOrBlank() && existing.photoUrl.startsWith("data:image", ignoreCase = true) -> existing.photoUrl
                else -> incoming.photoUrl?.ifBlank { null } ?: existing.photoUrl
            }
            teacherMap[cleanEmail] = existing.copy(
                name = incoming.name.ifBlank { existing.name },
                photoUrl = mergedPhoto,
                phone = incoming.phone.ifBlank { existing.phone },
                contactEmail = incoming.contactEmail.ifBlank { existing.contactEmail },
                department = incoming.department.ifBlank { existing.department },
                shift = incoming.shift.ifBlank { existing.shift },
                registeredAt = maxOf(existing.registeredAt, incoming.registeredAt),
                updatedAt = maxOf(existing.updatedAt, incoming.updatedAt),
            )
        }
    }

    fun itemFromDoc(doc: WebFirestoreDoc): TeacherDirectoryItem? {
        val d = doc.data
        val em = d.optStr("email").ifBlank { doc.id }.trim().lowercase()
        if (em.isBlank()) return null
        return TeacherDirectoryItem(
            email = em,
            name = d.optStr("name").trim(),
            photoUrl = d.optNullableStr("photo_url"),
            phone = d.optStr("phone").trim(),
            contactEmail = d.optStr("contact_email").trim(),
            department = d.optStr("department").trim(),
            shift = d.optStr("shift").trim(),
            registeredAt = d.optLong("registered_at", 0L),
            updatedAt = d.optLong("updated_at", 0L),
        )
    }

    // Single source: 'users' documents with category TEACHER. The teacher's
    // full profile (department, shift, phone, ...) and scheduling prefs live
    // in the same document.
    val userTeacherDocs = WebFirebaseBridge.queryEquals("users", "category", "TEACHER", mergeAllDbs = true)
    userTeacherDocs.forEach { itemFromDoc(it)?.let { item -> mergeIntoMap(item.email, item) } }

    return teacherMap.values
        .map { item ->
            item.copy(
                name = item.name.ifBlank { item.email.substringBefore("@") },
                contactEmail = item.contactEmail.ifBlank { item.email },
            )
        }
        .sortedWith(
            compareByDescending<TeacherDirectoryItem> { maxOf(it.updatedAt, it.registeredAt) }
                .thenBy { it.name.lowercase() }
        )
}

actual suspend fun deleteTeacherFromDatabaseInFirestore(email: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val userDoc = WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)
    if (userDoc != null) {
        val cat = userDoc.optStr("category").ifBlank { userDoc.optStr("role") }.trim().uppercase()
        if (cat.isBlank() || cat == "TEACHER") {
            WebFirebaseBridge.deleteDoc("users", cleanEmail, writeAllDbs = true)
            WebFirebaseBridge.deleteDoc("teacher_credentials", cleanEmail, writeAllDbs = true)
        }
    }
    val matching = WebFirebaseBridge.queryEquals("users", "email", cleanEmail, mergeAllDbs = true)
    matching.forEach { doc ->
        val cat = doc.data.optStr("category").ifBlank { doc.data.optStr("role") }.trim().uppercase()
        if (cat.isBlank() || cat == "TEACHER") {
            WebFirebaseBridge.deleteDoc("users", doc.id, writeAllDbs = true)
            WebFirebaseBridge.deleteDoc("teacher_credentials", doc.id, writeAllDbs = true)
        }
    }
    return Result.success(Unit)
}

actual suspend fun resolveRegisteredRoleFromFirestore(email: String): UserRole? {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return null

    WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)?.let { d ->
        val cat = UserRole.fromRaw(d.optStr("category")) ?: UserRole.fromRaw(d.optStr("role"))
        if (cat != null) {
            if (cat == UserRole.ADMIN) {
                val st = d.optStr("status").trim().uppercase()
                val enabled = d.optBool("enabled", true)
                if (!enabled || st != "APPROVED") {
                    return null
                }
            }
            return cat
        }
    }

    return null
}
