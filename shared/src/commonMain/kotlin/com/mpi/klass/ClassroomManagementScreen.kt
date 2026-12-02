package com.mpi.klass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpi.klass.theme.BookIcon
import com.mpi.klass.theme.ProSectionLabel
import com.mpi.klass.theme.CheckIcon
import com.mpi.klass.theme.ChevronRightIcon
import com.mpi.klass.theme.ClockIcon
import com.mpi.klass.theme.DoorOpenIcon
import com.mpi.klass.theme.EditIcon
import com.mpi.klass.theme.GraduationCapIcon
import com.mpi.klass.theme.KlassFeaturePalette
import com.mpi.klass.theme.LayerGroupIcon
import com.mpi.klass.theme.LocationDotIcon
import com.mpi.klass.theme.MoreVertIcon
import com.mpi.klass.theme.PersonIcon
import com.mpi.klass.theme.PlusIcon
import com.mpi.klass.theme.RefreshIcon
import com.mpi.klass.theme.SparkleIcon
import com.mpi.klass.theme.TrashCanIcon
import com.mpi.klass.theme.VisualIconChip
import kotlinx.coroutines.launch

@Composable
fun ClassroomManagementScreen(
    isDark: Boolean,
    hindSiliguri: FontFamily,
    canEdit: Boolean = true,
    topContentPadding: Dp = 72.dp,
    onFullScreenOverlayChange: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val classroomAccent = KlassFeaturePalette.routine(isDark)
    val theoryAccent = KlassFeaturePalette.routine(isDark)
    val errorAccent = KlassFeaturePalette.error(isDark)

    var rooms by remember { mutableStateOf<List<ClassroomItem>>(emptyList()) }
    var routinePlan by remember { mutableStateOf<RoutinePlan?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var typeFilter by remember { mutableStateOf<ClassroomType?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var editingRoom by remember { mutableStateOf<ClassroomItem?>(null) }
    var isAddEditorOpen by remember { mutableStateOf(false) }
    var inspectScheduleRoom by remember { mutableStateOf<ClassroomItem?>(null) }
    var confirmDeleteRoom by remember { mutableStateOf<ClassroomItem?>(null) }
    var confirmFreshReset by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val anyOverlay = isAddEditorOpen || editingRoom != null || inspectScheduleRoom != null || confirmDeleteRoom != null || confirmFreshReset
    LaunchedEffect(anyOverlay) {
        onFullScreenOverlayChange(anyOverlay)
    }
    DisposableEffect(Unit) {
        onDispose { onFullScreenOverlayChange(false) }
    }

    fun refreshAll() {
        scope.launch {
            isLoading = true
            try {
                rooms = fetchClassroomsFromFirestore()
                routinePlan = fetchRoutinePlanFromFirestore("master_6m_published")
                    ?: fetchRoutinePlanFromFirestore("master_6m")
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshAll()
    }

    val filteredRooms = remember(rooms, typeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        rooms.filter { r ->
            val typeOk = typeFilter == null || r.roomType == typeFilter
            val queryOk = q.isBlank() ||
                r.roomNumber.lowercase().contains(q) ||
                r.buildingOrFloor.lowercase().contains(q) ||
                r.nearestDepartment.lowercase().contains(q) ||
                r.effectiveNearestDepartments().any { it.lowercase().contains(q) } ||
                r.effectiveLabSpecialty().label.lowercase().contains(q) ||
                r.department.lowercase().contains(q)
            typeOk && queryOk
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MinimalBackdrop(isDark = isDark, focusAccent = classroomAccent.primary) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (topContentPadding > 0.dp) {
                    Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                    Spacer(modifier = Modifier.height(topContentPadding))
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 960.dp),
                ) {
                    // Single Search + Colored Actions Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MinimalSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Search rooms & labs (${filteredRooms.size})",
                            accent = classroomAccent.primary,
                            isDark = isDark,
                            hindSiliguri = hindSiliguri,
                            modifier = Modifier.weight(1f),
                        )

                        KlassHeaderIconButton(
                            icon = RefreshIcon,
                            contentDescription = "Refresh classrooms".localized(),
                            isDark = isDark,
                            containerColor = classroomAccent.softTint,
                            iconTint = classroomAccent.primary,
                            borderColor = classroomAccent.borderTint,
                            isLoading = isLoading,
                            enabled = !isLoading,
                            testTag = "classroom_refresh_button",
                            onClick = { refreshAll() },
                        )

                        if (canEdit && rooms.isNotEmpty()) {
                            KlassHeaderIconButton(
                                icon = TrashCanIcon,
                                contentDescription = "Reset all rooms".localized(),
                                isDark = isDark,
                                containerColor = errorAccent.softTint,
                                iconTint = errorAccent.primary,
                                borderColor = errorAccent.borderTint,
                                visualSize = 40.dp,
                                iconSize = 18.dp,
                                testTag = "reset_classrooms_button",
                                onClick = { confirmFreshReset = true },
                            )
                        }
                    }

                    // Colored Filter Chips Row
                    val chips = remember {
                        listOf(
                            null to "All",
                            ClassroomType.THEORY to "Theory",
                            ClassroomType.LAB to "Labs",
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(chips) { _, (typeVal, label) ->
                            val chipAccent = cs.primary
                            MinimalIconChip(
                                label = label,
                                selected = typeFilter == typeVal,
                                accent = chipAccent,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                                onClick = { typeFilter = typeVal },
                            )
                        }
                    }

                    SocialSectionDividerBand(isDark = isDark, height = 6.dp)

                    when {
                        isLoading && rooms.isEmpty() -> {
                            KlassRowListSkeleton(
                                isDark = isDark,
                                showHeaderBar = true,
                                showChipRow = true,
                                showActionPill = false,
                                badgeSize = 46.dp,
                                badgeCornerRadius = 14.dp,
                            )
                        }

                        filteredRooms.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    KlassEmptyState(
                                        icon = DoorOpenIcon,
                                        title = "No Classrooms Found".localized(),
                                        subtitle = if (canEdit) {
                                            "Tap Add Room to configure theory rooms and labs, or load realistic MPI demo campus rooms & teachers."
                                        } else {
                                            "No classroom schedule data is available yet."
                                        },
                                        accent = classroomAccent.primary,
                                        isDark = isDark,
                                        hindSiliguri = hindSiliguri,
                                        actionLabel = if (canEdit) "Add Room" else null,
                                        onActionClick = if (canEdit) {
                                            {
                                                editingRoom = null
                                                isAddEditorOpen = true
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                    if (canEdit && rooms.isEmpty()) {
                                        KlassTonalButton(
                                            text = if (isBusy) "Loading Demo Campus..." else "Load Demo Campus (Rooms & Teachers)",
                                            icon = SparkleIcon,
                                            accent = theoryAccent.primary,
                                            isDark = isDark,
                                            hindSiliguri = hindSiliguri,
                                            enabled = !isBusy,
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    try {
                                                        val res = CampusDemoCatalog.seedDemoCampusToFirestore()
                                                        res.onSuccess { (rCount, tCount) ->
                                                            showToast("Loaded $rCount rooms & $tCount teachers!")
                                                            refreshAll()
                                                        }.onFailure { err ->
                                                            showToast(err.message ?: "Failed to load demo campus data.")
                                                        }
                                                    } finally {
                                                        isBusy = false
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            val allEntries = routinePlan?.entries ?: emptyList()
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                // Visual room tiles: always two columns.
                                val cols = 2
                                val indexedRows = remember(filteredRooms, cols) {
                                    filteredRooms.withIndex().chunked(cols)
                                }

                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = if (canEdit) 88.dp else 24.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(
                                        items = indexedRows,
                                        key = { rowIdx, row ->
                                            row.firstOrNull()?.value?.id ?: "room_row_$rowIdx"
                                        },
                                    ) { rowIdx, rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            rowItems.forEach { indexed ->
                                                val room = indexed.value
                                                val occupiedCount = remember(allEntries, room.roomNumber) {
                                                    allEntries.count {
                                                        it.roomNumber.trim().equals(room.roomNumber.trim(), ignoreCase = true)
                                                    }
                                                }
                                                val isLab = room.roomType == ClassroomType.LAB
                                                val roomAccent = if (isLab) classroomAccent else theoryAccent
                                                val nearDepts = room.effectiveNearestDepartments()

                                                Box(modifier = Modifier.weight(1f)) {
                                                    AnimatedStaggeredItem(index = rowIdx) {
                                                        var menuExpanded by remember { mutableStateOf(false) }

                                                        // Visual room tile: big door icon, big
                                                        // room number, type + slots as chips.
                                                        Surface(
                                                            onClick = { inspectScheduleRoom = room },
                                                            shape = RoundedCornerShape(20.dp),
                                                            color = roomAccent.softTint,
                                                            border = BorderStroke(1.dp, roomAccent.borderTint),
                                                            shadowElevation = 0.dp,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("room_card_${room.roomNumber}"),
                                                        ) {
                                                            Column(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(14.dp),
                                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.Top,
                                                                ) {
                                                                    Surface(
                                                                        shape = CircleShape,
                                                                        color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f),
                                                                        border = BorderStroke(0.75.dp, roomAccent.borderTint),
                                                                        modifier = Modifier.size(48.dp),
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                                            Icon(
                                                                                imageVector = DoorOpenIcon,
                                                                                contentDescription = null,
                                                                                tint = roomAccent.primary,
                                                                                modifier = Modifier.size(24.dp),
                                                                            )
                                                                        }
                                                                    }
                                                                    if (canEdit) {
                                                                        Box {
                                                                            IconButton(
                                                                                onClick = { menuExpanded = true },
                                                                                modifier = Modifier.size(48.dp),
                                                                            ) {
                                                                                com.mpi.klass.theme.TelegramAnimatedIcon(
                                                                                    icon = MoreVertIcon,
                                                                                    contentDescription = "Room actions".localized(),
                                                                                    tint = cs.onSurfaceVariant,
                                                                                    size = 18.dp,
                                                                                )
                                                                            }

                                                                            DropdownMenu(
                                                                                expanded = menuExpanded,
                                                                                onDismissRequest = { menuExpanded = false },
                                                                                containerColor = cs.surfaceContainerLow,
                                                                            ) {
                                                                                DropdownMenuItem(
                                                                                    text = { Text("Edit".localized(), fontFamily = hindSiliguri) },
                                                                                    leadingIcon = {
                                                                                        com.mpi.klass.theme.TelegramAnimatedIcon(
                                                                                            icon = EditIcon,
                                                                                            contentDescription = null,
                                                                                            tint = classroomAccent.primary,
                                                                                            size = 18.dp,
                                                                                        )
                                                                                    },
                                                                                    onClick = {
                                                                                        menuExpanded = false
                                                                                        editingRoom = room
                                                                                        isAddEditorOpen = true
                                                                                    },
                                                                                )
                                                                                DropdownMenuItem(
                                                                                    text = { Text("Delete".localized(), color = errorAccent.primary, fontFamily = hindSiliguri) },
                                                                                    leadingIcon = {
                                                                                        com.mpi.klass.theme.TelegramAnimatedIcon(
                                                                                            icon = TrashCanIcon,
                                                                                            contentDescription = null,
                                                                                            tint = errorAccent.primary,
                                                                                            size = 18.dp,
                                                                                        )
                                                                                    },
                                                                                    onClick = {
                                                                                        menuExpanded = false
                                                                                        confirmDeleteRoom = room
                                                                                    },
                                                                                )
                                                                            }
                                                                        }
                                                                    } else {
                                                                        com.mpi.klass.theme.TelegramAnimatedIcon(
                                                                            icon = ChevronRightIcon,
                                                                            contentDescription = null,
                                                                            tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                                                            size = 18.dp,
                                                                            modifier = Modifier.padding(top = 14.dp),
                                                                        )
                                                                    }
                                                                }
                                                                Text(
                                                                    text = "Room ${room.roomNumber}",
                                                                    fontSize = 18.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontFamily = hindSiliguri,
                                                                    color = cs.onSurface,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                                Row(
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                ) {
                                                                    VisualIconChip(
                                                                        icon = DoorOpenIcon,
                                                                        label = if (isLab) room.effectiveLabSpecialty().label else "Theory",
                                                                        accent = roomAccent.primary,
                                                                        isDark = isDark,
                                                                        hindSiliguri = hindSiliguri,
                                                                    )
                                                                    VisualIconChip(
                                                                        icon = ClockIcon,
                                                                        label = "$occupiedCount slots",
                                                                        accent = roomAccent.primary,
                                                                        isDark = isDark,
                                                                        hindSiliguri = hindSiliguri,
                                                                    )
                                                                }
                                                                if (room.buildingOrFloor.isNotBlank() || nearDepts.isNotEmpty()) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = LocationDotIcon,
                                                                            contentDescription = null,
                                                                            tint = cs.onSurfaceVariant,
                                                                            modifier = Modifier.size(13.dp),
                                                                        )
                                                                        Text(
                                                                            text = listOfNotNull(
                                                                                nearDepts.takeIf { it.isNotEmpty() }?.let { "Near ${it.joinToString(", ")}" } ?: "All Depts",
                                                                                room.buildingOrFloor.takeIf { it.isNotBlank() },
                                                                            ).joinToString(" • "),
                                                                            fontSize = 12.5.sp,
                                                                            fontFamily = hindSiliguri,
                                                                            color = cs.onSurfaceVariant,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis,
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (cols == 2 && rowItems.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canEdit && !anyOverlay) {
            FloatingActionButton(
                onClick = {
                    editingRoom = null
                    isAddEditorOpen = true
                },
                containerColor = classroomAccent.primary,
                contentColor = cs.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .testTag("add_classroom_button"),
            ) {
                Icon(
                    imageVector = PlusIcon,
                    contentDescription = "Add room".localized(),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        KlassSubScreenHost(visible = isAddEditorOpen, zIndex = 80f) {
            RoomEditorFullScreen(
                initialRoom = editingRoom,
                isDark = isDark,
                hindSiliguri = hindSiliguri,
                isSaving = isBusy,
                onDismiss = {
                    if (!isBusy) {
                        isAddEditorOpen = false
                        editingRoom = null
                    }
                },
                onSave = { roomToSave ->
                    scope.launch {
                        isBusy = true
                        try {
                            val res = saveClassroomInFirestore(roomToSave)
                            if (res.isSuccess) {
                                showToast("Room saved successfully!".localized())
                                isAddEditorOpen = false
                                editingRoom = null
                                refreshAll()
                            } else {
                                showToast("Failed to save room.".localized())
                            }
                        } finally {
                            isBusy = false
                        }
                    }
                },
            )
        }

        KlassSubScreenHost(visible = inspectScheduleRoom != null, zIndex = 80f) {
            inspectScheduleRoom?.let { inspecting ->
                RoomScheduleViewerFullScreen(
                    room = inspecting,
                    plan = routinePlan,
                    canEdit = canEdit,
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                    onEditRoom = {
                        editingRoom = inspecting
                        inspectScheduleRoom = null
                        isAddEditorOpen = true
                    },
                    onDismiss = { inspectScheduleRoom = null },
                )
            }
        }
    }

    val toDelete = confirmDeleteRoom
    if (toDelete != null) {
        KlassConfirmDialog(
            title = "Delete Room ${toDelete.roomNumber}?",
            message = "This removes Room ${toDelete.roomNumber} from the classroom inventory.",
            icon = TrashCanIcon,
            accent = errorAccent.primary,
            isDark = isDark,
            hindSiliguri = hindSiliguri,
            confirmText = "Delete",
            cancelText = "Cancel",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    isBusy = true
                    try {
                        deleteClassroomFromFirestore(toDelete.id)
                        confirmDeleteRoom = null
                        refreshAll()
                        showToast("Room deleted.".localized())
                    } finally {
                        isBusy = false
                    }
                }
            },
            onDismiss = { if (!isBusy) confirmDeleteRoom = null },
        )
    }

    if (confirmFreshReset) {
        KlassConfirmDialog(
            title = "Clear All Rooms?".localized(),
            message = "All existing classrooms and labs will be deleted for fresh entry.".localized(),
            icon = TrashCanIcon,
            accent = errorAccent.primary,
            isDark = isDark,
            hindSiliguri = hindSiliguri,
            confirmText = "Delete All",
            cancelText = "Cancel",
            isDestructive = true,
            onConfirm = {
                scope.launch {
                    isBusy = true
                    try {
                        deleteAllClassroomsFromFirestore()
                        confirmFreshReset = false
                        refreshAll()
                        showToast("All classrooms cleared for fresh entry.".localized())
                    } finally {
                        isBusy = false
                    }
                }
            },
            onDismiss = { if (!isBusy) confirmFreshReset = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomEditorFullScreen(
    initialRoom: ClassroomItem?,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (ClassroomItem) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val classroomAccent = KlassFeaturePalette.routine(isDark)
    val theoryAccent = KlassFeaturePalette.routine(isDark)

    var roomNumber by remember(initialRoom) { mutableStateOf(initialRoom?.roomNumber ?: "") }
    var buildingOrFloor by remember(initialRoom) { mutableStateOf(initialRoom?.buildingOrFloor ?: "") }
    var roomType by remember(initialRoom) { mutableStateOf(initialRoom?.roomType ?: ClassroomType.THEORY) }
    var selectedLabSpecialty by remember(initialRoom) {
        mutableStateOf(LabSpecialty.fromRaw(initialRoom?.labSpecialty))
    }
    var selectedNearDepts by remember(initialRoom) {
        mutableStateOf(initialRoom?.effectiveNearestDepartments()?.toSet() ?: emptySet())
    }
    var shift1Enabled by remember(initialRoom) {
        mutableStateOf(initialRoom == null || RoutineRules.SHIFT_1 in initialRoom.shifts)
    }
    var shift2Enabled by remember(initialRoom) {
        mutableStateOf(initialRoom == null || RoutineRules.SHIFT_2 in initialRoom.shifts)
    }

    fun submitRoom() {
        val cleanRoom = roomNumber.trim()
        if (cleanRoom.isBlank()) {
            showToast("Please enter a room number or lab name.".localized())
            return
        }
        val shifts = buildList {
            if (shift1Enabled) add(RoutineRules.SHIFT_1)
            if (shift2Enabled) add(RoutineRules.SHIFT_2)
        }
        if (shifts.isEmpty()) {
            showToast("Select at least one shift.".localized())
            return
        }
        val sortedNear = RoutineRules.TECH_DEPARTMENTS.filter { it in selectedNearDepts }
        val safeId = initialRoom?.id?.takeIf { it.isNotBlank() }
            ?: ("room_" + cleanRoom.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') + "_" + getCurrentTimeMillis())
        onSave(
            ClassroomItem(
                id = safeId,
                roomNumber = cleanRoom,
                buildingOrFloor = buildingOrFloor.trim(),
                roomType = roomType,
                department = "ALL",
                nearestDepartment = sortedNear.joinToString(", "),
                nearestDepartments = sortedNear,
                shifts = shifts,
                labSpecialty = if (roomType == ClassroomType.LAB) (selectedLabSpecialty?.key ?: "") else "",
                updatedAt = getCurrentTimeMillis(),
            )
        )
    }

    val activeTypeAccent = if (roomType == ClassroomType.LAB) classroomAccent else theoryAccent
    val sortedSelectedNear = RoutineRules.TECH_DEPARTMENTS.filter { it in selectedNearDepts }
    val deptAccent = classroomAccent

    Box(modifier = Modifier.fillMaxSize()) {
        MinimalFullScreenSheet(
            title = if (initialRoom == null) "Add Classroom / Lab" else "Edit Room ${initialRoom.roomNumber}",
            subtitle = "Classroom Inventory".localized(),
            levelLabel = "Classrooms • Level 1",
            icon = DoorOpenIcon,
            accent = activeTypeAccent.primary,
            isDark = isDark,
            hindSiliguri = hindSiliguri,
            onDismiss = onDismiss,
            dismissEnabled = !isSaving,
            maxContentWidth = 760.dp,
            headerActions = {
                HeaderSavePillButton(
                    text = if (initialRoom == null) "Save" else "Update",
                    accent = classroomAccent.primary,
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                    isLoading = isSaving,
                    enabled = !isSaving && roomNumber.trim().isNotBlank() && (shift1Enabled || shift2Enabled),
                    testTag = "save_room_button",
                    onClick = { submitRoom() },
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SocialSurfaceBlock(isDark = isDark, showTopHairline = true, showBottomHairline = true) {
                    ProSectionLabel(
                        title = "Room Details".localized(),
                        hindSiliguri = hindSiliguri,
                        accent = activeTypeAccent.primary,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val twoCol = maxWidth >= 560.dp
                            if (twoCol) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ClassroomTextInput(
                                        label = "Room Number / Lab *".localized(),
                                        value = roomNumber,
                                        placeholder = "e.g. 301 or CST-Lab-1".localized(),
                                        accent = activeTypeAccent.primary,
                                        onValueChange = { roomNumber = it },
                                        hindSiliguri = hindSiliguri,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ClassroomTextInput(
                                        label = "Building / Floor".localized(),
                                        value = buildingOrFloor,
                                        placeholder = "e.g. Academic Bldg 2, 3F".localized(),
                                        accent = activeTypeAccent.primary,
                                        onValueChange = { buildingOrFloor = it },
                                        hindSiliguri = hindSiliguri,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    ClassroomTextInput(
                                        label = "Room Number / Lab *".localized(),
                                        value = roomNumber,
                                        placeholder = "e.g. 301 or CST-Lab-1".localized(),
                                        accent = activeTypeAccent.primary,
                                        onValueChange = { roomNumber = it },
                                        hindSiliguri = hindSiliguri,
                                    )
                                    ClassroomTextInput(
                                        label = "Building / Floor".localized(),
                                        value = buildingOrFloor,
                                        placeholder = "e.g. Academic Bldg 2, 3F".localized(),
                                        accent = activeTypeAccent.primary,
                                        onValueChange = { buildingOrFloor = it },
                                        hindSiliguri = hindSiliguri,
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Room Category".localized(),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = hindSiliguri,
                                color = cs.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ClassroomType.entries.forEach { t ->
                                    val tAccent = cs.primary
                                    MinimalIconChip(
                                        label = t.label,
                                        selected = roomType == t,
                                        accent = tAccent,
                                        isDark = isDark,
                                        hindSiliguri = hindSiliguri,
                                        modifier = Modifier.weight(1f),
                                        onClick = { roomType = t },
                                    )
                                }
                            }
                        }

                        if (roomType == ClassroomType.LAB) {
                            val autoDetected = ClassroomItem(
                                roomNumber = roomNumber,
                                buildingOrFloor = buildingOrFloor,
                                roomType = ClassroomType.LAB,
                                nearestDepartments = selectedNearDepts.toList(),
                            ).effectiveLabSpecialty()
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Lab Specialty (for Physics / Chemistry / Subject Routing)".localized(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurfaceVariant,
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MinimalIconChip(
                                        label = "Auto (${autoDetected.label})",
                                        selected = selectedLabSpecialty == null,
                                        accent = classroomAccent.primary,
                                        isDark = isDark,
                                        hindSiliguri = hindSiliguri,
                                        onClick = { selectedLabSpecialty = null },
                                    )
                                    LabSpecialty.entries.forEach { spec ->
                                        MinimalIconChip(
                                            label = spec.label,
                                            selected = selectedLabSpecialty == spec,
                                            accent = classroomAccent.primary,
                                            isDark = isDark,
                                            hindSiliguri = hindSiliguri,
                                            onClick = { selectedLabSpecialty = spec },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SocialSurfaceBlock(isDark = isDark, showTopHairline = true, showBottomHairline = true) {
                    ProSectionLabel(
                        title = "Near Departments & Shifts".localized(),
                        hindSiliguri = hindSiliguri,
                        accent = deptAccent.primary,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Near Departments (Multi-select)".localized(),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = if (sortedSelectedNear.isEmpty()) {
                                        "Shared across all departments (Campus Center)"
                                    } else {
                                        "Prioritized for ${sortedSelectedNear.joinToString(", ")} — open to all"
                                    },
                                    fontSize = 13.sp,
                                    fontFamily = hindSiliguri,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = deptAccent.softTint,
                                border = BorderStroke(0.75.dp, deptAccent.borderTint),
                            ) {
                                Text(
                                    text = if (sortedSelectedNear.isEmpty()) "All Depts" else "${sortedSelectedNear.size} selected",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = hindSiliguri,
                                    color = deptAccent.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MinimalIconChip(
                                label = "All Depts (Center)".localized(),
                                selected = selectedNearDepts.isEmpty(),
                                accent = classroomAccent.primary,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                                onClick = { selectedNearDepts = emptySet() },
                            )
                            RoutineRules.TECH_DEPARTMENTS.forEach { dept ->
                                val dAccent = cs.primary
                                val isSelected = dept in selectedNearDepts
                                MinimalIconChip(
                                    label = dept,
                                    selected = isSelected,
                                    accent = dAccent,
                                    isDark = isDark,
                                    hindSiliguri = hindSiliguri,
                                    onClick = {
                                        selectedNearDepts = if (isSelected) {
                                            selectedNearDepts - dept
                                        } else {
                                            selectedNearDepts + dept
                                        }
                                    },
                                )
                            }
                        }
                    }
                    SocialInsetDivider(startIndent = 16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MinimalIconChip(
                            label = RoutineRules.SHIFT_1,
                            selected = shift1Enabled,
                            accent = classroomAccent.primary,
                            isDark = isDark,
                            hindSiliguri = hindSiliguri,
                            modifier = Modifier.weight(1f),
                            onClick = { shift1Enabled = !shift1Enabled },
                        )
                        MinimalIconChip(
                            label = RoutineRules.SHIFT_2,
                            selected = shift2Enabled,
                            accent = classroomAccent.primary,
                            isDark = isDark,
                            hindSiliguri = hindSiliguri,
                            modifier = Modifier.weight(1f),
                            onClick = { shift2Enabled = !shift2Enabled },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomScheduleViewerFullScreen(
    room: ClassroomItem,
    plan: RoutinePlan?,
    canEdit: Boolean,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    onEditRoom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isLab = room.roomType == ClassroomType.LAB
    val roomAccent = KlassFeaturePalette.routine(isDark)
    val freeAccent = KlassFeaturePalette.success(isDark)

    var selectedShift by remember {
        mutableStateOf(RoutineRules.normalizeShift(room.shifts.firstOrNull() ?: RoutineRules.SHIFT_1))
    }
    var inspectingSlot by remember { mutableStateOf<Pair<RoutineEntry, Int>?>(null) }

    val config = plan?.config ?: RoutineConfig()
    val periodsCount = config.periodsPerDay.coerceIn(4, 10)
    val roomEntries = remember(plan, room.roomNumber, selectedShift) {
        (plan?.entries ?: emptyList()).filter {
            it.roomNumber.trim().equals(room.roomNumber.trim(), ignoreCase = true) &&
                RoutineRules.normalizeShift(it.shift) == RoutineRules.normalizeShift(selectedShift)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val zoneLabel = room.effectiveNearestDepartments()
            .takeIf { it.isNotEmpty() }
            ?.let { "Near ${it.joinToString(", ")}" }
            ?: "All Departments"
        val typeLabel = if (isLab) room.effectiveLabSpecialty().label else room.roomType.label
        MinimalFullScreenSheet(
            title = "Room ${room.roomNumber} Schedule",
            subtitle = "$typeLabel • $zoneLabel",
            levelLabel = "Classroom Schedule • Level 1",
            icon = DoorOpenIcon,
            accent = roomAccent.primary,
            isDark = isDark,
            hindSiliguri = hindSiliguri,
            onDismiss = onDismiss,
            maxContentWidth = 880.dp,
            headerActions = {
                if (canEdit) {
                    KlassTonalButton(
                        text = "Edit".localized(),
                        icon = EditIcon,
                        accent = roomAccent.primary,
                        isDark = isDark,
                        hindSiliguri = hindSiliguri,
                        height = 36.dp,
                        onClick = onEditRoom,
                    )
                }
            },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2).forEach { sh ->
                        MinimalIconChip(
                            label = sh,
                            selected = selectedShift == sh,
                            accent = roomAccent.primary,
                            isDark = isDark,
                            hindSiliguri = hindSiliguri,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedShift = sh },
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val cols = if (maxWidth >= 640.dp) 2 else 1
                    val dayRows = remember(cols) { RoutineRules.WORKING_DAYS.chunked(cols) }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    ) {

                        itemsIndexed(dayRows) { rowIdx, rowDays ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                rowDays.forEach { day ->
                                    val dayIdx = RoutineRules.WORKING_DAYS.indexOf(day).coerceAtLeast(0)
                                    val dayAccent = roomAccent
                                    Box(modifier = Modifier.weight(1f)) {
                                        SocialSurfaceBlock(
                                            isDark = isDark,
                                            showTopHairline = true,
                                            showBottomHairline = true,
                                        ) {
                                            ProSectionLabel(
                                                title = day,
                                                hindSiliguri = hindSiliguri,
                                                accent = dayAccent.primary,
                                            )
                                            for (p in 0 until periodsCount) {
                                                val slot = roomEntries.firstOrNull {
                                                    it.day.equals(day, ignoreCase = true) && it.periodIndex == p
                                                }
                                                val (st, et) = RoutineRules.periodTimeRange(selectedShift, p, config)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .then(
                                                            if (slot != null) {
                                                                Modifier.clickable { inspectingSlot = slot to dayIdx }
                                                            } else {
                                                                Modifier
                                                            }
                                                        )
                                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = if (slot == null) freeAccent.softTint else dayAccent.softTint,
                                                        border = BorderStroke(
                                                            0.75.dp,
                                                            if (slot == null) freeAccent.borderTint else dayAccent.borderTint,
                                                        ),
                                                    ) {
                                                        Text(
                                                            text = "P${p + 1} • $st",
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            fontFamily = hindSiliguri,
                                                            color = if (slot == null) freeAccent.primary else dayAccent.primary,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    if (slot == null) {
                                                        Text(
                                                            text = "Free ($st–$et)",
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            fontFamily = hindSiliguri,
                                                            color = freeAccent.primary,
                                                        )
                                                    } else {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "${slot.subjectTitle} (${slot.subjectCode})",
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = hindSiliguri,
                                                                color = cs.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = "${slot.department} • ${RoutineRules.semesterShortLabel(slot.semester)} • ${slot.group} • ${slot.teacherName}",
                                                                fontSize = 13.5.sp,
                                                                fontFamily = hindSiliguri,
                                                                color = cs.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                        Icon(
                                                            imageVector = ChevronRightIcon,
                                                            contentDescription = null,
                                                            tint = dayAccent.primary,
                                                            modifier = Modifier.size(17.dp),
                                                        )
                                                    }
                                                }
                                                if (p < periodsCount - 1) {
                                                    SocialInsetDivider(startIndent = 16.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                                if (cols == 2 && rowDays.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            if (rowIdx < dayRows.lastIndex) {
                                SocialSectionDividerBand(isDark = isDark)
                            }
                        }
                    }
                }
            }
        }

        // Level 2 Sub-Sub-Screen: Occupied Room Slot Details
        KlassSubScreenHost(visible = inspectingSlot != null, zIndex = 90f) {
            inspectingSlot?.let { (slot, _) ->
                val dayAccent = roomAccent
                val deptAccent = roomAccent
                MinimalFullScreenSheet(
                    title = slot.subjectTitle,
                    subtitle = "${slot.day} • Period ${slot.periodIndex + 1}",
                    levelLabel = "Room Slot • Level 2",
                    icon = BookIcon,
                    accent = dayAccent.primary,
                    isDark = isDark,
                    hindSiliguri = hindSiliguri,
                    onDismiss = { inspectingSlot = null },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SocialSurfaceBlock(isDark = isDark, showTopHairline = true, showBottomHairline = true) {
                            KlassDetailFieldRow(
                                label = "Department & Group".localized(),
                                value = "${slot.department} • ${RoutineRules.semesterDisplayLabel(slot.semester)} • ${slot.group}",
                                icon = LayerGroupIcon,
                                accent = deptAccent.primary,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                            )
                            SocialInsetDivider(startIndent = 68.dp)
                            KlassDetailFieldRow(
                                label = "Instructor".localized(),
                                value = slot.teacherName.ifBlank { slot.teacherEmail },
                                icon = PersonIcon,
                                accent = cs.primary,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                            )
                            SocialInsetDivider(startIndent = 68.dp)
                            KlassDetailFieldRow(
                                label = "Shift & Timing".localized(),
                                value = "${slot.shift} • ${slot.day} (${slot.startTime} – ${slot.endTime})",
                                icon = ClockIcon,
                                accent = dayAccent.primary,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                            )
                            SocialInsetDivider(startIndent = 68.dp)
                            KlassDetailFieldRow(
                                label = "Session Type".localized(),
                                value = if (slot.isPractical) "Practical / Lab Class" else "Theory Lecture",
                                icon = SparkleIcon,
                                accent = cs.primary,
                                isDark = isDark,
                                hindSiliguri = hindSiliguri,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassroomTextInput(
    label: String,
    value: String,
    placeholder: String,
    accent: Color,
    onValueChange: (String) -> Unit,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        label = {
            Text(
                text = label,
                fontFamily = hindSiliguri,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        placeholder = {
            Text(
                text = placeholder,
                fontFamily = hindSiliguri,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        textStyle = TextStyle(
            fontSize = 16.sp,
            fontFamily = hindSiliguri,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = cs.outlineVariant,
            focusedLabelColor = accent,
            unfocusedLabelColor = cs.onSurfaceVariant,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}
