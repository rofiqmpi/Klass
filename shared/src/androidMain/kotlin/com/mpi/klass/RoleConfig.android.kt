package com.mpi.klass

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserProfileChangeRequest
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

// ─── Firebase Auth (teacher email/password) ────────────────────────────────
// Teachers authenticate with Firebase Auth only. There is no client-side
// password hash and no /teacher_credentials access any more: Firestore
// rules deny that legacy collection to every client, and any documents
// left in it must be deleted from the Firebase console.
//
// Sign-up creates the Firebase Auth account and sends a verification
// email. The /users/{email} teacher document is created on the first
// verified sign-in (rules require a verified owner + registration
// toggle on), so an unverified sign-up cannot squat a teacher record
// for an email the person does not own. Existing legacy teachers (a
// TEACHER document but no Auth account) migrate by signing up with the
// same email, verifying it, then signing in.

private fun clearLegacyPasswordPrefs(cleanEmail: String) {
    // One-time cleanup of the removed local password-hash keys.
    getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
        ?.edit()
        ?.remove("${cleanEmail}_pw_salt")
        ?.remove("${cleanEmail}_pw_hash")
        ?.remove("${cleanEmail}_pw_algo")
        ?.remove("${cleanEmail}_has_pw")
        ?.remove("${cleanEmail}_pw_fail_count")
        ?.remove("${cleanEmail}_pw_lock_until")
        ?.apply()
}

private fun firebaseAuthErrorMessage(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    return when (code) {
        "ERROR_EMAIL_ALREADY_IN_USE" ->
            "এই ইমেইল দিয়ে ইতোমধ্যেই অ্যাকাউন্ট রয়েছে। দয়া করে সাইন ইন করুন; ইমেইল যাচাই না হয়ে থাকলে ইনবক্সের যাচাই লিংকে ক্লিক করুন।"
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_EMAIL" ->
            "ইমেইল অথবা পাসওয়ার্ড সঠিক নয়। পুরনো শিক্ষক অ্যাকাউন্ট হলে একই ইমেইলে সাইন আপ করে ইমেইল যাচাই করে তারপর সাইন ইন করুন।"
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "ইমেইল/পাসওয়ার্ড সাইন-ইন এখনো চালু করা হয়নি। এডমিনকে Firebase Console-এ Email/Password provider চালু করতে বলুন।"
        "ERROR_TOO_MANY_REQUESTS" ->
            "অনেকবার চেষ্টা করা হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।"
        "ERROR_WEAK_PASSWORD" ->
            "পাসওয়ার্ডটি যথেষ্ট শক্তিশালী নয়। শক্তিশালী পাসওয়ার্ড দিন।"
        "ERROR_REQUIRES_RECENT_LOGIN" ->
            "নিরাপত্তার জন্য আবার সাইন ইন করে চেষ্টা করুন।"
        "ERROR_USER_DISABLED" ->
            "এই অ্যাকাউন্টটি বন্ধ করা হয়েছে। এডমিনের সাথে যোগাযোগ করুন।"
        else -> e.localizedMessage ?: "সাইন-ইন করা যায়নি। আবার চেষ্টা করুন।"
    }
}

private fun currentAuthUserFor(cleanEmail: String) =
    runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        ?.takeIf { it.email?.trim()?.lowercase() == cleanEmail }

actual suspend fun setOrUpdateLoginPassword(
    email: String,
    newPassword: String,
    currentPassword: String?,
): Result<Unit> {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return Result.failure(Exception("সঠিক ইমেইল পাওয়া যায়নি"))

    val validationErr = validateLoginPassword(newPassword, email = cleanEmail)
    if (validationErr != null) return Result.failure(Exception(validationErr))

    val user = currentAuthUserFor(cleanEmail)
        ?: return Result.failure(Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে আবার সাইন-ইন করুন।"))
    if (!user.isEmailVerified) {
        return Result.failure(Exception("আগে ইমেইল যাচাই সম্পন্ন করুন।"))
    }
    val hasPasswordProvider = user.providerData.any { it.providerId == "password" }
    if (!hasPasswordProvider) {
        return Result.failure(
            Exception("এই অ্যাকাউন্টে পাসওয়ার্ড সেট করা যাবে না। ইমেইল/পাসওয়ার্ড দিয়ে সাইন ইন করা শিক্ষক অ্যাকাউন্ট ব্যবহার করুন।")
        )
    }
    if (currentPassword.isNullOrBlank()) {
        return Result.failure(Exception("বর্তমান পাসওয়ার্ডটি লিখুন"))
    }
    if (currentPassword == newPassword) {
        return Result.failure(Exception("নতুন পাসওয়ার্ডটি বর্তমান পাসওয়ার্ড থেকে ভিন্ন হতে হবে"))
    }
    return try {
        val credential = EmailAuthProvider.getCredential(cleanEmail, currentPassword)
        user.reauthenticate(credential).awaitTask()
        user.updatePassword(newPassword).awaitTask()
        clearLegacyPasswordPrefs(cleanEmail)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(Exception(firebaseAuthErrorMessage(e)))
    }
}

actual suspend fun checkHasLoginPassword(email: String): Boolean {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank()) return false
    val user = currentAuthUserFor(cleanEmail) ?: return false
    return user.providerData.any { it.providerId == "password" }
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

    // Registration gate (sign-up only; login is always open). Firestore
    // rules enforce the same toggle when the teacher document is
    // created on first verified sign-in.
    val control = fetchRegistrationControlFromFirestore()
    if (!control.teacherRegistrationEnabled) {
        return EmailPasswordLoginResult.Error(ErrorImageType.SIGN_IN_DISABLED)
    }

    val auth = FirebaseAuth.getInstance()
    return try {
        val result = auth.createUserWithEmailAndPassword(cleanEmail, password).awaitTask()
        val user = result.user
        if (user == null) {
            return EmailPasswordLoginResult.Error(
                ErrorImageType.GENERAL_ERROR,
                "অ্যাকাউন্ট তৈরি করা যায়নি। আবার চেষ্টা করুন।",
            )
        }
        runCatching {
            user.updateProfile(
                UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
            ).awaitTask()
        }
        user.sendEmailVerification().awaitTask()
        clearLegacyPasswordPrefs(cleanEmail)
        auth.signOut()
        EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "অ্যাকাউন্ট তৈরি হয়েছে। $cleanEmail ঠিকানায় যাচাই (verification) ইমেইল পাঠানো হয়েছে। " +
                "ইনবক্স থেকে লিংকে ক্লিক করে ইমেইল যাচাই করুন, তারপর সাইন ইন করুন।",
        )
    } catch (e: Exception) {
        runCatching { auth.signOut() }
        EmailPasswordLoginResult.Error(ErrorImageType.GENERAL_ERROR, firebaseAuthErrorMessage(e))
    }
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
    if (!isNetworkAvailable()) {
        return EmailPasswordLoginResult.Error(ErrorImageType.NO_INTERNET)
    }

    val auth = FirebaseAuth.getInstance()
    val user = try {
        auth.signInWithEmailAndPassword(cleanEmail, password).awaitTask().user
    } catch (e: Exception) {
        return EmailPasswordLoginResult.Error(ErrorImageType.GENERAL_ERROR, firebaseAuthErrorMessage(e))
    } ?: return EmailPasswordLoginResult.Error(
        ErrorImageType.GENERAL_ERROR,
        "সাইন-ইন করা যায়নি। আবার চেষ্টা করুন।",
    )

    runCatching { user.reload().awaitTask() }
    if (!user.isEmailVerified) {
        runCatching { user.sendEmailVerification().awaitTask() }
        auth.signOut()
        return EmailPasswordLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "ইমেইল যাচাই সম্পন্ন হয়নি। $cleanEmail ঠিকানায় যাচাই লিংক আবার পাঠানো হয়েছে; " +
                "লিংকে ক্লিক করে তারপর সাইন ইন করুন।",
        )
    }

    // Verified owner: read own /users document (rules allow owner get).
    var existing = fetchUserFromFirestore(cleanEmail)
    if (existing == null) {
        // First verified sign-in after sign-up: create the teacher
        // document. Rules re-check the registration toggle, so a
        // sign-up finished after registration closed cannot create it.
        val control = fetchRegistrationControlFromFirestore()
        if (!control.teacherRegistrationEnabled) {
            auth.signOut()
            return EmailPasswordLoginResult.Error(ErrorImageType.SIGN_IN_DISABLED)
        }
        val now = System.currentTimeMillis()
        val payload = mapOf<String, Any>(
            "email" to cleanEmail,
            "name" to (user.displayName?.trim()?.ifBlank { null } ?: cleanEmail.substringBefore("@")),
            "provider" to "teacher_account",
            "category" to UserRole.TEACHER.name,
            "role" to UserRole.TEACHER.name,
            "uid" to user.uid,
            "registered_at" to now,
            "updated_at" to now,
        )
        var created = false
        var createErr: Exception? = null
        for ((db, dbLabel) in getFirestoreInstances()) {
            val ok = withTimeoutOrNull(7.seconds) {
                try {
                    db.collection("users").document(cleanEmail).set(payload).awaitTask()
                    true
                } catch (e: Exception) {
                    createErr = e
                    Log.w(TAG, "[$dbLabel] Teacher document create failed: ${e.message}")
                    false
                }
            }
            if (ok == true) {
                FirestoreResolver.markWorkingDatabase(dbLabel)
                created = true
                break
            }
        }
        if (!created) {
            auth.signOut()
            return EmailPasswordLoginResult.Error(
                ErrorImageType.GENERAL_ERROR,
                createErr?.localizedMessage ?: "শিক্ষক অ্যাকাউন্ট তৈরি করা যায়নি। আবার চেষ্টা করুন।",
            )
        }
        existing = fetchUserFromFirestore(cleanEmail)
    }

    val category = existing?.category?.trim()?.uppercase().orEmpty()
    if (category == UserRole.ADMIN.name) {
        auth.signOut()
        return EmailPasswordLoginResult.Error(
            ErrorImageType.ROLE_MISMATCH,
            "এডমিন অ্যাকাউন্টে ইমেইল/পাসওয়ার্ড দিয়ে সাইন-ইন করা যায় না। এডমিন বাটন থেকে Google Auth দিয়ে প্রবেশ করুন।",
        )
    }
    if (category != UserRole.TEACHER.name) {
        auth.signOut()
        return EmailPasswordLoginResult.Error(
            ErrorImageType.ROLE_MISMATCH,
            "এই ইমেইলটি শুধুমাত্র শিক্ষক সাইন-ইনের জন্য প্রযোজ্য।",
        )
    }

    // Bind the document to this Auth uid (legacy documents have none).
    // Rules reject the update when a different uid is already recorded,
    // which means this Auth account is not the document's owner.
    var uidBound = false
    var uidBindDenied = false
    for ((db, _) in getFirestoreInstances()) {
        try {
            db.collection("users").document(cleanEmail)
                .set(mapOf("uid" to user.uid, "updated_at" to System.currentTimeMillis()), SetOptions.merge())
                .awaitTask()
            uidBound = true
            break
        } catch (e: Exception) {
            if (e.message?.let { it.contains("PERMISSION_DENIED") || it.contains("insufficient permissions", ignoreCase = true) } == true) uidBindDenied = true
        }
    }
    if (!uidBound && uidBindDenied) {
        auth.signOut()
        return EmailPasswordLoginResult.Error(
            ErrorImageType.ROLE_MISMATCH,
            "এই শিক্ষক অ্যাকাউন্টটি অন্য একটি লগইনের সাথে যুক্ত। এডমিনের সাথে যোগাযোগ করুন।",
        )
    }

    clearLegacyPasswordPrefs(cleanEmail)
    val teacherDetails = RoleConfig.fetchAccountProfile(cleanEmail)
    val finalName = existing?.name?.ifBlank { null }
        ?: teacherDetails?.name?.ifBlank { null }
        ?: user.displayName?.trim()?.ifBlank { null }
        ?: cleanEmail.substringBefore("@")
    val finalPhoto = listOfNotNull(
        existing?.photoUrl?.ifBlank { null },
        teacherDetails?.photoUrl?.ifBlank { null },
    ).firstOrNull { it.startsWith("data:image") }
        ?: existing?.photoUrl?.ifBlank { null }
        ?: teacherDetails?.photoUrl?.ifBlank { null }

    saveLocalProfile(cleanEmail, finalName, finalPhoto, existing?.provider ?: "teacher_account", UserRole.TEACHER.name)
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
    currentAuthUserFor(cleanEmail)?.let { data["uid"] = it.uid }

    val instances = getFirestoreInstances()
    if (instances.isEmpty()) return Result.failure(Exception("Firestore not initialized"))
    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    val hasFirebaseApp = ctx != null && runCatching {
        com.google.firebase.FirebaseApp.getApps(ctx).isNotEmpty()
    }.getOrDefault(false)
    if (category != UserRole.STUDENT.name && hasFirebaseApp && isNetworkAvailable() &&
        (currentUser == null || currentUser.email?.trim()?.lowercase() != cleanEmail)
    ) {
        return Result.failure(Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে আবার সাইন-ইন করুন।"))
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
    currentAuthUserFor(cleanEmail)?.let { data["uid"] = it.uid }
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
        for ((db, _) in getFirestoreInstances()) {
            try {
                db.collection("users").document(cleanEmail).delete().awaitTask()
            } catch (_: Exception) {}
        }
        // Deleting one's own account also deletes the Firebase Auth
        // user. (An admin deleting a teacher cannot delete that
        // teacher's Auth account from a client; see console steps.)
        try {
            val cur = FirebaseAuth.getInstance().currentUser
            if (cur != null && cur.email?.trim()?.lowercase() == cleanEmail) {
                cur.delete().awaitTask()
            }
        } catch (_: Exception) {}
    }
    clearLegacyPasswordPrefs(cleanEmail)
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

// Admin removing a teacher deletes the /users document (rules allow
// approved admin). The teacher's Firebase Auth account itself can only
// be removed from the Firebase console / Admin SDK.
actual suspend fun deleteTeacherFromDatabaseInFirestore(email: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    var anyAttemptSucceeded = false
    var lastError: Exception? = null

    val completed = withTimeoutOrNull(8.seconds) {
        val instances = getFirestoreInstances()
        for ((db, dbLabel) in instances) {
            try {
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
