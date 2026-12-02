package com.mpi.klass

private const val STUDENT_LOCAL_DEPARTMENT_KEY = "klass_student_local_department"
private const val STUDENT_LOCAL_SEMESTER_KEY = "klass_student_local_semester"
private const val STUDENT_LOCAL_SHIFT_KEY = "klass_student_local_shift"
private const val STUDENT_LOCAL_SECTION_KEY = "klass_student_local_section"

actual fun saveStudentLocalSetup(setup: StudentLocalSetup) {
    jsStorageSet(STUDENT_LOCAL_DEPARTMENT_KEY, setup.department)
    jsStorageSet(STUDENT_LOCAL_SEMESTER_KEY, setup.semester)
    jsStorageSet(STUDENT_LOCAL_SHIFT_KEY, setup.shift)
    jsStorageSet(STUDENT_LOCAL_SECTION_KEY, setup.section)
}

actual fun loadStudentLocalSetup(): StudentLocalSetup? {
    val department = jsStorageGet(STUDENT_LOCAL_DEPARTMENT_KEY) ?: ""
    val semester = jsStorageGet(STUDENT_LOCAL_SEMESTER_KEY) ?: ""
    val shift = jsStorageGet(STUDENT_LOCAL_SHIFT_KEY) ?: ""
    val section = jsStorageGet(STUDENT_LOCAL_SECTION_KEY) ?: ""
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
    jsStorageRemove(STUDENT_LOCAL_DEPARTMENT_KEY)
    jsStorageRemove(STUDENT_LOCAL_SEMESTER_KEY)
    jsStorageRemove(STUDENT_LOCAL_SHIFT_KEY)
    jsStorageRemove(STUDENT_LOCAL_SECTION_KEY)
}
