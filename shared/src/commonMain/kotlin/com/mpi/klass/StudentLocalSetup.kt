package com.mpi.klass

/**
 * A student's four class selections (department, semester, shift, section).
 *
 * Students sign in exactly like teachers (Google or email link, no
 * password); these four values are the only student information collected.
 * They are stored on the student's `users` document (see
 * [saveStudentClassSelectionsInFirestore]) and mirrored on this device so
 * the routine home restores instantly and works offline.
 */
data class StudentLocalSetup(
    val department: String = "",
    val semester: String = "",
    val shift: String = "",
    /** Class group, e.g. "Group A". */
    val section: String = "",
) {
    /** True once all four selections have been made. */
    val isComplete: Boolean
        get() = department.isNotBlank() &&
            semester.isNotBlank() &&
            shift.isNotBlank() &&
            section.isNotBlank()
}

/** Persist the student's four selections on this device. */
expect fun saveStudentLocalSetup(setup: StudentLocalSetup)

/** Read the student's locally stored four selections, or null if none. */
expect fun loadStudentLocalSetup(): StudentLocalSetup?

/** Forget the student's locally stored four selections (e.g. on sign-out). */
expect fun clearStudentLocalSetup()
