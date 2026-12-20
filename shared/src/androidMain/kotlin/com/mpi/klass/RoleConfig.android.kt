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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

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

actual fun fetchLocalStudentProfile(email: String): StudentProfile? {
    if (email.isBlank()) return null
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE) ?: return null
    val cleanEmail = email.trim().lowercase()
    val localName = prefs.getString("${cleanEmail}_student_name", "")?.ifBlank { prefs.getString("${cleanEmail}_name", "") } ?: ""
    val localBio = prefs.getString("${cleanEmail}_student_bio", "") ?: ""
    val localPhoto = prefs.getString("${cleanEmail}_student_photo", "")?.ifBlank { prefs.getString("${cleanEmail}_photo", "")?.ifBlank { null } }
    val localCoverPhoto = prefs.getString("${cleanEmail}_student_cover_photo", "")?.ifBlank { null }
    val localComplete = prefs.getBoolean("${cleanEmail}_student_complete", false)
    val semester = prefs.getString("${cleanEmail}_student_semester", "") ?: ""
    val shift = prefs.getString("${cleanEmail}_student_shift", "") ?: ""
    val dept = prefs.getString("${cleanEmail}_student_department", "") ?: ""
    val section = prefs.getString("${cleanEmail}_student_section", "") ?: ""
    val phone = prefs.getString("${cleanEmail}_student_phone", "") ?: ""
    val blood = prefs.getString("${cleanEmail}_student_blood", "") ?: ""
    val address = prefs.getString("${cleanEmail}_student_address", "") ?: ""
    val roll = prefs.getString("${cleanEmail}_student_roll", "") ?: ""
    val father = prefs.getString("${cleanEmail}_student_father", "") ?: ""
    val mother = prefs.getString("${cleanEmail}_student_mother", "") ?: ""
    val dob = prefs.getString("${cleanEmail}_student_dob", "") ?: ""
    val religion = prefs.getString("${cleanEmail}_student_religion", "") ?: ""
    val gender = prefs.getString("${cleanEmail}_student_gender", "") ?: ""
    val marital = prefs.getString("${cleanEmail}_student_marital", "") ?: ""
    val contactEmail = prefs.getString("${cleanEmail}_student_contact_email", "") ?: ""
    val permAddr = prefs.getString("${cleanEmail}_student_permanent_address", "") ?: ""
    val reg = prefs.getString("${cleanEmail}_student_registration", "") ?: ""
    val privacyMap = decodeFieldPrivacyJson(prefs.getString("${cleanEmail}_student_field_privacy", null))

    if (!localComplete && localName.isBlank() && localBio.isBlank() && localPhoto.isNullOrBlank() && localCoverPhoto.isNullOrBlank() && phone.isBlank() && dept.isBlank() && roll.isBlank()) {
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

internal fun encodeFieldPrivacyJson(map: Map<String, ProfilePrivacy>): String {
    if (map.isEmpty()) return ""
    val obj = JSONObject()
    map.forEach { (k, v) ->
        if (k.isNotBlank()) obj.put(k.trim(), v.key)
    }
    return obj.toString()
}

internal fun decodeFieldPrivacyJson(raw: String?): Map<String, ProfilePrivacy> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val obj = JSONObject(raw)
        val out = linkedMapOf<String, ProfilePrivacy>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next().trim()
            if (k.isNotBlank()) {
                out[k] = ProfilePrivacy.fromKey(obj.optString(k))
            }
        }
        out
    } catch (_: Exception) {
        emptyMap()
    }
}

internal fun decodeFieldPrivacyMap(raw: Any?): Map<String, ProfilePrivacy> {
    val map = raw as? Map<*, *> ?: return emptyMap()
    val out = linkedMapOf<String, ProfilePrivacy>()
    map.forEach { (k, v) ->
        val key = (k as? String)?.trim()
        val valStr = v as? String
        if (!key.isNullOrBlank() && valStr != null) {
            out[key] = ProfilePrivacy.fromKey(valStr)
        }
    }
    return out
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

        val control = fetchSignInControlFromFirestore()
        if (!control.teacherSignInEnabled && !RoleConfig.isUserRegisteredForRole(cleanEmail, UserRole.TEACHER)) {
            return EmailPasswordLoginResult.Error(ErrorImageType.SIGN_IN_DISABLED)
        }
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

    actual suspend fun saveStudentProfileDataInFirestore(profile: StudentProfile): Result<Unit> {
    if (profile.email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = profile.email.trim().lowercase()
    val ctx = getAppContext()
    val prefs = ctx?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    val now = System.currentTimeMillis()
    val category = prefs?.getString("${cleanEmail}_category", "STUDENT")?.trim()?.uppercase()?.ifBlank { "STUDENT" } ?: "STUDENT"

    // 1. Save locally in SharedPreferences (never wipe existing photo or category with blank)
    val editor = prefs?.edit()
        ?.putString("${cleanEmail}_student_bio", profile.bio)
        ?.putString("${cleanEmail}_student_semester", profile.semester)
        ?.putString("${cleanEmail}_student_shift", profile.shift)
        ?.putString("${cleanEmail}_student_department", profile.department)
        ?.putString("${cleanEmail}_student_section", profile.section)
        ?.putString("${cleanEmail}_student_phone", profile.phone)
        ?.putString("${cleanEmail}_student_blood", profile.bloodGroup)
        ?.putString("${cleanEmail}_student_address", profile.address)
        ?.putString("${cleanEmail}_student_roll", profile.rollNumber)
        ?.putString("${cleanEmail}_student_father", profile.fatherName)
        ?.putString("${cleanEmail}_student_mother", profile.motherName)
        ?.putString("${cleanEmail}_student_dob", profile.dob)
        ?.putString("${cleanEmail}_student_religion", profile.religion)
        ?.putString("${cleanEmail}_student_gender", profile.gender)
        ?.putString("${cleanEmail}_student_marital", profile.maritalStatus)
        ?.putString("${cleanEmail}_student_contact_email", profile.contactEmail)
        ?.putString("${cleanEmail}_student_permanent_address", profile.permanentAddress)
        ?.putString("${cleanEmail}_student_registration", profile.registrationNumber)
        ?.putString("${cleanEmail}_student_field_privacy", encodeFieldPrivacyJson(profile.fieldPrivacy))
        ?.putBoolean("${cleanEmail}_student_complete", profile.profileSetupComplete)
        ?.putLong("${cleanEmail}_student_time", now)
    if (prefs?.contains("${cleanEmail}_category") != true) {
        editor?.putString("${cleanEmail}_category", category)
    }
    if (profile.name.isNotBlank()) {
        editor?.putString("${cleanEmail}_name", profile.name)
        editor?.putString("${cleanEmail}_student_name", profile.name)
    }
    if (!profile.photoUrl.isNullOrBlank()) {
        editor?.putString("${cleanEmail}_photo", profile.photoUrl)
        editor?.putString("${cleanEmail}_student_photo", profile.photoUrl)
    }
    if (!profile.coverPhotoUrl.isNullOrBlank()) {
        editor?.putString("${cleanEmail}_student_cover_photo", profile.coverPhotoUrl)
    }
    editor?.apply()

    // 2. Save in Firestore in the single 'users' collection (all profile fields
    // in one document, distinguished by the category field).
    val privacyFirestoreMap = profile.fieldPrivacy.entries.associate { it.key to it.value.key }
    val data = mutableMapOf<String, Any>(
        "email" to cleanEmail,
        "name" to profile.name,
        "bio" to profile.bio,
        "category" to category,
        "role" to category,
        "semester" to profile.semester,
        "shift" to profile.shift,
        "department" to profile.department,
        "section" to profile.section,
        "phone" to profile.phone,
        "blood_group" to profile.bloodGroup,
        "address" to profile.address,
        "roll_number" to profile.rollNumber,
        "father_name" to profile.fatherName,
        "mother_name" to profile.motherName,
        "dob" to profile.dob,
        "religion" to profile.religion,
        "gender" to profile.gender,
        "marital_status" to profile.maritalStatus,
        "contact_email" to profile.contactEmail,
        "permanent_address" to profile.permanentAddress,
        "registration_number" to profile.registrationNumber,
        "field_privacy" to privacyFirestoreMap,
        "profile_setup_complete" to profile.profileSetupComplete,
        "updated_at" to now,
    )
    if (!profile.photoUrl.isNullOrBlank()) {
        data["photo_url"] = profile.photoUrl
    }
    if (!profile.coverPhotoUrl.isNullOrBlank()) {
        data["cover_photo_url"] = profile.coverPhotoUrl
    }

    val resolvedCategory = prefs?.getString("${cleanEmail}_category", "")?.trim()?.uppercase()?.ifBlank { null }
        ?: resolveRegisteredRoleFromFirestore(cleanEmail)?.name
        ?: category
    data["category"] = resolvedCategory
    data["role"] = resolvedCategory

    val instances = getFirestoreInstances()
    if (instances.isEmpty()) {
        return Result.failure(Exception("Firestore not initialized"))
    }

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val hasFirebaseApp = ctx != null && runCatching { com.google.firebase.FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)
    if (resolvedCategory == UserRole.ADMIN.name && hasFirebaseApp && currentUser == null && isNetworkAvailable()) {
        return Result.failure(
            Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে Google Auth দিয়ে পুনরায় সাইন-ইন করুন।"),
        )
    }

    var firestoreSaved = false
    var lastError: Exception? = null

    for ((db, dbLabel) in instances) {
        val savedOnThisDb = withTimeoutOrNull(7.seconds) {
            try {
                db.collection("users").document(cleanEmail).set(data, SetOptions.merge()).awaitTask()
                true
            } catch (e: Exception) {
                lastError = e
                Log.e("StudentProfile", "[$dbLabel] Failed saving profile to firestore: ${e.message}")
                false
            }
        }
        if (savedOnThisDb == true) {
            FirestoreResolver.markWorkingDatabase(dbLabel)
            firestoreSaved = true
            break
        }
    }

    if (firestoreSaved) {
        return Result.success(Unit)
    }
    lastError?.let { err ->
        val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Firestore save failed"
        if (msg.contains("PERMISSION_DENIED", ignoreCase = true) && resolvedCategory == UserRole.ADMIN.name && currentUser == null) {
            return Result.failure(
                Exception("প্রোফাইল সংরক্ষণের অনুমতি পাওয়া যায়নি। Google Auth দিয়ে আবার সাইন-ইন করুন।"),
            )
        }
        return Result.failure(err)
    }
    return if (isNetworkAvailable()) {
        Result.failure(Exception("সার্ভারের সাথে সংযোগ করতে সময় বেশি লাগছে। ইন্টারনেট যাচাই করে আবার চেষ্টা করুন।"))
    } else {
        Result.success(Unit)
    }
}

actual suspend fun updateStudentAddressInFirestore(email: String, address: String): Result<Unit> {
    if (email.isBlank() || address.isBlank()) return Result.failure(Exception("Invalid address"))
    val cleanEmail = email.trim().lowercase()
    val cleanAddress = address.trim()
    val now = System.currentTimeMillis()
    val prefs = getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    prefs?.edit()
        ?.putString("${cleanEmail}_student_address", cleanAddress)
        ?.putLong("${cleanEmail}_student_time", now)
        ?.apply()

    val patch = mapOf<String, Any>(
        "address" to cleanAddress,
        "updated_at" to now,
    )
    withTimeoutOrNull(6.seconds) {
        for ((db, dbLabel) in getFirestoreInstances()) {
            try {
                db.collection("users").document(cleanEmail).set(patch, SetOptions.merge()).awaitTask()
            } catch (e: Exception) {
                Log.w("StudentProfile", "[$dbLabel] Address sync failed: ${e.message}")
            }
        }
    }
    return Result.success(Unit)
}

actual suspend fun fetchStudentProfileDataFromFirestore(email: String): StudentProfile? {
    if (email.isBlank()) return null
    val cleanEmail = email.trim().lowercase()
    val ctx = getAppContext()
    val prefs = ctx?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)

    // 1. Read local cache (never return early before checking Firestore, or returning users miss cloud sync)
    val localTime = prefs?.getLong("${cleanEmail}_student_time", 0L) ?: 0L
    val localComplete = prefs?.getBoolean("${cleanEmail}_student_complete", false) ?: false
    val localName = prefs?.getString("${cleanEmail}_student_name", "")?.ifBlank { prefs.getString("${cleanEmail}_name", "") } ?: ""
    val localBio = prefs?.getString("${cleanEmail}_student_bio", "") ?: ""
    val localPhoto = prefs?.getString("${cleanEmail}_student_photo", "")?.ifBlank { prefs.getString("${cleanEmail}_photo", "")?.ifBlank { null } }
    val localCoverPhoto = prefs?.getString("${cleanEmail}_student_cover_photo", "")?.ifBlank { null }
    val localProfile = StudentProfile(
        email = cleanEmail,
        name = localName,
        bio = localBio,
        photoUrl = localPhoto,
        coverPhotoUrl = localCoverPhoto,
        semester = prefs?.getString("${cleanEmail}_student_semester", "") ?: "",
        shift = prefs?.getString("${cleanEmail}_student_shift", "") ?: "",
        department = prefs?.getString("${cleanEmail}_student_department", "") ?: "",
        section = prefs?.getString("${cleanEmail}_student_section", "") ?: "",
        phone = prefs?.getString("${cleanEmail}_student_phone", "") ?: "",
        bloodGroup = prefs?.getString("${cleanEmail}_student_blood", "") ?: "",
        address = prefs?.getString("${cleanEmail}_student_address", "") ?: "",
        rollNumber = prefs?.getString("${cleanEmail}_student_roll", "") ?: "",
        fatherName = prefs?.getString("${cleanEmail}_student_father", "") ?: "",
        motherName = prefs?.getString("${cleanEmail}_student_mother", "") ?: "",
        dob = prefs?.getString("${cleanEmail}_student_dob", "") ?: "",
        religion = prefs?.getString("${cleanEmail}_student_religion", "") ?: "",
        gender = prefs?.getString("${cleanEmail}_student_gender", "") ?: "",
        maritalStatus = prefs?.getString("${cleanEmail}_student_marital", "") ?: "",
        contactEmail = prefs?.getString("${cleanEmail}_student_contact_email", "") ?: "",
        permanentAddress = prefs?.getString("${cleanEmail}_student_permanent_address", "") ?: "",
        registrationNumber = prefs?.getString("${cleanEmail}_student_registration", "") ?: "",
        profileSetupComplete = localComplete,
        fieldPrivacy = decodeFieldPrivacyJson(prefs?.getString("${cleanEmail}_student_field_privacy", null)),
    )

    // 2. Always attempt to fetch the latest document from the single 'users'
    // collection (the full profile lives there now).
    val remoteProfile = withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                val doc = db.collection("users").document(cleanEmail).get().awaitTask()
                if (doc.exists()) {
                    val d = doc.data ?: continue
                    val remoteUpdatedAt = (d["updated_at"] as? Number)?.toLong() ?: 0L
                    val remoteName = (d["name"] as? String) ?: ""
                    val remoteBio = (d["bio"] as? String) ?: ""
                    val remotePhoto = (d["photo_url"] as? String)?.ifBlank { null }
                    val remoteCoverPhoto = (d["cover_photo_url"] as? String)?.ifBlank { null }
                    val remoteSemester = (d["semester"] as? String) ?: ""
                    val remoteShift = (d["shift"] as? String) ?: ""
                    val remoteDepartment = (d["department"] as? String) ?: ""
                    val remoteSection = (d["section"] as? String) ?: ""
                    val remotePhone = (d["phone"] as? String) ?: ""
                    val remoteBlood = (d["blood_group"] as? String) ?: ""
                    val remoteAddress = (d["address"] as? String) ?: ""
                    val remoteRoll = (d["roll_number"] as? String) ?: ""
                    val remoteFather = (d["father_name"] as? String) ?: ""
                    val remoteMother = (d["mother_name"] as? String) ?: ""
                    val remoteDob = (d["dob"] as? String) ?: ""
                    val remoteReligion = (d["religion"] as? String) ?: ""
                    val remoteGender = (d["gender"] as? String) ?: ""
                    val remoteMarital = (d["marital_status"] as? String) ?: ""
                    val remoteContactEmail = (d["contact_email"] as? String) ?: ""
                    val remotePermAddress = (d["permanent_address"] as? String) ?: ""
                    val remoteReg = (d["registration_number"] as? String) ?: ""
                    val remoteComplete = (d["profile_setup_complete"] as? Boolean) ?: false
                    val remotePrivacy = decodeFieldPrivacyMap(d["field_privacy"])

                    val preferLocal = localTime > remoteUpdatedAt && localComplete
                    fun pick(remoteVal: String, localVal: String): String =
                        if (preferLocal) localVal.ifBlank { remoteVal } else remoteVal.ifBlank { localVal }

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
                        email = (d["email"] as? String)?.ifBlank { cleanEmail } ?: cleanEmail,
                        name = pick(remoteName, localProfile.name),
                        bio = pick(remoteBio, localProfile.bio),
                        photoUrl = mergedPhoto,
                        coverPhotoUrl = mergedCoverPhoto,
                        semester = pick(remoteSemester, localProfile.semester),
                        shift = pick(remoteShift, localProfile.shift),
                        department = pick(remoteDepartment, localProfile.department),
                        section = pick(remoteSection, localProfile.section),
                        phone = pick(remotePhone, localProfile.phone),
                        bloodGroup = pick(remoteBlood, localProfile.bloodGroup),
                        address = pick(remoteAddress, localProfile.address),
                        rollNumber = pick(remoteRoll, localProfile.rollNumber),
                        fatherName = pick(remoteFather, localProfile.fatherName),
                        motherName = pick(remoteMother, localProfile.motherName),
                        dob = pick(remoteDob, localProfile.dob),
                        religion = pick(remoteReligion, localProfile.religion),
                        gender = pick(remoteGender, localProfile.gender),
                        maritalStatus = pick(remoteMarital, localProfile.maritalStatus),
                        contactEmail = pick(remoteContactEmail, localProfile.contactEmail),
                        permanentAddress = pick(remotePermAddress, localProfile.permanentAddress),
                        registrationNumber = pick(remoteReg, localProfile.registrationNumber),
                        profileSetupComplete = remoteComplete || localComplete,
                        fieldPrivacy = mergedPrivacy,
                    )

                    // Update local cache with merged authoritative data
                    val cacheEditor = prefs?.edit()
                        ?.putString("${cleanEmail}_student_bio", merged.bio)
                        ?.putString("${cleanEmail}_student_semester", merged.semester)
                        ?.putString("${cleanEmail}_student_shift", merged.shift)
                        ?.putString("${cleanEmail}_student_department", merged.department)
                        ?.putString("${cleanEmail}_student_section", merged.section)
                        ?.putString("${cleanEmail}_student_phone", merged.phone)
                        ?.putString("${cleanEmail}_student_blood", merged.bloodGroup)
                        ?.putString("${cleanEmail}_student_address", merged.address)
                        ?.putString("${cleanEmail}_student_roll", merged.rollNumber)
                        ?.putString("${cleanEmail}_student_father", merged.fatherName)
                        ?.putString("${cleanEmail}_student_mother", merged.motherName)
                        ?.putString("${cleanEmail}_student_dob", merged.dob)
                        ?.putString("${cleanEmail}_student_religion", merged.religion)
                        ?.putString("${cleanEmail}_student_gender", merged.gender)
                        ?.putString("${cleanEmail}_student_marital", merged.maritalStatus)
                        ?.putString("${cleanEmail}_student_contact_email", merged.contactEmail)
                        ?.putString("${cleanEmail}_student_permanent_address", merged.permanentAddress)
                        ?.putString("${cleanEmail}_student_registration", merged.registrationNumber)
                        ?.putString("${cleanEmail}_student_field_privacy", encodeFieldPrivacyJson(merged.fieldPrivacy))
                        ?.putBoolean("${cleanEmail}_student_complete", merged.profileSetupComplete)
                        ?.putLong("${cleanEmail}_student_time", maxOf(localTime, remoteUpdatedAt))
                    if (merged.name.isNotBlank()) {
                        cacheEditor?.putString("${cleanEmail}_name", merged.name)
                        cacheEditor?.putString("${cleanEmail}_student_name", merged.name)
                    }
                    if (!merged.photoUrl.isNullOrBlank()) {
                        cacheEditor?.putString("${cleanEmail}_photo", merged.photoUrl)
                        cacheEditor?.putString("${cleanEmail}_student_photo", merged.photoUrl)
                    }
                    if (!merged.coverPhotoUrl.isNullOrBlank()) {
                        cacheEditor?.putString("${cleanEmail}_student_cover_photo", merged.coverPhotoUrl)
                    }
                    cacheEditor?.apply()
                    return@withTimeoutOrNull merged
                }
            } catch (e: Exception) {
                Log.w("StudentProfile", "Firestore profile fetch exception: ${e.message}")
            }
        }
        null
    }

    if (remoteProfile != null) return remoteProfile

    val hasAnyLocal = localComplete || localProfile.semester.isNotBlank() || localProfile.department.isNotBlank() ||
        localProfile.rollNumber.isNotBlank() || localProfile.fatherName.isNotBlank() ||
        localProfile.registrationNumber.isNotBlank() || localProfile.phone.isNotBlank() ||
        localProfile.address.isNotBlank() || !localPhoto.isNullOrBlank() || !localCoverPhoto.isNullOrBlank() || localName.isNotBlank()
    if (hasAnyLocal) return localProfile

    val basicUser = fetchLocalProfile(cleanEmail)
    return StudentProfile(email = cleanEmail, name = basicUser?.name ?: "", photoUrl = basicUser?.photoUrl)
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

actual suspend fun fetchSignInControlFromFirestore(): SignInControlConfig {
    return withTimeoutOrNull(4.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                val doc = db.collection("config").document("signin_control").get().awaitTask()
                if (doc.exists()) {
                    val data = doc.data
                    if (data != null) {
                        return@withTimeoutOrNull SignInControlConfig(
                            adminSignInEnabled = data["adminSignInEnabled"] as? Boolean ?: true,
                            teacherSignInEnabled = data["teacherSignInEnabled"] as? Boolean ?: true,
                            studentSignInEnabled = data["studentSignInEnabled"] as? Boolean ?: true,
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        SignInControlConfig()
    } ?: SignInControlConfig()
}

actual suspend fun saveSignInControlInFirestore(config: SignInControlConfig): Result<Unit> {
    val instances = getFirestoreInstances()
    val data = mapOf(
        "adminSignInEnabled" to config.adminSignInEnabled,
        "teacherSignInEnabled" to config.teacherSignInEnabled,
        "studentSignInEnabled" to config.studentSignInEnabled,
        "updatedAt" to System.currentTimeMillis()
    )
    withTimeoutOrNull(4.seconds) {
        for ((db, _) in instances) {
            try {
                db.collection("config").document("signin_control").set(data, SetOptions.merge()).awaitTask()
            } catch (_: Exception) {}
        }
    }
    return Result.success(Unit)
}

actual suspend fun fetchAppUpdateConfigFromFirestore(): AppUpdateConfig {
    return withTimeoutOrNull(5.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                val doc = db.collection("config").document("app_update").get().awaitTask()
                if (doc.exists()) {
                    val data = doc.data ?: continue
                    val version = (data["latest_version"] as? String
                        ?: data["version"] as? String
                        ?: data["versionName"] as? String
                        ?: data["tag"] as? String
                        ?: data["tag_name"] as? String).orEmpty().trim()
                    val apkUrl = (data["apk_url"] as? String
                        ?: data["download_url"] as? String
                        ?: data["apkUrl"] as? String
                        ?: data["downloadUrl"] as? String).orEmpty().trim()
                    return@withTimeoutOrNull AppUpdateConfig(
                        enabled = data["enabled"] as? Boolean ?: true,
                        latestVersion = version,
                        apkUrl = apkUrl,
                        notes = (data["notes"] as? String).orEmpty().trim(),
                        force = data["force"] as? Boolean ?: false,
                        updatedAt = (data["updated_at"] as? Number)?.toLong() ?: 0L,
                    )
                }
            } catch (_: Exception) {}
        }
        AppUpdateConfig()
    } ?: AppUpdateConfig()
}

actual suspend fun saveAppUpdateConfigInFirestore(config: AppUpdateConfig): Result<Unit> {
    val instances = getFirestoreInstances()
    val normalizedVersion = config.latestVersion.trim().removePrefix("v").removePrefix("V").trim()
    val normalizedApkUrl = KlassUpdateUtils.normalizeApkDownloadUrl(config.apkUrl)
    val now = System.currentTimeMillis()
    val data = mapOf(
        "enabled" to config.enabled,
        "latest_version" to normalizedVersion,
        "version" to normalizedVersion,
        "apk_url" to normalizedApkUrl,
        "notes" to config.notes.trim(),
        "force" to config.force,
        "updated_at" to now,
    )
    var savedAny = false
    var lastError: Throwable? = null
    withTimeoutOrNull(8.seconds) {
        for ((db, label) in instances) {
            try {
                db.collection("config").document("app_update").set(data, SetOptions.merge()).awaitTask()
                FirestoreResolver.markWorkingDatabase(label)
                savedAny = true
            } catch (e: Exception) {
                lastError = e
            }
        }
    }
    return if (savedAny) {
        Result.success(Unit)
    } else {
        Result.failure(lastError ?: Exception("Could not save app_update config to Firestore"))
    }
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

actual suspend fun fetchPendingAdminRequestsFromFirestore(): List<AdminRequestItem> {
    val list = mutableListOf<AdminRequestItem>()
    val currentAuthEmail = try {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email?.trim()?.lowercase()
    } catch (_: Exception) { null }

    withTimeoutOrNull(5.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                // Pending admin requests are 'users' docs with status PENDING.
                val snap = db.collection("users").whereEqualTo("status", "PENDING").get().awaitTask()
                for (doc in snap.documents) {
                    val em = (doc.getString("email") ?: doc.id).trim().lowercase()
                    val st = doc.getString("status")?.uppercase()

                    // Skip current admin user and primary admin and non-pending accounts
                    if (em.isBlank() || em == currentAuthEmail || em == PRIMARY_ADMIN_EMAIL || st != "PENDING") {
                        continue
                    }

                    if (list.none { it.email == em }) {
                        list.add(
                            AdminRequestItem(
                                email = em,
                                name = doc.getString("name") ?: em.substringBefore("@"),
                                photoUrl = doc.getString("photo_url")?.ifBlank { null },
                                status = "PENDING",
                                requestedAt = doc.getLong("requested_at") ?: System.currentTimeMillis(),
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
        }
    }
    return list
}

actual suspend fun updateAdminRequestStatusInFirestore(email: String, newStatus: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val now = System.currentTimeMillis()
    val status = newStatus.uppercase()
    val data = mutableMapOf<String, Any>(
        "status" to status,
        "updated_at" to now,
    )
    // Approving a request makes the user an admin in the single collection.
    if (status == "APPROVED") {
        data["category"] = "ADMIN"
        data["role"] = "ADMIN"
    }

    withTimeoutOrNull(4.seconds) {
        val instances = getFirestoreInstances()
        for ((db, _) in instances) {
            try {
                db.collection("users").document(cleanEmail).set(data, SetOptions.merge()).awaitTask()
            } catch (_: Exception) {}
        }
    }
    return Result.success(Unit)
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
                bloodGroup = incoming.bloodGroup.ifBlank { existing.bloodGroup },
                gender = incoming.gender.ifBlank { existing.gender },
                address = incoming.address.ifBlank { existing.address },
                permanentAddress = incoming.permanentAddress.ifBlank { existing.permanentAddress },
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
            bloodGroup = (data["blood_group"] as? String)?.trim() ?: "",
            gender = (data["gender"] as? String)?.trim() ?: "",
            address = (data["address"] as? String)?.trim() ?: "",
            permanentAddress = (data["permanent_address"] as? String)?.trim() ?: "",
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

private const val BOOKS_CACHE_PREFS = "klass_books_cache"
private const val BOOKS_CACHE_KEY = "books_json"
private const val BTEB_SEED_FLAG_KEY = "bteb_2022_v1_seeded"
private val booksSeedMutex = Mutex()
private var booksSeedVerifiedThisSession = false

private val booksSortComparator = compareByDescending<LibraryBook> {
    maxOf(it.updatedAt, it.createdAt)
}.thenBy {
    it.subjectCode.trim()
}.thenBy {
    it.title.lowercase()
}

private fun bookToFirestoreMap(book: LibraryBook): Map<String, Any> = mapOf(
    "id" to book.id,
    "title" to book.title,
    "subject_code" to book.subjectCode,
    "department_semesters" to book.departmentSemesters,
    "theory_classes_per_week" to book.theoryClassesPerWeek,
    "practical_classes_per_week" to book.practicalClassesPerWeek,
    "practical_block_periods" to book.practicalBlockPeriods,
    "lab_specialty" to book.labSpecialty,
    "credit" to book.credit,
    "department_credits" to book.departmentCredits,
    "created_at" to book.createdAt,
    "updated_at" to book.updatedAt,
)

private fun readLocalBooksCache(): List<LibraryBook> {
    val prefs = getAppContext()?.getSharedPreferences(BOOKS_CACHE_PREFS, Context.MODE_PRIVATE) ?: return emptyList()
    val raw = prefs.getString(BOOKS_CACHE_KEY, null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        val result = mutableListOf<LibraryBook>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val deptSemMap = linkedMapOf<String, List<String>>()
            val deptObj = obj.optJSONObject("department_semesters")
            if (deptObj != null) {
                val keys = deptObj.keys()
                while (keys.hasNext()) {
                    val deptKey = keys.next()
                    val semArr = deptObj.optJSONArray(deptKey) ?: continue
                    val sems = mutableListOf<String>()
                    for (j in 0 until semArr.length()) {
                        val s = semArr.optString(j).trim()
                        if (s.isNotBlank()) sems.add(s)
                    }
                    if (sems.isNotEmpty()) {
                        deptSemMap[deptKey] = sems
                    }
                }
            }
            result.add(
                LibraryBook(
                    id = id,
                    title = obj.optString("title"),
                    subjectCode = obj.optString("subject_code"),
                    departmentSemesters = deptSemMap,
                    theoryClassesPerWeek = obj.optInt("theory_classes_per_week", 0),
                    practicalClassesPerWeek = obj.optInt("practical_classes_per_week", 0),
                    practicalBlockPeriods = obj.optInt("practical_block_periods", 0),
                    labSpecialty = obj.optString("lab_specialty"),
                    credit = obj.optString("credit"),
                    departmentCredits = obj.optJSONObject("department_credits")?.let { dc ->
                        dc.keys().asSequence().associateWith { dc.optString(it) }
                    } ?: emptyMap(),
                    createdAt = obj.optLong("created_at", 0L),
                    updatedAt = obj.optLong("updated_at", 0L),
                )
            )
        }
        result.sortedWith(booksSortComparator)
    } catch (_: Exception) {
        emptyList()
    }
}

private fun writeLocalBooksCache(books: List<LibraryBook>) {
    val prefs = getAppContext()?.getSharedPreferences(BOOKS_CACHE_PREFS, Context.MODE_PRIVATE) ?: return
    try {
        val arr = JSONArray()
        for (book in books) {
            val obj = JSONObject()
            obj.put("id", book.id)
            obj.put("title", book.title)
            obj.put("subject_code", book.subjectCode)
            val deptObj = JSONObject()
            for ((dept, sems) in book.departmentSemesters) {
                val semArr = JSONArray()
                for (sem in sems) {
                    semArr.put(sem)
                }
                deptObj.put(dept, semArr)
            }
            obj.put("department_semesters", deptObj)
            obj.put("theory_classes_per_week", book.theoryClassesPerWeek)
            obj.put("practical_classes_per_week", book.practicalClassesPerWeek)
            obj.put("practical_block_periods", book.practicalBlockPeriods)
            obj.put("lab_specialty", book.labSpecialty)
            obj.put("credit", book.credit)
            obj.put("department_credits", JSONObject(book.departmentCredits))
            obj.put("created_at", book.createdAt)
            obj.put("updated_at", book.updatedAt)
            arr.put(obj)
        }
        prefs.edit().putString(BOOKS_CACHE_KEY, arr.toString()).apply()
    } catch (_: Exception) {}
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
        val merged = existing.values.sortedWith(booksSortComparator)
        writeLocalBooksCache(merged)
    }
}

actual suspend fun seedBtebLibraryBooksInFirestore(forceReseed: Boolean): Result<Int> {
    return booksSeedMutex.withLock {
        val prefs = getAppContext()?.getSharedPreferences(BOOKS_CACHE_PREFS, Context.MODE_PRIVATE)
        val isAuthenticated = try {
            FirebaseAuth.getInstance().currentUser != null
        } catch (_: Exception) {
            false
        }

        if (!isAuthenticated) {
            mergeBtebCatalogIntoLocalCache()
            return@withLock Result.failure(Exception("Firebase user not signed in"))
        }

        val catalogBooks = BtebBooksCatalog.books
        val instances = getFirestoreInstances()
        if (instances.isEmpty()) {
            mergeBtebCatalogIntoLocalCache()
            return@withLock Result.failure(Exception("No Firestore instances available"))
        }

        var seededOrVerifiedDbs = 0
        var lastError: Exception? = null

        for ((db, dbLabel) in instances) {
            try {
                val markerRef = db.collection("config").document(BtebBooksCatalog.SEED_VERSION_DOC)
                val markerDoc = withTimeoutOrNull(6.seconds) { markerRef.get().awaitTask() }
                val markerExists = markerDoc != null && markerDoc.exists()
                val markerCount = markerDoc?.getLong("count") ?: 0L
                val alreadySeeded = markerExists &&
                    markerDoc.getBoolean("seeded") == true &&
                    markerCount >= catalogBooks.size
                if (!forceReseed && alreadySeeded) {
                    seededOrVerifiedDbs++
                    continue
                }

                // When not force-reseeding, inspect existing doc IDs so non-admin users only create
                // missing bteb_* documents (Firestore rules allow create for bteb_*, update is admin-only).
                val booksToWrite = if (forceReseed) {
                    catalogBooks
                } else {
                    val existingIds = withTimeoutOrNull(8.seconds) {
                        db.collection("books").get().awaitTask().documents.map { it.id }.toSet()
                    } ?: emptySet()
                    catalogBooks.filter { it.id !in existingIds }
                }

                var batchWriteOk = true
                if (booksToWrite.isNotEmpty()) {
                    val chunks = booksToWrite.chunked(450)
                    for (chunk in chunks) {
                        val batch = db.batch()
                        for (book in chunk) {
                            val docRef = db.collection("books").document(book.id)
                            if (forceReseed) {
                                batch.set(docRef, bookToFirestoreMap(book), SetOptions.merge())
                            } else {
                                batch.set(docRef, bookToFirestoreMap(book))
                            }
                        }
                        val committed = withTimeoutOrNull(14.seconds) {
                            batch.commit().awaitTask()
                            true
                        } ?: false
                        if (!committed) {
                            batchWriteOk = false
                            break
                        }
                    }
                }

                if (batchWriteOk) {
                    val markerData = mapOf(
                        "seeded" to true,
                        "count" to catalogBooks.size,
                        "source" to "bteb.gov.bd",
                        "probidhan" to "2022",
                        "seeded_at" to System.currentTimeMillis(),
                    )
                    if (!markerExists) {
                        withTimeoutOrNull(6.seconds) {
                            runCatching { markerRef.set(markerData).awaitTask() }
                        }
                    } else if (forceReseed || markerCount < catalogBooks.size) {
                        withTimeoutOrNull(6.seconds) {
                            runCatching { markerRef.set(markerData, SetOptions.merge()).awaitTask() }
                        }
                    }
                    seededOrVerifiedDbs++
                }
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "[$dbLabel] BTEB books seeding failed: ${e.message}")
            }
        }

        if (seededOrVerifiedDbs > 0) {
            mergeBtebCatalogIntoLocalCache()
            prefs?.edit()?.putBoolean(BTEB_SEED_FLAG_KEY, true)?.apply()
            booksSeedVerifiedThisSession = true
            Result.success(catalogBooks.size)
        } else {
            mergeBtebCatalogIntoLocalCache()
            Result.failure(lastError ?: Exception("Failed to seed BTEB books in Firestore"))
        }
    }
}

actual suspend fun fetchLibraryBooksFromFirestore(): List<LibraryBook> {
    val prefs = getAppContext()?.getSharedPreferences(BOOKS_CACHE_PREFS, Context.MODE_PRIVATE)
    val localSeedFlag = prefs?.getBoolean(BTEB_SEED_FLAG_KEY, false) ?: false
    val isAuthenticated = try {
        FirebaseAuth.getInstance().currentUser != null
    } catch (_: Exception) {
        false
    }

    if (isAuthenticated && (!localSeedFlag || !booksSeedVerifiedThisSession)) {
        seedBtebLibraryBooksInFirestore(forceReseed = false)
    }

    val bookMap = linkedMapOf<String, LibraryBook>()
    var fetchedAnyDbSuccessfully = false
    var serverSeedComplete = false

    withTimeoutOrNull(12.seconds) {
        val instances = getFirestoreInstances()
        for ((db, dbLabel) in instances) {
            try {
                val markerDoc = runCatching {
                    db.collection("config").document(BtebBooksCatalog.SEED_VERSION_DOC).get().awaitTask()
                }.getOrNull()
                if (markerDoc != null &&
                    markerDoc.exists() &&
                    markerDoc.getBoolean("seeded") == true &&
                    (markerDoc.getLong("count") ?: 0L) >= BtebBooksCatalog.books.size
                ) {
                    serverSeedComplete = true
                }

                val snap = db.collection("books").get().awaitTask()
                fetchedAnyDbSuccessfully = true
                for (doc in snap.documents) {
                    val data = doc.data ?: continue
                    val id = ((data["id"] as? String)?.takeIf { it.isNotBlank() } ?: doc.id).trim()
                    if (id.isBlank()) continue

                    val deptSemMap = linkedMapOf<String, List<String>>()
                    val rawMap = data["department_semesters"] as? Map<*, *>
                    if (rawMap != null) {
                        for ((k, v) in rawMap) {
                            val deptKey = (k as? String)?.trim() ?: continue
                            val rawList = v as? List<*> ?: continue
                            val sems = rawList.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
                            if (sems.isNotEmpty()) {
                                deptSemMap[deptKey] = sems
                            }
                        }
                    }

                    val incoming = LibraryBook(
                        id = id,
                        title = (data["title"] as? String)?.trim() ?: "",
                        subjectCode = (data["subject_code"] as? String)?.trim() ?: "",
                        departmentSemesters = deptSemMap,
                        theoryClassesPerWeek = (data["theory_classes_per_week"] as? Number)?.toInt() ?: 0,
                        practicalClassesPerWeek = (data["practical_classes_per_week"] as? Number)?.toInt() ?: 0,
                        practicalBlockPeriods = (data["practical_block_periods"] as? Number)?.toInt() ?: 0,
                        labSpecialty = (data["lab_specialty"] as? String)?.trim() ?: "",
                        departmentCredits = (data["department_credits"] as? Map<*, *>)?.entries
                            ?.mapNotNull { (k, v) ->
                                val dept = (k as? String)?.trim().orEmpty()
                                val cr = (v as? String)?.trim().orEmpty()
                                if (dept.isNotBlank() && cr.isNotBlank()) dept to cr else null
                            }?.toMap() ?: emptyMap(),
                        credit = (data["credit"] as? String)?.trim() ?: ((data["credit"] as? Number)?.toString() ?: ""),
                        createdAt = (data["created_at"] as? Number)?.toLong() ?: 0L,
                        updatedAt = (data["updated_at"] as? Number)?.toLong() ?: 0L,
                    )

                    val existing = bookMap[id]
                    if (existing == null || incoming.updatedAt >= existing.updatedAt) {
                        bookMap[id] = incoming
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "[$dbLabel] Failed fetching books library: ${e.message}")
            }
        }
    }

    if (fetchedAnyDbSuccessfully) {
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
    val now = System.currentTimeMillis()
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
    if (existingIdx >= 0) {
        currentCache[existingIdx] = cleanBook
    } else {
        currentCache.add(0, cleanBook)
    }
    writeLocalBooksCache(currentCache.sortedWith(booksSortComparator))

    val data = bookToFirestoreMap(cleanBook)

    var anySucceeded = false
    var lastError: Exception? = null
    withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, dbLabel) in instances) {
            try {
                db.collection("books").document(bookId).set(data, SetOptions.merge()).awaitTask()
                anySucceeded = true
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "[$dbLabel] Failed saving book $bookId: ${e.message}")
            }
        }
    }

    return if (anySucceeded) {
        Result.success(Unit)
    } else {
        Result.failure(lastError ?: Exception("Failed to save book to Firestore"))
    }
}

actual suspend fun deleteLibraryBookFromFirestore(bookId: String): Result<Unit> {
    val cleanId = bookId.trim()
    if (cleanId.isBlank()) return Result.failure(Exception("Invalid book ID"))

    val updatedCache = readLocalBooksCache().filterNot { it.id == cleanId }
    writeLocalBooksCache(updatedCache)

    var anySucceeded = false
    var lastError: Exception? = null
    withTimeoutOrNull(6.seconds) {
        val instances = getFirestoreInstances()
        for ((db, dbLabel) in instances) {
            try {
                db.collection("books").document(cleanId).delete().awaitTask()
                anySucceeded = true
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "[$dbLabel] Failed deleting book $cleanId: ${e.message}")
            }
        }
    }

    return if (anySucceeded) {
        Result.success(Unit)
    } else {
        Result.failure(lastError ?: Exception("Failed to delete book from Firestore"))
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
