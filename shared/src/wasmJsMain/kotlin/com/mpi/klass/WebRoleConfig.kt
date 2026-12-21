package com.mpi.klass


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

// ─── Firebase Auth (passwordless email link) ─────────────────────────────
// Unified sign-in for every role (see firebase-web.js): the user enters
// an email, Firebase mails a one-time sign-in link, and opening it in
// this browser completes sign-in. There are no passwords anywhere (no
// createUser / signInWithEmailAndPassword / reauthenticate-with-password)
// and no client-side password hash: Firestore rules deny the legacy
// /teacher_credentials collection to every client. The pending email is
// kept in localStorage by firebase-web.js because Firebase requires the
// email again at completion.
//
// Console prerequisites: Authentication > Sign-in method > Email/Password
// provider enabled WITH "Email link (passwordless sign-in)" turned on,
// and rofiqmpi.github.io in Authentication > Settings > Authorized
// domains; the continue URL (https://rofiqmpi.github.io/Klass/) must
// stay on an authorized domain or Firebase rejects sending the link.

private fun clearLegacyPasswordPrefs(cleanEmail: String) {
    listOf("pw_salt", "pw_hash", "pw_algo", "has_pw", "pw_fail_count", "pw_lock_until")
        .forEach { jsStorageRemove(localDbKey(cleanEmail, it)) }
}

private fun webAuthErrorMessage(code: String): String = when (code) {
    "ERROR_INVALID_ACTION_CODE", "ERROR_INVALID_CREDENTIAL" ->
        "সাইন-ইন লিংকটির মেয়াদ শেষ হয়ে গেছে অথবা লিংকটি অবৈধ। নতুন লিংক পাঠিয়ে আবার চেষ্টা করুন।"
    "ERROR_INVALID_EMAIL" ->
        "সঠিক ইমেইল ঠিকানা লিখুন"
    "ERROR_PENDING_EMAIL_MISSING" ->
        "এই ব্রাউজার থেকে লিংকটি পাঠানো হয়নি। এই ব্রাউজারেই আবার ইমেইল দিয়ে নতুন সাইন-ইন লিংক পাঠান, তারপর সেই লিংকে ক্লিক করুন।"
    "ERROR_OPERATION_NOT_ALLOWED" ->
        "ইমেইল লিংক সাইন-ইন এখনো চালু করা হয়নি। এডমিনকে Firebase Console-এ Email/Password provider-এর Email link (passwordless sign-in) চালু করতে বলুন।"
    "ERROR_UNAUTHORIZED_DOMAIN" ->
        "সাইন-ইন লিংকের ডোমেইন অনুমোদিত নয়। এডমিনকে Firebase Console-এর Authorized domains-এ rofiqmpi.github.io যুক্ত করতে বলুন।"
    "ERROR_TOO_MANY_REQUESTS" -> "অনেকবার চেষ্টা করা হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
    "ERROR_USER_DISABLED" -> "এই অ্যাকাউন্টটি বন্ধ করা হয়েছে। এডমিনের সাথে যোগাযোগ করুন।"
    "NO_INTERNET" -> "ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।"
    "WEB_FIREBASE_CONFIG_MISSING" -> "Firebase Web backend is not configured."
    else -> code.ifBlank { "সাইন-ইন করা যায়নি। আবার চেষ্টা করুন।" }
}

actual suspend fun sendEmailSignInLink(email: String): EmailLinkResult {
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@") ||
        !cleanEmail.substringAfter("@").contains(".")
    ) {
        return EmailLinkResult(success = false, message = "সঠিক ইমেইল ঠিকানা লিখুন")
    }
    if (!jsIsOnline()) {
        return EmailLinkResult(success = false, message = "ইন্টারনেট সংযোগ নেই। অনলাইনে এসে আবার চেষ্টা করুন।")
    }
    val res = WebFirebaseBridge.sendEmailSignInLink(cleanEmail)
        ?: return EmailLinkResult(success = false, message = "Firebase request timed out")
    return if (res.optBool("ok", false)) {
        EmailLinkResult(
            success = true,
            message = "$cleanEmail ঠিকানায় সাইন-ইন লিংক পাঠানো হয়েছে। ইনবক্স থেকে লিংকে ক্লিক করুন।",
        )
    } else {
        EmailLinkResult(success = false, message = webAuthErrorMessage(res.optStr("error")))
    }
}

/**
 * Completes sign-in when the page was opened from an email sign-in
 * link. Returns null when no link is present (normal page load). The
 * returned role is best-effort from an existing /users document
 * (STUDENT placeholder for a brand-new email); NO document is created
 * here — common's resolveUnifiedSignIn owns category, registration
 * gating and mismatch handling.
 */
actual suspend fun completeEmailLinkSignInIfPresent(): AuthLoginResult? {
    // No offline pre-check: link presence is a local check in
    // firebase-web.js, so a normal offline page load still returns
    // null; only an actual link attempt fails with NO_INTERNET (and
    // keeps the oobCode in the URL so a reload once online retries).
    val res = WebFirebaseBridge.completeEmailLinkSignIn()
        ?: return AuthLoginResult.Error(ErrorImageType.GENERAL_ERROR, "Firebase request timed out")
    if (!res.optBool("present", false)) {
        return null
    }
    if (!res.optBool("ok", false)) {
        return AuthLoginResult.Error(
            ErrorImageType.GENERAL_ERROR,
            webAuthErrorMessage(res.optStr("error")),
        )
    }
    val cleanEmail = res.optStr("email").trim().lowercase()
    val uid = res.optStr("uid")
    val displayName = res.optStr("name").trim()
    val authPhoto = res.optStr("photoUrl").trim().ifBlank { null }
    clearLegacyPasswordPrefs(cleanEmail)

    val existing = fetchUserFromFirestore(cleanEmail)
    val role = UserRole.fromRaw(existing?.category) ?: UserRole.STUDENT

    // Bind an existing document to this Auth uid (legacy documents have
    // none). Best-effort only: category/mismatch decisions belong to
    // common's resolveUnifiedSignIn, so a denied bind does not fail
    // sign-in here.
    if (existing != null && uid.isNotBlank()) {
        val bindPayload = jObj {
            put("uid", uid)
            put("updated_at", jsNowMillis().toLong())
        }
        WebFirebaseBridge.setDoc("users", cleanEmail, bindPayload, merge = true, writeAllDbs = false)
    }

    val accountDetails = if (existing != null) RoleConfig.fetchAccountProfile(cleanEmail) else null
    val finalName = existing?.name?.ifBlank { null }
        ?: accountDetails?.name?.ifBlank { null }
        ?: displayName.ifBlank { null }
        ?: cleanEmail.substringBefore("@")
    val finalPhoto = listOfNotNull(
        existing?.photoUrl?.ifBlank { null },
        accountDetails?.photoUrl?.ifBlank { null },
    ).firstOrNull { it.startsWith("data:image") }
        ?: existing?.photoUrl?.ifBlank { null }
        ?: accountDetails?.photoUrl?.ifBlank { null }
        ?: authPhoto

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
// Platform storage only (localStorage); survives the trip to the inbox
// and back so common can resolve the category after sign-in completes.
// firebase-web.js also reads this key to aim the emailed link at the
// matching flavor app (com.klass.mpi.admin/.teacher/.student).

private const val PENDING_AUTH_CATEGORY_KEY = "klass_pending_auth_category"

actual fun savePendingAuthCategory(category: String) {
    jsStorageSet(PENDING_AUTH_CATEGORY_KEY, category.trim().uppercase())
}

actual fun loadPendingAuthCategory(): String? =
    jsStorageGet(PENDING_AUTH_CATEGORY_KEY)?.ifBlank { null }

actual fun clearPendingAuthCategory() {
    jsStorageRemove(PENDING_AUTH_CATEGORY_KEY)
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
    if (category != UserRole.STUDENT.name && jsIsOnline() &&
        WebFirebaseBridge.currentEmail() != cleanEmail
    ) {
        return Result.failure(Exception("সেশন মেয়াদ উত্তীর্ণ হয়েছে। দয়া করে আবার সাইন-ইন করুন।"))
    }
    val ownerUid = if (WebFirebaseBridge.currentEmail() == cleanEmail) {
        WebFirebaseBridge.currentUid()
    } else {
        null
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
        if (!ownerUid.isNullOrBlank()) put("uid", ownerUid)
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

actual suspend fun saveStudentClassSelectionsInFirestore(
    email: String,
    setup: StudentLocalSetup,
): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val data = jObj {
        put("department", setup.department)
        put("semester", setup.semester)
        put("shift", setup.shift)
        put("section", setup.section)
        put("updated_at", jsNowMillis().toLong())
    }
    val res = WebFirebaseBridge.setDoc("users", cleanEmail, data, merge = true, writeAllDbs = false)
    return if (res.isSuccess || !jsIsOnline()) Result.success(Unit) else res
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
    val ownerUid = if (WebFirebaseBridge.currentEmail() == cleanEmail) {
        WebFirebaseBridge.currentUid()
    } else {
        null
    }
    val data = jObj {
        put("email", cleanEmail)
        put("name", name)
        put("provider", provider)
        put("category", category)
        put("role", category)
        put("updated_at", now)
        if (!ownerUid.isNullOrBlank()) put("uid", ownerUid)
        if (!photoUrl.isNullOrBlank() && category.uppercase() != "STUDENT") put("photo_url", photoUrl)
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
    WebFirebaseBridge.deleteDoc("users", cleanEmail, writeAllDbs = true)
    // Deleting one's own account also deletes the Firebase Auth user.
    if (WebFirebaseBridge.currentEmail() == cleanEmail) {
        WebFirebaseBridge.deleteCurrentAuthUser()
    }
    clearLegacyPasswordPrefs(cleanEmail)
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

// Admin removing a teacher deletes the /users document; the teacher's
// Firebase Auth account can only be removed from the console/Admin SDK.
actual suspend fun deleteTeacherFromDatabaseInFirestore(email: String): Result<Unit> {
    if (email.isBlank()) return Result.failure(Exception("Invalid email"))
    val cleanEmail = email.trim().lowercase()
    val userDoc = WebFirebaseBridge.getDoc("users", cleanEmail, tryAllDbs = true)
    if (userDoc != null) {
        val cat = userDoc.optStr("category").ifBlank { userDoc.optStr("role") }.trim().uppercase()
        if (cat.isBlank() || cat == "TEACHER") {
            WebFirebaseBridge.deleteDoc("users", cleanEmail, writeAllDbs = true)
        }
    }
    val matching = WebFirebaseBridge.queryEquals("users", "email", cleanEmail, mergeAllDbs = true)
    matching.forEach { doc ->
        val cat = doc.data.optStr("category").ifBlank { doc.data.optStr("role") }.trim().uppercase()
        if (cat.isBlank() || cat == "TEACHER") {
            WebFirebaseBridge.deleteDoc("users", doc.id, writeAllDbs = true)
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
