package com.mpi.klass


enum class UserRole(
    val dashboardTitle: String,
    val defaultName: String,
) {
    ADMIN("এডমিন ড্যাশবোর্ড", "এডমিনিস্ট্রেটর"),
    TEACHER("শিক্ষক ড্যাশবোর্ড", "শিক্ষক"),
    STUDENT("শিক্ষার্থী ড্যাশবোর্ড", "শিক্ষার্থী");

    companion object {
        fun fromRaw(role: String?): UserRole? {
            val cleaned = role?.trim()?.uppercase() ?: return null
            return when (cleaned) {
                "ADMIN", "এডমিন" -> ADMIN
                "TEACHER", "শিক্ষক" -> TEACHER
                "STUDENT", "শিক্ষার্থী" -> STUDENT
                else -> null
            }
        }
    }
}

data class UserProfile(
    val email: String = "",
    val name: String = "",
    val photoUrl: String? = null,
    val provider: String = "", // "google" or "email"
    val category: String = "STUDENT", // selected in Profile screen
    val registeredAt: Long = 0L,
    val updatedAt: Long = 0L,
)

const val PRIMARY_ADMIN_EMAIL = "mdrofiqmpi@gmail.com"

/**
 * Fixed role for the three flavor apps (Admin / Teacher / Student, same
 * codebase and database). The platform entry point sets [fixedRole] from
 * `BuildConfig.APP_ROLE` before calling `App()`; null (web) shows all
 * roles with role selection. When fixed, role selection is skipped and
 * only that role's sign-in flow/screens are reachable.
 */
object KlassAppRole {
    var fixedRole: UserRole? = null
}

/**
 * A signed-in user's own account information — only what the app needs.
 * Students and teachers sign in the same passwordless way (Google or email
 * link); a student's profile carries only their four class selections
 * (department, semester, shift, section — see StudentLocalSetup), a
 * teacher's/admin's carries name, phone, department and shift.
 */
data class AccountProfile(
    val email: String = "",
    val name: String = "",
    val photoUrl: String? = null,
    val department: String = "",
    val shift: String = "",
    /** Student only: semester selection, stored on the users document. */
    val semester: String = "",
    /** Student only: section/group selection, stored on the users document. */
    val section: String = "",
    val phone: String = "",
    val contactEmail: String = "",
    val profileSetupComplete: Boolean = false,
    val registeredAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * Registration on/off switches, set by admin in Settings
 * (Firestore `config/signin_control`).
 *
 * Students and teachers use the same passwordless sign-in (Google primary,
 * email sign-in link as the alternative). These switches gate NEW accounts
 * only: when a signed-in email has no `users` document yet, the document is
 * created only if registration is enabled for the chosen category.
 * Sign-in for existing accounts is always open and is never switched off.
 * Admin accounts are added manually in the database only — no client
 * request can create an admin, whatever the admin toggle says — so it
 * defaults to off.
 */
data class RegistrationControlConfig(
    val teacherRegistrationEnabled: Boolean = true,
    val studentRegistrationEnabled: Boolean = true,
    val adminRegistrationEnabled: Boolean = false,
)

enum class AdminStatus {
    APPROVED,
    PENDING,
    DECLINED,
    NOT_REQUESTED,
}

data class TeacherDirectoryItem(
    val email: String = "",
    val name: String = "",
    val photoUrl: String? = null,
    val phone: String = "",
    val contactEmail: String = "",
    val department: String = "",
    val shift: String = "",
    val registeredAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/**
 * One subject from the fixed BTEB Diploma in Engineering board list.
 * Admin cannot add or remove subjects; the catalog in BtebBooksCatalog is
 * the single source. [labSpecialty] is explicit data (LabSpecialty key),
 * never guessed from the title at runtime: it is required whenever
 * [practicalClassesPerWeek] > 0 and blank for theory-only subjects.
 * [practicalBlockPeriods] is the length of one practical block.
 * [departmentCredits] holds a credit override only where the board gives
 * a different credit for the same subject in one department.
 */
data class LibraryBook(
    val id: String = "",
    val title: String = "",
    val subjectCode: String = "",
    val departmentSemesters: Map<String, List<String>> = emptyMap(),
    val theoryClassesPerWeek: Int = 0,
    val practicalClassesPerWeek: Int = 0,
    val practicalBlockPeriods: Int = 0,
    val labSpecialty: String = "",
    val credit: String = "",
    val departmentCredits: Map<String, String> = emptyMap(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    fun creditFor(department: String): String =
        departmentCredits[department] ?: credit

    fun requiredLabSpecialty(): LabSpecialty? =
        if (practicalClassesPerWeek > 0) LabSpecialty.fromRaw(labSpecialty) else null
}

/**
 * Result of a completed passwordless authentication (Google or email
 * sign-in link). [Success.role] is best-effort from an existing `users`
 * document (STUDENT placeholder for a brand-new email): the common
 * [RoleConfig.resolveUnifiedSignIn] logic is authoritative for the final
 * category, registration gating and category-mismatch handling.
 * [Success.provider] is "google" or "email_link".
 */
sealed class AuthLoginResult {
    data class Success(
        val role: UserRole,
        val email: String,
        val name: String,
        val photoUrl: String? = null,
        val provider: String = "",
    ) : AuthLoginResult()

    data class Error(
        val errorType: ErrorImageType,
        val detail: String? = null,
    ) : AuthLoginResult()
}

/** Legacy name kept as an alias so older call sites keep compiling. */
typealias EmailPasswordLoginResult = AuthLoginResult

/** Result of asking Firebase to email a passwordless sign-in link. */
data class EmailLinkResult(
    val success: Boolean,
    val message: String? = null,
)

/** Outcome of resolving a completed student/teacher sign-in. */
sealed class UnifiedAuthOutcome {
    /** Sign-in accepted; [isNewUser] when the users document was just created. */
    data class Ready(val role: UserRole, val isNewUser: Boolean) : UnifiedAuthOutcome()

    /** The email already belongs to a different category (1 email = 1 category). */
    data class CategoryMismatch(val existingRole: UserRole) : UnifiedAuthOutcome()

    /** New account, but admin has registration switched off for [role]. */
    data class RegistrationClosed(val role: UserRole) : UnifiedAuthOutcome()

    /** New account, but no category was chosen (e.g. pending choice was lost). */
    data object CategoryUnknown : UnifiedAuthOutcome()
}

enum class PasswordStrengthLevel {
    EMPTY,
    WEAK,
    FAIR,
    GOOD,
    STRONG,
}

data class PasswordSecurityEvaluation(
    val hasMinLength: Boolean = false,
    val hasUppercase: Boolean = false,
    val hasLowercase: Boolean = false,
    val hasDigit: Boolean = false,
    val hasSpecialChar: Boolean = false,
    val hasNoWhitespace: Boolean = false,
    val notCommonOrEmailDerived: Boolean = true,
    val score: Int = 0, // 0..4 segments
    val progress: Float = 0f,
    val level: PasswordStrengthLevel = PasswordStrengthLevel.EMPTY,
    val isAcceptable: Boolean = false,
)

private val COMMON_WEAK_PASSWORDS = setOf(
    "password", "password1", "password123", "12345678", "123456789", "1234567890",
    "qwerty123", "qwertyui", "admin123", "letmein1", "welcome1", "abc12345",
    "11111111", "00000000", "iloveyou", "pass@123", "admin@123",
)

fun evaluatePasswordStrength(password: String, email: String = ""): PasswordSecurityEvaluation {
    if (password.isEmpty()) return PasswordSecurityEvaluation()

    val hasMinLength = password.length >= 8
    val hasUppercase = password.any { it in 'A'..'Z' }
    val hasLowercase = password.any { it in 'a'..'z' }
    val hasDigit = password.any { it in '0'..'9' }
    val hasSpecialChar = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
    val hasNoWhitespace = password.none { it.isWhitespace() }

    val lowerPw = password.lowercase()
    val emailLocal = email.trim().lowercase().substringBefore("@")
    val containsEmailPart = emailLocal.length >= 3 && lowerPw.contains(emailLocal)
    val isCommonWeak = lowerPw in COMMON_WEAK_PASSWORDS || password.toSet().size <= 2
    val notCommonOrEmailDerived = !containsEmailPart && !isCommonWeak

    val criteriaMetCount = listOf(
        hasMinLength,
        hasUppercase && hasLowercase,
        hasDigit,
        hasSpecialChar,
    ).count { it }

    val isAcceptable = hasMinLength &&
        hasUppercase &&
        hasLowercase &&
        hasDigit &&
        hasSpecialChar &&
        hasNoWhitespace &&
        notCommonOrEmailDerived

    val rawScore = when {
        !hasNoWhitespace || !notCommonOrEmailDerived -> 1
        criteriaMetCount == 0 -> 1
        criteriaMetCount == 1 -> 1
        criteriaMetCount == 2 -> 2
        criteriaMetCount == 3 -> 3
        isAcceptable && password.length >= 10 -> 4
        isAcceptable -> 4
        else -> 3
    }.coerceIn(1, 4)

    val level = when {
        !hasNoWhitespace || !notCommonOrEmailDerived -> PasswordStrengthLevel.WEAK
        rawScore <= 1 -> PasswordStrengthLevel.WEAK
        rawScore == 2 -> PasswordStrengthLevel.FAIR
        rawScore == 3 -> PasswordStrengthLevel.GOOD
        else -> PasswordStrengthLevel.STRONG
    }

    return PasswordSecurityEvaluation(
        hasMinLength = hasMinLength,
        hasUppercase = hasUppercase,
        hasLowercase = hasLowercase,
        hasDigit = hasDigit,
        hasSpecialChar = hasSpecialChar,
        hasNoWhitespace = hasNoWhitespace,
        notCommonOrEmailDerived = notCommonOrEmailDerived,
        score = rawScore,
        progress = rawScore / 4f,
        level = level,
        isAcceptable = isAcceptable,
    )
}

fun validateLoginPassword(
    password: String,
    confirmPassword: String? = null,
    email: String = "",
): String? {
    val eval = evaluatePasswordStrength(password, email)
    if (password.isEmpty()) {
        return "লগইন পাসওয়ার্ড লিখুন"
    }
    if (!eval.hasNoWhitespace) {
        return "পাসওয়ার্ডে কোনো স্পেস ব্যবহার করা যাবে না"
    }
    if (!eval.hasMinLength) {
        return "লগইন পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে"
    }
    if (!eval.notCommonOrEmailDerived) {
        return "ইমেইল বা সহজ পাসওয়ার্ডের পরিবর্তে শক্তিশালী পাসওয়ার্ড দিন"
    }
    if (!eval.hasUppercase || !eval.hasLowercase) {
        return "পাসওয়ার্ডে অন্তত একটি বড় (A-Z) ও একটি ছোট (a-z) অক্ষর থাকতে হবে"
    }
    if (!eval.hasDigit) {
        return "পাসওয়ার্ডে অন্তত একটি সংখ্যা (0-9) থাকতে হবে"
    }
    if (!eval.hasSpecialChar) {
        return "পাসওয়ার্ডে অন্তত একটি বিশেষ চিহ্ন (@, #, $, ! ইত্যাদি) থাকতে হবে"
    }
    if (confirmPassword != null && password != confirmPassword) {
        return "উভয় পাসওয়ার্ড একরকম হতে হবে"
    }
    return null
}

expect fun saveLocalProfile(email: String, name: String, photoUrl: String?, provider: String, category: String)
expect fun fetchLocalProfile(email: String): UserProfile?
expect fun fetchLocalAccountProfile(email: String): AccountProfile?
expect fun deleteLocalProfile(email: String)
expect fun updateLocalCategory(email: String, category: String)
/**
 * Passwordless email sign-in, step 1: email a sign-in link to [email]
 * (Firebase `sendSignInLinkToEmail`). The platform must remember [email]
 * locally so step 2 can complete without asking again. No users document
 * is created here — that happens in common code after authentication.
 */
expect suspend fun sendEmailSignInLink(email: String): EmailLinkResult

/**
 * Passwordless email sign-in, step 2: if the app was opened from an email
 * sign-in link (Android deep link / web URL), complete the sign-in and
 * return the authenticated identity; return null when no link is pending.
 * A failed completion returns [AuthLoginResult.Error]. No users document
 * is created here — common code resolves category/registration next.
 */
expect suspend fun completeEmailLinkSignInIfPresent(): AuthLoginResult?

/**
 * Persist the category (TEACHER/STUDENT) chosen before an email link was
 * sent, so it survives the trip to the inbox and back. Platform storage
 * only (SharedPreferences / localStorage); never sent to Firestore.
 */
expect fun savePendingAuthCategory(category: String)
expect fun loadPendingAuthCategory(): String?
expect fun clearPendingAuthCategory()

/**
 * Persist a student's four class selections on their `users` document.
 * Student document payload is restricted to: name, email, category, role,
 * uid, provider, department, semester, shift, section, registered_at,
 * updated_at — the platform must write only department/semester/shift/
 * section (+ updated_at) here, never phone/contact/profile flags.
 */
expect suspend fun saveStudentClassSelectionsInFirestore(
    email: String,
    setup: StudentLocalSetup,
): Result<Unit>
expect suspend fun saveAccountProfileDataInFirestore(profile: AccountProfile): Result<Unit>
expect suspend fun fetchAccountProfileDataFromFirestore(email: String): AccountProfile?
expect suspend fun saveUserInFirestore(email: String, name: String, photoUrl: String?, provider: String, category: String): Result<Unit>
expect suspend fun fetchUserFromFirestore(email: String): UserProfile?
expect suspend fun deleteUserFromFirestore(email: String, role: String): Result<Unit>
expect suspend fun fetchRegistrationControlFromFirestore(): RegistrationControlConfig
expect suspend fun saveRegistrationControlInFirestore(config: RegistrationControlConfig): Result<Unit>
expect suspend fun getAdminStatusFromFirestore(email: String): AdminStatus
expect suspend fun fetchLoggedInTeachersFromFirestore(): List<TeacherDirectoryItem>
expect suspend fun deleteTeacherFromDatabaseInFirestore(email: String): Result<Unit>
expect suspend fun resolveRegisteredRoleFromFirestore(email: String): UserRole?

object RoleConfig {
    fun configureLocalEmulator(host: String = "10.0.2.2") {
        // No-op: Always connect directly to live Firebase services
    }

    suspend fun saveTeacherProfile(
        email: String,
        name: String,
        photoUrl: String?,
        provider: String = "teacher_account",
    ): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid email"))
        val cleanEmail = email.trim().lowercase()

        // 1. Save locally on device
        saveLocalProfile(cleanEmail, name, photoUrl, provider, UserRole.TEACHER.name)

        // 2. Save to the single Firebase 'users' collection (category TEACHER)
        return saveUserInFirestore(cleanEmail, name, photoUrl, provider, UserRole.TEACHER.name)
    }

    suspend fun saveStudentProfile(
        email: String,
        name: String,
        photoUrl: String?,
        provider: String = "google",
    ): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid email"))
        val cleanEmail = email.trim().lowercase()

        // 1. Save locally on device
        saveLocalProfile(cleanEmail, name, photoUrl, provider, UserRole.STUDENT.name)

        // 2. Save to the single Firebase 'users' collection (category STUDENT).
        return saveUserInFirestore(cleanEmail, name, photoUrl, provider, UserRole.STUDENT.name)
    }

    /** Legacy name for [saveStudentProfile]. */
    suspend fun saveLegacyStudentAccount(
        email: String,
        name: String,
        photoUrl: String?,
        provider: String = "google",
    ): Result<Unit> = saveStudentProfile(email, name, photoUrl, provider)

    suspend fun saveUserProfile(
        email: String,
        name: String,
        photoUrl: String?,
        provider: String,
        category: String = "STUDENT",
    ): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid email"))
        val cleanEmail = email.trim().lowercase()

        // 1. Save locally on device
        saveLocalProfile(cleanEmail, name, photoUrl, provider, category)

        // 2. Save once to the single Firebase 'users' collection across active
        // databases. Every user (teacher, student, admin) lives in 'users',
        // distinguished by the category field — no per-role collections.
        return when (category.uppercase()) {
            UserRole.TEACHER.name -> saveTeacherProfile(cleanEmail, name, photoUrl, provider)
            UserRole.STUDENT.name -> saveStudentProfile(cleanEmail, name, photoUrl, provider)
            else -> saveUserInFirestore(cleanEmail, name, photoUrl, provider, category)
        }
    }

    suspend fun isAuthorizedAdminEmail(email: String): Boolean {
        if (email.isBlank()) return false
        val cleanEmail = email.trim().lowercase()
        val status = getAdminStatusFromFirestore(cleanEmail)
        return status == AdminStatus.APPROVED
    }

    suspend fun saveAdminEmail(email: String, name: String, photoUrl: String?): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid admin email"))
        val cleanEmail = email.trim().lowercase()
        saveLocalProfile(cleanEmail, name, photoUrl, "google", UserRole.ADMIN.name)
        // Admins live in the single 'users' collection (category ADMIN).
        // Approval status is NOT set here — admin is added manually in the database.
        return saveUserInFirestore(cleanEmail, name, photoUrl, "google", UserRole.ADMIN.name)
    }

    suspend fun fetchUserProfile(email: String): UserProfile? {
        if (email.isBlank()) return null
        val cleanEmail = email.trim().lowercase()

        val localProf = fetchLocalProfile(cleanEmail)
        val remoteProf = fetchUserFromFirestore(cleanEmail)
        if (remoteProf != null) {
            val mergedName = remoteProf.name.ifBlank { localProf?.name ?: "" }
            val remotePhoto = remoteProf.photoUrl?.ifBlank { null }
            val localPhoto = localProf?.photoUrl?.ifBlank { null }
            val mergedPhoto = when {
                remotePhoto != null && remotePhoto.startsWith("data:image", ignoreCase = true) -> remotePhoto
                localPhoto != null && localPhoto.startsWith("data:image", ignoreCase = true) -> localPhoto
                else -> remotePhoto ?: localPhoto
            }
            val mergedCategory = remoteProf.category.ifBlank { localProf?.category ?: "STUDENT" }
            val merged = remoteProf.copy(name = mergedName, photoUrl = mergedPhoto, category = mergedCategory)
            saveLocalProfile(cleanEmail, merged.name, merged.photoUrl, merged.provider, merged.category)
            return merged
        }

        return localProf
    }

    suspend fun updateUserCategory(email: String, category: String): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid email"))
        val cleanEmail = email.trim().lowercase()

        // Update local storage
        updateLocalCategory(cleanEmail, category)

        val local = fetchLocalProfile(cleanEmail)
        val name = local?.name ?: cleanEmail.substringBefore("@")
        val photoUrl = local?.photoUrl
        val provider = local?.provider ?: "google"

        // If updated to TEACHER, also record the teacher profile (single
        // 'users' collection, category TEACHER).
        if (category.equals(UserRole.TEACHER.name, ignoreCase = true)) {
            saveTeacherProfile(cleanEmail, name, photoUrl, provider)
        }

        saveUserInFirestore(cleanEmail, name, photoUrl, provider, category)

        return Result.success(Unit)
    }

    suspend fun deleteUserAccount(email: String, role: UserRole): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid email"))
        val cleanEmail = email.trim().lowercase()

        deleteLocalProfile(cleanEmail)
        deleteUserFromFirestore(cleanEmail, role.name)

        clearUserSession()
        return Result.success(Unit)
    }

    suspend fun resolveRegisteredRole(email: String): UserRole? {
        if (email.isBlank()) return null
        val cleanEmail = email.trim().lowercase()
        val remoteRole = resolveRegisteredRoleFromFirestore(cleanEmail)
        if (remoteRole != null) return remoteRole
        val localProf = fetchLocalProfile(cleanEmail)
        return UserRole.fromRaw(localProf?.category)
    }

    suspend fun isUserRegisteredForRole(email: String, role: UserRole): Boolean {
        if (email.isBlank()) return false
        val cleanEmail = email.trim().lowercase()
        return when (role) {
            UserRole.ADMIN -> isAuthorizedAdminEmail(cleanEmail)
            UserRole.TEACHER -> {
                val profile = fetchUserProfile(cleanEmail)
                profile != null && profile.category.trim().uppercase() == UserRole.TEACHER.name
            }
            UserRole.STUDENT -> {
                val profile = fetchUserProfile(cleanEmail)
                profile != null && profile.category.trim().uppercase() == UserRole.STUDENT.name
            }
        }
    }

    // Teacher/admin account profile persistence
    suspend fun fetchAccountProfile(email: String): AccountProfile? {
        if (email.isBlank()) return null
        return fetchAccountProfileDataFromFirestore(email.trim().lowercase())
    }

    suspend fun saveAccountProfile(profile: AccountProfile): Result<Unit> {
        if (profile.email.isBlank()) return Result.failure(Exception("Invalid email"))
        return saveAccountProfileDataInFirestore(profile)
    }

    suspend fun fetchRegistrationControl(): RegistrationControlConfig =
        fetchRegistrationControlFromFirestore()

    suspend fun saveRegistrationControl(config: RegistrationControlConfig): Result<Unit> =
        saveRegistrationControlInFirestore(config)

    suspend fun getAdminStatusFromFirestore(email: String): AdminStatus =
        com.mpi.klass.getAdminStatusFromFirestore(email)
    suspend fun deleteAccountFromFirebase(email: String, role: UserRole): Result<Unit> =
        deleteUserAccount(email, role)
    fun fetchLocalProfile(email: String): UserProfile? = com.mpi.klass.fetchLocalProfile(email)
    suspend fun fetchRemoteUserProfile(email: String): UserProfile? = fetchUserFromFirestore(email.trim().lowercase())
    suspend fun fetchLoggedInTeachers(): List<TeacherDirectoryItem> = fetchLoggedInTeachersFromFirestore()
    suspend fun deleteTeacherFromDatabase(email: String): Result<Unit> {
        if (email.isBlank()) return Result.failure(Exception("Invalid email"))
        val cleanEmail = email.trim().lowercase()
        deleteLocalProfile(cleanEmail)
        return deleteTeacherFromDatabaseInFirestore(cleanEmail)
    }
    /** Email a passwordless sign-in link; remembers [category] for the return trip. */
    suspend fun sendEmailLink(email: String, category: UserRole): EmailLinkResult {
        savePendingAuthCategory(category.name)
        return sendEmailSignInLink(email.trim().lowercase())
    }

    /** Complete an email-link sign-in if the app was opened from a link. */
    suspend fun completeEmailLinkSignIn(): AuthLoginResult? =
        completeEmailLinkSignInIfPresent()

    fun pendingAuthCategory(): UserRole? =
        UserRole.fromRaw(loadPendingAuthCategory())
            ?.takeIf { it == UserRole.TEACHER || it == UserRole.STUDENT }

    fun clearPendingCategory() = clearPendingAuthCategory()

    /** Save the student's four selections to their users document (+ local copy). */
    suspend fun saveStudentClassSelections(
        email: String,
        setup: StudentLocalSetup,
    ): Result<Unit> {
        saveStudentLocalSetup(setup)
        if (email.isBlank()) return Result.success(Unit)
        return saveStudentClassSelectionsInFirestore(email.trim().lowercase(), setup)
    }

    /** Registration switch for a category; login itself is always open. */
    suspend fun isRegistrationEnabled(role: UserRole): Boolean {
        val control = fetchRegistrationControl()
        return when (role) {
            UserRole.TEACHER -> control.teacherRegistrationEnabled
            UserRole.STUDENT -> control.studentRegistrationEnabled
            // Admin is manual-database only; the toggle never creates one.
            UserRole.ADMIN -> false
        }
    }

    /**
     * Resolve a completed passwordless sign-in (Google or email link) for a
     * student/teacher into an outcome:
     * - existing `users` document in the chosen category → Ready (login is
     *   always open, registration toggles never block it);
     * - existing document in another category → CategoryMismatch
     *   (1 email = 1 category; an ADMIN document must use Admin sign-in);
     * - no document yet → create the minimal document (category only plus
     *   name/photo/provider) if registration is enabled for the chosen
     *   category, else RegistrationClosed and nothing is created.
     * [chosenRole] is null only when an email link returned without a
     * remembered category; an existing document still signs in as itself.
     */
    suspend fun resolveUnifiedSignIn(
        email: String,
        name: String,
        photoUrl: String?,
        provider: String,
        chosenRole: UserRole?,
    ): UnifiedAuthOutcome {
        val cleanEmail = email.trim().lowercase()
        // The remote document is authoritative; the local profile only
        // covers an existing user whose document fetch failed (offline).
        val existingRole = UserRole.fromRaw(fetchUserFromFirestore(cleanEmail)?.category)
            ?: UserRole.fromRaw(fetchLocalProfile(cleanEmail)?.category)

        if (existingRole != null) {
            return if (chosenRole == null || chosenRole == existingRole) {
                // Keep the local copy in sync for offline restarts, without
                // blanking a known name/photo (email-link sign-in has none).
                val local = fetchLocalProfile(cleanEmail)
                saveLocalProfile(
                    cleanEmail,
                    name.ifBlank { local?.name ?: "" },
                    photoUrl ?: local?.photoUrl,
                    provider,
                    existingRole.name,
                )
                UnifiedAuthOutcome.Ready(existingRole, isNewUser = false)
            } else {
                UnifiedAuthOutcome.CategoryMismatch(existingRole)
            }
        }

        val role = chosenRole?.takeIf { it == UserRole.TEACHER || it == UserRole.STUDENT }
            ?: return UnifiedAuthOutcome.CategoryUnknown
        if (!isRegistrationEnabled(role)) {
            return UnifiedAuthOutcome.RegistrationClosed(role)
        }
        saveUserProfile(cleanEmail, name, photoUrl, provider, role.name)
        return UnifiedAuthOutcome.Ready(role, isNewUser = true)
    }
}
