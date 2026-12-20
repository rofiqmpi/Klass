package com.mpi.klass

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val PW_MAX_FAILED_ATTEMPTS = 5
private const val PW_LOCKOUT_DURATION_MS = 60_000L

private fun localDbKey(cleanEmail: String, field: String): String =
    "klass_local_${cleanEmail}_$field"

private fun encodeFieldPrivacyJson(map: Map<String, ProfilePrivacy>): String {
    if (map.isEmpty()) return ""
    return WebJson.stringify(
        jObj {
            map.forEach { (k, v) ->
                if (k.isNotBlank()) put(k.trim(), v.key)
            }
        }
    )
}

private fun decodeFieldPrivacyJson(raw: String?): Map<String, ProfilePrivacy> {
    val obj = WebJson.parseObj(raw) ?: return emptyMap()
    val out = linkedMapOf<String, ProfilePrivacy>()
    for ((k, v) in obj.entries) {
        val cleanKey = k.trim()
        if (cleanKey.isNotBlank()) {
            out[cleanKey] = ProfilePrivacy.fromKey(v.asStr())
        }
    }
    return out
}

private fun decodeFieldPrivacyMap(obj: JValue.JObj?): Map<String, ProfilePrivacy> {
    if (obj == null) return emptyMap()
    val out = linkedMapOf<String, ProfilePrivacy>()
    for ((k, v) in obj.entries) {
        val cleanKey = k.trim()
        val valStr = v.asStr()
        if (cleanKey.isNotBlank() && valStr.isNotBlank()) {
            out[cleanKey] = ProfilePrivacy.fromKey(valStr)
        }
    }
    return out
}

private fun encodeFieldPrivacyToJObj(map: Map<String, ProfilePrivacy>): JValue.JObj =
    jObj {
        map.forEach { (k, v) ->
            if (k.isNotBlank()) put(k.trim(), v.key)
        }
    }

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

actual fun fetchLocalStudentProfile(email: String): StudentProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()
    val localName = jsStorageGet(localDbKey(cleanEmail, "student_name"))?.ifBlank { null }
        ?: jsStorageGet(localDbKey(cleanEmail, "name"))
        ?: ""
    val localBio = jsStorageGet(localDbKey(cleanEmail, "student_bio")) ?: ""
    val localPhoto = jsStorageGet(localDbKey(cleanEmail, "student_photo"))?.ifBlank { null }
        ?: jsStorageGet(localDbKey(cleanEmail, "photo"))?.ifBlank { null }
    val localCoverPhoto = jsStorageGet(localDbKey(cleanEmail, "student_cover_photo"))?.ifBlank { null }
    val localComplete = jsStorageGet(localDbKey(cleanEmail, "student_complete")) == "true"
    val semester = jsStorageGet(localDbKey(cleanEmail, "student_semester")) ?: ""
    val shift = jsStorageGet(localDbKey(cleanEmail, "student_shift")) ?: ""
    val dept = jsStorageGet(localDbKey(cleanEmail, "student_department")) ?: ""
    val section = jsStorageGet(localDbKey(cleanEmail, "student_section")) ?: ""
    val phone = jsStorageGet(localDbKey(cleanEmail, "student_phone")) ?: ""
    val blood = jsStorageGet(localDbKey(cleanEmail, "student_blood")) ?: ""
    val address = jsStorageGet(localDbKey(cleanEmail, "student_address")) ?: ""
    val roll = jsStorageGet(localDbKey(cleanEmail, "student_roll")) ?: ""
    val father = jsStorageGet(localDbKey(cleanEmail, "student_father")) ?: ""
    val mother = jsStorageGet(localDbKey(cleanEmail, "student_mother")) ?: ""
    val dob = jsStorageGet(localDbKey(cleanEmail, "student_dob")) ?: ""
    val religion = jsStorageGet(localDbKey(cleanEmail, "student_religion")) ?: ""
    val gender = jsStorageGet(localDbKey(cleanEmail, "student_gender")) ?: ""
    val marital = jsStorageGet(localDbKey(cleanEmail, "student_marital")) ?: ""
    val contactEmail = jsStorageGet(localDbKey(cleanEmail, "student_contact_email")) ?: ""
    val permAddr = jsStorageGet(localDbKey(cleanEmail, "student_permanent_address")) ?: ""
    val reg = jsStorageGet(localDbKey(cleanEmail, "student_registration")) ?: ""
    val privacyMap = decodeFieldPrivacyJson(jsStorageGet(localDbKey(cleanEmail, "student_field_privacy")))

    if (!localComplete && localName.isBlank() && localBio.isBlank() && localPhoto.isNullOrBlank() &&
        localCoverPhoto.isNullOrBlank() && phone.isBlank() && dept.isBlank() && roll.isBlank()
    ) {
        return null
    }

    return StudentProfile(
        email = cleanEmail,
        name = localName,
        bio = localBio,
        photoUrl = localPhoto,
        coverPhotoUrl = localCoverPhoto,
        semester = semester,
        shift = shift,
        department = dept,
        section = section,
        phone = phone,
        bloodGroup = blood,
        address = address,
        rollNumber = roll,
        fatherName = father,
        motherName = mother,
        dob = dob,
        religion = religion,
        gender = gender,
        maritalStatus = marital,
        contactEmail = contactEmail,
        permanentAddress = permAddr,
        registrationNumber = reg,
        profileSetupComplete = localComplete,
        fieldPrivacy = privacyMap,
    )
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

    val control = fetchSignInControlFromFirestore()
    if (!control.teacherSignInEnabled) {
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

        val control = fetchSignInControlFromFirestore()
        if (!control.teacherSignInEnabled && !RoleConfig.isUserRegisteredForRole(cleanEmail, UserRole.TEACHER)) {
            return EmailPasswordLoginResult.Error(ErrorImageType.SIGN_IN_DISABLED)
        }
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
    val teacherDetails = RoleConfig.fetchStudentProfile(cleanEmail)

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

actual suspend fun saveStudentProfileDataInFirestore(profile: StudentProfile): Result<Unit> {
    if (profile.email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = profile.email.trim().lowercase()
    val now = jsNowMillis().toLong()
    val category = jsStorageGet(localDbKey(cleanEmail, "category"))
        ?.trim()?.uppercase()?.ifBlank { "STUDENT" } ?: "STUDENT"

    jsStorageSet(localDbKey(cleanEmail, "student_bio"), profile.bio)
    jsStorageSet(localDbKey(cleanEmail, "student_semester"), profile.semester)
    jsStorageSet(localDbKey(cleanEmail, "student_shift"), profile.shift)
    jsStorageSet(localDbKey(cleanEmail, "student_department"), profile.department)
    jsStorageSet(localDbKey(cleanEmail, "student_section"), profile.section)
    jsStorageSet(localDbKey(cleanEmail, "student_phone"), profile.phone)
    jsStorageSet(localDbKey(cleanEmail, "student_blood"), profile.bloodGroup)
    jsStorageSet(localDbKey(cleanEmail, "student_address"), profile.address)
    jsStorageSet(localDbKey(cleanEmail, "student_roll"), profile.rollNumber)
    jsStorageSet(localDbKey(cleanEmail, "student_father"), profile.fatherName)
    jsStorageSet(localDbKey(cleanEmail, "student_mother"), profile.motherName)
    jsStorageSet(localDbKey(cleanEmail, "student_dob"), profile.dob)
    jsStorageSet(localDbKey(cleanEmail, "student_religion"), profile.religion)
    jsStorageSet(localDbKey(cleanEmail, "student_gender"), profile.gender)
    jsStorageSet(localDbKey(cleanEmail, "student_marital"), profile.maritalStatus)
    jsStorageSet(localDbKey(cleanEmail, "student_contact_email"), profile.contactEmail)
    jsStorageSet(localDbKey(cleanEmail, "student_permanent_address"), profile.permanentAddress)
    jsStorageSet(localDbKey(cleanEmail, "student_registration"), profile.registrationNumber)
    jsStorageSet(localDbKey(cleanEmail, "student_field_privacy"), encodeFieldPrivacyJson(profile.fieldPrivacy))
    jsStorageSet(localDbKey(cleanEmail, "student_complete"), profile.profileSetupComplete.toString())
    jsStorageSet(localDbKey(cleanEmail, "student_time"), now.toString())
    if (jsStorageGet(localDbKey(cleanEmail, "category")).isNullOrBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "category"), category)
    }
    if (profile.name.isNotBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "name"), profile.name)
        jsStorageSet(localDbKey(cleanEmail, "student_name"), profile.name)
    }
    if (!profile.photoUrl.isNullOrBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "photo"), profile.photoUrl)
        jsStorageSet(localDbKey(cleanEmail, "student_photo"), profile.photoUrl)
    }
    if (!profile.coverPhotoUrl.isNullOrBlank()) {
        jsStorageSet(localDbKey(cleanEmail, "student_cover_photo"), profile.coverPhotoUrl)
    }

    val resolvedCategory = jsStorageGet(localDbKey(cleanEmail, "category"))
        ?.trim()?.uppercase()?.ifBlank { null }
        ?: resolveRegisteredRoleFromFirestore(cleanEmail)?.name
        ?: category

    if (resolvedCategory == UserRole.ADMIN.name && jsIsOnline() && !WebFirebaseBridge.isSignedIn()) {
        return Result.failure(Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে Google Auth দিয়ে পুনরায় সাইন-ইন করুন।"))
    }

    val privacyObj = encodeFieldPrivacyToJObj(profile.fieldPrivacy)
    val data = jObj {
        put("email", cleanEmail)
        put("name", profile.name)
        put("bio", profile.bio)
        put("category", resolvedCategory)
        put("role", resolvedCategory)
        put("semester", profile.semester)
        put("shift", profile.shift)
        put("department", profile.department)
        put("section", profile.section)
        put("phone", profile.phone)
        put("blood_group", profile.bloodGroup)
        put("address", profile.address)
        put("roll_number", profile.rollNumber)
        put("father_name", profile.fatherName)
        put("mother_name", profile.motherName)
        put("dob", profile.dob)
        put("religion", profile.religion)
        put("gender", profile.gender)
        put("marital_status", profile.maritalStatus)
        put("contact_email", profile.contactEmail)
        put("permanent_address", profile.permanentAddress)
        put("registration_number", profile.registrationNumber)
        put("field_privacy", privacyObj)
        put("profile_setup_complete", profile.profileSetupComplete)
        put("updated_at", now)
        if (!profile.photoUrl.isNullOrBlank()) put("photo_url", profile.photoUrl)
        if (!profile.coverPhotoUrl.isNullOrBlank()) put("cover_photo_url", profile.coverPhotoUrl)
    }

    val userRes = WebFirebaseBridge.setDoc("users", cleanEmail, data, merge = true, writeAllDbs = false)
    if (userRes.isSuccess) return Result.success(Unit)
    return if (!jsIsOnline()) Result.success(Unit) else userRes
}

actual suspend fun fetchStudentProfileDataFromFirestore(email: String): StudentProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()

    val localTime = jsStorageGet(localDbKey(cleanEmail, "student_time"))?.toLongOrNull() ?: 0L
    val localComplete = jsStorageGet(localDbKey(cleanEmail, "student_complete")) == "true"
    val localPhoto = jsStorageGet(localDbKey(cleanEmail, "student_photo"))?.ifBlank { null }
        ?: jsStorageGet(localDbKey(cleanEmail, "photo"))?.ifBlank { null }
    val localCoverPhoto = jsStorageGet(localDbKey(cleanEmail, "student_cover_photo"))?.ifBlank { null }
    val localProfile = fetchLocalStudentProfile(cleanEmail) ?: StudentProfile(
        email = cleanEmail,
        name = fetchLocalProfile(cleanEmail)?.name ?: "",
        photoUrl = localPhoto,
        coverPhotoUrl = localCoverPhoto,
        profileSetupComplete = false,
    )

    // Single source: the 'users' document holds the full profile now.
    val doc = WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)

    if (doc != null) {
        val remoteUpdatedAt = doc.optLong("updated_at", 0L)
        val remoteComplete = doc.optBool("profile_setup_complete", false)
        val remotePhoto = doc.optNullableStr("photo_url")
        val remoteCoverPhoto = doc.optNullableStr("cover_photo_url")
        val remotePrivacy = decodeFieldPrivacyMap(doc.optObj("field_privacy"))

        val preferLocal = localTime > remoteUpdatedAt && localComplete
        fun pick(remoteKey: String, localVal: String): String {
            val remoteVal = doc.optStr(remoteKey)
            return if (preferLocal) localVal.ifBlank { remoteVal } else remoteVal.ifBlank { localVal }
        }

        val mergedPrivacy = if (preferLocal) {
            remotePrivacy + localProfile.fieldPrivacy
        } else {
            localProfile.fieldPrivacy + remotePrivacy
        }
        val mergedPhoto = when {
            preferLocal && !localPhoto.isNullOrBlank() -> localPhoto
            remotePhoto != null && remotePhoto.startsWith("data:image", ignoreCase = true) -> remotePhoto
            localPhoto != null && localPhoto.startsWith("data:image", ignoreCase = true) -> localPhoto
            else -> remotePhoto ?: localPhoto
        }
        val mergedCoverPhoto = when {
            preferLocal && !localCoverPhoto.isNullOrBlank() -> localCoverPhoto
            remoteCoverPhoto != null && remoteCoverPhoto.startsWith("data:image", ignoreCase = true) -> remoteCoverPhoto
            localCoverPhoto != null && localCoverPhoto.startsWith("data:image", ignoreCase = true) -> localCoverPhoto
            else -> remoteCoverPhoto ?: localCoverPhoto
        }

        val merged = StudentProfile(
            email = doc.optStr("email").ifBlank { cleanEmail },
            name = pick("name", localProfile.name),
            bio = pick("bio", localProfile.bio),
            photoUrl = mergedPhoto,
            coverPhotoUrl = mergedCoverPhoto,
            semester = pick("semester", localProfile.semester),
            shift = pick("shift", localProfile.shift),
            department = pick("department", localProfile.department),
            section = pick("section", localProfile.section),
            phone = pick("phone", localProfile.phone),
            bloodGroup = pick("blood_group", localProfile.bloodGroup),
            address = pick("address", localProfile.address),
            rollNumber = pick("roll_number", localProfile.rollNumber),
            fatherName = pick("father_name", localProfile.fatherName),
            motherName = pick("mother_name", localProfile.motherName),
            dob = pick("dob", localProfile.dob),
            religion = pick("religion", localProfile.religion),
            gender = pick("gender", localProfile.gender),
            maritalStatus = pick("marital_status", localProfile.maritalStatus),
            contactEmail = pick("contact_email", localProfile.contactEmail),
            permanentAddress = pick("permanent_address", localProfile.permanentAddress),
            registrationNumber = pick("registration_number", localProfile.registrationNumber),
            profileSetupComplete = remoteComplete || localComplete,
            fieldPrivacy = mergedPrivacy,
        )

        jsStorageSet(localDbKey(cleanEmail, "student_bio"), merged.bio)
        jsStorageSet(localDbKey(cleanEmail, "student_semester"), merged.semester)
        jsStorageSet(localDbKey(cleanEmail, "student_shift"), merged.shift)
        jsStorageSet(localDbKey(cleanEmail, "student_department"), merged.department)
        jsStorageSet(localDbKey(cleanEmail, "student_section"), merged.section)
        jsStorageSet(localDbKey(cleanEmail, "student_phone"), merged.phone)
        jsStorageSet(localDbKey(cleanEmail, "student_blood"), merged.bloodGroup)
        jsStorageSet(localDbKey(cleanEmail, "student_address"), merged.address)
        jsStorageSet(localDbKey(cleanEmail, "student_roll"), merged.rollNumber)
        jsStorageSet(localDbKey(cleanEmail, "student_father"), merged.fatherName)
        jsStorageSet(localDbKey(cleanEmail, "student_mother"), merged.motherName)
        jsStorageSet(localDbKey(cleanEmail, "student_dob"), merged.dob)
        jsStorageSet(localDbKey(cleanEmail, "student_religion"), merged.religion)
        jsStorageSet(localDbKey(cleanEmail, "student_gender"), merged.gender)
        jsStorageSet(localDbKey(cleanEmail, "student_marital"), merged.maritalStatus)
        jsStorageSet(localDbKey(cleanEmail, "student_contact_email"), merged.contactEmail)
        jsStorageSet(localDbKey(cleanEmail, "student_permanent_address"), merged.permanentAddress)
        jsStorageSet(localDbKey(cleanEmail, "student_registration"), merged.registrationNumber)
        jsStorageSet(localDbKey(cleanEmail, "student_field_privacy"), encodeFieldPrivacyJson(merged.fieldPrivacy))
        jsStorageSet(localDbKey(cleanEmail, "student_complete"), merged.profileSetupComplete.toString())
        jsStorageSet(localDbKey(cleanEmail, "student_time"), maxOf(localTime, remoteUpdatedAt).toString())
        if (merged.name.isNotBlank()) {
            jsStorageSet(localDbKey(cleanEmail, "name"), merged.name)
            jsStorageSet(localDbKey(cleanEmail, "student_name"), merged.name)
        }
        if (!merged.photoUrl.isNullOrBlank()) {
            jsStorageSet(localDbKey(cleanEmail, "photo"), merged.photoUrl)
            jsStorageSet(localDbKey(cleanEmail, "student_photo"), merged.photoUrl)
        }
        if (!merged.coverPhotoUrl.isNullOrBlank()) {
            jsStorageSet(localDbKey(cleanEmail, "student_cover_photo"), merged.coverPhotoUrl)
        }
        return merged
    }

    val hasAnyLocal = localComplete || localProfile.semester.isNotBlank() || localProfile.department.isNotBlank() ||
        localProfile.rollNumber.isNotBlank() || localProfile.fatherName.isNotBlank() ||
        localProfile.registrationNumber.isNotBlank() || localProfile.phone.isNotBlank() ||
        localProfile.address.isNotBlank() || !localPhoto.isNullOrBlank() || !localCoverPhoto.isNullOrBlank() ||
        localProfile.name.isNotBlank()
    if (hasAnyLocal) return localProfile

    val basicUser = fetchLocalProfile(cleanEmail)
    return StudentProfile(email = cleanEmail, name = basicUser?.name ?: "", photoUrl = basicUser?.photoUrl)
}

actual suspend fun updateStudentAddressInFirestore(email: String, address: String): Result<Unit> {
    if (email.isBlank() || address.isBlank()) return Result.failure(Exception("Invalid address"))
    val cleanEmail = email.trim().lowercase()
    val cleanAddress = address.trim()
    val now = jsNowMillis().toLong()
    jsStorageSet(localDbKey(cleanEmail, "student_address"), cleanAddress)
    jsStorageSet(localDbKey(cleanEmail, "student_time"), now.toString())

    val patch = jObj {
        put("address", cleanAddress)
        put("updated_at", now)
    }
    WebFirebaseBridge.setDoc("users", cleanEmail, patch, merge = true, writeAllDbs = true)
    return Result.success(Unit)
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

actual suspend fun fetchSignInControlFromFirestore(): SignInControlConfig {
    val doc = WebFirebaseBridge.getDoc("config", "signin_control", tryAllDbs = true) ?: return SignInControlConfig()
    return SignInControlConfig(
        adminSignInEnabled = doc.optBool("adminSignInEnabled", true),
        teacherSignInEnabled = doc.optBool("teacherSignInEnabled", true),
        studentSignInEnabled = doc.optBool("studentSignInEnabled", true),
    )
}

actual suspend fun saveSignInControlInFirestore(config: SignInControlConfig): Result<Unit> {
    val data = jObj {
        put("adminSignInEnabled", config.adminSignInEnabled)
        put("teacherSignInEnabled", config.teacherSignInEnabled)
        put("studentSignInEnabled", config.studentSignInEnabled)
        put("updatedAt", jsNowMillis().toLong())
    }
    return WebFirebaseBridge.setDoc("config", "signin_control", data, merge = true, writeAllDbs = true)
}

actual suspend fun fetchAppUpdateConfigFromFirestore(): AppUpdateConfig {
    val doc = WebFirebaseBridge.getDoc("config", "app_update", tryAllDbs = true) ?: return AppUpdateConfig()
    val version = doc.optStr("latest_version")
        .ifBlank { doc.optStr("version") }
        .ifBlank { doc.optStr("versionName") }
        .ifBlank { doc.optStr("tag") }
        .ifBlank { doc.optStr("tag_name") }
        .trim()
    val apkUrl = doc.optStr("apk_url")
        .ifBlank { doc.optStr("download_url") }
        .ifBlank { doc.optStr("apkUrl") }
        .ifBlank { doc.optStr("downloadUrl") }
        .trim()
    return AppUpdateConfig(
        enabled = doc.optBool("enabled", true),
        latestVersion = version,
        apkUrl = apkUrl,
        notes = doc.optStr("notes").trim(),
        force = doc.optBool("force", false),
        updatedAt = doc.optLong("updated_at", 0L),
    )
}

actual suspend fun saveAppUpdateConfigInFirestore(config: AppUpdateConfig): Result<Unit> {
    val normalizedVersion = config.latestVersion.trim().removePrefix("v").removePrefix("V").trim()
    val data = jObj {
        put("enabled", config.enabled)
        put("latest_version", normalizedVersion)
        put("version", normalizedVersion)
        put("apk_url", config.apkUrl.trim())
        put("notes", config.notes.trim())
        put("force", config.force)
        put("updated_at", jsNowMillis().toLong())
    }
    return WebFirebaseBridge.setDoc("config", "app_update", data, merge = true, writeAllDbs = true)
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

actual suspend fun fetchPendingAdminRequestsFromFirestore(): List<AdminRequestItem> {
    val currentAuthEmail = WebFirebaseBridge.currentEmail()
    // Pending admin requests are 'users' docs with status PENDING.
    val docs = WebFirebaseBridge.queryEquals("users", "status", "PENDING", mergeAllDbs = true)
    val list = mutableListOf<AdminRequestItem>()
    for (doc in docs) {
        val em = doc.data.optStr("email").ifBlank { doc.id }.trim().lowercase()
        val st = doc.data.optStr("status").trim().uppercase()
        if (em.isBlank() || em == currentAuthEmail || em == PRIMARY_ADMIN_EMAIL || st != "PENDING") {
            continue
        }
        if (list.none { it.email == em }) {
            list.add(
                AdminRequestItem(
                    email = em,
                    name = doc.data.optStr("name").ifBlank { em.substringBefore("@") },
                    photoUrl = doc.data.optNullableStr("photo_url"),
                    status = "PENDING",
                    requestedAt = doc.data.optLong("requested_at", jsNowMillis().toLong()),
                )
            )
        }
    }
    return list
}

actual suspend fun updateAdminRequestStatusInFirestore(
    email: String,
    newStatus: String,
): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val status = newStatus.trim().uppercase()
    val data = jObj {
        put("status", status)
        put("updated_at", jsNowMillis().toLong())
        // Approving a request makes the user an admin in the single collection.
        if (status == "APPROVED") {
            put("category", "ADMIN")
            put("role", "ADMIN")
        }
    }
    WebFirebaseBridge.setDoc("users", cleanEmail, data, merge = true, writeAllDbs = true)
    return Result.success(Unit)
}

// ─── Teachers Directory ──────────────────────────────────────────────────────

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
                bloodGroup = incoming.bloodGroup.ifBlank { existing.bloodGroup },
                gender = incoming.gender.ifBlank { existing.gender },
                address = incoming.address.ifBlank { existing.address },
                permanentAddress = incoming.permanentAddress.ifBlank { existing.permanentAddress },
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
            bloodGroup = d.optStr("blood_group").trim(),
            gender = d.optStr("gender").trim(),
            address = d.optStr("address").trim(),
            permanentAddress = d.optStr("permanent_address").trim(),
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

// ─── BTEB Books Library ──────────────────────────────────────────────────────

private const val BOOKS_CACHE_KEY = "klass_books_cache_json"
private const val BTEB_SEED_FLAG_KEY = "klass_bteb_2022_v1_seeded"
private val booksSeedMutex = Mutex()
private var booksSeedVerifiedThisSession = false

private val booksSortComparator = compareByDescending<LibraryBook> {
    maxOf(it.updatedAt, it.createdAt)
}.thenBy {
    it.subjectCode.trim()
}.thenBy {
    it.title.lowercase()
}

private fun bookToJObj(book: LibraryBook): JValue.JObj = jObj {
    put("id", book.id)
    put("title", book.title)
    put("subject_code", book.subjectCode)
    put(
        "department_semesters",
        jObj {
            for ((dept, sems) in book.departmentSemesters) {
                put(dept, jStrArr(sems))
            }
        }
    )
    put("theory_classes_per_week", book.theoryClassesPerWeek)
    put("practical_classes_per_week", book.practicalClassesPerWeek)
    put("practical_block_periods", book.practicalBlockPeriods)
    put("lab_specialty", book.labSpecialty)
    put("credit", book.credit)
    put(
        "department_credits",
        jObj {
            for ((dept, cr) in book.departmentCredits) {
                put(dept, cr)
            }
        }
    )
    put("created_at", book.createdAt)
    put("updated_at", book.updatedAt)
}

private fun bookFromJObj(idFallback: String, obj: JValue.JObj): LibraryBook? {
    val id = obj.optStr("id").ifBlank { idFallback }.trim()
    if (id.isBlank()) return null
    val deptSemMap = linkedMapOf<String, List<String>>()
    val deptObj = obj.optObj("department_semesters")
    if (deptObj != null) {
        for ((deptKey, rawArr) in deptObj.entries) {
            val sems = rawArr.asArr()?.items
                ?.mapNotNull { it.asStr().trim().takeIf { s -> s.isNotBlank() } }
                ?: emptyList()
            if (sems.isNotEmpty()) {
                deptSemMap[deptKey.trim()] = sems
            }
        }
    }
    return LibraryBook(
        id = id,
        title = obj.optStr("title").trim(),
        subjectCode = obj.optStr("subject_code").trim(),
        departmentSemesters = deptSemMap,
        theoryClassesPerWeek = obj.optInt("theory_classes_per_week", 0),
        practicalClassesPerWeek = obj.optInt("practical_classes_per_week", 0),
        practicalBlockPeriods = obj.optInt("practical_block_periods", 0),
        labSpecialty = obj.optStr("lab_specialty").trim(),
        credit = obj.optStr("credit").trim(),
        departmentCredits = obj.optObj("department_credits")?.entries
            ?.mapNotNull { (dept, raw) ->
                val cr = raw.asStr().trim()
                if (dept.isNotBlank() && cr.isNotBlank()) dept.trim() to cr else null
            }?.toMap() ?: emptyMap(),
        createdAt = obj.optLong("created_at", 0L),
        updatedAt = obj.optLong("updated_at", 0L),
    )
}

private fun readLocalBooksCache(): List<LibraryBook> {
    val raw = jsStorageGet(BOOKS_CACHE_KEY) ?: return emptyList()
    val arr = WebJson.parseArr(raw) ?: return emptyList()
    return arr.items.mapNotNull { item ->
        val obj = item.asObj() ?: return@mapNotNull null
        bookFromJObj("", obj)
    }.sortedWith(booksSortComparator)
}

private fun writeLocalBooksCache(books: List<LibraryBook>) {
    jsStorageSet(BOOKS_CACHE_KEY, WebJson.stringify(jObjArr(books.map(::bookToJObj))))
}

private fun mergeBtebCatalogIntoLocalCache() {
    val existing = readLocalBooksCache().associateBy { it.id }.toMutableMap()
    var changed = false
    for (catalogBook in BtebBooksCatalog.books) {
        if (!existing.containsKey(catalogBook.id)) {
            existing[catalogBook.id] = catalogBook
            changed = true
        }
    }
    if (changed || existing.isEmpty()) {
        writeLocalBooksCache(existing.values.sortedWith(booksSortComparator))
    }
}

actual suspend fun seedBtebLibraryBooksInFirestore(forceReseed: Boolean): Result<Int> {
    return booksSeedMutex.withLock {
        val isAuthenticated = WebFirebaseBridge.isSignedIn()
        if (!isAuthenticated) {
            mergeBtebCatalogIntoLocalCache()
            return@withLock Result.failure(Exception("Firebase user not signed in"))
        }

        val catalogBooks = BtebBooksCatalog.books
        val markerDoc = WebFirebaseBridge.getDoc("config", BtebBooksCatalog.SEED_VERSION_DOC, tryAllDbs = true)
        val markerCount = markerDoc?.optLong("count", 0L) ?: 0L
        val alreadySeeded = markerDoc != null &&
            markerDoc.optBool("seeded", false) &&
            markerCount >= catalogBooks.size

        if (!forceReseed && alreadySeeded) {
            mergeBtebCatalogIntoLocalCache()
            jsStorageSet(BTEB_SEED_FLAG_KEY, "true")
            booksSeedVerifiedThisSession = true
            return@withLock Result.success(catalogBooks.size)
        }

        val booksToWrite = if (forceReseed) {
            catalogBooks
        } else {
            val (_, existingDocs) = WebFirebaseBridge.getCollection("books", mergeAllDbs = false)
            val existingIds = existingDocs.map { it.id }.toSet()
            catalogBooks.filter { it.id !in existingIds }
        }

        val batchRes = if (booksToWrite.isNotEmpty()) {
            WebFirebaseBridge.batchSetDocs(
                collection = "books",
                docs = booksToWrite.map { it.id to bookToJObj(it) },
                merge = forceReseed,
                writeAllDbs = false,
            )
        } else {
            Result.success(Unit)
        }

        if (batchRes.isSuccess) {
            val markerData = jObj {
                put("seeded", true)
                put("count", catalogBooks.size)
                put("source", "bteb.gov.bd")
                put("probidhan", "2022")
                put("seeded_at", jsNowMillis().toLong())
            }
            if (markerDoc == null || forceReseed || markerCount < catalogBooks.size) {
                WebFirebaseBridge.setDoc(
                    "config",
                    BtebBooksCatalog.SEED_VERSION_DOC,
                    markerData,
                    merge = markerDoc != null,
                    writeAllDbs = false,
                )
            }
            mergeBtebCatalogIntoLocalCache()
            jsStorageSet(BTEB_SEED_FLAG_KEY, "true")
            booksSeedVerifiedThisSession = true
            Result.success(catalogBooks.size)
        } else {
            mergeBtebCatalogIntoLocalCache()
            Result.failure(batchRes.exceptionOrNull() ?: Exception("Failed to seed BTEB books in Firestore"))
        }
    }
}

actual suspend fun fetchLibraryBooksFromFirestore(): List<LibraryBook> {
    val localSeedFlag = jsStorageGet(BTEB_SEED_FLAG_KEY) == "true"
    val isAuthenticated = WebFirebaseBridge.isSignedIn()
    if (isAuthenticated && (!localSeedFlag || !booksSeedVerifiedThisSession)) {
        seedBtebLibraryBooksInFirestore(forceReseed = false)
    }

    val markerDoc = WebFirebaseBridge.getDoc("config", BtebBooksCatalog.SEED_VERSION_DOC, tryAllDbs = true)
    val serverSeedComplete = markerDoc != null &&
        markerDoc.optBool("seeded", false) &&
        markerDoc.optLong("count", 0L) >= BtebBooksCatalog.books.size

    val (fetchedAny, remoteDocs) = WebFirebaseBridge.getCollection("books", mergeAllDbs = true)
    if (fetchedAny) {
        val bookMap = linkedMapOf<String, LibraryBook>()
        for (doc in remoteDocs) {
            val incoming = bookFromJObj(doc.id, doc.data) ?: continue
            val existing = bookMap[incoming.id]
            if (existing == null || incoming.updatedAt >= existing.updatedAt) {
                bookMap[incoming.id] = incoming
            }
        }
        if (!serverSeedComplete || bookMap.isEmpty()) {
            for (catalogBook in BtebBooksCatalog.books) {
                if (!bookMap.containsKey(catalogBook.id)) {
                    bookMap[catalogBook.id] = catalogBook
                }
            }
        }
        val sorted = bookMap.values.sortedWith(booksSortComparator)
        writeLocalBooksCache(sorted)
        return sorted
    }

    val cached = readLocalBooksCache()
    if (cached.size >= BtebBooksCatalog.books.size) return cached
    mergeBtebCatalogIntoLocalCache()
    return readLocalBooksCache()
}

actual suspend fun saveLibraryBookInFirestore(book: LibraryBook): Result<Unit> {
    val now = jsNowMillis().toLong()
    val safeCode = book.subjectCode.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
    val bookId = book.id.trim().ifBlank {
        "book_${now}_${safeCode.ifBlank { (1000..9999).random().toString() }}"
    }
    val createdAt = if (book.createdAt > 0L) book.createdAt else now
    val cleanBook = book.copy(
        id = bookId,
        title = book.title.trim(),
        subjectCode = book.subjectCode.trim(),
        credit = book.credit.trim(),
        createdAt = createdAt,
        updatedAt = now,
    )

    val currentCache = readLocalBooksCache().toMutableList()
    val existingIdx = currentCache.indexOfFirst { it.id == bookId }
    if (existingIdx >= 0) currentCache[existingIdx] = cleanBook else currentCache.add(0, cleanBook)
    writeLocalBooksCache(currentCache.sortedWith(booksSortComparator))

    return WebFirebaseBridge.setDoc("books", bookId, bookToJObj(cleanBook), merge = true, writeAllDbs = true)
}

actual suspend fun deleteLibraryBookFromFirestore(bookId: String): Result<Unit> {
    val cleanId = bookId.trim()
    if (cleanId.isBlank()) return Result.failure(Exception("Invalid book ID"))
    writeLocalBooksCache(readLocalBooksCache().filterNot { it.id == cleanId })
    return WebFirebaseBridge.deleteDoc("books", cleanId, writeAllDbs = true)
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
