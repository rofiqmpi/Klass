package com.mpi.klass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Rooms — classrooms and lab rooms of the institute.
 *
 * Admin adds and updates rooms; everyone else only views the list. This is
 * the only dataset admin types in by hand (subjects are the fixed board
 * list, teachers enter their own information).
 */
@Composable
fun ClassroomManagementScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    canEdit: Boolean = false,
    topContentPadding: Dp = 0.dp,
    onFullScreenOverlayChange: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<ClassroomItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("All") }
    var editing by remember { mutableStateOf<ClassroomItem?>(null) }
    var isAdding by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(isAdding, editing) {
        onFullScreenOverlayChange(isAdding || editing != null)
    }
    DisposableEffect(Unit) {
        onDispose { onFullScreenOverlayChange(false) }
    }

    fun refresh() {
        scope.launch {
            isLoading = true
            try {
                rooms = dedupeClassroomsByRoomNumber(fetchClassroomsFromFirestore())
                    .sortedBy { it.roomNumber.lowercase() }
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val filtered = remember(rooms, query, typeFilter) {
        val q = query.trim().lowercase()
        rooms.filter { room ->
            val typeOk = when (typeFilter) {
                "Theory" -> room.roomType == ClassroomType.THEORY
                "Labs" -> room.roomType == ClassroomType.LAB
                else -> true
            }
            val queryOk = q.isBlank() ||
                room.roomNumber.lowercase().contains(q) ||
                room.buildingOrFloor.lowercase().contains(q) ||
                room.effectiveNearestDepartments().any { it.lowercase().contains(q) } ||
                room.effectiveLabSpecialty().label.lowercase().contains(q)
            typeOk && queryOk
        }
    }

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                MinimalSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search rooms (${filtered.size})",
                    hindSiliguri = hindSiliguri,
                    testTag = "rooms_search_input",
                )
            }
            if (canEdit) {
                Button(
                    onClick = { isAdding = true },
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .testTag("add_classroom_button"),
                ) {
                    Text("Add", fontFamily = hindSiliguri)
                }
            }
        }
        MinimalChipRow(
            labels = listOf("All", "Theory", "Labs"),
            selected = typeFilter,
            hindSiliguri = hindSiliguri,
            onSelect = { typeFilter = it },
        )
        when {
            isLoading && rooms.isEmpty() -> MinimalLoading()
            filtered.isEmpty() -> MinimalEmptyText(
                if (canEdit) "No rooms yet. Tap Add." else "No rooms yet",
                hindSiliguri,
            )
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered, key = { it.id.ifBlank { it.roomNumber } }) { room ->
                    val detail = buildString {
                        append(if (room.roomType == ClassroomType.LAB) room.effectiveLabSpecialty().label else "Theory room")
                        if (room.buildingOrFloor.isNotBlank()) append("  •  ${room.buildingOrFloor}")
                        val near = room.effectiveNearestDepartments()
                        if (near.isNotEmpty()) append("\nNear ${near.joinToString(", ")}")
                    }
                    MinimalListRow(
                        title = room.roomNumber,
                        leadingText = if (room.roomType == ClassroomType.LAB) "L" else "R",
                        detail = detail,
                        hindSiliguri = hindSiliguri,
                        trailingText = room.shifts.joinToString(" + ") {
                            if (RoutineRules.normalizeShift(it) == RoutineRules.SHIFT_2) "2nd" else "1st"
                        },
                        onClick = if (canEdit) {
                            { editing = room }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    if (canEdit && (isAdding || editing != null)) {
        RoomEditorDialog(
            initial = editing,
            hindSiliguri = hindSiliguri,
            isBusy = isBusy,
            onDismiss = {
                if (!isBusy) {
                    isAdding = false
                    editing = null
                }
            },
            onSave = { room ->
                scope.launch {
                    isBusy = true
                    try {
                        val result = saveClassroomInFirestore(room)
                        if (result.isSuccess) {
                            showToast("Room saved")
                            isAdding = false
                            editing = null
                            refresh()
                        } else {
                            showToast("Could not save room")
                        }
                    } finally {
                        isBusy = false
                    }
                }
            },
            onDelete = editing?.let { room ->
                {
                    scope.launch {
                        isBusy = true
                        try {
                            deleteClassroomFromFirestore(room.id)
                            showToast("Room deleted")
                            editing = null
                            refresh()
                        } finally {
                            isBusy = false
                        }
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomEditorDialog(
    initial: ClassroomItem?,
    hindSiliguri: FontFamily,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ClassroomItem) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var roomNumber by remember(initial) { mutableStateOf(initial?.roomNumber ?: "") }
    var building by remember(initial) { mutableStateOf(initial?.buildingOrFloor ?: "") }
    var isLab by remember(initial) { mutableStateOf(initial?.roomType == ClassroomType.LAB) }
    var specialty by remember(initial) {
        mutableStateOf(LabSpecialty.fromRaw(initial?.labSpecialty) ?: LabSpecialty.GENERAL)
    }
    var nearDepts by remember(initial) {
        mutableStateOf(initial?.effectiveNearestDepartments()?.toSet() ?: emptySet())
    }
    var shift1 by remember(initial) {
        mutableStateOf(initial == null || RoutineRules.SHIFT_1 in initial.shifts)
    }
    var shift2 by remember(initial) {
        mutableStateOf(initial == null || RoutineRules.SHIFT_2 in initial.shifts)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Add room" else "Edit room",
                fontFamily = hindSiliguri,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = roomNumber,
                    onValueChange = { roomNumber = it },
                    singleLine = true,
                    label = { Text("Room number / lab name", fontFamily = hindSiliguri) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_number_input"),
                )
                OutlinedTextField(
                    value = building,
                    onValueChange = { building = it },
                    singleLine = true,
                    label = { Text("Building / floor", fontFamily = hindSiliguri) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Lab room", fontFamily = hindSiliguri)
                    Switch(checked = isLab, onCheckedChange = { isLab = it })
                }
                if (isLab) {
                    Text("Lab type", fontFamily = hindSiliguri)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LabSpecialty.entries.forEach { item ->
                            MinimalChip(
                                label = item.label,
                                selected = specialty == item,
                                hindSiliguri = hindSiliguri,
                                onClick = { specialty = item },
                            )
                        }
                    }
                }
                Text("Near departments", fontFamily = hindSiliguri)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RoutineRules.TECH_DEPARTMENTS.forEach { dept ->
                        MinimalChip(
                            label = dept,
                            selected = dept in nearDepts,
                            hindSiliguri = hindSiliguri,
                            onClick = {
                                nearDepts = if (dept in nearDepts) nearDepts - dept else nearDepts + dept
                            },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("1st shift", fontFamily = hindSiliguri)
                    Switch(checked = shift1, onCheckedChange = { shift1 = it })
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("2nd shift", fontFamily = hindSiliguri)
                    Switch(checked = shift2, onCheckedChange = { shift2 = it })
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete, enabled = !isBusy) {
                        Text("Delete room", fontFamily = hindSiliguri)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && roomNumber.isNotBlank() && (shift1 || shift2),
                onClick = {
                    val cleanRoom = roomNumber.trim()
                    val sortedNear = RoutineRules.TECH_DEPARTMENTS.filter { it in nearDepts }
                    val id = initial?.id?.takeIf { it.isNotBlank() }
                        ?: ("room_" + cleanRoom.lowercase()
                            .replace(Regex("[^a-z0-9]+"), "_").trim('_') +
                            "_" + getCurrentTimeMillis())
                    onSave(
                        ClassroomItem(
                            id = id,
                            roomNumber = cleanRoom,
                            buildingOrFloor = building.trim(),
                            roomType = if (isLab) ClassroomType.LAB else ClassroomType.THEORY,
                            department = "ALL",
                            nearestDepartment = sortedNear.joinToString(", "),
                            nearestDepartments = sortedNear,
                            shifts = buildList {
                                if (shift1) add(RoutineRules.SHIFT_1)
                                if (shift2) add(RoutineRules.SHIFT_2)
                            },
                            capacity = initial?.capacity ?: 40,
                            labSpecialty = if (isLab) specialty.key else "",
                            updatedAt = getCurrentTimeMillis(),
                        )
                    )
                },
                modifier = Modifier.testTag("save_room_button"),
            ) {
                Text(if (initial == null) "Save" else "Update", fontFamily = hindSiliguri)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel", fontFamily = hindSiliguri)
            }
        },
    )
}
