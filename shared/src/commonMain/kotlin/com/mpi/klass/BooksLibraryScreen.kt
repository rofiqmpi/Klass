package com.mpi.klass

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Subjects — the fixed BTEB Diploma in Engineering board list, view only.
 *
 * Subjects come straight from [BtebBooksCatalog]; nobody (admin included)
 * can add, edit or remove a subject in the app. Search and the department /
 * semester chips only filter what is shown.
 */
@Composable
fun SubjectsScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    topContentPadding: Dp = 0.dp,
    initialDept: String? = null,
    initialSem: String? = null,
    initialQuery: String = "",
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var dept by remember(initialDept) {
        mutableStateOf(
            initialDept?.let { RoutineRules.normalizeDepartmentShort(it) }
                ?.takeIf { it in RoutineRules.TECH_DEPARTMENTS } ?: "All"
        )
    }
    var semester by remember(initialSem) {
        mutableStateOf(
            initialSem?.let { RoutineRules.canonicalSemesterKey(it) }
                ?.takeIf { it.isNotBlank() } ?: "All"
        )
    }

    val subjects = remember(query, dept, semester) {
        val q = query.trim().lowercase()
        BtebBooksCatalog.books.filter { book ->
            val deptOk = dept == "All" || book.departmentSemesters.keys.any {
                RoutineRules.normalizeDepartmentShort(it) == dept
            }
            val semOk = semester == "All" || book.departmentSemesters.entries.any { (bookDept, sems) ->
                (dept == "All" || RoutineRules.normalizeDepartmentShort(bookDept) == dept) &&
                    sems.any { RoutineRules.canonicalSemesterKey(it) == semester }
            }
            val queryOk = q.isBlank() ||
                book.title.lowercase().contains(q) ||
                book.subjectCode.lowercase().contains(q)
            deptOk && semOk && queryOk
        }.sortedWith(compareBy<LibraryBook> { it.subjectCode }.thenBy { it.title })
    }

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        MinimalSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search subjects (${subjects.size})",
            hindSiliguri = hindSiliguri,
            testTag = "subjects_search_input",
        )
        MinimalChipRow(
            labels = listOf("All") + RoutineRules.TECH_DEPARTMENTS,
            selected = dept,
            hindSiliguri = hindSiliguri,
            onSelect = { dept = it },
        )
        MinimalChipRow(
            labels = listOf("All") + RoutineRules.ALL_SEMESTER_KEYS.map {
                RoutineRules.semesterDisplayLabel(it)
            },
            selected = if (semester == "All") "All" else RoutineRules.semesterDisplayLabel(semester),
            hindSiliguri = hindSiliguri,
            onSelect = { label ->
                semester = if (label == "All") {
                    "All"
                } else {
                    RoutineRules.ALL_SEMESTER_KEYS.firstOrNull {
                        RoutineRules.semesterDisplayLabel(it) == label
                    } ?: "All"
                }
            },
        )
        if (subjects.isEmpty()) {
            MinimalEmptyText("No subjects found", hindSiliguri)
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(subjects, key = { it.id }) { book ->
                    val depts = book.departmentSemesters.keys
                        .map { RoutineRules.normalizeDepartmentShort(it) }
                        .filter { it.isNotBlank() }
                        .distinct()
                    val detail = buildString {
                        append(book.subjectCode)
                        if (book.theoryClassesPerWeek > 0) {
                            append("  •  Theory ${book.theoryClassesPerWeek}/week")
                        }
                        if (book.practicalClassesPerWeek > 0) {
                            append("  •  Practical ${book.practicalClassesPerWeek}/week")
                            book.requiredLabSpecialty()?.let { append(" (${it.label})") }
                        }
                        if (depts.isNotEmpty()) {
                            append("\n")
                            append(depts.joinToString(", "))
                        }
                    }
                    MinimalListRow(
                        title = book.title,
                        leadingText = book.title.trim().firstOrNull()?.uppercase() ?: "S",
                        detail = detail,
                        hindSiliguri = hindSiliguri,
                        trailingText = book.credit.takeIf { it.isNotBlank() }?.let { "$it cr" },
                    )
                }
            }
        }
    }
}
