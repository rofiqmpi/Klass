package com.mpi.klass

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
 * Teachers — one plain list. Teachers add and update their own information;
 * this screen only shows it (admin may remove a teacher record).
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
    var isDeleting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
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

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        MinimalSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search teachers (${filtered.size})",
            hindSiliguri = hindSiliguri,
            testTag = "teachers_search_input",
        )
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
                            TextButton(
                                onClick = { teacherToDelete = teacher },
                                modifier = Modifier.padding(start = 52.dp),
                            ) {
                                Text("Remove teacher", fontFamily = hindSiliguri)
                            }
                        }
                    }
                }
            }
        }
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

