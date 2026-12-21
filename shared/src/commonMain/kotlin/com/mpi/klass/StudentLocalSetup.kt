package com.mpi.klass

/**
 * Local-only student setup.
 *
 * Students do NOT sign in and have no account: tapping "Student" goes straight
 * to a four-selection setup (department, semester, shift, group). Those four
 * values live ONLY on this device — they are never sent to Firestore and no
 * Firebase Auth account is created for a student. No other student
 * information is collected anywhere in the app.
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

/** Persist the student's four selections on this device only. */
expect fun saveStudentLocalSetup(setup: StudentLocalSetup)

/** Read the student's locally stored four selections, or null if none. */
expect fun loadStudentLocalSetup(): StudentLocalSetup?

/** Forget the student's locally stored four selections (e.g. on sign-out). */
expect fun clearStudentLocalSetup()
