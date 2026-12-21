package com.mpi.klass

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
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

// ─── Firebase Auth (passwordless email link) ─────────────────────────────
// Unified sign-in for every role: the user enters an email, Firebase
// mails a one-time sign-in link, and opening it on this device completes
// sign-in. There are no passwords anywhere (no createUser /
// signInWithEmailAndPassword / reauthenticate-with-password), and no
// client-side password hash: Firestore rules deny the legacy
// /teacher_credentials collection to every client.
//
// The link's continue URL is the web app; the Android app claims that
// URL with an intent filter (see AndroidManifest) so tapping the link
// on a phone with the app installed opens MainActivity, which captures
// the full link into EmailLinkDeepLinkStore. completeEmailLinkSignInIfPresent
// (called by common on startup) then finishes sign-in with the pending
// email stored when the link was requested — Firebase requires the
// email again, so the link only completes on a device that requested
// it (or has the pending email stored).
//
// Console prerequisites: Authentication > Sign-in method > Email/Password
// provider enabled WITH "Email link (passwordless sign-in)" turned on,
// and rofiqmpi.github.io in Authentication > Settings > Authorized
// domains. The action/continue URL below must stay on an authorized
// domain or Firebase rejects sending the link.

private const val EMAIL_LINK_CONTINUE_URL = "https://rofiqmpi.github.io/Klass/"
private const val EMAIL_LINK_ANDROID_PACKAGE_FALLBACK = "com.klass.mpi"
private const val PENDING_EMAIL_LINK_EMAIL_KEY = "pending_email_link_email"
private const val PENDING_EMAIL_LINK_URL_KEY = "pending_email_link_url"

/**
 * Holds an email sign-in link delivered to MainActivity via deep link
 * until common calls [completeEmailLinkSignInIfPresent]. Persisted in
 * SharedPreferences so it survives process death between the tap and
 * the app finishing startup.
 */
object EmailLinkDeepLinkStore {
    fun capture(context: Context, link: String?) {
        val clean = link?.trim().orEmpty()
        if (clean.isBlank()) return
        // Web sign-in return (klass-admin://auth?status=..&email=..):
        // no tokens arrive here; remember the verified-on-web email so
        // the app can finish passwordless sign-in natively, and keep
        // cancel/failure visible instead of silently dropping it.
        if (clean.startsWith("klass-")) {
            val uri = runCatching { android.net.Uri.parse(clean) }.getOrNull()
            val status = uri?.getQueryParameter("status").orEmpty()
            val email = uri?.getQueryParameter("email")?.trim()?.lowercase().orEmpty()
            val prefs = context.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
            when (status) {
                "success" -> if (email.isNotBlank()) {
                    prefs.edit()
                        .putString(PENDING_EMAIL_LINK_EMAIL_KEY, email)
                        .putString("web_signin_return_status", "success")
                        .apply()
                }
                "cancel", "failure" -> prefs.edit()
                    .putString("web_signin_return_status", status)
                    .apply()
            }
            return
        }
        val isSignInLink = runCatching {
            FirebaseAuth.getInstance().isSignInWithEmailLink(clean)
        }.getOrDefault(clean.contains("oobCode") && clean.contains("mode=signIn"))
        if (!isSignInLink) return
        context.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
            .edit()
            .putString(PENDING_EMAIL_LINK_URL_KEY, clean)
            .apply()
    }

    internal fun peek(context: Context): String? =
        context.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
            .getString(PENDING_EMAIL_LINK_URL_KEY, null)?.ifBlank { null }

    internal fun clear(context: Context) {
        context.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
            .edit()
            .remove(PENDING_EMAIL_LINK_URL_KEY)
            .apply()
    }
}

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
        "ERROR_INVALID_ACTION_CODE", "ERROR_EXPIRED_ACTION_CODE",
        "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" ->
            "সাইন-ইন লিংকটির মেয়াদ শেষ হয়ে গেছে অথবা লিংকটি অবৈধ। নতুন লিংক পাঠিয়ে আবার চেষ্টা করুন।"
        "ERROR_INVALID_EMAIL" ->
            "সঠিক ইমেইল ঠিকানা লিখুন"
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "ইমেইল লিংক সাইন-ইন এখনো চালু করা হয়নি। এডমিনকে Firebase Console-এ Email/Password provider-এর Email link (passwordless sign-in) চালু করতে বলুন।"
        "ERROR_UNAUTHORIZED_DOMAIN", "ERROR_INVALID_CONTINUE_URI", "ERROR_MISSING_CONTINUE_URI" ->
            "সাইন-ইন লিংকের ডোমেইন অনুমোদিত নয়। এডমিনকে Firebase Console-এর Authorized domains-এ rofiqmpi.github.io যুক্ত করতে বলুন।"
        "ERROR_TOO_MANY_REQUESTS" ->
            "অনেকবার চেষ্টা করা হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।"
        "ERROR_USER_DISABLED" ->
            "এই অ্যাকাউন্টটি বন্ধ করা হয়েছে। এডমিনের সাথে যোগাযোগ করুন।"
        else -> e.localizedMessage ?: "সাইন-ইন করা যায়নি। আবার চেষ্টা করুন।"
    }
}

private fun currentAuthUserFor(cleanEmail: String) =
    runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        ?.takeIf { it.email?.trim()?.lowercase() == cleanEmail }

actual suspend fun sendEmailSignInLink(email: String): EmailLinkResult {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") ||
        !cleanEmail.substringAfter("@").contains(".")
    ) {
        return EmailLinkResult(success = false, message = "সঠিক ইমেইল ঠিকানা লিখুন")
    }
    if (!isNetworkAvailable()) {
        return EmailLinkResult(success = false, message = "ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।")
    }
    val settings = ActionCodeSettings.newBuilder()
        .setUrl(EMAIL_LINK_CONTINUE_URL)
        .setHandleCodeInApp(true)
        .setAndroidPackageName(
            getAppContext()?.packageName ?: EMAIL_LINK_ANDROID_PACKAGE_FALLBACK,
            true,
            null,
        )
        .build()
    return try {
        FirebaseAuth.getInstance().sendSignInLinkToEmail(cleanEmail, settings).awaitTask()
        // Firebase asks for the email again when the link is opened;
        // remember it on this device so completion needs no re-typing.
        getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(PENDING_EMAIL_LINK_EMAIL_KEY, cleanEmail)
            ?.apply()
        EmailLinkResult(
            success = true,
            message = "$cleanEmail ঠিকানায় সাইন-ইন লিংক পাঠানো হয়েছে। ইনবক্স থেকে লিংকে ক্লিক করুন।",
        )
    } catch (e: Exception) {
        EmailLinkResult(success = false, message = firebaseAuthErrorMessage(e))
    }
}

/**
 * Completes sign-in when the app was opened from an email sign-in
 * link. Returns null when no link is present (normal startup). The
 * returned role is best-effort from an existing /users document
 * (STUDENT placeholder for a brand-new email); NO document is created
 * here — common's resolveUnifiedSignIn owns category, registration
 * gating and mismatch handling.
 */
actual suspend fun completeEmailLinkSignInIfPresent(): AuthLoginResult? {
    val ctx = getAppContext() ?: return null
    val link = EmailLinkDeepLinkStore.peek(ctx) ?: return null
    val auth = FirebaseAuth.getInstance()
    if (!runCatching { auth.isSignInWithEmailLink(link) }.getOrDefault(false)) {
        EmailLinkDeepLinkStore.clear(ctx)
        return null
    }
    if (!isNetworkAvailable()) {
        // Keep the link stored so a later startup can retry.
        return AuthLoginResult.Error(ErrorImageType.NO_INTERNET)
    }
    val prefs = ctx.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
    val pendingEmail = prefs.getString(PENDING_EMAIL_LINK_EMAIL_KEY, null)
        ?.trim()?.lowercase()?.ifBlank { null }
    if (pendingEmail == null) {
        // Link opened on a device that never requested it: Firebase
        // needs the email to complete, and this contract carries no
        // email input, so ask for a fresh link on this device.
        EmailLinkDeepLinkStore.clear(ctx)
        return AuthLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "এই ডিভাইস থেকে লিংকটি পাঠানো হয়নি। এই ডিভাইসেই আবার ইমেইল দিয়ে নতুন সাইন-ইন লিংক পাঠান, তারপর সেই লিংকে ক্লিক করুন।",
        )
    }

    val user = try {
        auth.signInWithEmailLink(pendingEmail, link).awaitTask().user
    } catch (e: Exception) {
        EmailLinkDeepLinkStore.clear(ctx)
        return AuthLoginResult.Error(ErrorImageType.GENERAL_ERROR, firebaseAuthErrorMessage(e))
    } ?: run {
        EmailLinkDeepLinkStore.clear(ctx)
        return AuthLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            "সাইন-ইন করা যায়নি। আবার চেষ্টা করুন।",
        )
    }
    EmailLinkDeepLinkStore.clear(ctx)
    prefs.edit().remove(PENDING_EMAIL_LINK_EMAIL_KEY).apply()
    clearLegacyPasswordPrefs(pendingEmail)

    val cleanEmail = user.email?.trim()?.lowercase()?.ifBlank { null } ?: pendingEmail
    val existing = fetchUserFromFirestore(cleanEmail)
    val role = UserRole.fromRaw(existing?.category) ?: UserRole.STUDENT

    // Bind an existing document to this Auth uid (legacy documents have
    // none). Best-effort only: category/mismatch decisions belong to
    // common's resolveUnifiedSignIn, so a denied bind does not fail
    // sign-in here.
    if (existing != null) {
        for ((db, _) in getFirestoreInstances()) {
            try {
                db.collection("users").document(cleanEmail)
                    .set(mapOf("uid" to user.uid, "updated_at" to System.currentTimeMillis()), SetOptions.merge())
                    .awaitTask()
                break
            } catch (_: Exception) {
            }
        }
    }

    val accountDetails = if (existing != null) RoleConfig.fetchAccountProfile(cleanEmail) else null
    val finalName = existing?.name?.ifBlank { null }
        ?: accountDetails?.name?.ifBlank { null }
        ?: user.displayName?.trim()?.ifBlank { null }
        ?: cleanEmail.substringBefore("@")
    val finalPhoto = listOfNotNull(
        existing?.photoUrl?.ifBlank { null },
        accountDetails?.photoUrl?.ifBlank { null },
    ).firstOrNull { it.startsWith("data:image") }
        ?: existing?.photoUrl?.ifBlank { null }
        ?: accountDetails?.photoUrl?.ifBlank { null }
        ?: user.photoUrl?.toString()?.ifBlank { null }

    if (existing != null) {
        saveLocalProfile(
            cleanEmail,
            finalName,
            finalPhoto,
            existing.provider.ifBlank { "email_link" },
            role.name,
        )
    }
    return AuthLoginResult.Success(
        role = role,
        email = cleanEmail,
        name = finalName,
        photoUrl = finalPhoto,
        provider = "email_link",
    )
}

// ─── Pending auth category (chosen before the email link was sent) ───────
// Platform storage only; survives the trip to the inbox and back so
// common can resolve the category after the link completes sign-in.

private const val PENDING_AUTH_CATEGORY_KEY = "pending_auth_category"

actual fun savePendingAuthCategory(category: String) {
    getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
        ?.edit()
        ?.putString(PENDING_AUTH_CATEGORY_KEY, category.trim().uppercase())
        ?.apply()
}

actual fun loadPendingAuthCategory(): String? =
    getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
        ?.getString(PENDING_AUTH_CATEGORY_KEY, null)?.ifBlank { null }

actual fun clearPendingAuthCategory() {
    getAppContext()?.getSharedPreferences("klass_local_db", Context.MODE_PRIVATE)
        ?.edit()
        ?.remove(PENDING_AUTH_CATEGORY_KEY)
        ?.apply()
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

actual suspend fun saveStudentClassSelectionsInFirestore(
    email: String,
    setup: StudentLocalSetup,
): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val data = mapOf<String, Any>(
        "department" to setup.department,
        "semester" to setup.semester,
        "shift" to setup.shift,
        "section" to setup.section,
        "updated_at" to System.currentTimeMillis(),
    )
    var saved = false
    var lastErr: Exception? = null
    for ((db, dbLabel) in getFirestoreInstances()) {
        val ok = withTimeoutOrNull(5.seconds) {
            try {
                db.collection("users").document(cleanEmail).set(data, SetOptions.merge()).awaitTask()
                true
            } catch (e: Exception) { lastErr = e; false }
        }
        if (ok == true) { FirestoreResolver.markWorkingDatabase(dbLabel); saved = true; break }
    }
    return if (saved || !isNetworkAvailable()) Result.success(Unit)
        else Result.failure(lastErr ?: Exception("Failed to save class selections"))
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
    if (!photoUrl.isNullOrBlank() && category.uppercase() != "STUDENT") {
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
