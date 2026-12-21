package com.mpi.klass

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Teachers — managed here: add a teacher, edit their information and
 * preferred subjects, or remove the record. Teachers never sign in.
 */
@Composable
fun TeachersDirectoryScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    canEdit: Boolean = false,
    topContentPadding: Dp = 0.dp,
    onFullScreenOverlayChange: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var teachers by remember { mutableStateOf<List<TeacherDirectoryItem>>(emptyList()) }
    var prefsByEmail by remember { mutableStateOf<Map<String, TeacherSchedulingPref>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("All") }
    var expandedEmail by remember { mutableStateOf<String?>(null) }
    var teacherToDelete by remember { mutableStateOf<TeacherDirectoryItem?>(null) }
    var editingTeacher by remember { mutableStateOf<TeacherDirectoryItem?>(null) }
    var showAddTeacher by remember { mutableStateOf(false) }
    var newTeacherName by remember { mutableStateOf("") }
    var newTeacherEmail by remember { mutableStateOf("") }
    var isAdding by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    var reloadKey by remember { mutableStateOf(0) }
    LaunchedEffect(reloadKey) {
        isLoading = true
        try {
            teachers = RoleConfig.fetchLoggedInTeachers()
            prefsByEmail = fetchAllTeacherSchedulingPrefsFromFirestore()
                .associateBy { it.email.trim().lowercase() }
        } finally {
            isLoading = false
        }
    }

    val filtered = remember(teachers, query, dept) {
        val q = query.trim().lowercase()
        teachers.filter { teacher ->
            val deptOk = dept == "All" ||
                RoutineRules.normalizeDepartmentShort(teacher.department)
                    .equals(dept, ignoreCase = true)
            val queryOk = q.isBlank() ||
                teacher.name.lowercase().contains(q) ||
                teacher.email.lowercase().contains(q) ||
                teacher.department.lowercase().contains(q) ||
                teacher.phone.lowercase().contains(q)
            deptOk && queryOk
        }.sortedBy { it.name.lowercase() }
    }

    val subjectTitleByCode = remember {
        BtebBooksCatalog.books.associate { it.subjectCode.trim() to it.title }
    }

    editingTeacher?.let { teacher ->
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                TextButton(onClick = { editingTeacher = null; reloadKey++ }) {
                    Text("← Teachers", fontFamily = hindSiliguri)
                }
                Text(
                    teacher.name.ifBlank { teacher.email },
                    fontFamily = hindSiliguri,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            MyPreferencesScreen(
                email = teacher.email,
                userName = teacher.name,
                isDark = isDark,
                hindSiliguri = hindSiliguri,
                onSaved = { pref ->
                    scope.launch {
                        RoleConfig.saveTeacherProfile(pref.email, pref.name, null)
                        editingTeacher = null
                        reloadKey++
                    }
                },
            )
        }
        return
    }

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        MinimalSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search teachers (${filtered.size})",
            hindSiliguri = hindSiliguri,
            testTag = "teachers_search_input",
        )
        if (canEdit) {
            Button(
                onClick = { showAddTeacher = true },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            ) { Text("Add teacher", fontFamily = hindSiliguri) }
        }
        MinimalChipRow(
            labels = listOf("All") + RoutineRules.ALL_TEACHER_DEPARTMENTS,
            selected = dept,
            hindSiliguri = hindSiliguri,
            onSelect = { dept = it },
        )
        when {
            isLoading && teachers.isEmpty() -> MinimalLoading()
            filtered.isEmpty() -> MinimalEmptyText("No teachers yet", hindSiliguri)
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered, key = { it.email }) { teacher ->
                    val pref = prefsByEmail[teacher.email.trim().lowercase()]
                    val expanded = expandedEmail == teacher.email
                    val detail = buildString {
                        val deptLabel = RoutineRules.normalizeDepartmentShort(teacher.department)
                        if (deptLabel.isNotBlank()) append(deptLabel)
                        if (teacher.shift.isNotBlank()) {
                            if (isNotEmpty()) append("  •  ")
                            append(RoutineRules.normalizeShift(teacher.shift))
                        }
                        if (teacher.phone.isNotBlank()) {
                            if (isNotEmpty()) append("\n")
                            append(teacher.phone)
                        }
                        if (expanded) {
                            val codes = pref?.effectivePreferredSubjectCodes().orEmpty()
                            if (codes.isNotEmpty()) {
                                append("\n")
                                append(
                                    codes.joinToString(", ") { code ->
                                        subjectTitleByCode[code.trim()] ?: code
                                    }
                                )
                            }
                            if (pref != null && pref.maxClassesPerWeek > 0) {
                                append("\nMax ${pref.maxClassesPerWeek} classes/week")
                            }
                        }
                    }
                    Column {
                        MinimalListRow(
                            title = teacher.name.ifBlank { teacher.email.substringBefore("@") },
                            detail = detail,
                            hindSiliguri = hindSiliguri,
                            leadingText = teacher.name.trim().firstOrNull()?.uppercase()
                                ?: teacher.email.firstOrNull()?.uppercase() ?: "?",
                            onClick = {
                                expandedEmail = if (expanded) null else teacher.email
                            },
                        )
                        if (expanded && canEdit) {
                            Row(modifier = Modifier.padding(start = 52.dp)) {
                                TextButton(onClick = { editingTeacher = teacher }) {
                                    Text("Edit information", fontFamily = hindSiliguri)
                                }
                                TextButton(onClick = { teacherToDelete = teacher }) {
                                    Text("Remove teacher", fontFamily = hindSiliguri)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTeacher) {
        AlertDialog(
            onDismissRequest = { if (!isAdding) showAddTeacher = false },
            title = { Text("Add teacher", fontFamily = hindSiliguri) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newTeacherName,
                        onValueChange = { newTeacherName = it },
                        label = { Text("Name", fontFamily = hindSiliguri) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = newTeacherEmail,
                        onValueChange = { newTeacherEmail = it },
                        label = { Text("Email (record id)", fontFamily = hindSiliguri) },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isAdding && newTeacherName.isNotBlank() &&
                        newTeacherEmail.contains("@"),
                    onClick = {
                        scope.launch {
                            isAdding = true
                            try {
                                val email = newTeacherEmail.trim().lowercase()
                                val result = RoleConfig.saveTeacherProfile(
                                    email, newTeacherName.trim(), null,
                                )
                                if (result.isSuccess) {
                                    showAddTeacher = false
                                    editingTeacher = TeacherDirectoryItem(
                                        email = email,
                                        name = newTeacherName.trim(),
                                    )
                                    newTeacherName = ""
                                    newTeacherEmail = ""
                                } else {
                                    showToast("Could not add teacher")
                                }
                            } finally {
                                isAdding = false
                            }
                        }
                    },
                ) { Text("Add", fontFamily = hindSiliguri) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddTeacher = false },
                    enabled = !isAdding,
                ) { Text("Cancel", fontFamily = hindSiliguri) }
            },
        )
    }

    teacherToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isDeleting) teacherToDelete = null },
            title = { Text("Remove teacher?", fontFamily = hindSiliguri) },
            text = {
                Text(
                    "${target.name.ifBlank { target.email }} (${target.email})",
                    fontFamily = hindSiliguri,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        scope.launch {
                            isDeleting = true
                            try {
                                val result = RoleConfig.deleteTeacherFromDatabase(target.email)
                                if (result.isSuccess) {
                                    teachers = teachers.filterNot {
                                        it.email.equals(target.email, ignoreCase = true)
                                    }
                                    teacherToDelete = null
                                    showToast("Teacher removed")
                                } else {
                                    showToast("Could not remove teacher")
                                }
                            } finally {
                                isDeleting = false
                            }
                        }
                    },
                ) {
                    Text("Remove", fontFamily = hindSiliguri)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { teacherToDelete = null },
                    enabled = !isDeleting,
                ) {
                    Text("Cancel", fontFamily = hindSiliguri)
                }
            },
        )
    }
}

