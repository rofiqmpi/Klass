package com.mpi.klass

import android.content.Context
import com.mpi.klass.theme.getAppContext

private const val STUDENT_LOCAL_PREFS = "klass_student_local"

private fun studentLocalPrefs() =
    getAppContext()?.getSharedPreferences(STUDENT_LOCAL_PREFS, Context.MODE_PRIVATE)

actual fun saveStudentLocalSetup(setup: StudentLocalSetup) {
    studentLocalPrefs()?.edit()
        ?.putString("department", setup.department)
        ?.putString("semester", setup.semester)
        ?.putString("shift", setup.shift)
        ?.putString("section", setup.section)
        ?.apply()
}

actual fun loadStudentLocalSetup(): StudentLocalSetup? {
    val prefs = studentLocalPrefs() ?: return null
    val department = prefs.getString("department", "") ?: ""
    val semester = prefs.getString("semester", "") ?: ""
    val shift = prefs.getString("shift", "") ?: ""
    val section = prefs.getString("section", "") ?: ""
    if (department.isBlank() && semester.isBlank() && shift.isBlank() && section.isBlank()) {
        return null
    }
    return StudentLocalSetup(
        department = department,
        semester = semester,
        shift = shift,
        section = section,
    )
}

actual fun clearStudentLocalSetup() {
    studentLocalPrefs()?.edit()?.clear()?.apply()
}
