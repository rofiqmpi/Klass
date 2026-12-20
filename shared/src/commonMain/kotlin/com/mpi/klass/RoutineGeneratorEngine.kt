package com.mpi.klass

import kotlinx.coroutines.CancellationException
import kotlin.math.abs

/**
 * Honest, determinate progress of a routine generation run. The fraction is
 * work completed (demands processed), not classes placed — with the
 * institute's real lab counts some practicals legitimately cannot fit, so
 * placed/total would never reach 100%. [placed] and [conflicts] are the
 * live counts so the UI can show what has actually been scheduled so far.
 */
data class RoutineGenerationProgress(
    val stage: String,
    val demandsDone: Int,
    val demandsTotal: Int,
    val placed: Int,
    val conflicts: Int,
) {
    val fraction: Float
        get() = if (demandsTotal <= 0) 0f else (demandsDone.toFloat() / demandsTotal).coerceIn(0f, 1f)
}

object RoutineGeneratorEngine {

    /**
     * Day model (user rule, 2026-12-04): the time grid is 7 periods per day per
     * shift, but a regular group has at most [MAX_CLASSES_PER_GROUP_PER_DAY] and
     * at least [MIN_CLASSES_PER_GROUP_PER_DAY] classes a day. A theory lecture is
     * 1 class (1 slot); a practical block is 1 class (2 slots, 3 for some subjects).
     */
    const val MAX_CLASSES_PER_GROUP_PER_DAY = 5
    const val MIN_CLASSES_PER_GROUP_PER_DAY = 3

    /**
     * Field-venue rule (user, 2026-12-04): "Physical Education & Life skills
     * Development" (BTEB code 25812) is taught in the field — on any ground on
     * campus — and has NO fixed classroom or lab. Its routine entries carry the
     * [FIELD_VENUE_ROOM_NUMBER] marker instead of a room number, and the marker
     * never consumes room capacity: it is skipped by room occupancy
     * ([SlotOccupancy]) and by room-overlap validation ([validatePlan],
     * [validateSlotEdit]), so any number of PE classes may run at the same time
     * on different fields.
     */
    const val FIELD_VENUE_ROOM_NUMBER = "Field"

    /** BTEB subject code for Physical Education & Life skills Development. */
    const val PHYSICAL_EDUCATION_SUBJECT_CODE = "25812"

    /**
     * True when this subject is taught in the field (no fixed room).
     * Matched by the explicit BTEB subject code only — never guessed from
     * the title, so a mistyped or renamed subject cannot silently lose its
     * lab routing.
     */
    fun isFieldSubject(book: LibraryBook): Boolean =
        book.subjectCode.trim() == PHYSICAL_EDUCATION_SUBJECT_CODE

    /** True when this room number is the field venue marker, not a real room. */
    fun isFieldVenue(roomNumber: String): Boolean =
        roomNumber.trim().equals(FIELD_VENUE_ROOM_NUMBER, ignoreCase = true)

    private data class GroupSubjectKey(
        val department: String,
        val shift: String,
        val semester: String,
        val group: String,
        val subjectCode: String,
    )

    private data class SlotOccupancy(
        val teacherBusy: MutableSet<String> = mutableSetOf(), // key: shift|day|period|teacherEmail
        val roomBusy: MutableSet<String> = mutableSetOf(),    // key: shift|day|period|roomKey
        val groupBusy: MutableSet<String> = mutableSetOf(),   // key: shift|dept|sem|group|day|period
        // Teacher unavailable slots by email ("day|period"). Checked inside
        // isFree/isTeacherFree so EVERY placement and displacement move in
        // the generator respects unavailable times, with no call site able
        // to forget the check.
        val teacherUnavailable: Map<String, Set<String>> = emptyMap(),
    ) {
        fun teacherKey(shift: String, day: String, period: Int, email: String) =
            "${shift.lowercase()}|$day|$period|${email.lowercase()}"

        fun roomKey(shift: String, day: String, period: Int, roomNumber: String) =
            "${shift.lowercase()}|$day|$period|${roomNumber.trim().uppercase()}"

        fun groupKey(shift: String, dept: String, sem: String, group: String, day: String, period: Int) =
            "${shift.lowercase()}|$dept|$sem|$group|$day|$period"

        // A blank room number or the field venue is not a room: it never
        // occupies room capacity and never conflicts with anything. (A blank
        // used to act as one shared room, blocking unrelated room-less entries
        // from sharing a slot; the field venue must allow any number of PE
        // classes on different fields at the same time.)
        private fun isRoomTracked(roomNumber: String): Boolean =
            roomNumber.isNotBlank() && !isFieldVenue(roomNumber)

        fun isFree(
            shift: String,
            day: String,
            period: Int,
            teacherEmail: String,
            roomNumber: String,
            dept: String,
            sem: String,
            group: String,
        ): Boolean {
            if (groupKey(shift, dept, sem, group, day, period) in groupBusy) return false
            if (isRoomTracked(roomNumber) && roomKey(shift, day, period, roomNumber) in roomBusy) return false
            if (!isTeacherFree(shift, day, period, teacherEmail)) return false
            return true
        }

        fun isTeacherFree(shift: String, day: String, period: Int, email: String): Boolean {
            if (email.isBlank()) return true
            if (teacherKey(shift, day, period, email) in teacherBusy) return false
            val unavailable = teacherUnavailable[email.trim().lowercase()] ?: emptySet()
            return "${day.trim().lowercase()}|$period" !in unavailable
        }

        fun isRoomFree(shift: String, day: String, period: Int, roomNumber: String): Boolean =
            !isRoomTracked(roomNumber) || roomKey(shift, day, period, roomNumber) !in roomBusy

        fun isGroupFree(shift: String, day: String, period: Int, dept: String, sem: String, group: String): Boolean =
            groupKey(shift, dept, sem, group, day, period) !in groupBusy

        fun reserve(
            shift: String,
            day: String,
            period: Int,
            teacherEmail: String,
            roomNumber: String,
            dept: String,
            sem: String,
            group: String,
        ) {
            groupBusy.add(groupKey(shift, dept, sem, group, day, period))
            if (isRoomTracked(roomNumber)) {
                roomBusy.add(roomKey(shift, day, period, roomNumber))
            }
            if (teacherEmail.isNotBlank()) {
                teacherBusy.add(teacherKey(shift, day, period, teacherEmail))
            }
        }

        fun unreserve(
            shift: String,
            day: String,
            period: Int,
            teacherEmail: String,
            roomNumber: String,
            dept: String,
            sem: String,
            group: String,
        ) {
            groupBusy.remove(groupKey(shift, dept, sem, group, day, period))
            if (isRoomTracked(roomNumber)) {
                roomBusy.remove(roomKey(shift, day, period, roomNumber))
            }
            if (teacherEmail.isNotBlank()) {
                teacherBusy.remove(teacherKey(shift, day, period, teacherEmail))
            }
        }
    }

    private fun countPackableBlocks(freeFlags: BooleanArray, blockLen: Int): Int {
        if (blockLen <= 1) return freeFlags.count { it }
        var count = 0
        var run = 0
        for (free in freeFlags) {
            if (free) {
                run++
                if (run >= blockLen) {
                    count++
                    run = 0
                }
            } else {
                run = 0
            }
        }
        return count
    }

    private fun blockFragmentationPenalty(
        periodsPerDay: Int,
        startP: Int,
        blockLen: Int,
        isSlotFree: (Int) -> Boolean,
    ): Int {
        if (blockLen < 2) return 0
        val before = BooleanArray(periodsPerDay) { p -> isSlotFree(p) }
        val after = BooleanArray(periodsPerDay) { p -> before[p] && (p < startP || p >= startP + blockLen) }
        val beforeMax = countPackableBlocks(before, blockLen)
        val afterMax = countPackableBlocks(after, blockLen)
        val lostBlocks = (beforeMax - afterMax) - 1
        return if (lostBlocks > 0) lostBlocks * 10 else 0
    }

    /**
     * Generates a conflict-free 6-month (weekly repeating Sun-Thu) master routine.
     *
     * Rules enforced:
     * 1. Zero teacher, room and group overlap per (shift, day, period).
     * 2. Theory only in THEORY rooms; practicals only in a LAB of the
     *    subject's explicit lab type (never a guessed/compatible lab), in
     *    contiguous blocks of the subject's explicit block length.
     * 3. Only a teacher who selected the subject as preferred teaches it;
     *    single-teacher lock per (department, shift, semester, group,
     *    subjectCode); teacher shift, unavailable times and maximum
     *    classes per week are hard limits.
     * 4. CT & ET have 3 groups (A, B, C); CST, MT, PT, ENT, EMT have 2
     *    groups (A, B); both shifts are generated.
     * 5. Weekly theory/practical counts are exact when placement succeeds;
     *    anything unplaced is reported per item with its binding reason.
     *    The finished plan is re-checked by [validateRoutine]; publishing
     *    requires that validation to pass with exact counts.
     */
    fun generateRoutine(
        config: RoutineConfig,
        books: List<LibraryBook>,
        teachers: List<TeacherSchedulingPref>,
        classrooms: List<ClassroomItem>,
        generatedBy: String,
        nowMillis: Long,
        activeBookCodes: Set<String>? = null,
        activeTeacherEmails: Set<String>? = null,
        activeClassroomIds: Set<String>? = null,
        // Called from a background thread with honest progress (see
        // RoutineGenerationProgress). May be null for callers that do not
        // show progress (tests, host test).
        onProgress: ((RoutineGenerationProgress) -> Unit)? = null,
        // Cooperative cancellation: polled at the same points as progress.
        // The caller runs generation on a background dispatcher and passes
        // a lambda tied to its Job (e.g. `{ !job.isActive }`); when it
        // returns true the run stops with a CancellationException. May be
        // null (generation then always runs to completion).
        shouldCancel: (() -> Boolean)? = null,
    ): RoutinePlan {
        val periodsPerDay = config.periodsPerDay.coerceIn(4, 10)
        val activeSemesters = config.activeSemesters
            .mapNotNull { RoutineRules.canonicalSemesterKey(it).takeIf { k -> k.isNotBlank() } }
            .distinct()
            .ifEmpty { RoutineRules.ALL_SEMESTER_KEYS }

        val normBookKeys = activeBookCodes?.map { it.trim().lowercase() }?.toSet()
        val effectiveBooks = if (normBookKeys == null) {
            books
        } else {
            books.filter { book ->
                book.id.trim().lowercase() in normBookKeys ||
                    book.subjectCode.trim().lowercase() in normBookKeys
            }
        }

        val normTeacherKeys = activeTeacherEmails?.map { it.trim().lowercase() }?.toSet()
        val effectiveTeachers = if (normTeacherKeys == null) {
            teachers
        } else {
            teachers.filter { it.email.trim().lowercase() in normTeacherKeys }
        }

        val normRoomKeys = activeClassroomIds?.map { it.trim().lowercase() }?.toSet()
        // One physical lab is a single shared entry: collapse duplicate
        // documents for the same room number (e.g. the same lab saved once
        // per shift, or seeded under different document ids) so the room
        // pool contains each lab once. Labs are shared across shifts — room
        // occupancy is keyed per (shift, day, period) — so the morning and
        // day shifts can both use the same lab, while a double-booking
        // within one shift+day+period stays impossible (see SlotOccupancy).
        val effectiveClassrooms = dedupeClassroomsByRoomNumber(
            if (normRoomKeys == null) {
                classrooms
            } else {
                classrooms.filter { room ->
                    room.id.trim().lowercase() in normRoomKeys ||
                        room.roomNumber.trim().lowercase() in normRoomKeys
                }
            },
        )

        val entries = mutableListOf<RoutineEntry>()
        val conflicts = mutableListOf<RoutineConflict>()
        // Teacher unavailable slots ("day|period") by email, enforced by
        // SlotOccupancy on every placement and displacement move.
        val teacherUnavailable = effectiveTeachers.associate {
            it.email.trim().lowercase() to it.unavailableSlotKeys()
        }
        val occupancy = SlotOccupancy(teacherUnavailable = teacherUnavailable)

        // Track assigned load per teacher for balanced distribution
        val teacherLoad = mutableMapOf<String, Int>()
        val teacherPracticalLoad = mutableMapOf<String, Int>()
        effectiveTeachers.forEach {
            val email = it.email.lowercase()
            teacherLoad[email] = 0
            teacherPracticalLoad[email] = 0
        }

        // Weekly cap: a teacher with maxClassesPerWeek > 0 may never be
        // assigned more scheduled periods than the cap (0 = no cap set).
        // teacherLoad holds already-reserved periods, so an alternate
        // teacher may only take a demand that still fits under their cap.
        fun teacherWithinMax(teacher: TeacherSchedulingPref, extraPeriods: Int): Boolean {
            val cap = teacher.maxClassesPerWeek
            if (cap <= 0) return true
            return (teacherLoad[teacher.email.lowercase()] ?: 0) + extraPeriods <= cap
        }

        // Lock single teacher per (dept, shift, sem, group, subjectCode)
        val lockedTeacherMap = mutableMapOf<GroupSubjectKey, TeacherSchedulingPref?>()

        val shifts = listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2)
        val days = RoutineRules.WORKING_DAYS

        // Build all scheduling work units sorted so harder-to-place labs and single-choice subjects go first
        data class SchedulingDemand(
            val department: String,
            val shift: String,
            val semester: String,
            val group: String,
            val book: LibraryBook,
            val candidateCount: Int,
        )

        val demands = mutableListOf<SchedulingDemand>()
        for (dept in RoutineRules.TECH_DEPARTMENTS) {
            val groups = RoutineRules.groupsForDepartment(dept)
            for (sem in activeSemesters) {
                val semBooks = effectiveBooks.filter { book ->
                    book.departmentSemesters.any { (bookDept, bookSems) ->
                        RoutineRules.normalizeDepartmentShort(bookDept) == dept &&
                            bookSems.any { RoutineRules.canonicalSemesterKey(it) == sem }
                    }
                }.distinctBy { it.subjectCode.trim() }
                for (shift in shifts) {
                    for (group in groups) {
                        for (book in semBooks) {
                            if (book.theoryClassesPerWeek <= 0 && book.practicalClassesPerWeek <= 0) continue
                            val candidates = findMatchingTeachers(
                                teachers = effectiveTeachers,
                                dept = dept,
                                shift = shift,
                                semester = sem,
                                subjectCode = book.subjectCode,
                            )
                            demands.add(
                                SchedulingDemand(
                                    department = dept,
                                    shift = shift,
                                    semester = sem,
                                    group = group,
                                    book = book,
                                    candidateCount = candidates.size,
                                )
                            )
                        }
                    }
                }
            }
        }

        // Prioritize fewest teacher candidates, then dedicated science/drawing labs, then practical hours
        val sortedDemands = demands.sortedWith(
            compareBy<SchedulingDemand> { if (it.candidateCount == 0) Int.MAX_VALUE else it.candidateCount }
                .thenBy {
                    when (requiredLabSpecialty(it.book)) {
                        LabSpecialty.PHYSICS, LabSpecialty.CHEMISTRY -> 0
                        LabSpecialty.DRAWING -> 1
                        LabSpecialty.GENERAL, null -> 3
                        else -> 2
                    }
                }
                .thenByDescending { it.book.practicalClassesPerWeek }
                .thenByDescending { it.book.theoryClassesPerWeek }
                .thenBy { it.department }
                .thenBy { RoutineRules.semesterNumber(it.semester) ?: 9 }
        )

        var entrySeq = 1
        var conflictSeq = 1

        // Progress + cooperative cancellation (user fix, 2026-12-04): the
        // generator used to run silently on the UI thread until it finished,
        // so the screen froze. Work units are demands processed across the
        // three loops below (teacher lock, practical blocks, theory), so the
        // fraction reaches 1.0 when the run completes even when some classes
        // legitimately cannot be placed (lab shortage).
        val practicalDemandCount = sortedDemands.count { it.book.practicalClassesPerWeek > 0 }
        val theoryDemandCount = sortedDemands.count { it.book.theoryClassesPerWeek > 0 }
        val totalWork = sortedDemands.size + practicalDemandCount + theoryDemandCount
        var workDone = 0
        var practicalDone = 0
        var theoryDone = 0
        fun reportProgress(stage: String) {
            onProgress?.invoke(
                RoutineGenerationProgress(stage, workDone, totalWork, entries.size, conflicts.size)
            )
        }
        fun checkCancelled() {
            if (shouldCancel?.invoke() == true) throw CancellationException("Routine generation cancelled")
        }
        reportProgress("Starting…")

        // Groups (shift|dept|sem|group) with classes that could not be placed —
        // drives the minimum-3-classes-per-day shortfall report at the end.
        val groupsWithUnplacedDemand = mutableSetOf<String>()
        fun markUnplacedDemand(shift: String, dept: String, sem: String, group: String) {
            groupsWithUnplacedDemand.add("$shift|$dept|$sem|$group")
        }

        // 1. Lock one teacher per Group+Subject and schedule Practical (Lab) blocks first
        for ((lockIdx, demand) in sortedDemands.withIndex()) {
            workDone = lockIdx + 1
            if ((lockIdx + 1) % 100 == 0) reportProgress("Locking teachers…")
            checkCancelled()
            val key = GroupSubjectKey(
                department = demand.department,
                shift = demand.shift,
                semester = demand.semester,
                group = demand.group,
                subjectCode = demand.book.subjectCode,
            )
            val demandPeriods = demand.book.theoryClassesPerWeek + demand.book.practicalClassesPerWeek
            val chosenTeacher = lockedTeacherMap.getOrPut(key) {
                pickBestTeacher(
                    teachers = effectiveTeachers,
                    teacherLoad = teacherLoad,
                    teacherPracticalLoad = teacherPracticalLoad,
                    dept = demand.department,
                    shift = demand.shift,
                    semester = demand.semester,
                    subjectCode = demand.book.subjectCode,
                    incomingPracticalHours = demand.book.practicalClassesPerWeek,
                    incomingTotalPeriods = demandPeriods,
                    maxWeeklyPracticalPerTeacher = (periodsPerDay / 2) * days.size * 3,
                )
            }

            if (chosenTeacher == null) {
                val preferring = findMatchingTeachers(
                    teachers = effectiveTeachers,
                    dept = demand.department,
                    shift = demand.shift,
                    semester = demand.semester,
                    subjectCode = demand.book.subjectCode,
                )
                val reason = if (preferring.isEmpty()) {
                    "No teacher has selected ${demand.book.subjectCode} (${demand.book.title}) as a preferred subject for ${RoutineRules.semesterDisplayLabel(demand.semester)} in ${demand.shift}, so its $demandPeriods weekly period(s) are unplaced."
                } else {
                    val caps = preferring.joinToString(", ") {
                        "${it.name} (max ${it.maxClassesPerWeek}/week, already assigned ${teacherLoad[it.email.lowercase()] ?: 0})"
                    }
                    "Every teacher who selected ${demand.book.subjectCode} (${demand.book.title}) in ${demand.shift} would exceed their maximum classes per week by taking this group's $demandPeriods period(s): $caps. Its classes are unplaced."
                }
                conflicts.add(
                    RoutineConflict(
                        id = "conf_${conflictSeq++}",
                        severity = "ERROR",
                        department = demand.department,
                        semester = demand.semester,
                        shift = demand.shift,
                        group = demand.group,
                        subjectCode = demand.book.subjectCode,
                        subjectTitle = demand.book.title,
                        reason = reason,
                    )
                )
                markUnplacedDemand(demand.shift, demand.department, demand.semester, demand.group)
                continue
            }

            // Reserve expected load evenly across faculty before placement
            val teacherEmail = chosenTeacher.email.lowercase()
            teacherLoad[teacherEmail] = (teacherLoad[teacherEmail] ?: 0) +
                demand.book.practicalClassesPerWeek + demand.book.theoryClassesPerWeek
            teacherPracticalLoad[teacherEmail] = (teacherPracticalLoad[teacherEmail] ?: 0) +
                demand.book.practicalClassesPerWeek
        }

        // Helper to order periods by teacher time preference
        fun orderedPeriodsFor(pref: TeacherSchedulingPref): List<Int> {
            val all = (0 until periodsPerDay).toList()
            return when (pref.timePreference) {
                TeacherTimePreference.EARLY -> all
                TeacherTimePreference.LATE -> all.reversed()
                TeacherTimePreference.ANY -> {
                    val mid = periodsPerDay / 2
                    all.sortedBy { abs(it - mid) }
                }
            }
        }

        // Helper to match compatible classrooms. Theory goes only to THEORY
        // rooms; a practical goes only to a LAB room whose explicitly saved
        // specialty equals the subject's explicit lab type — never to a
        // "compatible" lab of another type and never by guessing from a
        // room or subject title. No correct lab means the practical stays
        // unplaced with a clear reason instead of being taught in the
        // wrong lab. Within the correct rooms, nearest-department rooms
        // rank first.
        fun matchingRooms(book: LibraryBook, dept: String, shift: String, isLab: Boolean): List<ClassroomItem> {
            val targetType = if (isLab) ClassroomType.LAB else ClassroomType.THEORY
            val normDept = RoutineRules.normalizeDepartmentShort(dept)
            val neededSpec = if (isLab) requiredLabSpecialty(book) else null
            if (isLab && neededSpec == null) return emptyList()
            return effectiveClassrooms.filter { room ->
                room.roomType == targetType &&
                    (room.shifts.isEmpty() || room.shifts.any { RoutineRules.normalizeShift(it) == shift }) &&
                    (!isLab || room.effectiveLabSpecialty() == neededSpec)
            }.sortedWith(
                compareBy<ClassroomItem> { room ->
                    val nearList = room.effectiveNearestDepartments()
                    when {
                        normDept in nearList -> 0
                        nearList.isEmpty() -> 1
                        else -> 2
                    }
                }.thenBy { room ->
                    room.effectiveNearestDepartments().size
                }.thenBy { it.roomNumber.lowercase() }
            )
        }

        // Phase A: Place Practical Lab blocks (contiguous 2 or 3 period blocks)
        val groupDayHasPractical = mutableSetOf<String>() // shift|dept|sem|group|day
        val groupDayLoad = mutableMapOf<String, Int>() // shift|dept|sem|group|day -> occupied periods
        // Per-day CLASS count per group (shift|dept|sem|group|day -> classes).
        // A theory lecture is 1 class; a practical block is 1 class however many
        // periods it spans. Enforces MAX_CLASSES_PER_GROUP_PER_DAY as a hard cap.
        val groupDayClassCount = mutableMapOf<String, Int>()
        fun classCountKey(shift: String, dept: String, sem: String, group: String, day: String) =
            "$shift|$dept|$sem|$group|$day"
        fun dayClassCount(shift: String, dept: String, sem: String, group: String, day: String): Int =
            groupDayClassCount[classCountKey(shift, dept, sem, group, day)] ?: 0
        fun addDayClass(shift: String, dept: String, sem: String, group: String, day: String) {
            val k = classCountKey(shift, dept, sem, group, day)
            groupDayClassCount[k] = (groupDayClassCount[k] ?: 0) + 1
        }
        fun removeDayClass(shift: String, dept: String, sem: String, group: String, day: String) {
            val k = classCountKey(shift, dept, sem, group, day)
            groupDayClassCount[k] = ((groupDayClassCount[k] ?: 1) - 1).coerceAtLeast(0)
        }
        fun moveDayClass(shift: String, dept: String, sem: String, group: String, fromDay: String, toDay: String) {
            if (fromDay == toDay) return
            removeDayClass(shift, dept, sem, group, fromDay)
            addDayClass(shift, dept, sem, group, toDay)
        }
        // One day per practical block in the given entries of one group+subject
        // (a block = one class, however many periods it spans).
        fun practicalBlockDays(pracEntries: List<RoutineEntry>): List<String> {
            val sorted = pracEntries.sortedWith(compareBy({ it.day }, { it.periodIndex }))
            val days = mutableListOf<String>()
            var prev: RoutineEntry? = null
            for (e in sorted) {
                val p = prev
                if (p == null || p.day != e.day || e.periodIndex != p.periodIndex + 1 ||
                    !p.roomNumber.equals(e.roomNumber, ignoreCase = true) ||
                    !p.teacherEmail.equals(e.teacherEmail, ignoreCase = true)
                ) days.add(e.day)
                prev = e
            }
            return days
        }
        val booksByCode = effectiveBooks.associateBy { it.subjectCode.trim() }

        fun findContiguousPracticalPlacement(
            demand: SchedulingDemand,
            teacher: TeacherSchedulingPref,
            labRooms: List<ClassroomItem>,
            dayOrder: List<Int>,
            effectiveBlock: Int,
            ignoreGroupKey: GroupSubjectKey? = null,
            isField: Boolean = false,
        ): Triple<String, Int, ClassroomItem?>? {
            val maxStart = (periodsPerDay - effectiveBlock).coerceAtLeast(0)
            val startCandidates = when (teacher.timePreference) {
                TeacherTimePreference.LATE -> (maxStart downTo 0).toList()
                else -> (0..maxStart).toList()
            }
            var bestScore = Int.MAX_VALUE
            var bestDay = ""
            var bestStartP = 0
            var bestRoom: ClassroomItem? = null
            var found = false

            // A field subject has no room: a single "no room" candidate. The
            // field venue never consumes room capacity (see SlotOccupancy), so
            // placement only needs the teacher and the group to be free.
            val roomOptions: List<ClassroomItem?> = if (isField) listOf(null) else labRooms
            for (dayOrderPos in dayOrder.indices) {
                val day = days[dayOrder[dayOrderPos]]
                val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$day"
                // Hard cap: never place a 6th class for this group on one day.
                if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                val sameDayPenalty = if (gdKey in groupDayHasPractical) 1 else 0
                val dayLoad = groupDayLoad[gdKey] ?: 0

                for (roomIdx in roomOptions.indices) {
                    val room = roomOptions[roomIdx]
                    val roomNumber = room?.roomNumber ?: FIELD_VENUE_ROOM_NUMBER
                    for (startIdx in startCandidates.indices) {
                        val startP = startCandidates[startIdx]
                        val allFree = (0 until effectiveBlock).all { offset ->
                            occupancy.isFree(
                                shift = demand.shift,
                                day = day,
                                period = startP + offset,
                                teacherEmail = teacher.email,
                                roomNumber = roomNumber,
                                dept = demand.department,
                                sem = demand.semester,
                                group = demand.group,
                            )
                        }
                        if (!allFree) continue

                        val teacherFrag = blockFragmentationPenalty(periodsPerDay, startP, effectiveBlock) { p ->
                            occupancy.isTeacherFree(demand.shift, day, p, teacher.email)
                        }
                        val roomFrag = if (room == null) 0 else blockFragmentationPenalty(periodsPerDay, startP, effectiveBlock) { p ->
                            occupancy.isRoomFree(demand.shift, day, p, room.roomNumber)
                        }
                        val groupFrag = blockFragmentationPenalty(periodsPerDay, startP, effectiveBlock) { p ->
                            occupancy.isGroupFree(demand.shift, day, p, demand.department, demand.semester, demand.group)
                        }
                        val score = (roomIdx * 1000) +
                            (sameDayPenalty * 200) +
                            ((teacherFrag + roomFrag + groupFrag) * 5) +
                            (dayLoad * 4) +
                            (dayOrderPos * 2) +
                            startIdx

                        if (score < bestScore) {
                            bestScore = score
                            bestDay = day
                            bestStartP = startP
                            bestRoom = room
                            found = true
                            if (score == 0) break
                        }
                    }
                    if (bestScore == 0) break
                }
                if (bestScore == 0) break
            }
            return if (found) Triple(bestDay, bestStartP, bestRoom) else null
        }

        fun tryMovePracticalBlock(
            anchorIdx: Int,
            visitedIds: MutableSet<String>,
        ): Boolean {
            val anchor = entries[anchorIdx]
            if (!anchor.isPractical) return false

            val blockIndices = entries.indices.filter { idx ->
                val e = entries[idx]
                e.isPractical &&
                    e.shift == anchor.shift &&
                    e.day == anchor.day &&
                    e.department == anchor.department &&
                    e.semester == anchor.semester &&
                    e.group == anchor.group &&
                    e.subjectCode == anchor.subjectCode
            }.sortedBy { entries[it].periodIndex }
            if (blockIndices.isEmpty()) return false
            // Ensure contiguous single block (in case 2 separate blocks exist, split at gaps)
            val anchorPosInList = blockIndices.indexOf(anchorIdx)
            if (anchorPosInList < 0) return false
            var lo = anchorPosInList
            while (lo > 0 && entries[blockIndices[lo - 1]].periodIndex == entries[blockIndices[lo]].periodIndex - 1) lo--
            var hi = anchorPosInList
            while (hi < blockIndices.lastIndex && entries[blockIndices[hi + 1]].periodIndex == entries[blockIndices[hi]].periodIndex + 1) hi++
            val contiguousIndices = blockIndices.subList(lo, hi + 1)

            if (contiguousIndices.any { entries[it].id in visitedIds }) return false
            contiguousIndices.forEach { visitedIds.add(entries[it].id) }

            val blockLen = contiguousIndices.size
            val blockBook = booksByCode[anchor.subjectCode.trim()]
                ?: LibraryBook(subjectCode = anchor.subjectCode, title = anchor.subjectTitle)
            // A field-venue block has no room: it moves to a free day/time,
            // never into a lab.
            val altRooms: List<ClassroomItem?> =
                if (isFieldSubject(blockBook)) listOf(null)
                else matchingRooms(blockBook, anchor.department, anchor.shift, isLab = true)
            if (altRooms.isEmpty()) return false

            val candidateDays = days.sortedBy { d ->
                val gdKey = "${anchor.shift}|${anchor.department}|${anchor.semester}|${anchor.group}|$d"
                val hasPrac = if (d != anchor.day && gdKey in groupDayHasPractical) 1 else 0
                (hasPrac * 20) + (groupDayLoad[gdKey] ?: 0)
            }

            // Temporarily unreserve current block to evaluate valid destination slots cleanly
            for (idx in contiguousIndices) {
                val e = entries[idx]
                occupancy.unreserve(
                    e.shift, e.day, e.periodIndex,
                    e.teacherEmail, e.roomNumber,
                    e.department, e.semester, e.group,
                )
            }

            val maxStart = (periodsPerDay - blockLen).coerceAtLeast(0)
            for (altDay in candidateDays) {
                // Hard cap: moving this block onto a day already at 5 classes
                // would make 6 — refuse (same-day moves don't change the count).
                if (altDay != anchor.day && dayClassCount(anchor.shift, anchor.department, anchor.semester, anchor.group, altDay) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                for (altRoom in altRooms) {
                    val altRoomNumber = altRoom?.roomNumber ?: FIELD_VENUE_ROOM_NUMBER
                    for (startP in 0..maxStart) {
                        if (altDay == anchor.day && startP == entries[contiguousIndices.first()].periodIndex) continue
                        val canPlace = (0 until blockLen).all { off ->
                            occupancy.isFree(
                                shift = anchor.shift,
                                day = altDay,
                                period = startP + off,
                                teacherEmail = anchor.teacherEmail,
                                roomNumber = altRoomNumber,
                                dept = anchor.department,
                                sem = anchor.semester,
                                group = anchor.group,
                            )
                        }
                        if (canPlace) {
                            val oldGdKey = "${anchor.shift}|${anchor.department}|${anchor.semester}|${anchor.group}|${anchor.day}"
                            val newGdKey = "${anchor.shift}|${anchor.department}|${anchor.semester}|${anchor.group}|$altDay"
                            contiguousIndices.forEachIndexed { off, idx ->
                                val oldE = entries[idx]
                                val p = startP + off
                                occupancy.reserve(
                                    anchor.shift, altDay, p,
                                    anchor.teacherEmail, altRoomNumber,
                                    anchor.department, anchor.semester, anchor.group,
                                )
                                val (st, et) = RoutineRules.periodTimeRange(anchor.shift, p, config)
                                entries[idx] = oldE.copy(
                                    day = altDay,
                                    periodIndex = p,
                                    startTime = st,
                                    endTime = et,
                                    roomId = altRoom?.id ?: "",
                                    roomNumber = altRoomNumber,
                                )
                            }
                            groupDayLoad[oldGdKey] = ((groupDayLoad[oldGdKey] ?: blockLen) - blockLen).coerceAtLeast(0)
                            groupDayLoad[newGdKey] = (groupDayLoad[newGdKey] ?: 0) + blockLen
                            moveDayClass(anchor.shift, anchor.department, anchor.semester, anchor.group, anchor.day, altDay)
                            if (entries.none { it.isPractical && it.shift == anchor.shift && it.day == anchor.day && it.department == anchor.department && it.semester == anchor.semester && it.group == anchor.group }) {
                                groupDayHasPractical.remove(oldGdKey)
                            }
                            groupDayHasPractical.add(newGdKey)
                            return true
                        }
                    }
                }
            }

            // Restore original block reservation on failure
            for (idx in contiguousIndices) {
                val e = entries[idx]
                occupancy.reserve(
                    e.shift, e.day, e.periodIndex,
                    e.teacherEmail, e.roomNumber,
                    e.department, e.semester, e.group,
                )
            }
            return false
        }
        for (demand in sortedDemands) {
            checkCancelled()
            val practicalHours = demand.book.practicalClassesPerWeek
            if (practicalHours <= 0) continue
            practicalDone++
            workDone = sortedDemands.size + practicalDone
            if (practicalDone % 10 == 0) reportProgress("Placing practical blocks…")

            val key = GroupSubjectKey(demand.department, demand.shift, demand.semester, demand.group, demand.book.subjectCode)
            val teacher = lockedTeacherMap[key] ?: continue
            // Field-venue subject (Physical Education): no room at all — never
            // a "No LAB room" error, never consumes lab capacity.
            val isFieldDemand = isFieldSubject(demand.book)
            val labRooms = if (isFieldDemand) emptyList() else matchingRooms(demand.book, demand.department, demand.shift, isLab = true)
            val neededSpec = requiredLabSpecialty(demand.book)

            if (labRooms.isEmpty() && !isFieldDemand) {
                val reason = if (neededSpec == null) {
                    "Subject ${demand.book.subjectCode} (${demand.book.title}) has $practicalHours practical period(s) but no explicit lab type in the catalog data, so no lab can be chosen without guessing. Its practicals are unplaced."
                } else {
                    "No ${neededSpec.label} is configured for ${demand.shift} (a practical may only use a lab of its own type), so $practicalHours practical period(s) of ${demand.book.subjectCode} (${demand.book.title}) are unplaced. Add a ${neededSpec.label} in Classrooms."
                }
                conflicts.add(
                    RoutineConflict(
                        id = "conf_${conflictSeq++}",
                        severity = "ERROR",
                        department = demand.department,
                        semester = demand.semester,
                        shift = demand.shift,
                        group = demand.group,
                        subjectCode = demand.book.subjectCode,
                        subjectTitle = demand.book.title,
                        reason = reason,
                    )
                )
                markUnplacedDemand(demand.shift, demand.department, demand.semester, demand.group)
                continue
            }

            // Contiguous blocks: the subject's explicit block length from the
            // catalog wins; the config mode only splits subjects without one.
            val explicitBlock = demand.book.practicalBlockPeriods
            val blockSizes = if (explicitBlock > 0 && practicalHours % explicitBlock == 0) {
                List(practicalHours / explicitBlock) { explicitBlock }
            } else {
                splitPracticalIntoBlocks(practicalHours, config.practicalBlockMode)
            }
            if (blockSizes.any { it > periodsPerDay }) {
                conflicts.add(
                    RoutineConflict(
                        id = "conf_${conflictSeq++}",
                        severity = "ERROR",
                        department = demand.department,
                        semester = demand.semester,
                        shift = demand.shift,
                        group = demand.group,
                        subjectCode = demand.book.subjectCode,
                        subjectTitle = demand.book.title,
                        reason = "A practical block of ${demand.book.subjectCode} (${demand.book.title}) needs ${blockSizes.max()} contiguous periods but a day has only $periodsPerDay periods, so its $practicalHours practical period(s) are unplaced.",
                    )
                )
                markUnplacedDemand(demand.shift, demand.department, demand.semester, demand.group)
                continue
            }
            val dayOrder = days.indices.sortedBy {
                // Rotate start day across depts & groups so labs balance across the 5 days
                (it + demand.department.hashCode() + demand.group.hashCode()).let { v -> ((v % 5) + 5) % 5 }
            }

            var activeTeacher = teacher
            fun placeAllBlocksForTeacher(candTeacher: TeacherSchedulingPref): Int {
                val placedBlockSnapshots = mutableListOf<Triple<Int, String, Int>>() // entryIdx, day, blockLen
                var unplaced = 0
                for (blockSize in blockSizes) {
                    val effectiveBlock = blockSize
                    var placement = findContiguousPracticalPlacement(
                        demand = demand,
                        teacher = candTeacher,
                        labRooms = labRooms,
                        dayOrder = dayOrder,
                        effectiveBlock = effectiveBlock,
                        isField = isFieldDemand,
                    )

                    // 1-hop practical block displacement if blocked on all windows
                    if (placement == null) {
                        val maxStart = (periodsPerDay - effectiveBlock).coerceAtLeast(0)
                        // A field-venue block has no room: displacement only needs
                        // the teacher (or the field slot) to free up, never a lab.
                        val displacementRooms: List<ClassroomItem?> =
                            if (isFieldDemand) listOf(null) else labRooms
                        outer@ for (dayIdx in dayOrder) {
                            val day = days[dayIdx]
                            for (room in displacementRooms) {
                                for (startP in 0..maxStart) {
                                    val groupFreeAll = (0 until effectiveBlock).all { off ->
                                        occupancy.isGroupFree(demand.shift, day, startP + off, demand.department, demand.semester, demand.group)
                                    }
                                    if (!groupFreeAll) continue
                                    val blockingPracticalIndices = (0 until effectiveBlock).mapNotNull { off ->
                                        val p = startP + off
                                        entries.indexOfFirst { e ->
                                            e.isPractical &&
                                                e.shift == demand.shift &&
                                                e.day == day &&
                                                e.periodIndex == p &&
                                                (e.teacherEmail.equals(candTeacher.email, ignoreCase = true) ||
                                                    (room != null && e.roomNumber.equals(room.roomNumber, ignoreCase = true)))
                                        }.takeIf { it >= 0 }
                                    }.distinct()
                                    if (blockingPracticalIndices.size == 1) {
                                        if (tryMovePracticalBlock(blockingPracticalIndices.first(), mutableSetOf())) {
                                            val nowFree = (0 until effectiveBlock).all { off ->
                                                occupancy.isFree(
                                                    demand.shift, day, startP + off,
                                                    candTeacher.email, room?.roomNumber ?: FIELD_VENUE_ROOM_NUMBER,
                                                    demand.department, demand.semester, demand.group,
                                                )
                                            }
                                            if (nowFree) {
                                                placement = Triple(day, startP, room)
                                                break@outer
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (placement != null) {
                        val (bestDay, bestStartP, bestRoom) = placement
                        // A field-venue block carries the Field marker and no room
                        // id; a lab block carries its room as before.
                        val placedRoomNumber = bestRoom?.roomNumber ?: FIELD_VENUE_ROOM_NUMBER
                        val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$bestDay"
                        val firstIdx = entries.size
                        for (offset in 0 until effectiveBlock) {
                            val p = bestStartP + offset
                            occupancy.reserve(
                                shift = demand.shift,
                                day = bestDay,
                                period = p,
                                teacherEmail = candTeacher.email,
                                roomNumber = placedRoomNumber,
                                dept = demand.department,
                                sem = demand.semester,
                                group = demand.group,
                            )
                            val (st, et) = RoutineRules.periodTimeRange(demand.shift, p, config)
                            entries.add(
                                RoutineEntry(
                                    id = "ent_${entrySeq++}",
                                    day = bestDay,
                                    periodIndex = p,
                                    startTime = st,
                                    endTime = et,
                                    shift = demand.shift,
                                    department = demand.department,
                                    semester = demand.semester,
                                    group = demand.group,
                                    subjectCode = demand.book.subjectCode,
                                    subjectTitle = demand.book.title,
                                    isPractical = true,
                                    teacherEmail = candTeacher.email,
                                    teacherName = candTeacher.name,
                                    roomId = bestRoom?.id ?: "",
                                    roomNumber = placedRoomNumber,
                                )
                            )
                        }
                        placedBlockSnapshots.add(Triple(firstIdx, bestDay, effectiveBlock))
                        groupDayHasPractical.add(gdKey)
                        groupDayLoad[gdKey] = (groupDayLoad[gdKey] ?: 0) + effectiveBlock
                        addDayClass(demand.shift, demand.department, demand.semester, demand.group, bestDay)
                    } else {
                        unplaced += effectiveBlock
                    }
                }
                return unplaced
            }

            val firstAttemptUnplaced = placeAllBlocksForTeacher(activeTeacher)
            var unplacedHours = firstAttemptUnplaced

            // If primary teacher failed to place any block, roll back partial placements for this key and try alternate eligible teachers
            if (unplacedHours > 0) {
                val altCandidates = findMatchingTeachers(
                    teachers = effectiveTeachers,
                    dept = demand.department,
                    shift = demand.shift,
                    semester = demand.semester,
                    subjectCode = demand.book.subjectCode,
                ).filter {
                    !it.email.equals(activeTeacher.email, ignoreCase = true) &&
                        teacherWithinMax(it, demand.book.theoryClassesPerWeek + demand.book.practicalClassesPerWeek)
                }
                    .sortedBy { teacherLoad[it.email.lowercase()] ?: 0 }

                if (altCandidates.isNotEmpty()) {
                    // Snapshot & remove current demand's partial practical entries
                    val rollbackEntries = entries.filter {
                        it.isPractical &&
                            it.shift == demand.shift &&
                            it.department == demand.department &&
                            it.semester == demand.semester &&
                            it.group == demand.group &&
                            it.subjectCode == demand.book.subjectCode
                    }
                    fun removeRollbackEntries() {
                        entries.removeAll { e ->
                            e.isPractical &&
                                e.shift == demand.shift &&
                                e.department == demand.department &&
                                e.semester == demand.semester &&
                                e.group == demand.group &&
                                e.subjectCode == demand.book.subjectCode
                        }
                        // The removed entries were whole practical blocks (1 class
                        // each) — drop them from the per-day class count too.
                        practicalBlockDays(rollbackEntries).forEach { blockDay ->
                            removeDayClass(demand.shift, demand.department, demand.semester, demand.group, blockDay)
                        }
                        rollbackEntries.forEach { e ->
                            occupancy.unreserve(
                                e.shift, e.day, e.periodIndex,
                                e.teacherEmail, e.roomNumber,
                                e.department, e.semester, e.group,
                            )
                            val gdKey = "${e.shift}|${e.department}|${e.semester}|${e.group}|${e.day}"
                            groupDayLoad[gdKey] = ((groupDayLoad[gdKey] ?: 1) - 1).coerceAtLeast(0)
                            if (entries.none { it.isPractical && it.shift == e.shift && it.day == e.day && it.department == e.department && it.semester == e.semester && it.group == e.group }) {
                                groupDayHasPractical.remove(gdKey)
                            }
                        }
                    }

                    removeRollbackEntries()
                    var succeeded = false
                    for (altTeacher in altCandidates) {
                        val altUnplaced = placeAllBlocksForTeacher(altTeacher)
                        if (altUnplaced == 0) {
                            val totalWeight = demand.book.practicalClassesPerWeek + demand.book.theoryClassesPerWeek
                            val oldEmail = activeTeacher.email.lowercase()
                            val newEmail = altTeacher.email.lowercase()
                            teacherLoad[oldEmail] = ((teacherLoad[oldEmail] ?: totalWeight) - totalWeight).coerceAtLeast(0)
                            teacherPracticalLoad[oldEmail] = ((teacherPracticalLoad[oldEmail] ?: practicalHours) - practicalHours).coerceAtLeast(0)
                            teacherLoad[newEmail] = (teacherLoad[newEmail] ?: 0) + totalWeight
                            teacherPracticalLoad[newEmail] = (teacherPracticalLoad[newEmail] ?: 0) + practicalHours
                            lockedTeacherMap[key] = altTeacher
                            activeTeacher = altTeacher
                            unplacedHours = 0
                            succeeded = true
                            break
                        } else {
                            // Clear failed alt attempt
                            val failedAttempt = entries.filter {
                                it.isPractical &&
                                    it.shift == demand.shift &&
                                    it.department == demand.department &&
                                    it.semester == demand.semester &&
                                    it.group == demand.group &&
                                    it.subjectCode == demand.book.subjectCode
                            }
                            entries.removeAll { e ->
                                e.isPractical &&
                                    e.shift == demand.shift &&
                                    e.department == demand.department &&
                                    e.semester == demand.semester &&
                                    e.group == demand.group &&
                                    e.subjectCode == demand.book.subjectCode
                            }
                            practicalBlockDays(failedAttempt).forEach { blockDay ->
                                removeDayClass(demand.shift, demand.department, demand.semester, demand.group, blockDay)
                            }
                            failedAttempt.forEach { e ->
                                occupancy.unreserve(
                                    e.shift, e.day, e.periodIndex,
                                    e.teacherEmail, e.roomNumber,
                                    e.department, e.semester, e.group,
                                )
                                val gdKey = "${e.shift}|${e.department}|${e.semester}|${e.group}|${e.day}"
                                groupDayLoad[gdKey] = ((groupDayLoad[gdKey] ?: 1) - 1).coerceAtLeast(0)
                                if (entries.none { it.isPractical && it.shift == e.shift && it.day == e.day && it.department == e.department && it.semester == e.semester && it.group == e.group }) {
                                    groupDayHasPractical.remove(gdKey)
                                }
                            }
                        }
                    }
                    if (!succeeded) {
                        // Restore best original entries
                        rollbackEntries.forEach { e ->
                            occupancy.reserve(
                                e.shift, e.day, e.periodIndex,
                                e.teacherEmail, e.roomNumber,
                                e.department, e.semester, e.group,
                            )
                            entries.add(e)
                            val gdKey = "${e.shift}|${e.department}|${e.semester}|${e.group}|${e.day}"
                            groupDayLoad[gdKey] = (groupDayLoad[gdKey] ?: 0) + 1
                            groupDayHasPractical.add(gdKey)
                        }
                        practicalBlockDays(rollbackEntries).forEach { blockDay ->
                            addDayClass(demand.shift, demand.department, demand.semester, demand.group, blockDay)
                        }
                    }
                }
            }

            if (unplacedHours > 0) {
                markUnplacedDemand(demand.shift, demand.department, demand.semester, demand.group)
                // Diagnose the binding constraint so admin knows what to fix:
                // group timetable full, teacher busy/unavailable in every
                // free window, or every correct lab occupied in those windows.
                val blockLen = blockSizes.firstOrNull() ?: 1
                val maxStart = (periodsPerDay - blockLen).coerceAtLeast(0)
                var groupWindowExists = false
                var teacherWindowExists = false
                for (day in days) {
                    if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                    for (startP in 0..maxStart) {
                        val groupFree = (0 until blockLen).all { off ->
                            occupancy.isGroupFree(demand.shift, day, startP + off, demand.department, demand.semester, demand.group)
                        }
                        if (!groupFree) continue
                        groupWindowExists = true
                        val teacherFree = (0 until blockLen).all { off ->
                            occupancy.isTeacherFree(demand.shift, day, startP + off, activeTeacher.email)
                        }
                        if (teacherFree) teacherWindowExists = true
                    }
                }
                val cause = when {
                    !groupWindowExists ->
                        "the group's own timetable has no free $blockLen-period window left (or every day is already at $MAX_CLASSES_PER_GROUP_PER_DAY classes)"
                    !teacherWindowExists ->
                        "teacher ${activeTeacher.name} is busy or marked unavailable in every window where the group is free"
                    isFieldDemand ->
                        "no field window is free for both the group and teacher ${activeTeacher.name} at the same time"
                    else ->
                        "every ${neededSpec?.label ?: "lab"} (${labRooms.size} configured for ${demand.shift}) is occupied in every window where the group and teacher ${activeTeacher.name} are free — more ${neededSpec?.label ?: "lab"} capacity is needed"
                }
                conflicts.add(
                    RoutineConflict(
                        id = "conf_${conflictSeq++}",
                        severity = "WARNING",
                        department = demand.department,
                        semester = demand.semester,
                        shift = demand.shift,
                        group = demand.group,
                        subjectCode = demand.book.subjectCode,
                        subjectTitle = demand.book.title,
                        reason = "Could not place $unplacedHours practical period(s) of ${demand.book.subjectCode} (${demand.book.title}) for ${demand.department} ${RoutineRules.semesterDisplayLabel(demand.semester)} ${demand.group} (${demand.shift}): $cause.",
                    )
                )
            }
        }

        // Phase B: Place Theory classes spread evenly across Sunday-Thursday
        val groupTotalWeeklyDemand = mutableMapOf<String, Int>()
        sortedDemands.forEach { d ->
            val gKey = "${d.shift}|${d.department}|${d.semester}|${d.group}"
            groupTotalWeeklyDemand[gKey] = (groupTotalWeeklyDemand[gKey] ?: 0) +
                d.book.practicalClassesPerWeek + d.book.theoryClassesPerWeek
        }
        val theoryDemands = sortedDemands
            .filter { it.book.theoryClassesPerWeek > 0 }
            .sortedWith(
                compareByDescending<SchedulingDemand> {
                    groupTotalWeeklyDemand["${it.shift}|${it.department}|${it.semester}|${it.group}"] ?: 0
                }.thenByDescending { it.book.theoryClassesPerWeek }
                    .thenBy { if (it.candidateCount == 0) Int.MAX_VALUE else it.candidateCount }
            )
        val subjectOnDaySet = mutableSetOf<String>() // shift|dept|sem|group|subjectCode|day

        fun tryMoveTheoryEntry(
            entryIdx: Int,
            depth: Int,
            visitedIds: MutableSet<String>,
        ): Boolean {
            val target = entries[entryIdx]
            if (target.isPractical) return tryMovePracticalBlock(entryIdx, visitedIds)
            if (!visitedIds.add(target.id)) return false

            val targetBook = booksByCode[target.subjectCode.trim()]
                ?: LibraryBook(subjectCode = target.subjectCode, title = target.subjectTitle)
            val targetRooms = matchingRooms(targetBook, target.department, target.shift, isLab = false)
            if (targetRooms.isEmpty()) return false

            // Pass 1: Direct move to any completely free slot
            val candidateDays = days.sortedBy { d ->
                groupDayLoad["${target.shift}|${target.department}|${target.semester}|${target.group}|$d"] ?: 0
            }
            for (altDay in candidateDays) {
                // Hard cap: this class would become a 6th class on altDay.
                if (altDay != target.day && dayClassCount(target.shift, target.department, target.semester, target.group, altDay) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                for (altP in 0 until periodsPerDay) {
                    if (altDay == target.day && altP == target.periodIndex) continue
                    for (altRoom in targetRooms) {
                        if (occupancy.isFree(
                                shift = target.shift,
                                day = altDay,
                                period = altP,
                                teacherEmail = target.teacherEmail,
                                roomNumber = altRoom.roomNumber,
                                dept = target.department,
                                sem = target.semester,
                                group = target.group,
                            )
                        ) {
                            occupancy.unreserve(
                                target.shift, target.day, target.periodIndex,
                                target.teacherEmail, target.roomNumber,
                                target.department, target.semester, target.group,
                            )
                            val (bSt, bEt) = RoutineRules.periodTimeRange(target.shift, altP, config)
                            occupancy.reserve(
                                target.shift, altDay, altP,
                                target.teacherEmail, altRoom.roomNumber,
                                target.department, target.semester, target.group,
                            )
                            entries[entryIdx] = target.copy(
                                day = altDay,
                                periodIndex = altP,
                                startTime = bSt,
                                endTime = bEt,
                                roomId = altRoom.id,
                                roomNumber = altRoom.roomNumber,
                            )
                            val oldBgKey = "${target.shift}|${target.department}|${target.semester}|${target.group}|${target.day}"
                            val newBgKey = "${target.shift}|${target.department}|${target.semester}|${target.group}|$altDay"
                            groupDayLoad[oldBgKey] = ((groupDayLoad[oldBgKey] ?: 1) - 1).coerceAtLeast(0)
                            groupDayLoad[newBgKey] = (groupDayLoad[newBgKey] ?: 0) + 1
                            moveDayClass(target.shift, target.department, target.semester, target.group, target.day, altDay)
                            return true
                        }
                    }
                }
            }

            if (depth <= 1) {
                visitedIds.remove(target.id)
                return false
            }

            // Pass 2: 2-hop move (displace a single blocking theory entry of teacher or group)
            for (altDay in candidateDays) {
                // Hard cap: this class would become a 6th class on altDay.
                if (altDay != target.day && dayClassCount(target.shift, target.department, target.semester, target.group, altDay) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                for (altP in 0 until periodsPerDay) {
                    if (altDay == target.day && altP == target.periodIndex) continue
                    val freeRoom = targetRooms.firstOrNull { occupancy.isRoomFree(target.shift, altDay, altP, it.roomNumber) }
                        ?: continue
                    val tFree = occupancy.isTeacherFree(target.shift, altDay, altP, target.teacherEmail)
                    val gFree = occupancy.isGroupFree(target.shift, altDay, altP, target.department, target.semester, target.group)
                    if (tFree == gFree) continue // Either both free (handled above) or both busy (requires moving 2)

                    val b2Idx = if (!tFree) {
                        entries.indexOfFirst { e ->
                            e.shift == target.shift &&
                                e.day == altDay &&
                                e.periodIndex == altP &&
                                e.teacherEmail.equals(target.teacherEmail, ignoreCase = true)
                        }
                    } else {
                        entries.indexOfFirst { e ->
                            e.shift == target.shift &&
                                e.day == altDay &&
                                e.periodIndex == altP &&
                                e.department == target.department &&
                                e.semester == target.semester &&
                                e.group == target.group
                        }
                    }
                    if (b2Idx < 0) continue
                    if (tryMoveTheoryEntry(b2Idx, depth - 1, visitedIds)) {
                        val altRoom = targetRooms.firstOrNull { occupancy.isRoomFree(target.shift, altDay, altP, it.roomNumber) }
                            ?: freeRoom
                        if (occupancy.isFree(
                                shift = target.shift,
                                day = altDay,
                                period = altP,
                                teacherEmail = target.teacherEmail,
                                roomNumber = altRoom.roomNumber,
                                dept = target.department,
                                sem = target.semester,
                                group = target.group,
                            )
                        ) {
                            val latestTarget = entries[entryIdx]
                            occupancy.unreserve(
                                latestTarget.shift, latestTarget.day, latestTarget.periodIndex,
                                latestTarget.teacherEmail, latestTarget.roomNumber,
                                latestTarget.department, latestTarget.semester, latestTarget.group,
                            )
                            val (bSt, bEt) = RoutineRules.periodTimeRange(latestTarget.shift, altP, config)
                            occupancy.reserve(
                                latestTarget.shift, altDay, altP,
                                latestTarget.teacherEmail, altRoom.roomNumber,
                                latestTarget.department, latestTarget.semester, latestTarget.group,
                            )
                            entries[entryIdx] = latestTarget.copy(
                                day = altDay,
                                periodIndex = altP,
                                startTime = bSt,
                                endTime = bEt,
                                roomId = altRoom.id,
                                roomNumber = altRoom.roomNumber,
                            )
                            val oldBgKey = "${latestTarget.shift}|${latestTarget.department}|${latestTarget.semester}|${latestTarget.group}|${latestTarget.day}"
                            val newBgKey = "${latestTarget.shift}|${latestTarget.department}|${latestTarget.semester}|${latestTarget.group}|$altDay"
                            groupDayLoad[oldBgKey] = ((groupDayLoad[oldBgKey] ?: 1) - 1).coerceAtLeast(0)
                            groupDayLoad[newBgKey] = (groupDayLoad[newBgKey] ?: 0) + 1
                            moveDayClass(latestTarget.shift, latestTarget.department, latestTarget.semester, latestTarget.group, latestTarget.day, altDay)
                            return true
                        }
                    }
                }
            }

            if (depth <= 2) visitedIds.remove(target.id)
            return false
        }

        fun tryRelocateTheoryForSlot(
            demand: SchedulingDemand,
            teacher: TeacherSchedulingPref,
            theoryRooms: List<ClassroomItem>,
            rotatedDays: List<String>,
            periodOrder: List<Int>,
        ): Boolean {
            for (maxDepth in listOf(1, 2, 3)) {
                // 1. Group free + Teacher busy
                for (day in rotatedDays) {
                    // Hard cap: the new lecture would be a 6th class that day
                    // (moving the teacher's blocker does not free a class here).
                    if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                    for (p in periodOrder) {
                        if (!occupancy.isGroupFree(demand.shift, day, p, demand.department, demand.semester, demand.group)) continue
                        if (occupancy.isTeacherFree(demand.shift, day, p, teacher.email)) continue
                        val hasRoom = theoryRooms.any { occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) }
                        if (!hasRoom) continue

                        val blockerIdx = entries.indexOfFirst { e ->
                            e.shift == demand.shift &&
                                e.day == day &&
                                e.periodIndex == p &&
                                e.teacherEmail.equals(teacher.email, ignoreCase = true)
                        }
                        if (blockerIdx < 0) continue
                        if (tryMoveTheoryEntry(blockerIdx, maxDepth, mutableSetOf())) {
                            val roomForNew = theoryRooms.firstOrNull {
                                occupancy.isRoomFree(demand.shift, day, p, it.roomNumber)
                            }
                            if (roomForNew != null && occupancy.isFree(
                                    shift = demand.shift,
                                    day = day,
                                    period = p,
                                    teacherEmail = teacher.email,
                                    roomNumber = roomForNew.roomNumber,
                                    dept = demand.department,
                                    sem = demand.semester,
                                    group = demand.group,
                                )
                            ) {
                                occupancy.reserve(
                                    shift = demand.shift,
                                    day = day,
                                    period = p,
                                    teacherEmail = teacher.email,
                                    roomNumber = roomForNew.roomNumber,
                                    dept = demand.department,
                                    sem = demand.semester,
                                    group = demand.group,
                                )
                                val (st, et) = RoutineRules.periodTimeRange(demand.shift, p, config)
                                entries.add(
                                    RoutineEntry(
                                        id = "ent_${entrySeq++}",
                                        day = day,
                                        periodIndex = p,
                                        startTime = st,
                                        endTime = et,
                                        shift = demand.shift,
                                        department = demand.department,
                                        semester = demand.semester,
                                        group = demand.group,
                                        subjectCode = demand.book.subjectCode,
                                        subjectTitle = demand.book.title,
                                        isPractical = false,
                                        teacherEmail = teacher.email,
                                        teacherName = teacher.name,
                                        roomId = roomForNew.id,
                                        roomNumber = roomForNew.roomNumber,
                                    )
                                )
                                val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$day"
                                groupDayLoad[gdKey] = (groupDayLoad[gdKey] ?: 0) + 1
                                addDayClass(demand.shift, demand.department, demand.semester, demand.group, day)
                                return true
                            }
                        }
                    }
                }

                // 2. Teacher free + Group busy
                for (day in rotatedDays) {
                    for (p in periodOrder) {
                        if (!occupancy.isTeacherFree(demand.shift, day, p, teacher.email)) continue
                        if (occupancy.isGroupFree(demand.shift, day, p, demand.department, demand.semester, demand.group)) continue

                        val blockerIdx = entries.indexOfFirst { e ->
                            e.shift == demand.shift &&
                                e.day == day &&
                                e.periodIndex == p &&
                                e.department == demand.department &&
                                e.semester == demand.semester &&
                                e.group == demand.group
                        }
                        if (blockerIdx < 0) continue

                        val blocker = entries[blockerIdx]
                        val hasDirectFreeRoom = theoryRooms.any { occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) }
                        val canReuseBlockerRoom = theoryRooms.any { it.roomNumber.equals(blocker.roomNumber, ignoreCase = true) }
                        if (!hasDirectFreeRoom && !canReuseBlockerRoom) continue

                        if (tryMoveTheoryEntry(blockerIdx, maxDepth, mutableSetOf())) {
                            val roomForNew = theoryRooms.firstOrNull {
                                occupancy.isRoomFree(demand.shift, day, p, it.roomNumber)
                            }
                            // Hard cap, checked after the move: moving this group's
                            // blocker away freed a class slot on this day — unless it
                            // moved within the same day, in which case the day is
                            // still at 5 and the new lecture would be a 6th class.
                            if (roomForNew != null && dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) < MAX_CLASSES_PER_GROUP_PER_DAY && occupancy.isFree(
                                    shift = demand.shift,
                                    day = day,
                                    period = p,
                                    teacherEmail = teacher.email,
                                    roomNumber = roomForNew.roomNumber,
                                    dept = demand.department,
                                    sem = demand.semester,
                                    group = demand.group,
                                )
                            ) {
                                occupancy.reserve(
                                    shift = demand.shift,
                                    day = day,
                                    period = p,
                                    teacherEmail = teacher.email,
                                    roomNumber = roomForNew.roomNumber,
                                    dept = demand.department,
                                    sem = demand.semester,
                                    group = demand.group,
                                )
                                val (st, et) = RoutineRules.periodTimeRange(demand.shift, p, config)
                                entries.add(
                                    RoutineEntry(
                                        id = "ent_${entrySeq++}",
                                        day = day,
                                        periodIndex = p,
                                        startTime = st,
                                        endTime = et,
                                        shift = demand.shift,
                                        department = demand.department,
                                        semester = demand.semester,
                                        group = demand.group,
                                        subjectCode = demand.book.subjectCode,
                                        subjectTitle = demand.book.title,
                                        isPractical = false,
                                        teacherEmail = teacher.email,
                                        teacherName = teacher.name,
                                        roomId = roomForNew.id,
                                        roomNumber = roomForNew.roomNumber,
                                    )
                                )
                                val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$day"
                                groupDayLoad[gdKey] = (groupDayLoad[gdKey] ?: 0) + 1
                                addDayClass(demand.shift, demand.department, demand.semester, demand.group, day)
                                return true
                            }
                        }
                    }
                }
            }
            return false
        }

        for (demand in theoryDemands) {
            checkCancelled()
            val theoryHours = demand.book.theoryClassesPerWeek
            if (theoryHours <= 0) continue
            theoryDone++
            workDone = sortedDemands.size + practicalDemandCount + theoryDone
            if (theoryDone % 10 == 0) reportProgress("Placing theory classes…")

            val key = GroupSubjectKey(demand.department, demand.shift, demand.semester, demand.group, demand.book.subjectCode)
            var teacher = lockedTeacherMap[key] ?: continue
            val theoryRooms = matchingRooms(demand.book, demand.department, demand.shift, isLab = false)

            if (theoryRooms.isEmpty()) {
                conflicts.add(
                    RoutineConflict(
                        id = "conf_${conflictSeq++}",
                        severity = "ERROR",
                        department = demand.department,
                        semester = demand.semester,
                        shift = demand.shift,
                        group = demand.group,
                        subjectCode = demand.book.subjectCode,
                        subjectTitle = demand.book.title,
                        reason = "No THEORY room configured for ${demand.department} (${demand.shift}). Cannot place $theoryHours theory classes.",
                    )
                )
                markUnplacedDemand(demand.shift, demand.department, demand.semester, demand.group)
                continue
            }

            var unplacedTheory = 0

            for (lectureNum in 0 until theoryHours) {
                val periodOrder = orderedPeriodsFor(teacher)
                var placed = false
                // Distribute evenly across the 5 days, preferring days with fewer occupied periods (balancing 2-3p labs)
                val startDayIdx = ((lectureNum * 2) + abs(demand.book.subjectCode.hashCode())) % days.size
                val rotatedDays = (days.indices)
                    .map { days[(startDayIdx + it) % days.size] }
                    .sortedBy { dayName ->
                        val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$dayName"
                        groupDayLoad[gdKey] ?: 0
                    }

                // First pass avoids placing the same theory subject twice on the same day
                for (avoidDuplicateDay in listOf(true, false)) {
                    if (placed) break
                    for (day in rotatedDays) {
                        if (placed) break
                        val sdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|${demand.book.subjectCode}|$day"
                        if (avoidDuplicateDay && sdKey in subjectOnDaySet) continue
                        // Hard cap: never place a 6th class for this group on one day.
                        if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue

                        for (p in periodOrder) {
                            if (placed) break
                            for (room in theoryRooms) {
                                if (occupancy.isFree(
                                        shift = demand.shift,
                                        day = day,
                                        period = p,
                                        teacherEmail = teacher.email,
                                        roomNumber = room.roomNumber,
                                        dept = demand.department,
                                        sem = demand.semester,
                                        group = demand.group,
                                    )
                                ) {
                                    occupancy.reserve(
                                        shift = demand.shift,
                                        day = day,
                                        period = p,
                                        teacherEmail = teacher.email,
                                        roomNumber = room.roomNumber,
                                        dept = demand.department,
                                        sem = demand.semester,
                                        group = demand.group,
                                    )
                                    val (st, et) = RoutineRules.periodTimeRange(demand.shift, p, config)
                                    entries.add(
                                        RoutineEntry(
                                            id = "ent_${entrySeq++}",
                                            day = day,
                                            periodIndex = p,
                                            startTime = st,
                                            endTime = et,
                                            shift = demand.shift,
                                            department = demand.department,
                                            semester = demand.semester,
                                            group = demand.group,
                                            subjectCode = demand.book.subjectCode,
                                            subjectTitle = demand.book.title,
                                            isPractical = false,
                                            teacherEmail = teacher.email,
                                            teacherName = teacher.name,
                                            roomId = room.id,
                                            roomNumber = room.roomNumber,
                                        )
                                    )
                                    val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$day"
                                    groupDayLoad[gdKey] = (groupDayLoad[gdKey] ?: 0) + 1
                                    addDayClass(demand.shift, demand.department, demand.semester, demand.group, day)
                                    subjectOnDaySet.add(sdKey)
                                    placed = true
                                    break
                                }
                            }
                        }
                    }
                }
                if (!placed) {
                    placed = tryRelocateTheoryForSlot(
                        demand = demand,
                        teacher = teacher,
                        theoryRooms = theoryRooms,
                        rotatedDays = rotatedDays,
                        periodOrder = periodOrder,
                    )
                }
                // Fallback: switch the single-teacher lock for ALL entries of this (group, subject) to an eligible free teacher
                if (!placed) {
                    val existingIndices = entries.indices.filter { idx ->
                        val e = entries[idx]
                        e.shift == demand.shift &&
                            e.department == demand.department &&
                            e.semester == demand.semester &&
                            e.group == demand.group &&
                            e.subjectCode == demand.book.subjectCode
                    }
                    val altCandidates = findMatchingTeachers(
                        teachers = effectiveTeachers,
                        dept = demand.department,
                        shift = demand.shift,
                        semester = demand.semester,
                        subjectCode = demand.book.subjectCode,
                    ).filter {
                        !it.email.equals(teacher.email, ignoreCase = true) &&
                            teacherWithinMax(it, demand.book.theoryClassesPerWeek + demand.book.practicalClassesPerWeek)
                    }
                        .sortedBy { teacherLoad[it.email.lowercase()] ?: 0 }

                    for (altTeacher in altCandidates) {
                        val freeForExisting = existingIndices.all { idx ->
                            val e = entries[idx]
                            occupancy.isTeacherFree(e.shift, e.day, e.periodIndex, altTeacher.email)
                        }
                        if (!freeForExisting) continue

                        // Check if altTeacher can place this new theory period directly or via 1-hop relocation
                        var targetSlot: Triple<String, Int, ClassroomItem>? = null
                        for (day in rotatedDays) {
                            // Hard cap: the new lecture would be a 6th class that day.
                            if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                            for (p in periodOrder) {
                                if (!occupancy.isGroupFree(demand.shift, day, p, demand.department, demand.semester, demand.group)) continue
                                if (!occupancy.isTeacherFree(demand.shift, day, p, altTeacher.email)) continue
                                val r = theoryRooms.firstOrNull { occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) }
                                if (r != null) {
                                    targetSlot = Triple(day, p, r)
                                    break
                                }
                            }
                            if (targetSlot != null) break
                        }
                        if (targetSlot == null) {
                            val pinnedIds = existingIndices.map { entries[it].id }.toSet()
                            // Case 1: Group free, altTeacher busy -> move altTeacher's blocker
                            for (day in rotatedDays) {
                                // Hard cap: the new lecture would be a 6th class that
                                // day (moving altTeacher's blocker frees no class here).
                                if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                                for (p in periodOrder) {
                                    if (!occupancy.isGroupFree(demand.shift, day, p, demand.department, demand.semester, demand.group)) continue
                                    val r = theoryRooms.firstOrNull { occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) } ?: continue
                                    val altBlockerIdx = entries.indexOfFirst { e ->
                                        e.shift == demand.shift &&
                                            e.day == day &&
                                            e.periodIndex == p &&
                                            e.teacherEmail.equals(altTeacher.email, ignoreCase = true)
                                    }
                                    if (altBlockerIdx >= 0 && tryMoveTheoryEntry(altBlockerIdx, 2, pinnedIds.toMutableSet())) {
                                        val freedRoom = theoryRooms.firstOrNull { occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) } ?: r
                                        if (occupancy.isFree(demand.shift, day, p, altTeacher.email, freedRoom.roomNumber, demand.department, demand.semester, demand.group)) {
                                            targetSlot = Triple(day, p, freedRoom)
                                            break
                                        }
                                    }
                                }
                                if (targetSlot != null) break
                            }
                            // Case 2: altTeacher free, Group busy -> move Group's blocker
                            if (targetSlot == null) {
                                for (day in rotatedDays) {
                                    for (p in periodOrder) {
                                        if (!occupancy.isTeacherFree(demand.shift, day, p, altTeacher.email)) continue
                                        if (occupancy.isGroupFree(demand.shift, day, p, demand.department, demand.semester, demand.group)) continue
                                        val grpBlockerIdx = entries.indexOfFirst { e ->
                                            e.shift == demand.shift &&
                                                e.day == day &&
                                                e.periodIndex == p &&
                                                e.department == demand.department &&
                                                e.semester == demand.semester &&
                                                e.group == demand.group
                                        }
                                        if (grpBlockerIdx < 0 || grpBlockerIdx in existingIndices) continue
                                        val blocker = entries[grpBlockerIdx]
                                        val hasRoom = theoryRooms.any {
                                            occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) ||
                                                it.roomNumber.equals(blocker.roomNumber, ignoreCase = true)
                                        }
                                        if (!hasRoom) continue
                                        if (tryMoveTheoryEntry(grpBlockerIdx, 2, pinnedIds.toMutableSet())) {
                                            val freedRoom = theoryRooms.firstOrNull { occupancy.isRoomFree(demand.shift, day, p, it.roomNumber) }
                                            // Hard cap, checked after the move: the group's blocker
                                            // left this day, freeing a class slot — unless it moved
                                            // within the same day, in which case the day is still
                                            // at 5 and the new lecture would be a 6th class.
                                            if (freedRoom != null && dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) < MAX_CLASSES_PER_GROUP_PER_DAY && occupancy.isFree(demand.shift, day, p, altTeacher.email, freedRoom.roomNumber, demand.department, demand.semester, demand.group)) {
                                                targetSlot = Triple(day, p, freedRoom)
                                                break
                                            }
                                        }
                                    }
                                    if (targetSlot != null) break
                                }
                            }
                        }

                        if (targetSlot != null) {
                            // Re-validate before reassigning: the displacement above
                            // (tryMoveTheoryEntry in Case 1/2) may have moved altTeacher's
                            // own entry onto one of the existing slots. If altTeacher is
                            // no longer free there, skip this candidate — the lecture stays
                            // unplaced (RoutineConflict) instead of double-booking a teacher.
                            val stillFreeForExisting = existingIndices.all { idx ->
                                val e = entries[idx]
                                occupancy.isTeacherFree(e.shift, e.day, e.periodIndex, altTeacher.email)
                            }
                            if (!stillFreeForExisting) continue

                            // Reassign all existing entries for this Group+Subject to altTeacher
                            for (idx in existingIndices) {
                                val oldE = entries[idx]
                                occupancy.unreserve(
                                    oldE.shift, oldE.day, oldE.periodIndex,
                                    oldE.teacherEmail, oldE.roomNumber,
                                    oldE.department, oldE.semester, oldE.group,
                                )
                                occupancy.reserve(
                                    oldE.shift, oldE.day, oldE.periodIndex,
                                    altTeacher.email, oldE.roomNumber,
                                    oldE.department, oldE.semester, oldE.group,
                                )
                                entries[idx] = oldE.copy(
                                    teacherEmail = altTeacher.email,
                                    teacherName = altTeacher.name,
                                )
                            }
                            val (sDay, sP, sRoom) = targetSlot
                            occupancy.reserve(
                                shift = demand.shift,
                                day = sDay,
                                period = sP,
                                teacherEmail = altTeacher.email,
                                roomNumber = sRoom.roomNumber,
                                dept = demand.department,
                                sem = demand.semester,
                                group = demand.group,
                            )
                            val (st, et) = RoutineRules.periodTimeRange(demand.shift, sP, config)
                            entries.add(
                                RoutineEntry(
                                    id = "ent_${entrySeq++}",
                                    day = sDay,
                                    periodIndex = sP,
                                    startTime = st,
                                    endTime = et,
                                    shift = demand.shift,
                                    department = demand.department,
                                    semester = demand.semester,
                                    group = demand.group,
                                    subjectCode = demand.book.subjectCode,
                                    subjectTitle = demand.book.title,
                                    isPractical = false,
                                    teacherEmail = altTeacher.email,
                                    teacherName = altTeacher.name,
                                    roomId = sRoom.id,
                                    roomNumber = sRoom.roomNumber,
                                )
                            )
                            val totalWeight = demand.book.practicalClassesPerWeek + demand.book.theoryClassesPerWeek
                            val oldEmail = teacher.email.lowercase()
                            val newEmail = altTeacher.email.lowercase()
                            teacherLoad[oldEmail] = ((teacherLoad[oldEmail] ?: totalWeight) - totalWeight).coerceAtLeast(0)
                            teacherLoad[newEmail] = (teacherLoad[newEmail] ?: 0) + totalWeight
                            val gdKey = "${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|$sDay"
                            groupDayLoad[gdKey] = (groupDayLoad[gdKey] ?: 0) + 1
                            addDayClass(demand.shift, demand.department, demand.semester, demand.group, sDay)
                            subjectOnDaySet.add("${demand.shift}|${demand.department}|${demand.semester}|${demand.group}|${demand.book.subjectCode}|$sDay")
                            lockedTeacherMap[key] = altTeacher
                            teacher = altTeacher
                            placed = true
                            break
                        }
                    }
                }
                if (!placed) unplacedTheory++
            }

            if (unplacedTheory > 0) {
                markUnplacedDemand(demand.shift, demand.department, demand.semester, demand.group)
                var groupSlotExists = false
                var teacherSlotExists = false
                for (day in days) {
                    if (dayClassCount(demand.shift, demand.department, demand.semester, demand.group, day) >= MAX_CLASSES_PER_GROUP_PER_DAY) continue
                    for (period in 0 until periodsPerDay) {
                        if (!occupancy.isGroupFree(demand.shift, day, period, demand.department, demand.semester, demand.group)) continue
                        groupSlotExists = true
                        if (occupancy.isTeacherFree(demand.shift, day, period, teacher.email)) teacherSlotExists = true
                    }
                }
                val cause = when {
                    !groupSlotExists ->
                        "the group's own timetable is full (every day is already at $MAX_CLASSES_PER_GROUP_PER_DAY classes or fully occupied)"
                    !teacherSlotExists ->
                        "teacher ${teacher.name} is busy or marked unavailable in every slot where the group is free"
                    else ->
                        "every theory room (${theoryRooms.size} configured for ${demand.shift}) is occupied in every slot where the group and teacher ${teacher.name} are free"
                }
                conflicts.add(
                    RoutineConflict(
                        id = "conf_${conflictSeq++}",
                        severity = "WARNING",
                        department = demand.department,
                        semester = demand.semester,
                        shift = demand.shift,
                        group = demand.group,
                        subjectCode = demand.book.subjectCode,
                        subjectTitle = demand.book.title,
                        reason = "Could not fit $unplacedTheory theory period(s) of ${demand.book.subjectCode} (${demand.book.title}) for ${demand.department} ${RoutineRules.semesterDisplayLabel(demand.semester)} ${demand.group} (${demand.shift}): $cause.",
                    )
                )
            }
        }

        val sortedEntries = entries.sortedWith(
            compareBy<RoutineEntry> { RoutineRules.dayOrderIndex(it.day) }
                .thenBy { it.periodIndex }
                .thenBy { it.department }
                .thenBy { RoutineRules.semesterNumber(it.semester) ?: 9 }
                .thenBy { it.group }
        )

        // Day-model shortfall report (user rule, 2026-12-04): a regular group has
        // 3–5 classes a day on the 7-period grid. If a group still has unplaced
        // classes but some day has fewer than 3, report that day as a conflict
        // instead of silently leaving it light — and never invent classes to fill it.
        for (shortfall in findDayShortfalls(sortedEntries, groupsWithUnplacedDemand)) {
            conflicts.add(
                RoutineConflict(
                    id = "conf_${conflictSeq++}",
                    severity = "WARNING",
                    department = shortfall.department,
                    semester = shortfall.semester,
                    shift = shortfall.shift,
                    group = shortfall.group,
                    subjectCode = "",
                    subjectTitle = "",
                    reason = "Only ${shortfall.classCount} class(es) on ${shortfall.day} (minimum 3 classes per day). " +
                        "Some classes for this group could not be placed — see the unplaced-class conflicts.",
                )
            )
        }

        // Whole-plan safety net: a scheduling bug must never silently ship
        // a routine that breaks the rules — surface any hard violation
        // (overlap, wrong lab, unavailable/max/preference breach, broken
        // block, over-count) as an ERROR conflict. Exact counts are not
        // required here: legitimately unplaced classes are already
        // reported per item above, and publishing re-validates exactly.
        val planViolations = validateRoutine(
            entries = sortedEntries,
            config = config,
            books = effectiveBooks,
            teachers = effectiveTeachers,
            classrooms = effectiveClassrooms,
            requireExactCounts = false,
        )
        if (planViolations.isNotEmpty()) {
            conflicts.add(
                RoutineConflict(
                    id = "conf_${conflictSeq++}",
                    severity = "ERROR",
                    department = "",
                    semester = "",
                    shift = "",
                    group = "",
                    subjectCode = "",
                    subjectTitle = "",
                    reason = "Internal validation failed: ${planViolations.joinToString("; ")}",
                )
            )
        }

        workDone = totalWork
        reportProgress("Checking the routine…")

        return RoutinePlan(
            id = "master_6m",
            status = "DRAFT",
            config = config,
            entries = sortedEntries,
            conflicts = conflicts,
            generatedAt = nowMillis,
            publishedAt = 0L,
            generatedBy = generatedBy,
        )
    }

    /**
     * Checks live whether editing or moving a slot to a new day, period, room, or teacher introduces any clash.
     */
    fun validateSlotEdit(
        allEntries: List<RoutineEntry>,
        editingEntryId: String,
        targetShift: String,
        targetDay: String,
        targetPeriod: Int,
        targetDepartment: String,
        targetSemester: String,
        targetGroup: String,
        targetTeacherEmail: String,
        targetRoomNumber: String,
    ): List<String> {
        val clashes = mutableListOf<String>()
        val cleanTeacher = targetTeacherEmail.trim().lowercase()
        val cleanRoom = targetRoomNumber.trim().uppercase()
        val cleanShift = RoutineRules.normalizeShift(targetShift)
        val cleanSem = RoutineRules.canonicalSemesterKey(targetSemester).ifBlank { targetSemester }
        val cleanGroup = RoutineRules.normalizeGroup(targetDepartment, targetGroup)

        for (other in allEntries) {
            if (other.id == editingEntryId) continue
            if (RoutineRules.normalizeShift(other.shift) != cleanShift) continue
            if (!other.day.equals(targetDay, ignoreCase = true)) continue
            if (other.periodIndex != targetPeriod) continue

            if (cleanTeacher.isNotBlank() && other.teacherEmail.trim().lowercase() == cleanTeacher) {
                clashes.add(
                    "Teacher overlap: ${other.teacherName} is already teaching ${other.subjectCode} in ${other.department} (${RoutineRules.semesterShortLabel(other.semester)} ${other.group})."
                )
            }
            if (cleanRoom.isNotBlank() && !isFieldVenue(cleanRoom) && other.roomNumber.trim().uppercase() == cleanRoom) {
                clashes.add(
                    "Room overlap: Room $cleanRoom is occupied by ${other.department} (${RoutineRules.semesterShortLabel(other.semester)} ${other.group}, ${other.subjectCode})."
                )
            }
            val otherSem = RoutineRules.canonicalSemesterKey(other.semester).ifBlank { other.semester }
            val otherGroup = RoutineRules.normalizeGroup(other.department, other.group)
            if (other.department == targetDepartment && otherSem == cleanSem && otherGroup == cleanGroup) {
                clashes.add(
                    "Group overlap: $targetDepartment ${RoutineRules.semesterShortLabel(cleanSem)} $cleanGroup already has ${other.subjectTitle} in period ${targetPeriod + 1}."
                )
            }
        }
        return clashes.distinct()
    }

    /**
     * Whole-plan validation: checks a finished routine for teacher, room, and group
     * overlaps per (shift, day, period). One entry occupies exactly one slot, so any
     * repeated (shift, day, period) key for the same teacher, room, or group is a
     * real overlap. Returns one human-readable message per overlap; empty means
     * the plan is clean. The generator runs this on the final plan and reports any
     * finding as an ERROR conflict, so a scheduling bug can never silently ship an
     * overlapping routine.
     */
    fun validatePlan(entries: List<RoutineEntry>): List<String> {
        val overlaps = mutableListOf<String>()
        val seenTeacher = mutableSetOf<String>()
        val seenRoom = mutableSetOf<String>()
        val seenGroup = mutableSetOf<String>()
        for (e in entries) {
            val shift = RoutineRules.normalizeShift(e.shift)
            val slotLabel = "$shift ${e.day} period ${e.periodIndex + 1}"
            if (e.teacherEmail.isNotBlank()) {
                val teacherKey = "$shift|${e.day}|${e.periodIndex}|${e.teacherEmail.trim().lowercase()}"
                if (!seenTeacher.add(teacherKey)) {
                    overlaps.add("Teacher overlap: ${e.teacherName} (${e.teacherEmail}) is booked twice in $slotLabel.")
                }
            }
            // The field venue is not a room: any number of field classes may
            // share a slot on different fields.
            if (e.roomNumber.isNotBlank() && !isFieldVenue(e.roomNumber)) {
                val roomKey = "$shift|${e.day}|${e.periodIndex}|${e.roomNumber.trim().uppercase()}"
                if (!seenRoom.add(roomKey)) {
                    overlaps.add("Room overlap: Room ${e.roomNumber} is booked twice in $slotLabel.")
                }
            }
            val semKey = RoutineRules.canonicalSemesterKey(e.semester).ifBlank { e.semester }
            val groupKey = "$shift|${e.department}|$semKey|${RoutineRules.normalizeGroup(e.department, e.group)}|${e.day}|${e.periodIndex}"
            if (!seenGroup.add(groupKey)) {
                overlaps.add("Group overlap: ${e.department} ${RoutineRules.semesterShortLabel(e.semester)} ${e.group} has two classes in $slotLabel.")
            }
        }
        return overlaps.distinct()
    }

    /**
     * Full rules validation of a finished routine — the publish gate.
     *
     * Returns one human-readable message per violation; empty means the
     * routine may be published. Checks, against the same inputs the
     * generator used:
     * - zero teacher / room / group overlap per (shift, day, period);
     * - theory only in THEORY rooms, practicals only in a LAB of the
     *   subject's explicit lab type (field subject excepted), room usable
     *   in the entry's shift;
     * - the teacher selected the subject as preferred, teaches that shift,
     *   is not marked unavailable at that time, and stays within their
     *   maximum classes per week;
     * - one teacher per group+subject, at most
     *   [MAX_CLASSES_PER_GROUP_PER_DAY] classes per group-day;
     * - practicals in contiguous blocks of the subject's block length;
     * - weekly theory/practical counts: never more than the board counts,
     *   and exactly the board counts when [requireExactCounts] is true
     *   (publishing). Generation runs it with exact counts off, because
     *   legitimately unplaced classes are already reported per item.
     *
     * AI assistance may propose a routine, but it is only ever published
     * when this validation passes.
     */
    fun validateRoutine(
        entries: List<RoutineEntry>,
        config: RoutineConfig,
        books: List<LibraryBook>,
        teachers: List<TeacherSchedulingPref>,
        classrooms: List<ClassroomItem>,
        activeBookCodes: Set<String>? = null,
        activeTeacherEmails: Set<String>? = null,
        activeClassroomIds: Set<String>? = null,
        requireExactCounts: Boolean = true,
    ): List<String> {
        val errors = mutableListOf<String>()
        errors += validatePlan(entries)

        val periodsPerDay = config.periodsPerDay.coerceIn(4, 10)
        val activeSemesters = config.activeSemesters
            .mapNotNull { RoutineRules.canonicalSemesterKey(it).takeIf { k -> k.isNotBlank() } }
            .distinct()
            .ifEmpty { RoutineRules.ALL_SEMESTER_KEYS }
        val normBookKeys = activeBookCodes?.map { it.trim().lowercase() }?.toSet()
        val effectiveBooks = if (normBookKeys == null) books else books.filter {
            it.id.trim().lowercase() in normBookKeys || it.subjectCode.trim().lowercase() in normBookKeys
        }
        val normTeacherKeys = activeTeacherEmails?.map { it.trim().lowercase() }?.toSet()
        val effectiveTeachers = if (normTeacherKeys == null) teachers else teachers.filter {
            it.email.trim().lowercase() in normTeacherKeys
        }
        val normRoomKeys = activeClassroomIds?.map { it.trim().lowercase() }?.toSet()
        val effectiveClassrooms = dedupeClassroomsByRoomNumber(
            if (normRoomKeys == null) classrooms else classrooms.filter {
                it.id.trim().lowercase() in normRoomKeys || it.roomNumber.trim().lowercase() in normRoomKeys
            },
        )
        val booksByCode = effectiveBooks.associateBy { it.subjectCode.trim() }
        val teachersByEmail = effectiveTeachers.groupBy { it.email.trim().lowercase() }
        val roomsByNumber = effectiveClassrooms.associateBy { it.roomNumber.trim().uppercase() }
        val shifts = listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2)

        // Expected weekly counts per (shift, dept, semester, group, subject).
        data class DemandKey(val shift: String, val dept: String, val sem: String, val group: String, val code: String)
        val expected = mutableMapOf<DemandKey, LibraryBook>()
        for (dept in RoutineRules.TECH_DEPARTMENTS) {
            for (sem in activeSemesters) {
                val semBooks = effectiveBooks.filter { book ->
                    book.departmentSemesters.any { (bookDept, bookSems) ->
                        RoutineRules.normalizeDepartmentShort(bookDept) == dept &&
                            bookSems.any { RoutineRules.canonicalSemesterKey(it) == sem }
                    }
                }.distinctBy { it.subjectCode.trim() }
                for (shift in shifts) {
                    for (group in RoutineRules.groupsForDepartment(dept)) {
                        for (book in semBooks) {
                            if (book.theoryClassesPerWeek <= 0 && book.practicalClassesPerWeek <= 0) continue
                            expected[DemandKey(shift, dept, sem, group, book.subjectCode.trim())] = book
                        }
                    }
                }
            }
        }

        val actualTheory = mutableMapOf<DemandKey, Int>()
        val actualPractical = mutableMapOf<DemandKey, Int>()
        val groupSubjectTeachers = mutableMapOf<DemandKey, MutableSet<String>>()
        val teacherWeeklyPeriods = mutableMapOf<String, Int>()

        for (e in entries) {
            val label = "${e.department} ${RoutineRules.semesterDisplayLabel(e.semester)} ${e.group} ${e.subjectCode} (${e.shift} ${e.day} period ${e.periodIndex + 1})"
            if (e.shift !in shifts) errors += "Invalid shift in $label."
            if (e.day !in RoutineRules.WORKING_DAYS) errors += "Invalid day in $label."
            if (e.periodIndex !in 0 until periodsPerDay) errors += "Period out of range in $label."
            if (e.department !in RoutineRules.TECH_DEPARTMENTS) errors += "Invalid department in $label."
            if (e.group !in RoutineRules.groupsForDepartment(e.department)) errors += "Invalid group in $label."
            val semKey = RoutineRules.canonicalSemesterKey(e.semester)
            if (semKey.isBlank() || semKey !in activeSemesters) errors += "Semester is not active in $label."

            val book = booksByCode[e.subjectCode.trim()]
            if (book == null) {
                errors += "Unknown subject in $label."
                continue
            }
            val key = DemandKey(e.shift, e.department, semKey, e.group, e.subjectCode.trim())
            if (key !in expected) {
                errors += "Class is not part of the board demand for $label."
            }
            if (e.isPractical) {
                actualPractical[key] = (actualPractical[key] ?: 0) + 1
            } else {
                actualTheory[key] = (actualTheory[key] ?: 0) + 1
            }
            groupSubjectTeachers.getOrPut(key) { mutableSetOf() }
                .add(e.teacherEmail.trim().lowercase())
            val emailKey = e.teacherEmail.trim().lowercase()
            teacherWeeklyPeriods[emailKey] = (teacherWeeklyPeriods[emailKey] ?: 0) + 1

            // Teacher rules.
            val teacherRows = teachersByEmail[emailKey].orEmpty()
            if (e.teacherEmail.isBlank() || teacherRows.isEmpty()) {
                errors += "No known teacher assigned in $label."
            } else {
                if (teacherRows.none { it.prefersSubject(e.subjectCode, e.semester) }) {
                    errors += "Teacher ${e.teacherName} did not select ${e.subjectCode} as a preferred subject ($label)."
                }
                if (teacherRows.none { it.shift.isBlank() || RoutineRules.normalizeShift(it.shift) == e.shift }) {
                    errors += "Teacher ${e.teacherName} does not teach ${e.shift} ($label)."
                }
                if (teacherRows.all { it.isUnavailableAt(e.day, e.periodIndex) }) {
                    errors += "Teacher ${e.teacherName} is marked unavailable at ${e.day} period ${e.periodIndex + 1} ($label)."
                }
            }

            // Room rules.
            if (isFieldVenue(e.roomNumber)) {
                if (!e.isPractical || !isFieldSubject(book)) {
                    errors += "Field venue used for a class that needs a room in $label."
                }
            } else {
                val room = roomsByNumber[e.roomNumber.trim().uppercase()]
                if (room == null) {
                    errors += "Unknown room ${e.roomNumber} in $label."
                } else {
                    if (room.shifts.isNotEmpty() &&
                        room.shifts.none { RoutineRules.normalizeShift(it) == e.shift }
                    ) {
                        errors += "Room ${e.roomNumber} is not available in ${e.shift} ($label)."
                    }
                    if (e.isPractical) {
                        val needed = requiredLabSpecialty(book)
                        when {
                            room.roomType != ClassroomType.LAB ->
                                errors += "Practical placed outside a lab in $label (room ${e.roomNumber})."
                            needed == null ->
                                errors += "Subject ${e.subjectCode} has no explicit lab type, so its practical cannot be validated ($label)."
                            room.effectiveLabSpecialty() != needed ->
                                errors += "Practical placed in the wrong lab in $label: needs ${needed.label}, room ${e.roomNumber} is ${room.effectiveLabSpecialty().label}."
                        }
                    } else if (room.roomType != ClassroomType.THEORY) {
                        errors += "Theory class placed outside a theory room in $label (room ${e.roomNumber})."
                    }
                }
            }
        }

        for ((key, teacherEmails) in groupSubjectTeachers) {
            if (teacherEmails.size > 1) {
                errors += "One group's subject is split between teachers: ${key.dept} ${RoutineRules.semesterDisplayLabel(key.sem)} ${key.group} ${key.code} (${key.shift})."
            }
        }
        for ((email, periods) in teacherWeeklyPeriods) {
            val cap = teachersByEmail[email].orEmpty()
                .map { it.maxClassesPerWeek }.filter { it > 0 }.minOrNull()
            if (cap != null && periods > cap) {
                val name = teachersByEmail[email]?.firstOrNull()?.name ?: email
                errors += "Teacher $name is assigned $periods periods/week, over their maximum of $cap."
            }
        }
        for ((dayKey, count) in countClassesPerGroupDay(entries)) {
            if (count > MAX_CLASSES_PER_GROUP_PER_DAY) {
                errors += "Group-day $dayKey has $count classes, over the maximum of $MAX_CLASSES_PER_GROUP_PER_DAY."
            }
        }

        // Practical contiguity: runs of one group+subject on one day in one
        // room with one teacher must be whole blocks, never a lone period
        // or a broken block.
        val practicalsByDemand = entries.filter { it.isPractical }.groupBy {
            DemandKey(it.shift, it.department, RoutineRules.canonicalSemesterKey(it.semester), it.group, it.subjectCode.trim())
        }
        for ((key, pracEntries) in practicalsByDemand) {
            val book = expected[key] ?: booksByCode[key.code] ?: continue
            val blockLen = book.practicalBlockPeriods
            val sorted = pracEntries.sortedWith(compareBy({ RoutineRules.dayOrderIndex(it.day) }, { it.periodIndex }))
            var runLength = 0
            var prev: RoutineEntry? = null
            fun closeRun() {
                if (runLength == 0) return
                val bad = if (blockLen > 0) runLength % blockLen != 0 else runLength == 1
                if (bad) {
                    errors += "Practical block is not contiguous/whole for ${key.dept} ${RoutineRules.semesterDisplayLabel(key.sem)} ${key.group} ${key.code} (${key.shift}): a run of $runLength period(s) does not match the ${if (blockLen > 0) "$blockLen-period" else "block"} length."
                }
            }
            for (e in sorted) {
                val p = prev
                val continues = p != null && p.day == e.day && e.periodIndex == p.periodIndex + 1 &&
                    p.roomNumber.equals(e.roomNumber, ignoreCase = true) &&
                    p.teacherEmail.equals(e.teacherEmail, ignoreCase = true)
                if (!continues) {
                    closeRun()
                    runLength = 0
                }
                runLength++
                prev = e
            }
            closeRun()
        }

        // Weekly counts per demand.
        for ((key, book) in expected) {
            val theory = actualTheory[key] ?: 0
            val practical = actualPractical[key] ?: 0
            val label = "${key.dept} ${RoutineRules.semesterDisplayLabel(key.sem)} ${key.group} ${key.code} (${book.title}, ${key.shift})"
            if (theory > book.theoryClassesPerWeek) {
                errors += "Too many theory classes for $label: $theory placed, board count is ${book.theoryClassesPerWeek}."
            }
            if (practical > book.practicalClassesPerWeek) {
                errors += "Too many practical periods for $label: $practical placed, board count is ${book.practicalClassesPerWeek}."
            }
            if (requireExactCounts && theory != book.theoryClassesPerWeek) {
                errors += "Theory count is not exact for $label: $theory of ${book.theoryClassesPerWeek} placed, ${book.theoryClassesPerWeek - theory} unplaced."
            }
            if (requireExactCounts && practical != book.practicalClassesPerWeek) {
                errors += "Practical count is not exact for $label: $practical of ${book.practicalClassesPerWeek} placed, ${book.practicalClassesPerWeek - practical} unplaced."
            }
        }

        return errors.distinct()
    }

    /**
     * Counts classes per group-day from a finished entry list: keys are
     * "shift|department|semester|group|day". A theory entry is 1 class; a
     * practical block is 1 class however many periods it spans (a contiguous run
     * of practical entries for one group-day, subject, teacher and room). This is
     * the day-model count for the 3–5 classes-per-day rule: it reads the plan
     * itself, so it stays true even if the generator's incremental counters drift.
     */
    fun countClassesPerGroupDay(entries: List<RoutineEntry>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        val practicals = entries.filter { it.isPractical }
            .sortedWith(
                compareBy({ it.shift }, { it.department }, { it.semester }, { it.group }, { it.day }, { it.periodIndex })
            )
        var prev: RoutineEntry? = null
        for (e in practicals) {
            val p = prev
            val newBlock = p == null ||
                p.shift != e.shift || p.department != e.department || p.semester != e.semester || p.group != e.group ||
                p.day != e.day || e.periodIndex != p.periodIndex + 1 ||
                !p.subjectCode.equals(e.subjectCode, ignoreCase = true) ||
                !p.teacherEmail.equals(e.teacherEmail, ignoreCase = true) ||
                !p.roomNumber.equals(e.roomNumber, ignoreCase = true)
            if (newBlock) {
                val key = "${e.shift}|${e.department}|${e.semester}|${e.group}|${e.day}"
                counts[key] = (counts[key] ?: 0) + 1
            }
            prev = e
        }
        for (e in entries) {
            if (!e.isPractical) {
                val key = "${e.shift}|${e.department}|${e.semester}|${e.group}|${e.day}"
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        return counts
    }

    /** One group-day that fell below the minimum of 3 classes a day. */
    data class DayShortfall(
        val shift: String,
        val department: String,
        val semester: String,
        val group: String,
        val day: String,
        val classCount: Int,
    )

    /**
     * Finds group-days with fewer than [MIN_CLASSES_PER_GROUP_PER_DAY] classes,
     * but only for groups that still have unplaced classes ([groupsWithUnplacedDemand]
     * keys are "shift|department|semester|group"). A light day with no unplaced
     * demand is not a shortfall — the group's timetable is simply light and no
     * classes exist to fill it. Days with zero classes at all are reported too
     * (classCount 0): the group has demand the generator could not place, yet the
     * day sits empty. A group with no placed classes at all is not reported
     * here: every one of its subjects already carries an unplaced-class ERROR
     * (e.g. no teacher selected them in that shift), so five extra day
     * warnings would only duplicate that reason. Never invents classes; it
     * only reports.
     */
    fun findDayShortfalls(
        entries: List<RoutineEntry>,
        groupsWithUnplacedDemand: Set<String>,
    ): List<DayShortfall> {
        val counts = countClassesPerGroupDay(entries)
        val shortfalls = mutableListOf<DayShortfall>()
        for ((key, count) in counts) {
            if (count >= MIN_CLASSES_PER_GROUP_PER_DAY) continue
            val parts = key.split("|")
            if (parts.size != 5) continue
            val groupKey = "${parts[0]}|${parts[1]}|${parts[2]}|${parts[3]}"
            if (groupKey !in groupsWithUnplacedDemand) continue
            shortfalls.add(DayShortfall(parts[0], parts[1], parts[2], parts[3], parts[4], count))
        }
        for (groupKey in groupsWithUnplacedDemand) {
            val parts = groupKey.split("|")
            if (parts.size != 4) continue
            // Wholly unplaced group: already covered by per-subject ERRORs.
            if (counts.keys.none { it.startsWith("$groupKey|") }) continue
            for (day in RoutineRules.WORKING_DAYS) {
                val key = "$groupKey|$day"
                if (key in counts) continue // handled above, or at/above the minimum
                shortfalls.add(DayShortfall(parts[0], parts[1], parts[2], parts[3], day, 0))
            }
        }
        return shortfalls.sortedWith(
            compareBy({ it.department }, { it.semester }, { it.group }, { RoutineRules.dayOrderIndex(it.day) })
        )
    }

    internal fun splitPracticalIntoBlocks(
        hours: Int,
        mode: String = "AUTO_2_3",
    ): List<Int> {
        if (hours <= 0) return emptyList()
        if (hours == 1) return listOf(2) // Practical lab classes occupy at least 2 periods
        val normMode = mode.trim().uppercase()
        if (normMode == "TWO_PERIODS") {
            return when (hours) {
                2 -> listOf(2)
                3 -> listOf(3)
                4 -> listOf(2, 2)
                5 -> listOf(3, 2)
                6 -> listOf(2, 2, 2)
                else -> buildList {
                    var rem = hours
                    while (rem > 0) {
                        when {
                            rem == 3 -> { add(3); rem = 0 }
                            rem >= 2 -> { add(2); rem -= 2 }
                            else -> { add(2); rem = 0 }
                        }
                    }
                }
            }
        }
        val result = mutableListOf<Int>()
        var rem = hours
        while (rem > 0) {
            when {
                rem == 3 -> {
                    result.add(3)
                    rem -= 3
                }
                rem == 4 -> {
                    result.add(2)
                    result.add(2)
                    rem = 0
                }
                rem >= 5 -> {
                    result.add(3)
                    rem -= 3
                }
                rem == 2 -> {
                    result.add(2)
                    rem = 0
                }
                else -> {
                    result.add(2)
                    rem = 0
                }
            }
        }
        return result
    }

    /**
     * Teachers who may teach [subjectCode] in [shift]: they marked the
     * subject as preferred (flat preferred list, or the legacy per-semester
     * map for this semester) and their shift matches (blank shift = both).
     * A teacher who did not select the subject is never assigned it —
     * preferences come first, and an unselected subject stays unplaced
     * with a clear reason instead of being given to an unwilling teacher.
     */
    private fun findMatchingTeachers(
        teachers: List<TeacherSchedulingPref>,
        dept: String,
        shift: String,
        semester: String,
        subjectCode: String,
    ): List<TeacherSchedulingPref> =
        teachers.filter { teacher ->
            if (!teacher.prefersSubject(subjectCode, semester)) return@filter false
            val teacherShift = if (teacher.shift.isBlank()) "" else RoutineRules.normalizeShift(teacher.shift)
            teacherShift.isBlank() || teacherShift == shift
        }

    private fun pickBestTeacher(
        teachers: List<TeacherSchedulingPref>,
        teacherLoad: Map<String, Int>,
        teacherPracticalLoad: Map<String, Int>,
        dept: String,
        shift: String,
        semester: String,
        subjectCode: String,
        incomingPracticalHours: Int,
        incomingTotalPeriods: Int,
        maxWeeklyPracticalPerTeacher: Int,
    ): TeacherSchedulingPref? {
        // Hard weekly cap first: a teacher whose maxClassesPerWeek would be
        // exceeded by this demand is not a candidate at all (0 = no cap).
        val candidates = findMatchingTeachers(teachers, dept, shift, semester, subjectCode)
            .filter { t ->
                t.maxClassesPerWeek <= 0 ||
                    (teacherLoad[t.email.lowercase()] ?: 0) + incomingTotalPeriods <= t.maxClassesPerWeek
            }
        if (candidates.isEmpty()) return null
        return candidates.minByOrNull { t ->
            val email = t.email.lowercase()
            val tDept = RoutineRules.normalizeDepartmentShort(t.department)
            val deptPenalty = when {
                tDept == dept -> 0
                tDept == "Non-Tech" -> 2
                else -> 5
            }
            // An explicit flat-list preference ranks before a legacy
            // per-semester selection.
            val preferencePenalty = if (t.preferredSubjectCodes.isNotEmpty()) 0 else 1
            val pracLoad = teacherPracticalLoad[email] ?: 0
            val totalLoad = teacherLoad[email] ?: 0
            val pracOverflow = if (incomingPracticalHours > 0 && pracLoad + incomingPracticalHours > maxWeeklyPracticalPerTeacher) 1 else 0
            (pracOverflow * 10_000) + (preferencePenalty * 5_000) + (deptPenalty * 1_000) + (pracLoad * 3) + totalLoad
        }
    }

    /**
     * The lab a subject's practical needs comes from explicit catalog data
     * (LibraryBook.labSpecialty), never guessed from the title. Null when
     * the subject has practical periods but no explicit lab type — such a
     * practical stays unplaced with a clear reason rather than being
     * routed to a guessed lab. The fixed board catalog always sets it.
     */
    fun requiredLabSpecialty(book: LibraryBook): LabSpecialty? =
        book.requiredLabSpecialty()
}
