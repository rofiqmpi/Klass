package com.mpi.klass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Routine generator — minimal, as the user designed it: the relaxed
 * tea-sipping illustration in the centre, press-and-hold it to generate,
 * loading rings around it while generating, then the result in plain words:
 * how many classes were placed, what could not be placed and why, and the
 * Publish button. Publishing keeps the Batch 2 gate: the full rules
 * validation must pass with exact weekly counts before anything goes live.
 *
 * Inputs are exactly the three datasets: fixed board subjects
 * ([BtebBooksCatalog]), admin-entered rooms, teacher-entered preferences.
 */
@Composable
fun RoutineGeneratorScreen(
    adminEmail: String,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    topContentPadding: Dp = 0.dp,
    onFullScreenOverlayChange: (Boolean) -> Unit = {},
    onPlanPublished: (RoutinePlan) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var isGenerating by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<RoutineGenerationProgress?>(null) }
    var generationJob by remember { mutableStateOf<Job?>(null) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holdJob by remember { mutableStateOf<Job?>(null) }

    var teachers by remember { mutableStateOf<List<TeacherSchedulingPref>>(emptyList()) }
    var classrooms by remember { mutableStateOf<List<ClassroomItem>>(emptyList()) }
    var currentPlan by remember { mutableStateOf<RoutinePlan?>(null) }
    var pendingRequests by remember { mutableStateOf<List<RoutineEditRequest>>(emptyList()) }
    var gateErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    val books = remember { BtebBooksCatalog.books }

    DisposableEffect(Unit) {
        onDispose {
            generationJob?.cancel()
            onFullScreenOverlayChange(false)
        }
    }

    fun publishGateErrors(plan: RoutinePlan): List<String> =
        RoutineGeneratorEngine.validateRoutine(
            entries = plan.entries,
            config = plan.config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            requireExactCounts = true,
        )

    fun refresh() {
        scope.launch {
            isLoading = true
            try {
                teachers = fetchAllTeacherSchedulingPrefsFromFirestore()
                classrooms = dedupeClassroomsByRoomNumber(fetchClassroomsFromFirestore())
                val draft = fetchRoutinePlanFromFirestore("master_6m")
                val published = fetchRoutinePlanFromFirestore("master_6m_published")
                currentPlan = listOfNotNull(draft, published)
                    .maxByOrNull { maxOf(it.generatedAt, it.publishedAt) }
                pendingRequests = fetchRoutineEditRequestsFromFirestore()
                    .filter { it.status == EditRequestStatus.PENDING }
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    fun generate() {
        if (isGenerating || isLoading) return
        if (teachers.isEmpty()) {
            showToast("No teachers yet")
            return
        }
        if (classrooms.isEmpty()) {
            showToast("No rooms yet. Add rooms first.")
            return
        }
        generationJob = scope.launch {
            isGenerating = true
            progress = null
            gateErrors = emptyList()
            try {
                val config = currentPlan?.config ?: RoutineConfig()
                // Heavy synchronous compute: never on the main dispatcher.
                val draft = withContext(Dispatchers.Default) {
                    val job = coroutineContext[Job]
                    RoutineGeneratorEngine.generateRoutine(
                        config = config,
                        books = books,
                        teachers = teachers,
                        classrooms = classrooms,
                        generatedBy = adminEmail,
                        nowMillis = getCurrentTimeMillis(),
                        onProgress = { progress = it },
                        shouldCancel = { job?.isActive == false },
                    )
                }
                currentPlan = draft
                withContext(IoDispatcher) {
                    saveRoutinePlanInFirestore(draft)
                }
                showToast(
                    "Ready: ${draft.entries.size} classes, ${draft.conflicts.size} unplaced"
                )
            } catch (_: CancellationException) {
                showToast("Generation cancelled")
            } finally {
                isGenerating = false
                progress = null
                generationJob = null
                holdProgress = 0f
            }
        }
    }

    fun publish() {
        val plan = currentPlan ?: return
        if (isGenerating || isPublishing) return
        val errors = publishGateErrors(plan)
        gateErrors = errors
        if (errors.isNotEmpty()) {
            showToast("Cannot publish yet: ${errors.size} problem(s)")
            return
        }
        scope.launch {
            isPublishing = true
            try {
                val published = plan.copy(
                    id = "master_6m_published",
                    status = RoutinePlanStatus.PUBLISHED.key,
                    publishedAt = getCurrentTimeMillis(),
                )
                saveRoutinePlanInFirestore(published)
                saveRoutinePlanInFirestore(published.copy(id = "master_6m"))
                currentPlan = published
                onPlanPublished(published)
                showToast("Routine published")
            } finally {
                isPublishing = false
            }
        }
    }

    fun resolveRequest(request: RoutineEditRequest, approve: Boolean) {
        scope.launch {
            if (!approve) {
                resolveRoutineEditRequestInFirestore(
                    requestId = request.id,
                    newStatus = EditRequestStatus.DECLINED,
                    adminNote = "Declined by Admin",
                )
                pendingRequests = pendingRequests.filterNot { it.id == request.id }
                showToast("Request declined")
                return@launch
            }
            val plan = currentPlan
            if (plan == null || plan.entries.none { it.id == request.targetEntryId }) {
                showToast("That class is no longer in the routine")
                return@launch
            }
            val (startTime, endTime) = RoutineRules.periodTimeRange(
                request.shift,
                request.requestedPeriod,
                plan.config,
            )
            val updatedPlan = plan.copy(
                entries = plan.entries.map { entry ->
                    if (entry.id == request.targetEntryId) {
                        entry.copy(
                            day = request.requestedDay,
                            periodIndex = request.requestedPeriod,
                            startTime = startTime,
                            endTime = endTime,
                            roomId = request.requestedRoomId.ifBlank { entry.roomId },
                            roomNumber = request.requestedRoomNumber.ifBlank { entry.roomNumber },
                            isManualOverride = true,
                        )
                    } else {
                        entry
                    }
                },
                publishedAt = getCurrentTimeMillis(),
            )
            if (updatedPlan.isPublished()) {
                val errors = publishGateErrors(updatedPlan)
                if (errors.isNotEmpty()) {
                    gateErrors = errors
                    showToast("Cannot approve: it would break the routine rules")
                    return@launch
                }
            }
            saveRoutinePlanInFirestore(updatedPlan.copy(id = "master_6m"))
            if (updatedPlan.isPublished()) {
                saveRoutinePlanInFirestore(updatedPlan.copy(id = "master_6m_published"))
                onPlanPublished(updatedPlan)
            }
            currentPlan = updatedPlan
            resolveRoutineEditRequestInFirestore(
                requestId = request.id,
                newStatus = EditRequestStatus.APPROVED,
                adminNote = "Approved by Admin",
            )
            pendingRequests = pendingRequests.filterNot { it.id == request.id }
            showToast("Request approved")
        }
    }

    val plan = currentPlan
    val unplaced = plan?.conflicts.orEmpty()

    MinimalScreenColumn(topContentPadding = topContentPadding) {
        LazyColumn(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    RelaxHoldImage(
                        isGenerating = isGenerating,
                        holdProgress = holdProgress,
                        generationFraction = progress?.fraction ?: 0f,
                        onHoldStart = {
                            holdJob?.cancel()
                            holdProgress = 0f
                            holdJob = scope.launch {
                                val startedAt = getCurrentTimeMillis()
                                while (holdProgress < 1f) {
                                    delay(16L)
                                    holdProgress =
                                        ((getCurrentTimeMillis() - startedAt) / 450f)
                                            .coerceIn(0f, 1f)
                                }
                            }
                        },
                        onHoldComplete = {
                            holdJob?.cancel()
                            holdProgress = 1f
                            generate()
                        },
                        onHoldCancel = {
                            holdJob?.cancel()
                            if (!isGenerating) holdProgress = 0f
                        },
                    )
                    MinimalSpacer(16.dp)
                    Text(
                        text = when {
                            isLoading -> "Loading..."
                            isGenerating -> progress?.stage ?: "Generating..."
                            plan == null -> "Press and hold to generate"
                            plan.isPublished() -> "Published • ${plan.entries.size} classes"
                            else -> "Draft • ${plan.entries.size} classes"
                        },
                        fontFamily = hindSiliguri,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isGenerating) {
                        val current = progress
                        if (current != null) {
                            Text(
                                text = "${current.placed} placed • ${current.conflicts} unplaced",
                                fontFamily = hindSiliguri,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { generationJob?.cancel() }) {
                            Text("Cancel", fontFamily = hindSiliguri)
                        }
                    } else if (!isLoading) {
                        Text(
                            text = "${teachers.size} teachers • ${classrooms.size} rooms • ${books.size} subjects",
                            fontFamily = hindSiliguri,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (plan != null && !isGenerating) {
                        MinimalSpacer(12.dp)
                        Button(
                            onClick = { publish() },
                            enabled = !isPublishing && !plan.isPublished(),
                            modifier = Modifier.testTag("publish_routine_button"),
                        ) {
                            Text(
                                when {
                                    isPublishing -> "Publishing..."
                                    plan.isPublished() -> "Published"
                                    else -> "Publish"
                                },
                                fontFamily = hindSiliguri,
                            )
                        }
                    }
                }
            }

            if (gateErrors.isNotEmpty()) {
                item {
                    MinimalSectionLabel("Cannot publish yet", hindSiliguri)
                }
                items(gateErrors.take(20)) { error ->
                    MinimalListRow(
                        title = error,
                        hindSiliguri = hindSiliguri,
                    )
                }
            }

            if (unplaced.isNotEmpty() && !isGenerating) {
                item {
                    MinimalSectionLabel("Could not be placed (${unplaced.size})", hindSiliguri)
                }
                items(unplaced, key = { it.id }) { conflict ->
                    val title = buildString {
                        if (conflict.department.isNotBlank()) append(conflict.department)
                        if (conflict.semester.isNotBlank()) {
                            if (isNotEmpty()) append(" ")
                            append(RoutineRules.semesterDisplayLabel(conflict.semester))
                        }
                        if (conflict.group.isNotBlank()) append(" ${conflict.group}")
                        if (conflict.subjectTitle.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(conflict.subjectTitle)
                        } else if (conflict.subjectCode.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(conflict.subjectCode)
                        }
                    }.ifBlank { "Unplaced class" }
                    MinimalListRow(
                        title = title,
                        detail = conflict.reason,
                        hindSiliguri = hindSiliguri,
                    )
                }
            }

            if (pendingRequests.isNotEmpty()) {
                item {
                    MinimalSectionLabel("Edit requests (${pendingRequests.size})", hindSiliguri)
                }
                items(pendingRequests, key = { it.id }) { request ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MinimalListRow(
                            title = "${request.requestedByName.ifBlank { request.requestedByEmail }} • ${request.subjectTitle}",
                            detail = "${request.originalDay} P${request.originalPeriod + 1} → " +
                                "${request.requestedDay} P${request.requestedPeriod + 1}" +
                                if (request.reason.isNotBlank()) "\n${request.reason}" else "",
                            hindSiliguri = hindSiliguri,
                        )
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            TextButton(onClick = { resolveRequest(request, approve = false) }) {
                                Text("Decline", fontFamily = hindSiliguri)
                            }
                            TextButton(onClick = { resolveRequest(request, approve = true) }) {
                                Text("Approve", fontFamily = hindSiliguri)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The tea illustration with press-and-hold: hold for about a second and
 * generation starts. While generating, two rings rotate around the image
 * and a progress arc follows the engine's real progress.
 */
@Composable
private fun RelaxHoldImage(
    isGenerating: Boolean,
    holdProgress: Float,
    generationFraction: Float,
    onHoldStart: () -> Unit,
    onHoldComplete: () -> Unit,
    onHoldCancel: () -> Unit,
) {
    val bitmap = remember { routineRelaxImageBitmap() }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    val transition = rememberInfiniteTransition(label = "relax_rings")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "relax_ring_rotation",
    )
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "relax_pulse",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(280.dp)
            .testTag("routine_generator_hold_image")
            .pointerInput(isGenerating) {
                if (!isGenerating) {
                    detectTapGestures(
                        onPress = {
                            // Ring fills while the finger is down; the
                            // long-press below starts generation. A quick
                            // tap just cancels the ring.
                            onHoldStart()
                            tryAwaitRelease()
                            onHoldCancel()
                        },
                        onLongPress = { onHoldComplete() },
                    )
                }
            },
    ) {
        // Soft radial glow behind the illustration.
        Box(
            modifier = Modifier
                .size(264.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .backgroundGlow(primary),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 5.dp.toPx()
            val outerInset = strokeWidth
            val outerSize = Size(size.width - outerInset * 2, size.height - outerInset * 2)
            val outerTopLeft = Offset(outerInset, outerInset)
            if (isGenerating) {
                // Rotating dashed-feel arcs
                drawArc(
                    color = primary.copy(alpha = 0.85f),
                    startAngle = rotation,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = secondary.copy(alpha = 0.7f),
                    startAngle = -rotation + 180f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                // Real progress arc, inner ring
                val innerInset = 16.dp.toPx()
                drawArc(
                    color = primary.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(innerInset, innerInset),
                    size = Size(size.width - innerInset * 2, size.height - innerInset * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = primary,
                    startAngle = -90f,
                    sweepAngle = 360f * generationFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(innerInset, innerInset),
                    size = Size(size.width - innerInset * 2, size.height - innerInset * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            } else {
                // Idle: a faint full ring invites the press-and-hold.
                drawArc(
                    color = primary.copy(alpha = 0.16f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (holdProgress > 0f) {
                drawArc(
                    color = primary.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = primary,
                    startAngle = -90f,
                    sweepAngle = 360f * holdProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(224.dp)
                .graphicsLayer {
                    val scale = if (isGenerating) pulse else 1f - 0.04f * holdProgress.coerceIn(0f, 1f)
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(28.dp)),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Press and hold to generate the routine",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (isGenerating) {
                CircularProgressIndicator()
            } else {
                Text(
                    text = "Hold",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}


/** Radial cobalt glow used behind the generator illustration. */
private fun Modifier.backgroundGlow(color: androidx.compose.ui.graphics.Color): Modifier =
    this.then(
        Modifier.background(
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.20f), color.copy(alpha = 0.0f)),
            ),
        ),
    )
