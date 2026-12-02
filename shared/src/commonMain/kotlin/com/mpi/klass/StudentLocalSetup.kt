package com.mpi.klass

/**
 * Local-only student setup.
 *
 * Students do NOT sign in and have no account: tapping "Student" goes straight
 * to a four-selection setup (department, semester, shift, group). Those four
 * values live ONLY on this device — they are never sent to Firestore and no
 * Firebase Auth account is created for a student.
 *
 * The student home routine view, class reminders and notification logic keep
 * working from these four values via [toStudentProfile].
 */
data class StudentLocalSetup(
    val department: String = "",
    val semester: String = "",
    val shift: String = "",
    /** Class group, e.g. "Group A". Stored in [StudentProfile.section]. */
    val section: String = "",
) {
    /** True once all four selections have been made. */
    val isComplete: Boolean
        get() = department.isNotBlank() &&
            semester.isNotBlank() &&
            shift.isNotBlank() &&
            section.isNotBlank()

    /** View of the four values as a [StudentProfile] so routine filtering,
     * class reminders and notification logic keep working unchanged. */
    fun toStudentProfile(): StudentProfile = StudentProfile(
        department = department,
        semester = semester,
        shift = shift,
        section = section,
        profileSetupComplete = true,
    )
}

/** Persist the student's four selections on this device only. */
expect fun saveStudentLocalSetup(setup: StudentLocalSetup)

/** Read the student's locally stored four selections, or null if none. */
expect fun loadStudentLocalSetup(): StudentLocalSetup?

/** Forget the student's locally stored four selections (e.g. on sign-out). */
expect fun clearStudentLocalSetup()
