package com.mpi.klass

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.mpi.klass.theme.getAppContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AdminAuth"

private fun getFirestoreInstances(): List<Pair<FirebaseFirestore, String>> =
    FirestoreResolver.getFirestoreInstances()

suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exception ->
        if (cont.isActive) cont.resumeWithException(exception)
    }
}

actual fun saveLocalProfile(email: String, name: String, photoUrl: String?, provider: String, category: String) {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return
    val cleanEmail = email.trim().lowercase()
    val editor = prefs.edit()
        .putString("${cleanEmail}_provider", provider)
        .putString("${cleanEmail}_category", category)
        .putLong("${cleanEmail}_time", System.currentTimeMillis())
    if (name.isNotBlank()) {
        editor.putString("${cleanEmail}_name", name)
    }
    if (!photoUrl.isNullOrBlank()) {
        editor.putString("${cleanEmail}_photo", photoUrl)
    }
    editor.apply()
}

actual fun fetchLocalProfile(email: String): UserProfile? {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return null
    val cleanEmail = email.trim().lowercase()
    val name = prefs.getString("${cleanEmail}_name", null) ?: return null
    val photoUrl = prefs.getString("${cleanEmail}_photo", "")?.ifBlank { null }
    val provider = prefs.getString("${cleanEmail}_provider", "") ?: ""
    val category = prefs.getString("${cleanEmail}_category", "STUDENT") ?: "STUDENT"
    val time = prefs.getLong("${cleanEmail}_time", 0L)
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
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return null
    val cleanEmail = email.trim().lowercase()
    // Reuse the legacy local keys for the few fields teachers/admins still
    // keep, so existing installs do not lose their name/photo/department.
    val name = prefs.getString("${cleanEmail}_student_name", "")?.ifBlank {
        prefs.getString("${cleanEmail}_name", "")
    } ?: ""
    val photo = prefs.getString("${cleanEmail}_student_photo", "")?.ifBlank {
        prefs.getString("${cleanEmail}_photo", "")?.ifBlank { null }
    }
    val department = prefs.getString("${cleanEmail}_student_department", "") ?: ""
    val shift = prefs.getString("${cleanEmail}_student_shift", "") ?: ""
    val phone = prefs.getString("${cleanEmail}_student_phone", "") ?: ""
    val contactEmail = prefs.getString("${cleanEmail}_student_contact_email", "") ?: ""
    val complete = prefs.getBoolean("${cleanEmail}_student_complete", false)
    val updatedAt = prefs.getLong("${cleanEmail}_student_time", 0L)
    if (!complete && name.isBlank() && photo.isNullOrBlank() && phone.isBlank() && department.isBlank()) {
        return null
    }
    return AccountProfile(
        email = cleanEmail,
        name = name,
        photoUrl = photo,
        department = department,
        shift = shift,
        phone = phone,
        contactEmail = contactEmail,
        profileSetupComplete = complete,
        updatedAt = updatedAt,
    )
}

actual fun deleteLocalProfile(email: String) {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return
    val cleanEmail = email.trim().lowercase()
    prefs.edit()
        .remove("${cleanEmail}_name")
        .remove("${cleanEmail}_photo")
        .remove("${cleanEmail}_provider")
        .remove("${cleanEmail}_category")
        .remove("${cleanEmail}_time")
        .remove("${cleanEmail}_student_name")
        .remove("${cleanEmail}_student_bio")
        .remove("${cleanEmail}_student_photo")
        .remove("${cleanEmail}_student_cover_photo")
        .remove("${cleanEmail}_student_semester")
        .remove("${cleanEmail}_student_shift")
        .remove("${cleanEmail}_student_department")
        .remove("${cleanEmail}_student_section")
        .remove("${cleanEmail}_student_phone")
        .remove("${cleanEmail}_student_blood")
        .remove("${cleanEmail}_student_address")
        .remove("${cleanEmail}_student_roll")
        .remove("${cleanEmail}_student_father")
        .remove("${cleanEmail}_student_mother")
        .remove("${cleanEmail}_student_dob")
        .remove("${cleanEmail}_student_religion")
        .remove("${cleanEmail}_student_gender")
        .remove("${cleanEmail}_student_marital")
        .remove("${cleanEmail}_student_contact_email")
        .remove("${cleanEmail}_student_permanent_address")
        .remove("${cleanEmail}_student_registration")
        .remove("${cleanEmail}_student_field_privacy")
        .remove("${cleanEmail}_student_complete")
        .remove("${cleanEmail}_student_time")
        .remove("${cleanEmail}_pw_salt")
        .remove("${cleanEmail}_pw_hash")
        .remove("${cleanEmail}_pw_algo")
        .remove("${cleanEmail}_has_pw")
        .remove("${cleanEmail}_pw_fail_count")
        .remove("${cleanEmail}_pw_lock_until")
        .apply()
}

actual fun updateLocalCategory(email: String, category: String) {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return
    val cleanEmail = email.trim().lowercase()
    prefs.edit()
        .putString("${cleanEmail}_category", category)
        .apply()
}

private const val PW_MAX_FAILED_ATTEMPTS = 5
private const val PW_LOCKOUT_DURATION_MS = 60_000L

private fun getLockoutRemainingSeconds(cleanEmail: String): Long {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return 0L
    val lockUntil = prefs.getLong("${cleanEmail}_pw_lock_until", 0L)
    val remainingMs = lockUntil - System.currentTimeMillis()
    return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L) else 0L
}

private fun recordFailedPasswordAttempt(cleanEmail: String): Long {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return 0L
    val nextCount = prefs.getInt("${cleanEmail}_pw_fail_count", 0) + 1
    val editor = prefs.edit()
    return if (nextCount >= PW_MAX_FAILED_ATTEMPTS) {
        val lockUntil = System.currentTimeMillis() + PW_LOCKOUT_DURATION_MS
        editor.putInt("${cleanEmail}_pw_fail_count", 0)
            .putLong("${cleanEmail}_pw_lock_until", lockUntil)
            .apply()
        PW_LOCKOUT_DURATION_MS / 1000L
    } else {
        editor.putInt("${cleanEmail}_pw_fail_count", nextCount).apply()
        0L
    }
}

private fun resetPasswordAttemptCounter(cleanEmail: String) {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return
    prefs.edit()
        .remove("${cleanEmail}_pw_fail_count")
        .remove("${cleanEmail}_pw_lock_until")
        .apply()
}

private suspend fun fetchTeacherCredentialDoc(cleanEmail: String): Map<String, Any?>? {
    return withTimeoutOrNull(6.seconds) {
        for ((db, _) in getFirestoreInstances()) {
            try {
                val doc = db.collection("teacher_credentials").document(cleanEmail).get().awaitTask()
                if (doc.exists()) {
                    return@withTimeoutOrNull doc.data
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed reading teacher credential: ${e.message}")
            }
        }
        null
    }
}

private suspend fun saveTeacherCredentialDoc(
    cleanEmail: String,
    name: String,
    saltHex: String,
    hashHex: String,
): Result<Unit> {
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    prefs?.edit()
        ?.putString("${cleanEmail}_pw_salt", saltHex)
        ?.putString("${cleanEmail}_pw_hash", hashHex)
        ?.putString("${cleanEmail}_pw_algo", PasswordCrypto.ALGO_PBKDF2_SHA256)
        ?.putBoolean("${cleanEmail}_has_pw", true)
        ?.apply()

    val now = System.currentTimeMillis()
    val payload = mutableMapOf<String, Any>(
        "email" to cleanEmail,
        "password_salt" to saltHex,
        "password_hash" to hashHex,
        "password_algo" to PasswordCrypto.ALGO_PBKDF2_SHA256,
        "updated_at" to now,
    )
    if (name.isNotBlank()) {
        payload["name"] = name
    }

    var saved = false
    var lastError: Exception? = null
    for ((db, dbLabel) in getFirestoreInstances()) {
        val ok = withTimeoutOrNull(7.seconds) {
            try {
                db.collection("teacher_credentials").document(cleanEmail).set(payload, SetOptions.merge()).awaitTask()
                true
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "[$dbLabel] Failed saving teacher_credentials: ${e.message}")
                false
            }
        }
        if (ok == true) {
            FirestoreResolver.markWorkingDatabase(dbLabel)
            saved = true
            break
        }
    }
    return if (saved) {
        Result.success(Unit)
    } else if (!isNetworkAvailable()) {
        Result.failure(Exception("ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।"))
    } else {
        Result.failure(lastError ?: Exception("সার্ভারে পাসওয়ার্ড সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।"))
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

        val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
        val remoteCred = if (isNetworkAvailable()) fetchTeacherCredentialDoc(cleanEmail) else null
        val salt = (remoteCred?.get("password_salt") as? String)?.ifBlank { null }
            ?: prefs?.getString("${cleanEmail}_pw_salt", null)?.ifBlank { null }
            ?: ""
        val hash = (remoteCred?.get("password_hash") as? String)?.ifBlank { null }
            ?: prefs?.getString("${cleanEmail}_pw_hash", null)?.ifBlank { null }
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
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    if (prefs?.getString("${cleanEmail}_category", "")?.trim()?.uppercase() == UserRole.ADMIN.name) {
        return false
    }
    if (prefs?.getBoolean("${cleanEmail}_has_pw", false) == true &&
        !prefs.getString("${cleanEmail}_pw_hash", null).isNullOrBlank()
    ) {
        return true
    }
    if (isNetworkAvailable()) {
        val remoteCred = fetchTeacherCredentialDoc(cleanEmail)
        val hash = (remoteCred?.get("password_hash") as? String).orEmpty()
        val salt = (remoteCred?.get("password_salt") as? String).orEmpty()
        if (hash.isNotBlank() && salt.isNotBlank()) {
            prefs?.edit()
                ?.putString("${cleanEmail}_pw_salt", salt)
                ?.putString("${cleanEmail}_pw_hash", hash)
                ?.putString("${cleanEmail}_pw_algo", PasswordCrypto.ALGO_PBKDF2_SHA256)
                ?.putBoolean("${cleanEmail}_has_pw", true)
                ?.apply()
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
    if (!isNetworkAvailable()) {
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

    val now = System.currentTimeMillis()
    val userPayload = mapOf<String, Any>(
        "email" to cleanEmail,
        "name" to cleanName,
        "provider" to "teacher_account",
        "category" to UserRole.TEACHER.name,
        "role" to UserRole.TEACHER.name,
        "registered_at" to now,
        "updated_at" to now,
    )

    var userSaved = false
    var userErr: Exception? = null
    for ((db, dbLabel) in getFirestoreInstances()) {
        val ok = withTimeoutOrNull(7.seconds) {
            try {
                db.collection("users").document(cleanEmail).set(userPayload, SetOptions.merge()).awaitTask()
                true
            } catch (e: Exception) {
                userErr = e
                Log.w(TAG, "[$dbLabel] Teacher user record save failed: ${e.message}")
                false
            }
        }
        if (ok == true) {
            FirestoreResolver.markWorkingDatabase(dbLabel)
            userSaved = true
            break
        }
    }
    if (!userSaved) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            userErr?.localizedMessage ?: "শিক্ষক অ্যাকাউন্ট তৈরি করা যায়নি। আবার চেষ্টা করুন।",
        )
    }

    val credResult = saveTeacherCredentialDoc(cleanEmail, cleanName, salt, hash)
    if (credResult.isFailure) {
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            credResult.exceptionOrNull()?.message ?: "পাসওয়ার্ড সংরক্ষণ করা যায়নি। আবার চেষ্টা করুন।",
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

actual suspend fun signInWithEmailAndPasswordAccount(email: String, password: String): EmailPasswordLoginResult {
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

    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    val online = isNetworkAvailable()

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
        val salt = (remoteCred["password_salt"] as? String).orEmpty()
        val expectedHash = (remoteCred["password_hash"] as? String).orEmpty()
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
        prefs?.edit()
            ?.putString("${cleanEmail}_pw_salt", salt)
            ?.putString("${cleanEmail}_pw_hash", expectedHash)
            ?.putString("${cleanEmail}_pw_algo", PasswordCrypto.ALGO_PBKDF2_SHA256)
            ?.putBoolean("${cleanEmail}_has_pw", true)
            ?.apply()

    } else {
        val localCat = prefs?.getString("${cleanEmail}_category", "")?.trim()?.uppercase()
        if (localCat == UserRole.ADMIN.name) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.ROLE_MISMATCH,
                "এডমিন অ্যাকাউন্টে ইমেইল/পাসওয়ার্ড দিয়ে সাইন-ইন করা যায় না।",
            )
        }
        val localSalt = prefs?.getString("${cleanEmail}_pw_salt", null).orEmpty()
        val localHash = prefs?.getString("${cleanEmail}_pw_hash", null).orEmpty()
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


actual suspend fun saveAccountProfileDataInFirestore(profile: AccountProfile): Result<Unit> {
    if (profile.email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = profile.email.trim().lowercase()
    val ctx = getAppContext()
    val prefs = ctx?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    val now = System.currentTimeMillis()
    val category = prefs?.getString("${cleanEmail}_category", "")?.trim()?.uppercase()?.ifBlank { null }
        ?: resolveRegisteredRoleFromFirestore(cleanEmail)?.name
        ?: UserRole.TEACHER.name

    val editor = prefs?.edit()
        ?.putString("${cleanEmail}_student_shift", profile.shift)
        ?.putString("${cleanEmail}_student_department", profile.department)
        ?.putString("${cleanEmail}_student_phone", profile.phone)
        ?.putString("${cleanEmail}_student_contact_email", profile.contactEmail)
        ?.putBoolean("${cleanEmail}_student_complete", profile.profileSetupComplete)
        ?.putLong("${cleanEmail}_student_time", now)
    if (profile.name.isNotBlank()) {
        editor?.putString("${cleanEmail}_name", profile.name)
        editor?.putString("${cleanEmail}_student_name", profile.name)
    }
    if (!profile.photoUrl.isNullOrBlank()) {
        editor?.putString("${cleanEmail}_photo", profile.photoUrl)
        editor?.putString("${cleanEmail}_student_photo", profile.photoUrl)
    }
    editor?.apply()

    val data = mutableMapOf<String, Any>(
        "email" to cleanEmail,
        "name" to profile.name,
        "category" to category,
        "role" to category,
        "shift" to profile.shift,
        "department" to profile.department,
        "phone" to profile.phone,
        "contact_email" to profile.contactEmail,
        "profile_setup_complete" to profile.profileSetupComplete,
        "updated_at" to now,
    )
    if (!profile.photoUrl.isNullOrBlank()) data["photo_url"] = profile.photoUrl

    val instances = getFirestoreInstances()
    if (instances.isEmpty()) return Result.failure(Exception("Firestore not initialized"))
    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val hasFirebaseApp = ctx != null && runCatching {
        com.google.firebase.FirebaseApp.getApps(ctx).isNotEmpty()
    }.getOrDefault(false)
    if (category == UserRole.ADMIN.name && hasFirebaseApp && currentUser == null && isNetworkAvailable()) {
        return Result.failure(Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে Google Auth দিয়ে পুনরায় সাইন-ইন করুন।"))
    }

    var saved = false
    var lastError: Exception? = null
    for ((db, dbLabel) in instances) {
        val ok = withTimeoutOrNull(7.seconds) {
            try {
                db.collection("users").document(cleanEmail).set(data, SetOptions.merge()).awaitTask()
                true
            } catch (e: Exception) {
                lastError = e
                Log.e(TAG, "[$dbLabel] Failed saving account profile: ${e.message}")
                false
            }
        }
        if (ok == true) {
            FirestoreResolver.markWorkingDatabase(dbLabel)
            saved = true
            break
        }
    }
    if (saved) return Result.success(Unit)
    lastError?.let { return Result.failure(it) }
    return if (isNetworkAvailable()) {
        Result.failure(Exception("সার্ভারের সাথে সংযোগ করতে সময় বেশি লাগছে। ইন্টারনেট যাচাই করে আবার চেষ্টা করুন।"))
    } else {
        Result.success(Unit)
    }
}

actual suspend fun fetchAccountProfileDataFromFirestore(email: String): AccountProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()
    val local = fetchLocalAccountProfile(cleanEmail)
    val remote = withTimeoutOrNull(6.seconds) {
        for ((db, _) in getFirestoreInstances()) {
            try {
                val doc = db.collection("users").document(cleanEmail).get().awaitTask()
                if (doc.exists()) {
                    val d = doc.data ?: continue
                    return@withTimeoutOrNull AccountProfile(
                        email = (d["email"] as? String)?.ifBlank { cleanEmail } ?: cleanEmail,
                        name = (d["name"] as? String) ?: "",
                        photoUrl = (d["photo_url"] as? String)?.ifBlank { null },
                        department = (d["department"] as? String) ?: "",
                        shift = (d["shift"] as? String) ?: "",
                        phone = (d["phone"] as? String) ?: "",
                        contactEmail = (d["contact_email"] as? String) ?: "",
                        profileSetupComplete = (d["profile_setup_complete"] as? Boolean) ?: false,
                        registeredAt = (d["registered_at"] as? Number)?.toLong() ?: 0L,
                        updatedAt = (d["updated_at"] as? Number)?.toLong() ?: 0L,
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Firestore account profile fetch exception: ${e.message}")
            }
        }
        null
    }
    if (remote == null) {
        return local ?: fetchLocalProfile(cleanEmail)?.let {
            AccountProfile(email = cleanEmail, name = it.name, photoUrl = it.photoUrl)
        }
    }
    val merged = remote.copy(
        name = remote.name.ifBlank { local?.name ?: "" },
        photoUrl = remote.photoUrl ?: local?.photoUrl,
        department = remote.department.ifBlank { local?.department ?: "" },
        shift = remote.shift.ifBlank { local?.shift ?: "" },
        phone = remote.phone.ifBlank { local?.phone ?: "" },
        contactEmail = remote.contactEmail.ifBlank { local?.contactEmail ?: "" },
        profileSetupComplete = remote.profileSetupComplete || (local?.profileSetupComplete == true),
    )
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    val editor = prefs?.edit()
        ?.putString("${cleanEmail}_student_department", merged.department)
        ?.putString("${cleanEmail}_student_shift", merged.shift)
        ?.putString("${cleanEmail}_student_phone", merged.phone)
        ?.putString("${cleanEmail}_student_contact_email", merged.contactEmail)
        ?.putBoolean("${cleanEmail}_student_complete", merged.profileSetupComplete)
        ?.putLong("${cleanEmail}_student_time", maxOf(local?.updatedAt ?: 0L, merged.updatedAt))
    if (merged.name.isNotBlank()) {
        editor?.putString("${cleanEmail}_name", merged.name)
        editor?.putString("${cleanEmail}_student_name", merged.name)
    }
    if (!merged.photoUrl.isNullOrBlank()) {
        editor?.putString("${cleanEmail}_photo", merged.photoUrl)
        editor?.putString("${cleanEmail}_student_photo", merged.photoUrl)
    }
    editor?.apply()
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
    val now = System.currentTimeMillis()
    val data = mutableMapOf<String, Any>(
        "email" to cleanEmail,
        "name" to name,
        "provider" to provider,
        "category" to category,
        "role" to category,
        "updated_at" to now,
    )
    if (!photoUrl.isNullOrBlank()) {
        data["photo_url"] = photoUrl
    }
    var saved = false
    var lastErr: Exception? = null
    for ((db, dbLabel) in getFirestoreInstances()) {
        val ok = withTimeoutOrNull(5.seconds) {
            try {
                db.collection("users").document(cleanEmail).set(data, SetOptions.merge()).awaitTask()
                true
            } catch (e: Exception) {
                lastErr = e
                false
            }
        }
        if (ok == true) {
            FirestoreResolver.markWorkingDatabase(dbLabel)
            saved = true
            break
        }
    }
    return if (saved || !isNetworkAvailable()) Result.success(Unit)
    else Result.failure(lastErr ?: Exception("Firestore user save timed out"))
}

actual suspend fun fetchUserFromFirestore(email: String): UserProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()
    return withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            // Single source of truth: the 'users' collection. Every user
            // (teacher, student, admin) lives here, distinguished by category.
            try {
                val doc = db.collection("users").document(cleanEmail).get().awaitTask()
                if (doc.exists()) {
                    val data = doc.data
                    if (data != null) {
                        val category = ((data["category"] as? String)?.trim()?.ifBlank { null }
                            ?: (data["role"] as? String)?.trim()?.ifBlank { null }
                            ?: "STUDENT").uppercase()
                        // A declined admin request is not a usable profile.
                        if (category == "ADMIN" &&
                            (data["status"] as? String)?.trim()?.uppercase() == "DECLINED"
                        ) {
                            return@withTimeoutOrNull null
                        }
                        return@withTimeoutOrNull UserProfile(
                            email = (data["email"] as? String) ?: cleanEmail,
                            name = (data["name"] as? String) ?: "",
                            photoUrl = (data["photo_url"] as? String)?.ifBlank { null },
                            provider = (data["provider"] as? String) ?: "",
                            category = category,
                            registeredAt = (data["registered_at"] as? Number)?.toLong() ?: 0L,
                            updatedAt = (data["updated_at"] as? Number)?.toLong() ?: 0L,
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        null
    }
}

actual suspend fun deleteUserFromFirestore(email: String, role: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            if (role.equals(UserRole.TEACHER.name, ignoreCase = true)) {
                try {
                    db.collection("teacher_credentials").document(cleanEmail).delete().awaitTask()
                } catch (_: Exception) {}
            }
            try {
                db.collection("users").document(cleanEmail).delete().awaitTask()
            } catch (_: Exception) {}
        }
        if (role.equals(UserRole.ADMIN.name, ignoreCase = true)) {
            try {
                val cur = FirebaseAuth.getInstance().currentUser
                if (cur != null && cur.email?.trim()?.lowercase() == cleanEmail) {
                    cur.delete().awaitTask()
                }
            } catch (_: Exception) {}
        }
    }
    return Result.success(Unit)
}


actual suspend fun fetchRegistrationControlFromFirestore(): RegistrationControlConfig {
    return withTimeoutOrNull(4.seconds) {
        for ((db, _) in getFirestoreInstances()) {
            try {
                val doc = db.collection("config").document("signin_control").get().awaitTask()
                if (doc.exists()) {
                    val data = doc.data
                    if (data != null) {
                        return@withTimeoutOrNull RegistrationControlConfig(
                            teacherRegistrationEnabled = data["teacherRegistrationEnabled"] as? Boolean
                                ?: data["teacherSignInEnabled"] as? Boolean ?: true,
                            adminRegistrationEnabled = data["adminRegistrationEnabled"] as? Boolean ?: false,
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        RegistrationControlConfig()
    } ?: RegistrationControlConfig()
}

actual suspend fun saveRegistrationControlInFirestore(config: RegistrationControlConfig): Result<Unit> {
    val data = mapOf(
        "teacherRegistrationEnabled" to config.teacherRegistrationEnabled,
        "adminRegistrationEnabled" to config.adminRegistrationEnabled,
        "updatedAt" to System.currentTimeMillis(),
    )
    var saved = false
    var lastError: Exception? = null
    withTimeoutOrNull(4.seconds) {
        for ((db, label) in getFirestoreInstances()) {
            try {
                db.collection("config").document("signin_control").set(data, SetOptions.merge()).awaitTask()
                FirestoreResolver.markWorkingDatabase(label)
                saved = true
            } catch (e: Exception) {
                lastError = e
            }
        }
    }
    return if (saved) Result.success(Unit)
    else Result.failure(lastError ?: Exception("Could not save registration settings"))
}

actual suspend fun getAdminStatusFromFirestore(email: String): AdminStatus {
    if (email.isBlank()) return AdminStatus.NOT_REQUESTED
    val cleanEmail = email.trim().lowercase()

    fun parseStatus(data: Map<String, Any?>): AdminStatus {
        val statusStr = (data["status"] as? String)?.trim()?.uppercase()
        val enabled = (data["enabled"] as? Boolean) ?: true
        val category = ((data["category"] as? String) ?: (data["role"] as? String) ?: "")
            .trim().uppercase()
        return when {
            category != UserRole.ADMIN.name -> AdminStatus.NOT_REQUESTED
            !enabled -> AdminStatus.DECLINED
            statusStr == "DECLINED" -> AdminStatus.DECLINED
            statusStr == "PENDING" -> AdminStatus.PENDING
            statusStr == "APPROVED" -> AdminStatus.APPROVED
            else -> AdminStatus.NOT_REQUESTED
        }
    }

    val statusResult = withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                val doc = db.collection("users").document(cleanEmail).get().awaitTask()
                if (doc.exists()) {
                    return@withTimeoutOrNull parseStatus(doc.data ?: emptyMap())
                }

                val qSnap = db.collection("users").whereEqualTo("email", cleanEmail).get().awaitTask()
                if (!qSnap.isEmpty) {
                    return@withTimeoutOrNull parseStatus(qSnap.documents.first().data ?: emptyMap())
                }
            } catch (_: Exception) {}
        }
        AdminStatus.NOT_REQUESTED
    }

    return statusResult ?: AdminStatus.NOT_REQUESTED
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

    fun itemFromDoc(doc: DocumentSnapshot): TeacherDirectoryItem? {
        val data = doc.data ?: return null
        val em = ((data["email"] as? String) ?: doc.id).trim().lowercase()
        if (em.isBlank()) return null
        return TeacherDirectoryItem(
            email = em,
            name = (data["name"] as? String)?.trim() ?: "",
            photoUrl = (data["photo_url"] as? String)?.ifBlank { null },
            phone = (data["phone"] as? String)?.trim() ?: "",
            contactEmail = (data["contact_email"] as? String)?.trim() ?: "",
            department = (data["department"] as? String)?.trim() ?: "",
            shift = (data["shift"] as? String)?.trim() ?: "",
            registeredAt = (data["registered_at"] as? Number)?.toLong() ?: 0L,
            updatedAt = (data["updated_at"] as? Number)?.toLong() ?: 0L,
        )
    }

    withTimeoutOrNull(8.seconds) {
        val instances = getFirestoreInstances()
        for ((db, dbLabel) in instances) {
            try {
                // Single source: 'users' documents with category TEACHER. The
                // teacher's full profile (department, shift, phone, ...) and
                // scheduling prefs live in the same document.
                val usersTeacherSnap = db.collection("users").whereEqualTo("category", "TEACHER").get().awaitTask()
                for (doc in usersTeacherSnap.documents) {
                    val item = itemFromDoc(doc) ?: continue
                    mergeIntoMap(item.email, item)
                }
            } catch (e: Exception) {
                Log.w(TAG, "[$dbLabel] Failed fetching teachers directory: ${e.message}")
            }
        }
    }

    return teacherMap.values
        .map { item ->
            item.copy(
                name = item.name.ifBlank { item.email.substringBefore("@") },
                contactEmail = item.contactEmail.ifBlank { item.email },
            )
        }
        .sortedWith(compareByDescending<TeacherDirectoryItem> { maxOf(it.updatedAt, it.registeredAt) }.thenBy { it.name.lowercase() })
}

actual suspend fun deleteTeacherFromDatabaseInFirestore(email: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    var anyAttemptSucceeded = false
    var lastError: Exception? = null

    val completed = withTimeoutOrNull(8.seconds) {
        val instances = getFirestoreInstances()
        for ((db, dbLabel) in instances) {
            try {
                try {
                    db.collection("teacher_credentials").document(cleanEmail).delete().awaitTask()
                } catch (_: Exception) {}
                // Delete the teacher's document from the single 'users'
                // collection (direct doc + email-matched docs).
                try {
                    val userDoc = db.collection("users").document(cleanEmail).get().awaitTask()
                    if (userDoc.exists()) {
                        val cat = (userDoc.getString("category") ?: userDoc.getString("role") ?: "").trim().uppercase()
                        if (cat.isBlank() || cat == "TEACHER") {
                            userDoc.reference.delete().awaitTask()
                        }
                    }
                } catch (_: Exception) {}
                try {
                    val matching = db.collection("users").whereEqualTo("email", cleanEmail).get().awaitTask()
                    for (doc in matching.documents) {
                        val cat = (doc.getString("category") ?: doc.getString("role") ?: "").trim().uppercase()
                        if (cat.isBlank() || cat == "TEACHER") {
                            doc.reference.delete().awaitTask()
                        }
                    }
                } catch (_: Exception) {}

                anyAttemptSucceeded = true
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "[$dbLabel] Failed deleting teacher $cleanEmail: ${e.message}")
            }
        }
        anyAttemptSucceeded
    }

    return if (completed == true || anyAttemptSucceeded) {
        Result.success(Unit)
    } else {
        Result.failure(lastError ?: Exception("Failed to delete teacher from Firestore"))
    }
}



actual suspend fun resolveRegisteredRoleFromFirestore(email: String): UserRole? {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return null

    return withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                val userDoc = db.collection("users").document(cleanEmail).get().awaitTask()
                if (userDoc.exists()) {
                    val data = userDoc.data
                    if (data != null) {
                        val cat = UserRole.fromRaw((data["category"] as? String))
                            ?: UserRole.fromRaw((data["role"] as? String))
                        if (cat != null) {
                            if (cat == UserRole.ADMIN) {
                                val st = (data["status"] as? String)?.trim()?.uppercase()
                                val enabled = (data["enabled"] as? Boolean) ?: true
                                if (!enabled || st != "APPROVED") {
                                    return@withTimeoutOrNull null
                                }
                            }
                            return@withTimeoutOrNull cat
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        null
    }
}
