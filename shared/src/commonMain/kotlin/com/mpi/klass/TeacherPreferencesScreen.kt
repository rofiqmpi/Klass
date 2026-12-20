package com.mpi.klass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * My preferences — a teacher's own information for routine generation:
 * department, shift, the board subjects they prefer to teach, their weekly
 * class cap and the times they are unavailable. Only the teacher edits this.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyPreferencesScreen(
    email: String,
    userName: String,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    topContentPadding: Dp = 0.dp,
    isOnboardingPrompt: Boolean = false,
    onFullScreenOverlayChange: (Boolean) -> Unit = {},
    onSaved: (TeacherSchedulingPref) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val cleanEmail = email.trim().lowercase()
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var teacherName by remember(cleanEmail) { mutableStateOf(userName) }
    var department by remember(cleanEmail) { mutableStateOf("CST") }
    var shift by remember(cleanEmail) { mutableStateOf(RoutineRules.SHIFT_1) }
    var timePreference by remember(cleanEmail) { mutableStateOf(TeacherTimePreference.ANY) }
    var maxPerWeek by remember(cleanEmail) { mutableIntStateOf(0) }
    var selectedCodes by remember(cleanEmail) { mutableStateOf<Set<String>>(emptySet()) }
    var unavailable by remember(cleanEmail) { mutableStateOf<Set<String>>(emptySet()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(cleanEmail) {
        isLoading = true
        try {
            val existing = if (cleanEmail.isNotBlank()) {
                fetchTeacherSchedulingPrefFromFirestore(cleanEmail)
            } else {
                null
            }
            val profile = if (cleanEmail.isNotBlank()) {
                RoleConfig.fetchAccountProfile(cleanEmail)
            } else {
                null
            }
            if (existing != null) {
                teacherName = existing.name.ifBlank { userName }
                department = RoutineRules.normalizeDepartmentShort(
                    existing.department.ifBlank { profile?.department ?: "CST" }
                ).ifBlank { "CST" }
                shift = RoutineRules.normalizeShift(
                    existing.shift.ifBlank { profile?.shift ?: RoutineRules.SHIFT_1 }
                )
                timePreference = existing.timePreference
                maxPerWeek = existing.maxClassesPerWeek
                selectedCodes = existing.effectivePreferredSubjectCodes()
                    .map { it.trim() }.filter { it.isNotBlank() }.toSet()
                unavailable = existing.unavailableTimes
                    .map { it.trim() }.filter { it.isNotBlank() }.toSet()
            } else if (profile != null) {
                teacherName = profile.name.ifBlank { userName }
                val profDept = RoutineRules.normalizeDepartmentShort(profile.department)
                if (profDept.isNotBlank()) department = profDept
                if (profile.shift.isNotBlank()) shift = RoutineRules.normalizeShift(profile.shift)
            }
        } finally {
            isLoading = false
        }
    }

    val visibleSubjects = remember(department, query) {
        val q = query.trim().lowercase()
        BtebBooksCatalog.books.filter { book ->
            val deptOk = if (department == "Non-Tech") {
                book.departmentSemesters.keys.any {
                    RoutineRules.normalizeDepartmentShort(it) == "Non-Tech"
                } || book.subjectCode.trim().let {
                    it.startsWith("257") || it.startsWith("258") || it.startsWith("259")
                }
            } else {
                book.departmentSemesters.keys.any {
                    RoutineRules.normalizeDepartmentShort(it) == department
                }
            }
            val queryOk = q.isBlank() ||
                book.title.lowercase().contains(q) ||
                book.subjectCode.lowercase().contains(q)
            deptOk && queryOk
        }.distinctBy { it.subjectCode.trim() }
            .sortedWith(compareBy<LibraryBook> { it.subjectCode }.thenBy { it.title })
    }

    fun save() {
        if (cleanEmail.isBlank()) {
            showToast("Sign in required")
            return
        }
        if (selectedCodes.isEmpty()) {
            showToast("Select at least one subject")
            return
        }
        scope.launch {
            isSaving = true
            try {
                // Semester map kept in sync for older readers; the flat
                // preferred list is the source the engine checks first.
                val semesterMap = linkedMapOf<String, MutableList<String>>()
                BtebBooksCatalog.books
                    .filter { it.subjectCode.trim() in selectedCodes }
                    .forEach { book ->
                        book.departmentSemesters.values.flatten()
                            .map { RoutineRules.canonicalSemesterKey(it) }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .forEach { sem ->
                                val list = semesterMap.getOrPut(sem) { mutableListOf() }
                                if (book.subjectCode.trim() !in list) {
                                    list.add(book.subjectCode.trim())
                                }
                            }
                    }
                val pref = TeacherSchedulingPref(
                    email = cleanEmail,
                    name = teacherName.ifBlank { cleanEmail.substringBefore("@") },
                    department = department,
                    shift = shift,
                    timePreference = timePreference,
                    preferredSubjectCodes = selectedCodes.sorted(),
                    maxClassesPerWeek = maxPerWeek,
                    unavailableTimes = unavailable.sorted(),
                    semesterSubjects = semesterMap.mapValues { it.value.sorted() },
                    schedulingSetupComplete = true,
                    updatedAt = getCurrentTimeMillis(),
                )
                val result = saveTeacherSchedulingPrefInFirestore(pref)
                if (result.isSuccess) {
                    showToast("Preferences saved")
                    onSaved(pref)
                } else {
                    showToast("Could not save. Check network.")
                }
            } finally {
                isSaving = false
            }
        }
    }

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        if (isLoading) {
            MinimalLoading()
            return@MinimalScreenColumn
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = "${selectedCodes.size} subjects selected",
                fontFamily = hindSiliguri,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { save() },
                enabled = !isSaving && selectedCodes.isNotEmpty(),
                modifier = Modifier.testTag("save_teacher_preferences_button"),
            ) {
                Text(if (isSaving) "Saving..." else "Save", fontFamily = hindSiliguri)
            }
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                MinimalSectionLabel("Department", hindSiliguri)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2).forEach { item ->
                        MinimalChip(
                            label = item,
                            selected = shift == item,
                            hindSiliguri = hindSiliguri,
                            onClick = { shift = item },
                        )
                    }
                }
                MinimalSectionLabel("Preferred time", hindSiliguri)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    TeacherTimePreference.entries.forEach { item ->
                        MinimalChip(
                            label = item.label,
                            selected = timePreference == item,
                            hindSiliguri = hindSiliguri,
                            onClick = { timePreference = item },
                        )
                    }
                }
                MinimalSectionLabel("Max classes per week (0 = no limit)", hindSiliguri)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Button(
                        onClick = { maxPerWeek = (maxPerWeek - 1).coerceAtLeast(0) },
                        enabled = maxPerWeek > 0,
                    ) {
                        Text("−", fontFamily = hindSiliguri)
                    }
                    Text(
                        text = maxPerWeek.toString(),
                        fontFamily = hindSiliguri,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(onClick = { maxPerWeek = (maxPerWeek + 1).coerceAtMost(40) }) {
                        Text("+", fontFamily = hindSiliguri)
                    }
                }
                MinimalSectionLabel("Unavailable times", hindSiliguri)
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    RoutineRules.WORKING_DAYS.forEach { day ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = day.take(3),
                                fontFamily = hindSiliguri,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            (0 until 7).forEach { period ->
                                val key = "$day:$period"
                                MinimalChip(
                                    label = (period + 1).toString(),
                                    selected = key in unavailable,
                                    hindSiliguri = hindSiliguri,
                                    onClick = {
                                        unavailable = if (key in unavailable) {
                                            unavailable - key
                                        } else {
                                            unavailable + key
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                MinimalSectionLabel("Subjects I prefer to teach", hindSiliguri)
                MinimalSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search subjects",
                    hindSiliguri = hindSiliguri,
                    testTag = "my_preferences_search_input",
                )
            }
            if (visibleSubjects.isEmpty()) {
                item { MinimalEmptyText("No subjects found", hindSiliguri) }
            }
            items(visibleSubjects, key = { it.subjectCode.trim() }) { book ->
                val code = book.subjectCode.trim()
                val isSelected = code in selectedCodes
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable {
                            selectedCodes = if (isSelected) {
                                selectedCodes - code
                            } else {
                                selectedCodes + code
                            }
                        },
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Checkbox(
                        checked = code in selectedCodes,
                        onCheckedChange = { checked ->
                            selectedCodes = if (checked) selectedCodes + code else selectedCodes - code
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = book.title,
                            fontFamily = hindSiliguri,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = code,
                            fontFamily = hindSiliguri,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                }
            }
        }
    }
}
