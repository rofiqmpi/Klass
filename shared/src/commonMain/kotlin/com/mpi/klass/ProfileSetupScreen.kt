package com.mpi.klass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * First-time setup, one short screen per role:
 * - Student: only the four local selections (department, semester, shift,
 *   group). No account, nothing leaves the device.
 * - Teacher / admin: name, phone, department and shift.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSetupScreen(
    role: UserRole,
    initialProfile: AccountProfile,
    initialStudentSetup: StudentLocalSetup? = null,
    hindSiliguri: FontFamily,
    isDark: Boolean,
    localOnly: Boolean = false,
    onSaveAccount: suspend (AccountProfile) -> Result<Unit>,
    onSaveStudentSetup: (StudentLocalSetup) -> Unit = {},
    onComplete: (AccountProfile?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Student four selections
    var studentDept by remember {
        mutableStateOf(
            RoutineRules.normalizeDepartmentShort(initialStudentSetup?.department ?: "")
        )
    }
    var studentSemester by remember {
        mutableStateOf(
            RoutineRules.canonicalSemesterKey(initialStudentSetup?.semester ?: "")
        )
    }
    var studentShift by remember {
        mutableStateOf(
            initialStudentSetup?.shift?.takeIf { it.isNotBlank() }
                ?.let { RoutineRules.normalizeShift(it) } ?: ""
        )
    }
    var studentGroup by remember {
        mutableStateOf(initialStudentSetup?.section ?: "")
    }

    // Teacher / admin fields
    var name by remember { mutableStateOf(initialProfile.name) }
    var phone by remember { mutableStateOf(initialProfile.phone) }
    var department by remember {
        mutableStateOf(RoutineRules.normalizeDepartmentShort(initialProfile.department))
    }
    var shift by remember {
        mutableStateOf(
            initialProfile.shift.takeIf { it.isNotBlank() }
                ?.let { RoutineRules.normalizeShift(it) } ?: RoutineRules.SHIFT_1
        )
    }

    val studentComplete = studentDept.isNotBlank() &&
        studentSemester.isNotBlank() &&
        studentShift.isNotBlank() &&
        studentGroup.isNotBlank()

    MinimalScreenColumn {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            Text(
                text = if (localOnly) "My class" else "Your information",
                fontFamily = hindSiliguri,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (localOnly) {
                MinimalSectionLabel("Department", hindSiliguri)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RoutineRules.TECH_DEPARTMENTS.forEach { dept ->
                        MinimalChip(
                            label = dept,
                            selected = studentDept == dept,
                            hindSiliguri = hindSiliguri,
                            onClick = {
                                studentDept = dept
                                if (studentGroup.isNotBlank()) {
                                    studentGroup = RoutineRules.normalizeGroup(dept, studentGroup)
                                }
                            },
                        )
                    }
                }
                MinimalSectionLabel("Semester", hindSiliguri)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RoutineRules.ALL_SEMESTER_KEYS.forEach { sem ->
                        MinimalChip(
                            label = RoutineRules.semesterDisplayLabel(sem),
                            selected = studentSemester == sem,
                            hindSiliguri = hindSiliguri,
                            onClick = { studentSemester = sem },
                        )
                    }
                }
                MinimalSectionLabel("Shift", hindSiliguri)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2).forEach { item ->
                        MinimalChip(
                            label = item,
                            selected = studentShift == item,
                            hindSiliguri = hindSiliguri,
                            onClick = { studentShift = item },
                        )
                    }
                }
                MinimalSectionLabel("Group", hindSiliguri)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val groups = if (studentDept.isBlank()) {
                        listOf("Group A", "Group B", "Group C")
                    } else {
                        RoutineRules.groupsForDepartment(studentDept)
                    }
                    groups.forEach { group ->
                        MinimalChip(
                            label = group,
                            selected = studentGroup == group,
                            hindSiliguri = hindSiliguri,
                            onClick = { studentGroup = group },
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Name", fontFamily = hindSiliguri) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_name_input"),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    singleLine = true,
                    label = { Text("Phone", fontFamily = hindSiliguri) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_phone_input"),
                )
                MinimalSectionLabel("Department", hindSiliguri)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RoutineRules.ALL_TEACHER_DEPARTMENTS.forEach { dept ->
                        MinimalChip(
                            label = dept,
                            selected = department == dept,
                            hindSiliguri = hindSiliguri,
                            onClick = { department = dept },
                        )
                    }
                }
                MinimalSectionLabel("Shift", hindSiliguri)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2).forEach { item ->
                        MinimalChip(
                            label = item,
                            selected = shift == item,
                            hindSiliguri = hindSiliguri,
                            onClick = { shift = item },
                        )
                    }
                }
            }

            errorMsg?.let { message ->
                Text(
                    text = message,
                    fontFamily = hindSiliguri,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                enabled = !isSaving && if (localOnly) studentComplete else name.isNotBlank(),
                onClick = {
                    if (localOnly) {
                        onSaveStudentSetup(
                            StudentLocalSetup(
                                department = studentDept,
                                semester = studentSemester,
                                shift = studentShift,
                                section = RoutineRules.normalizeGroup(studentDept, studentGroup),
                            )
                        )
                        onComplete(null)
                    } else {
                        scope.launch {
                            isSaving = true
                            errorMsg = null
                            try {
                                val savedProfile = initialProfile.copy(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        department = department,
                                        shift = shift,
                                        profileSetupComplete = true,
                                        updatedAt = getCurrentTimeMillis(),
                                )
                                val result = onSaveAccount(savedProfile)
                                if (result.isSuccess) {
                                    onComplete(savedProfile)
                                } else {
                                    errorMsg = result.exceptionOrNull()?.message
                                        ?: "Could not save. Check network."
                                }
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_save_button"),
            ) {
                Text(if (isSaving) "Saving..." else "Save", fontFamily = hindSiliguri)
            }
        }
    }
}
