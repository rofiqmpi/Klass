package com.mpi.klass

import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RoutineGeneratorEngineTest {

    @Test
    fun groupCountMatchesDepartmentRules() {
        assertEquals(listOf("Group A", "Group B", "Group C"), RoutineRules.groupsForDepartment("CT"))
        assertEquals(listOf("Group A", "Group B", "Group C"), RoutineRules.groupsForDepartment("ET (Electrical Technology)"))
        assertEquals(listOf("Group A", "Group B"), RoutineRules.groupsForDepartment("CST"))
        assertEquals(listOf("Group A", "Group B"), RoutineRules.groupsForDepartment("MT"))
        assertEquals(listOf("Group A", "Group B"), RoutineRules.groupsForDepartment("PT"))
        assertEquals(listOf("Group A", "Group B"), RoutineRules.groupsForDepartment("ENT"))
        assertEquals(listOf("Group A", "Group B"), RoutineRules.groupsForDepartment("EMT"))
        assertEquals("Group A", RoutineRules.normalizeGroup("CST", "Section C"))
        assertEquals("Group C", RoutineRules.normalizeGroup("CT", "Section C"))
    }

    @Test
    fun generateRoutineEnforcesZeroOverlapAndSingleTeacherLock() {
        val books = listOf(
            LibraryBook(
                id = "b_prog",
                title = "Programming Essentials",
                subjectCode = "28511",
                departmentSemesters = mapOf(
                    "CST" to listOf("১ম সেমিস্টার"),
                    "CT" to listOf("১ম সেমিস্টার"),
                ),
                theoryClassesPerWeek = 2,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "COMPUTER",
                credit = "3",
            ),
            LibraryBook(
                id = "b_eng",
                title = "English-I",
                subjectCode = "25712",
                departmentSemesters = mapOf(
                    "CST" to listOf("১ম সেমিস্টার"),
                    "CT" to listOf("১ম সেমিস্টার"),
                ),
                theoryClassesPerWeek = 2,
                practicalClassesPerWeek = 0,
                credit = "2",
            ),
        )

        val teachers = listOf(
            TeacherSchedulingPref(
                email = "t1@mpi.edu.bd",
                name = "Rahman Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.EARLY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("28511")),
                schedulingSetupComplete = true,
            ),
            TeacherSchedulingPref(
                email = "t2@mpi.edu.bd",
                name = "Karim Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.LATE,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("28511")),
                schedulingSetupComplete = true,
            ),
            TeacherSchedulingPref(
                email = "nontech@mpi.edu.bd",
                name = "Nadia Madam",
                department = "Non-Tech",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("25712")),
                schedulingSetupComplete = true,
            ),
        )

        val classrooms = listOf(
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "r2", roomNumber = "102", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "r3", roomNumber = "103", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "l1", roomNumber = "Lab-1", roomType = ClassroomType.LAB, department = "ALL", labSpecialty = LabSpecialty.COMPUTER.key),
            ClassroomItem(id = "l2", roomNumber = "Lab-2", roomType = ClassroomType.LAB, department = "ALL", labSpecialty = LabSpecialty.COMPUTER.key),
        )

        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )

        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1000L,
        )

        // All Shift 1 slots should be placed cleanly
        val shift1Entries = plan.entries.filter { it.shift == RoutineRules.SHIFT_1 }
        assertTrue(shift1Entries.isNotEmpty(), "Expected Shift 1 routine entries")

        // Days must only be Sunday..Thursday
        assertTrue(plan.entries.all { it.day in RoutineRules.WORKING_DAYS })

        // Verify CT got 3 groups and CST got 2 groups in Shift 1
        val cstGroups = shift1Entries.filter { it.department == "CST" }.map { it.group }.toSet()
        val ctGroups = shift1Entries.filter { it.department == "CT" }.map { it.group }.toSet()
        assertEquals(setOf("Group A", "Group B"), cstGroups)
        assertEquals(setOf("Group A", "Group B", "Group C"), ctGroups)

        // Verify zero teacher overlap per (shift, day, period)
        val teacherSlotKeys = shift1Entries.map { "${it.shift}|${it.day}|${it.periodIndex}|${it.teacherEmail}" }
        assertEquals(teacherSlotKeys.size, teacherSlotKeys.distinct().size, "Teacher overlap detected!")

        // Verify zero room overlap per (shift, day, period)
        val roomSlotKeys = shift1Entries.map { "${it.shift}|${it.day}|${it.periodIndex}|${it.roomNumber}" }
        assertEquals(roomSlotKeys.size, roomSlotKeys.distinct().size, "Room overlap detected!")

        // Verify Single-Teacher-per-Group-Subject lock (never split one group's subject across teachers)
        val groupedTeachers = shift1Entries
            .groupBy { "${it.department}|${it.shift}|${it.semester}|${it.group}|${it.subjectCode}" }
            .mapValues { (_, list) -> list.map { it.teacherEmail }.distinct() }
        assertTrue(groupedTeachers.values.all { it.size == 1 }, "A group subject was split between multiple teachers!")

        // Verify Lab entries use LAB rooms and Theory entries use THEORY rooms
        val roomTypes = classrooms.associate { it.roomNumber to it.roomType }
        assertTrue(shift1Entries.all { e ->
            val expectedType = if (e.isPractical) ClassroomType.LAB else ClassroomType.THEORY
            roomTypes[e.roomNumber] == expectedType
        })
    }

    @Test
    fun validateSlotEditDetectsOverlaps() {
        val e1 = RoutineEntry(
            id = "e1",
            day = "Sunday",
            periodIndex = 0,
            shift = RoutineRules.SHIFT_1,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = "Group A",
            subjectCode = "28511",
            subjectTitle = "Programming",
            teacherEmail = "t1@mpi.edu.bd",
            teacherName = "Rahman Sir",
            roomNumber = "101",
        )
        val e2 = RoutineEntry(
            id = "e2",
            day = "Monday",
            periodIndex = 1,
            shift = RoutineRules.SHIFT_1,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = "Group B",
            subjectCode = "25712",
            subjectTitle = "English-I",
            teacherEmail = "t2@mpi.edu.bd",
            teacherName = "Nadia Madam",
            roomNumber = "102",
        )

        val clashes = RoutineGeneratorEngine.validateSlotEdit(
            allEntries = listOf(e1, e2),
            editingEntryId = "e2",
            targetShift = RoutineRules.SHIFT_1,
            targetDay = "Sunday",
            targetPeriod = 0,
            targetDepartment = "CST",
            targetSemester = "১ম সেমিস্টার",
            targetGroup = "Group A",
            targetTeacherEmail = "t1@mpi.edu.bd",
            targetRoomNumber = "101",
        )

        assertEquals(3, clashes.size, "Expected teacher, room, and group overlap warnings")
    }

    @Test
    fun lockSwitchFallbackNeverDoubleBooksTeacher() {
        // Saturated fixture: 6 subjects x 6 theory periods x 2 groups = 72 lectures
        // against 2 theory rooms x 5 days x 7 periods = 70 slots, so placement is
        // infeasible and the single-teacher-lock fallback (with displacement) is
        // forced. On the unfixed engine the fallback double-books a teacher; with
        // the fix the lecture stays unplaced (conflict) instead of overlapping.
        // NOTE (2026-12-04): the 3–5 classes-per-day cap also binds here — at most
        // 2 groups x 5 days x 5 classes = 50 lectures can be placed. The standalone
        // kotlinc harness (/tmp/kmp-harness) was swept over 72 fixture variants on
        // the unfixed engine (subjects 5–8 x theory 5–7 x teachers 2–3 x rooms 2–3
        // x 3 preference patterns, capped and uncapped) and none of them produced
        // the double-booking — the displacement lands on an existing slot only in
        // a narrow alignment the uniform fixtures never hit. So this test guards
        // the invariant (zero overlap + validatePlan clean) on a fixture that
        // forces the fallback path, and validatePlanDetectsOverlaps below proves
        // the safety net itself catches an overlap; the re-validation fix is the
        // only guard at the reassignment site (see the comment in the engine).
        val subjectCodes = listOf("28511", "28521", "28531", "28541", "28551", "28561")
        val books = subjectCodes.mapIndexed { i, code ->
            LibraryBook(
                id = "b_$code",
                title = "Subject ${i + 1}",
                subjectCode = code,
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 6,
                practicalClassesPerWeek = 0,
                credit = "3",
            )
        }
        val semesterSubjects = mapOf("১ম সেমিস্টার" to subjectCodes)
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "t1@mpi.edu.bd",
                name = "Rahman Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.EARLY,
                semesterSubjects = semesterSubjects,
                schedulingSetupComplete = true,
            ),
            TeacherSchedulingPref(
                email = "t2@mpi.edu.bd",
                name = "Karim Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.LATE,
                semesterSubjects = semesterSubjects,
                schedulingSetupComplete = true,
            ),
            TeacherSchedulingPref(
                email = "t3@mpi.edu.bd",
                name = "Hasan Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = semesterSubjects,
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "r2", roomNumber = "102", roomType = ClassroomType.THEORY, department = "ALL"),
        )
        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )

        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1000L,
        )
        val entries = plan.entries.filter { it.shift == RoutineRules.SHIFT_1 }

        // The fixture is infeasible (72 lectures > 70 slots), so something must be unplaced.
        assertTrue(entries.size < 72, "Fixture did not create contention: all 72 lectures placed")

        // Zero teacher overlap per (shift, day, period) — the regression assertion.
        val teacherKeys = entries.map { "${it.shift}|${it.day}|${it.periodIndex}|${it.teacherEmail.lowercase()}" }
        val teacherDupes = teacherKeys.groupingBy { it }.eachCount().filter { it.value > 1 }
        assertTrue(teacherDupes.isEmpty(), "Teacher double-booked: $teacherDupes")

        // Zero room overlap per (shift, day, period).
        val roomKeys = entries.map { "${it.shift}|${it.day}|${it.periodIndex}|${it.roomNumber}" }
        assertEquals(roomKeys.size, roomKeys.distinct().size, "Room overlap detected!")

        // Zero group overlap per (shift, day, period).
        val groupKeys = entries.map { "${it.shift}|${it.department}|${it.semester}|${it.group}|${it.day}|${it.periodIndex}" }
        assertEquals(groupKeys.size, groupKeys.distinct().size, "Group overlap detected!")

        // Single-teacher lock still holds per group+subject.
        val groupedTeachers = entries
            .groupBy { "${it.department}|${it.shift}|${it.semester}|${it.group}|${it.subjectCode}" }
            .mapValues { (_, list) -> list.map { it.teacherEmail }.distinct() }
        assertTrue(groupedTeachers.values.all { it.size == 1 }, "A group subject was split between multiple teachers!")

        // Whole-plan validation agrees: no overlaps.
        assertEquals(emptyList<String>(), RoutineGeneratorEngine.validatePlan(plan.entries))

        // Day model (user rule, 2026-12-04): 7-period grid, 3–5 classes per group
        // per day. The cap binds here: at most 2 groups x 5 days x 5 classes = 50.
        val dayClasses = RoutineGeneratorEngine.countClassesPerGroupDay(plan.entries)
        assertTrue(entries.size <= 50, "5-per-day cap allows at most 50 lectures, got ${entries.size}")
        assertTrue(dayClasses.values.all { it in 3..5 }, "Every group-day must have 3–5 classes: $dayClasses")

        // No spurious shortfalls when every day is full. Scoped to shift 1:
        // the fixture teachers are shift-1 only, so shift 2 legitimately has
        // unplaced-class ERRORs (no teacher selected the subjects there) —
        // fixture noise, as in the PE tests below. The shift-1 invariant
        // itself is unchanged: full days must not report a shortfall.
        assertTrue(
            plan.conflicts.none {
                it.shift == RoutineRules.SHIFT_1 &&
                    it.reason.contains("minimum 3 classes per day")
            },
            "No day-shortfall conflict expected when all days have 5 classes",
        )
    }

    @Test
    fun validatePlanDetectsOverlaps() {
        val base = RoutineEntry(
            id = "e1",
            day = "Sunday",
            periodIndex = 0,
            shift = RoutineRules.SHIFT_1,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = "Group A",
            subjectCode = "28511",
            subjectTitle = "Programming",
            teacherEmail = "t1@mpi.edu.bd",
            teacherName = "Rahman Sir",
            roomNumber = "101",
        )
        // Same teacher, same slot, different group/room -> teacher overlap only.
        val teacherClash = base.copy(
            id = "e2", group = "Group B", subjectCode = "28521", subjectTitle = "Math", roomNumber = "102",
        )
        // Same room, same slot, different teacher/group -> room overlap only.
        val roomClash = base.copy(
            id = "e3", group = "Group B", subjectCode = "28521", subjectTitle = "Math",
            teacherEmail = "t2@mpi.edu.bd", teacherName = "Karim Sir",
        )
        // Same group, same slot, different teacher/room/subject -> group overlap only.
        val groupClash = base.copy(
            id = "e4", subjectCode = "28521", subjectTitle = "Math",
            teacherEmail = "t2@mpi.edu.bd", teacherName = "Karim Sir", roomNumber = "102",
        )

        val teacherOnly = RoutineGeneratorEngine.validatePlan(listOf(base, teacherClash))
        assertEquals(1, teacherOnly.size, "Expected exactly one teacher overlap: $teacherOnly")
        assertTrue(teacherOnly[0].contains("Teacher overlap"))

        val roomOnly = RoutineGeneratorEngine.validatePlan(listOf(base, roomClash))
        assertEquals(1, roomOnly.size, "Expected exactly one room overlap: $roomOnly")
        assertTrue(roomOnly[0].contains("Room overlap"))

        val groupOnly = RoutineGeneratorEngine.validatePlan(listOf(base, groupClash))
        assertEquals(1, groupOnly.size, "Expected exactly one group overlap: $groupOnly")
        assertTrue(groupOnly[0].contains("Group overlap"))

        // Clean plan: same teacher/room/group at a different slot is fine.
        val clean = RoutineGeneratorEngine.validatePlan(
            listOf(base, base.copy(id = "e9", day = "Monday", periodIndex = 3)),
        )
        assertEquals(emptyList<String>(), clean)
    }

    @Test
    fun countClassesPerGroupDayCountsPracticalBlocksAsOneClass() {
        // Day model: a theory lecture is 1 class (1 slot); a practical block is 1
        // class however many periods it spans (2, or 3 for some subjects).
        fun entry(
            id: String,
            day: String,
            period: Int,
            group: String,
            subject: String,
            practical: Boolean,
            room: String = "101",
        ) = RoutineEntry(
            id = id,
            day = day,
            periodIndex = period,
            shift = RoutineRules.SHIFT_1,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = group,
            subjectCode = subject,
            subjectTitle = "Subject",
            isPractical = practical,
            teacherEmail = "t1@mpi.edu.bd",
            teacherName = "Rahman Sir",
            roomNumber = room,
        )
        val entries = listOf(
            // Group A, Sunday: 1 theory + one 2-period block + one 3-period block
            // + 1 theory = 4 classes over 7 entries.
            entry("a1", "Sunday", 0, "Group A", "28511", practical = false),
            entry("a2", "Sunday", 1, "Group A", "28521", practical = true, room = "Lab-1"),
            entry("a3", "Sunday", 2, "Group A", "28521", practical = true, room = "Lab-1"),
            entry("a4", "Sunday", 3, "Group A", "28531", practical = true, room = "Lab-1"),
            entry("a5", "Sunday", 4, "Group A", "28531", practical = true, room = "Lab-1"),
            entry("a6", "Sunday", 5, "Group A", "28531", practical = true, room = "Lab-1"),
            entry("a7", "Sunday", 6, "Group A", "28541", practical = false),
            // Group A, Monday: 1 theory class.
            entry("a8", "Monday", 0, "Group A", "28511", practical = false),
            // Group B, Sunday: 1 theory class.
            entry("b1", "Sunday", 0, "Group B", "28511", practical = false),
            // Group B, Monday: same subject practical twice with a gap, and two
            // adjacent blocks in different rooms — each is its own class (3 total).
            entry("b2", "Monday", 0, "Group B", "28521", practical = true, room = "Lab-1"),
            entry("b3", "Monday", 1, "Group B", "28521", practical = true, room = "Lab-1"),
            entry("b4", "Monday", 3, "Group B", "28521", practical = true, room = "Lab-1"),
            entry("b5", "Monday", 4, "Group B", "28521", practical = true, room = "Lab-1"),
            entry("b6", "Monday", 5, "Group B", "28521", practical = true, room = "Lab-2"),
            entry("b7", "Monday", 6, "Group B", "28521", practical = true, room = "Lab-2"),
        )
        val counts = RoutineGeneratorEngine.countClassesPerGroupDay(entries)
        val shift = RoutineRules.SHIFT_1
        assertEquals(4, counts["$shift|CST|১ম সেমিস্টার|Group A|Sunday"])
        assertEquals(1, counts["$shift|CST|১ম সেমিস্টার|Group A|Monday"])
        assertEquals(1, counts["$shift|CST|১ম সেমিস্টার|Group B|Sunday"])
        assertEquals(3, counts["$shift|CST|১ম সেমিস্টার|Group B|Monday"])
    }

    @Test
    fun findDayShortfallsReportsLightDaysOnlyWithUnplacedDemand() {
        fun theory(id: String, day: String, period: Int, group: String) = RoutineEntry(
            id = id,
            day = day,
            periodIndex = period,
            shift = RoutineRules.SHIFT_1,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = group,
            subjectCode = "28511",
            subjectTitle = "Programming",
            teacherEmail = "t1@mpi.edu.bd",
            teacherName = "Rahman Sir",
            roomNumber = "101",
        )
        val entries = listOf(
            theory("a1", "Sunday", 0, "Group A"),
            theory("a2", "Sunday", 1, "Group A"),
            theory("a3", "Monday", 0, "Group A"),
            theory("a4", "Monday", 1, "Group A"),
            theory("a5", "Monday", 2, "Group A"),
            theory("a6", "Monday", 3, "Group A"),
            theory("a7", "Monday", 4, "Group A"),
            theory("b1", "Sunday", 0, "Group B"),
        )
        val shift = RoutineRules.SHIFT_1
        val groupA = "$shift|CST|১ম সেমিস্টার|Group A"

        // Group A has unplaced demand: Sunday has only 2 classes (shortfall),
        // Monday has 5 (fine), Tuesday–Thursday are empty (0-class shortfalls).
        val shortfalls = RoutineGeneratorEngine.findDayShortfalls(entries, setOf(groupA))
        assertEquals(
            listOf("Sunday" to 2, "Tuesday" to 0, "Wednesday" to 0, "Thursday" to 0),
            shortfalls.map { it.day to it.classCount },
        )
        assertTrue(shortfalls.all { it.group == "Group A" })

        // Group B has only 1 class on Sunday but no unplaced demand: no shortfall.
        val noDemand = RoutineGeneratorEngine.findDayShortfalls(entries, emptySet())
        assertEquals(emptyList(), noDemand)
        val otherGroup = RoutineGeneratorEngine.findDayShortfalls(
            entries, setOf("$shift|CST|১ম সেমিস্টার|Group B"),
        )
        assertEquals(
            listOf("Sunday" to 1, "Monday" to 0, "Tuesday" to 0, "Wednesday" to 0, "Thursday" to 0),
            otherGroup.map { it.day to it.classCount },
        )

        // A wholly unplaced group (no entries at all, e.g. no teacher in
        // that shift) gets no day shortfalls: its subjects already carry
        // unplaced-class ERRORs, so day warnings would only duplicate them.
        val absentGroup = RoutineGeneratorEngine.findDayShortfalls(
            entries, setOf("${RoutineRules.SHIFT_2}|CST|১ম সেমিস্টার|Group A"),
        )
        assertEquals(emptyList(), absentGroup)
    }

    @Test
    fun dedupeClassroomsByRoomNumberCollapsesSameLabAndUnionsShifts() {
        // User report (2026-12-04): the same lab appeared twice — once per shift.
        // One physical room is one shared entry: duplicate documents for one
        // room number collapse into one, with the shifts unioned.
        val rooms = listOf(
            ClassroomItem(
                id = "room_physics_lab_1_1000",
                roomNumber = "Physics-Lab-1",
                roomType = ClassroomType.LAB,
                department = "ALL",
                shifts = listOf(RoutineRules.SHIFT_1),
                labSpecialty = LabSpecialty.PHYSICS.key,
                updatedAt = 1000L,
            ),
            ClassroomItem(
                id = "room_physics_lab_1_2000",
                roomNumber = " physics-lab-1 ",
                roomType = ClassroomType.LAB,
                department = "ALL",
                shifts = listOf(RoutineRules.SHIFT_2),
                labSpecialty = LabSpecialty.PHYSICS.key,
                updatedAt = 2000L,
            ),
            ClassroomItem(
                id = "demo_lab_physics_2",
                roomNumber = "Physics-Lab-2",
                roomType = ClassroomType.LAB,
                department = "ALL",
                shifts = listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2),
                labSpecialty = LabSpecialty.PHYSICS.key,
                updatedAt = 1500L,
            ),
        )
        val deduped = dedupeClassroomsByRoomNumber(rooms)
        assertEquals(2, deduped.size, "Expected one entry per physical lab, got: ${deduped.map { it.roomNumber }}")

        // The two Physics-Lab-1 copies merge into one entry, shared by both shifts.
        val merged = deduped.first { it.roomNumber.trim().equals("Physics-Lab-1", ignoreCase = true) }
        assertEquals(setOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2), merged.shifts.toSet())
        // The newest copy wins as the surviving entry.
        assertEquals("room_physics_lab_1_2000", merged.id)

        // A genuinely different lab is untouched.
        val other = deduped.first { it.roomNumber == "Physics-Lab-2" }
        assertEquals("demo_lab_physics_2", other.id)

        // Blank room numbers cannot be identified as the same room: kept as-is.
        val blanks = dedupeClassroomsByRoomNumber(
            listOf(
                ClassroomItem(id = "x1", roomNumber = "", roomType = ClassroomType.THEORY),
                ClassroomItem(id = "x2", roomNumber = "   ", roomType = ClassroomType.THEORY),
            ),
        )
        assertEquals(2, blanks.size)
    }

    @Test
    fun oneSharedLabServesBothShiftsButNeverDoubleBooksWithinAShift() {
        // User rule (2026-12-04): one lab per subject, shared by the morning and
        // day shifts — the shifts never run at the same time, so sharing is safe.
        // The room pool below deliberately contains the same lab twice under two
        // different ids (once per shift), as the app's data did: the engine must
        // treat it as one shared lab.
        fun physicsPractical(
            id: String,
            shift: String,
            group: String,
            teacherEmail: String,
        ) = RoutineEntry(
            id = id,
            day = "Sunday",
            periodIndex = 0,
            shift = shift,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = group,
            subjectCode = "25912",
            subjectTitle = "Physics-I",
            isPractical = true,
            teacherEmail = teacherEmail,
            teacherName = "Physics Teacher",
            roomNumber = "Physics-Lab-1",
        )

        // Same lab, same day+period, morning + day shift: sharing is allowed.
        val crossShift = RoutineGeneratorEngine.validatePlan(
            listOf(
                physicsPractical("m1", RoutineRules.SHIFT_1, "Group A", "phys1@mpi.edu.bd"),
                physicsPractical("d1", RoutineRules.SHIFT_2, "Group A", "phys2@mpi.edu.bd"),
            ),
        )
        assertEquals(emptyList<String>(), crossShift, "One lab must serve both shifts at the same slot")

        // Same lab, same day+period, same shift, different groups (and different
        // teachers, so only the room clashes): a room overlap.
        val sameShift = RoutineGeneratorEngine.validatePlan(
            listOf(
                physicsPractical("m1", RoutineRules.SHIFT_1, "Group A", "phys1@mpi.edu.bd"),
                physicsPractical("m2", RoutineRules.SHIFT_1, "Group B", "phys2@mpi.edu.bd"),
            ),
        )
        assertEquals(1, sameShift.size, "Expected exactly one room overlap: $sameShift")
        assertTrue(sameShift[0].contains("Room overlap"))

        // End to end: the generator receives the duplicated pool and still uses
        // the single shared lab for both shifts, with no double-booking.
        val books = listOf(
            LibraryBook(
                id = "b_phys",
                title = "Physics-I",
                subjectCode = "25912",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 2,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "PHYSICS",
                credit = "3",
            ),
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "phys1@mpi.edu.bd",
                name = "Physics Teacher (Morning)",
                department = "Non-Tech",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("25912")),
                schedulingSetupComplete = true,
            ),
            TeacherSchedulingPref(
                email = "phys2@mpi.edu.bd",
                name = "Physics Teacher (Day)",
                department = "Non-Tech",
                shift = RoutineRules.SHIFT_2,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("25912")),
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(
                id = "room_physics_lab_1_1000",
                roomNumber = "Physics-Lab-1",
                roomType = ClassroomType.LAB,
                department = "ALL",
                shifts = listOf(RoutineRules.SHIFT_1),
                labSpecialty = LabSpecialty.PHYSICS.key,
                updatedAt = 1000L,
            ),
            ClassroomItem(
                id = "room_physics_lab_1_2000",
                roomNumber = "Physics-Lab-1",
                roomType = ClassroomType.LAB,
                department = "ALL",
                shifts = listOf(RoutineRules.SHIFT_2),
                labSpecialty = LabSpecialty.PHYSICS.key,
                updatedAt = 2000L,
            ),
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "r2", roomNumber = "102", roomType = ClassroomType.THEORY, department = "ALL"),
        )
        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1000L,
        )
        val practicals = plan.entries.filter { it.isPractical }
        assertTrue(practicals.isNotEmpty(), "Expected physics practicals to be placed")
        // Both shifts' practicals land in the single shared lab.
        assertTrue(
            practicals.any { it.shift == RoutineRules.SHIFT_1 } &&
                practicals.any { it.shift == RoutineRules.SHIFT_2 },
            "Expected practicals in both shifts, got: ${practicals.map { it.shift }.toSet()}",
        )
        assertEquals(
            setOf("Physics-Lab-1"),
            practicals.map { it.roomNumber }.toSet(),
            "Expected every practical in the one shared lab",
        )
        // The lab is never double-booked within one shift+day+period.
        val roomSlotKeys = plan.entries.map { "${it.shift}|${it.day}|${it.periodIndex}|${it.roomNumber}" }
        assertEquals(roomSlotKeys.size, roomSlotKeys.distinct().size, "Room overlap detected!")
        assertEquals(emptyList<String>(), RoutineGeneratorEngine.validatePlan(plan.entries))
    }

    @Test
    fun splitPracticalIntoBlocksNeverYieldsSinglePeriod() {
        // Period model (user rule, 2026-12-04): practicals are 2-period blocks,
        // 3-period blocks where the subject needs 3 — never 1 period. A 1-hour
        // practical still takes 2 periods' space, and a 3-hour practical is one
        // 3-period block, not 2+1.
        for (mode in listOf("AUTO_2_3", "TWO_PERIODS")) {
            for (hours in 1..8) {
                val blocks = RoutineGeneratorEngine.splitPracticalIntoBlocks(hours, mode)
                assertTrue(blocks.all { it == 2 || it == 3 }, "hours=$hours mode=$mode gave $blocks")
                assertEquals(hours.coerceAtLeast(2), blocks.sum(), "hours=$hours mode=$mode gave $blocks")
            }
            assertEquals(listOf(2), RoutineGeneratorEngine.splitPracticalIntoBlocks(1, mode))
            assertEquals(listOf(3), RoutineGeneratorEngine.splitPracticalIntoBlocks(3, mode))
        }
        assertEquals(listOf(2, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(4, "TWO_PERIODS"))
        assertEquals(listOf(3, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(5, "TWO_PERIODS"))
        assertEquals(listOf(2, 2, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(6, "TWO_PERIODS"))
        assertEquals(listOf(2, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(4, "AUTO_2_3"))
        assertEquals(listOf(3, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(5, "AUTO_2_3"))
        assertEquals(listOf(3, 3), RoutineGeneratorEngine.splitPracticalIntoBlocks(6, "AUTO_2_3"))
    }

    @Test
    fun demoTeachersPartTimersTeachBothShifts() {
        // Part-timers are not shift-locked: a blank shift means the engine
        // matches them for either shift (see findMatchingTeachers).
        val teachers = CampusDemoCatalog.demoTeachers
        // 306 shift-locked teachers (109 tech + 44 Non-Tech per shift, x2)
        // + 24 part-timers (3 per tech dept + 3 Non-Tech).
        assertEquals(330, teachers.size, "Demo teacher count changed — update the fixture guard")
        assertEquals(
            teachers.size,
            teachers.map { it.email.trim().lowercase() }.distinct().size,
            "Demo teacher emails must be unique",
        )
        for (dept in RoutineRules.TECH_DEPARTMENTS) {
            val partTimers = teachers.filter { it.department == dept && it.shift.isBlank() }
            assertTrue(partTimers.size >= 3, "$dept has no blank-shift part-timers")
            assertTrue(
                partTimers.all { it.schedulingSetupComplete && it.semesterSubjects.isNotEmpty() },
                "$dept part-timers must be setup-complete with subjects",
            )
        }
        val nonTechPartTimers = teachers.filter { it.department == "Non-Tech" && it.shift.isBlank() }
        assertEquals(3, nonTechPartTimers.size, "Expected one Math, one Physics, one Humanities part-timer")
        assertTrue(
            nonTechPartTimers.all { it.schedulingSetupComplete && it.semesterSubjects.isNotEmpty() },
            "Non-Tech part-timers must be setup-complete with subjects",
        )
    }

    @Test
    fun physicalEducationIsFieldSubject() {
        // User rule (2026-12-04): Physical Education & Life skills
        // Development (BTEB 25812) is taught in the field — on any ground on
        // campus — and has NO fixed classroom or lab.
        val peBook = LibraryBook(
            id = "bteb_25812",
            title = "Physical Education & Life skills Development",
            subjectCode = "25812",
            departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
            theoryClassesPerWeek = 0,
            practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "GENERAL",
            credit = "1",
        )
        assertTrue(RoutineGeneratorEngine.isFieldSubject(peBook))
        // No title guessing: the same title under another code is NOT a
        // field subject — only the explicit BTEB code 25812 is.
        assertTrue(!RoutineGeneratorEngine.isFieldSubject(peBook.copy(subjectCode = "25813")))
        assertTrue(
            !RoutineGeneratorEngine.isFieldSubject(
                peBook.copy(subjectCode = "99999", title = "Physical Education (Field)"),
            ),
        )
        // Other subjects are not field subjects — not even other practicals.
        assertTrue(
            !RoutineGeneratorEngine.isFieldSubject(
                LibraryBook(subjectCode = "28511", title = "Programming Essentials"),
            ),
        )
        assertTrue(
            !RoutineGeneratorEngine.isFieldSubject(
                LibraryBook(subjectCode = "25912", title = "Physics-I"),
            ),
        )
        assertTrue(
            !RoutineGeneratorEngine.isFieldSubject(
                LibraryBook(subjectCode = "21011", title = "Engineering Drawing"),
            ),
        )
        // Venue marker identification.
        assertTrue(RoutineGeneratorEngine.isFieldVenue("Field"))
        assertTrue(RoutineGeneratorEngine.isFieldVenue("field"))
        assertTrue(!RoutineGeneratorEngine.isFieldVenue("Lab-1"))
        assertTrue(!RoutineGeneratorEngine.isFieldVenue(""))
    }

    @Test
    fun physicalEducationPracticalUsesFieldVenueNotALab() {
        // End to end: PE practicals (3 periods/week, one 3-period block per
        // group) must land on the Field venue and never take a lab room —
        // while a normal practical subject in the same plan still gets a lab.
        val books = listOf(
            LibraryBook(
                id = "bteb_25812",
                title = "Physical Education & Life skills Development",
                subjectCode = "25812",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 0,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "GENERAL",
                credit = "1",
            ),
            LibraryBook(
                id = "b_prog",
                title = "Programming Essentials",
                subjectCode = "28511",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 2,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "COMPUTER",
                credit = "3",
            ),
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "pe@mpi.edu.bd",
                name = "PE Teacher",
                department = "Non-Tech",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("25812")),
                schedulingSetupComplete = true,
            ),
            TeacherSchedulingPref(
                email = "prog@mpi.edu.bd",
                name = "Programming Teacher",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("28511")),
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "r2", roomNumber = "102", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "l1", roomNumber = "Lab-1", roomType = ClassroomType.LAB, department = "ALL", labSpecialty = LabSpecialty.COMPUTER.key),
        )
        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1000L,
        )

        // PE: one 3-period block per group (CST has 2 groups) — 6 entries,
        // all on the Field venue, no room id, never in a lab.
        val peEntries = plan.entries.filter { it.subjectCode == "25812" }
        assertEquals(6, peEntries.size, "Expected one 3-period PE block per group, got: $peEntries")
        assertTrue(peEntries.all { it.isPractical }, "PE entries must be practicals")
        assertTrue(
            peEntries.all { it.roomNumber == RoutineGeneratorEngine.FIELD_VENUE_ROOM_NUMBER },
            "PE must use the Field venue, got: ${peEntries.map { it.roomNumber }.toSet()}",
        )
        assertTrue(peEntries.all { it.roomId.isBlank() }, "PE entries must carry no room id")

        // The normal practical subject still gets the lab.
        val progPracticals = plan.entries.filter { it.subjectCode == "28511" && it.isPractical }
        assertEquals(6, progPracticals.size, "Expected programming practicals to be placed")
        assertTrue(
            progPracticals.all { it.roomNumber == "Lab-1" },
            "Programming practicals must use the lab, got: ${progPracticals.map { it.roomNumber }.toSet()}",
        )

        // No Shift 1 conflict may blame PE, and nothing may be an ERROR.
        // (2nd Shift has no teachers in this fixture, so its "No teacher has
        // selected ..." conflicts are expected fixture noise, not PE failures.)
        val shift1Conflicts = plan.conflicts.filter { it.shift == RoutineRules.SHIFT_1 }
        assertTrue(
            shift1Conflicts.none { it.subjectCode == "25812" },
            "No conflict may mention PE: ${shift1Conflicts.map { it.reason }}",
        )
        assertTrue(
            shift1Conflicts.none { it.severity.equals("ERROR", ignoreCase = true) },
            "Expected no ERROR conflicts: ${shift1Conflicts.map { it.reason }}",
        )
        assertEquals(emptyList<String>(), RoutineGeneratorEngine.validatePlan(plan.entries))

        // Direct validation check: two PE classes on different fields at the
        // same slot (different groups, different teachers) are NOT a room
        // overlap — the field venue never conflicts.
        fun fieldEntry(id: String, group: String, teacher: String) = RoutineEntry(
            id = id,
            day = "Sunday",
            periodIndex = 0,
            shift = RoutineRules.SHIFT_1,
            department = "CST",
            semester = "১ম সেমিস্টার",
            group = group,
            subjectCode = "25812",
            subjectTitle = "Physical Education & Life skills Development",
            isPractical = true,
            teacherEmail = teacher,
            teacherName = "PE Teacher",
            roomNumber = RoutineGeneratorEngine.FIELD_VENUE_ROOM_NUMBER,
        )
        val twoFieldsSameSlot = RoutineGeneratorEngine.validatePlan(
            listOf(
                fieldEntry("f1", "Group A", "pe1@mpi.edu.bd"),
                fieldEntry("f2", "Group B", "pe2@mpi.edu.bd"),
            ),
        )
        assertEquals(emptyList<String>(), twoFieldsSameSlot, "Two field classes at one slot must not clash: $twoFieldsSameSlot")

        // Manual slot edits agree: moving a PE entry onto a slot where
        // another PE class already sits on the field reports no room clash.
        val editClashes = RoutineGeneratorEngine.validateSlotEdit(
            allEntries = listOf(
                fieldEntry("f1", "Group A", "pe1@mpi.edu.bd"),
                fieldEntry("f2", "Group B", "pe2@mpi.edu.bd"),
            ),
            editingEntryId = "f2",
            targetShift = RoutineRules.SHIFT_1,
            targetDay = "Sunday",
            targetPeriod = 0,
            targetDepartment = "CST",
            targetSemester = "১ম সেমিস্টার",
            targetGroup = "Group B",
            targetTeacherEmail = "pe2@mpi.edu.bd",
            targetRoomNumber = RoutineGeneratorEngine.FIELD_VENUE_ROOM_NUMBER,
        )
        assertEquals(emptyList<String>(), editClashes, "Field venue must never report a room overlap: $editClashes")
    }

    @Test
    fun physicalEducationPlacesWithNoLabsConfigured() {
        // PE needs no room at all: with ZERO labs configured it must still
        // place fully and produce no "No LAB room" error.
        val books = listOf(
            LibraryBook(
                id = "bteb_25812",
                title = "Physical Education & Life skills Development",
                subjectCode = "25812",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 0,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "GENERAL",
                credit = "1",
            ),
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "pe@mpi.edu.bd",
                name = "PE Teacher",
                department = "Non-Tech",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("25812")),
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
        )
        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1000L,
        )
        val peEntries = plan.entries.filter { it.subjectCode == "25812" }
        assertEquals(6, peEntries.size, "Expected PE to place fully with no labs at all, got: $peEntries")
        assertTrue(
            peEntries.all { it.roomNumber == RoutineGeneratorEngine.FIELD_VENUE_ROOM_NUMBER },
            "PE must use the Field venue, got: ${peEntries.map { it.roomNumber }.toSet()}",
        )
        // (2nd Shift has no teachers in this fixture, so its "No teacher has
        // selected ..." conflicts are expected fixture noise, not PE failures.)
        val shift1Conflicts = plan.conflicts.filter { it.shift == RoutineRules.SHIFT_1 }
        assertTrue(
            shift1Conflicts.none { it.severity.equals("ERROR", ignoreCase = true) },
            "Expected no ERROR conflicts with zero labs: ${shift1Conflicts.map { it.reason }}",
        )
        assertEquals(emptyList<String>(), RoutineGeneratorEngine.validatePlan(plan.entries))
    }

    @Test
    fun teacherMergeKeepsDemoBaseAndFirestoreWins() {
        // User report (2026-12-04): the generator used the demo teachers
        // only when Firestore was completely empty, so one real teacher
        // meant the routine ran with just a handful of teachers. The demo
        // list (330) is now the base; Firestore teachers merge on top and
        // win when the same email exists in both.
        assertEquals(330, CampusDemoCatalog.demoTeachers.size)

        // Empty Firestore -> the full demo base, nothing lost.
        assertEquals(330, CampusDemoCatalog.mergeTeachers(emptyList()).size)

        val firestore = listOf(
            // Same email as a demo teacher (mixed case) with real details:
            // the real entry must win, not duplicate.
            TeacherSchedulingPref(
                email = "Demo_CST_1_S1@mpi.edu.bd",
                name = "Real CST One",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.EARLY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("28511")),
                schedulingSetupComplete = true,
            ),
            // A brand-new real teacher: appended on top of the demo base.
            TeacherSchedulingPref(
                email = "real.new@mpi.edu.bd",
                name = "New Real Teacher",
                department = "ET",
                shift = RoutineRules.SHIFT_2,
                timePreference = TeacherTimePreference.ANY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("25911")),
                schedulingSetupComplete = true,
            ),
        )
        val merged = CampusDemoCatalog.mergeTeachers(firestore)
        assertEquals(331, merged.size, "Expected 330 demo + 1 new real teacher")
        val emails = merged.map { it.email.trim().lowercase() }
        assertEquals(emails.size, emails.distinct().size, "Duplicate teacher emails after merge")
        assertEquals(
            "Real CST One",
            merged.first { it.email.trim().lowercase() == "demo_cst_1_s1@mpi.edu.bd" }.name,
            "Firestore entry must win on email conflict",
        )
        assertTrue(merged.any { it.email.trim().lowercase() == "real.new@mpi.edu.bd" })
        // Every demo teacher survives the merge.
        val demoEmails = CampusDemoCatalog.demoTeachers.map { it.email.trim().lowercase() }.toSet()
        assertTrue(demoEmails.all { it in emails }, "Demo teachers must survive the merge")
    }

    @Test
    fun teacherDirectoryMergeKeepsDemoBaseAndFirestoreWins() {
        val firestore = listOf(
            TeacherDirectoryItem(
                email = "real@mpi.edu.bd",
                name = "Real Teacher",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
            ),
        )
        val merged = CampusDemoCatalog.mergeDirectoryTeachers(firestore)
        assertEquals(331, merged.size)
        val demoEmails = CampusDemoCatalog.demoTeachers.map { it.email.trim().lowercase() }.toSet()
        assertEquals(330, merged.count { it.email in demoEmails }, "All 330 demo rows must survive the merge")
        assertEquals("Real Teacher", merged.first { it.email == "real@mpi.edu.bd" }.name)
        // A Firestore row with a demo email (e.g. seeded demo campus) wins
        // over the demo base row with the same email.
        val seeded = CampusDemoCatalog.mergeDirectoryTeachers(
            listOf(
                TeacherDirectoryItem(
                    email = "demo_cst_1_s1@mpi.edu.bd",
                    name = "Seeded Demo One",
                    department = "CST",
                    shift = RoutineRules.SHIFT_1,
                ),
            ),
        )
        assertEquals(330, seeded.size)
        val seededRow = seeded.first { it.email == "demo_cst_1_s1@mpi.edu.bd" }
        assertEquals("Seeded Demo One", seededRow.name)
    }

    @Test
    fun generateRoutineReportsProgress() {
        // Progress must be reported, stay within 0..1, never go backwards,
        // and finish at demandsDone == demandsTotal.
        val books = listOf(
            LibraryBook(
                id = "b_prog",
                title = "Programming Essentials",
                subjectCode = "28511",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 2,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "COMPUTER",
                credit = "3",
            ),
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "t1@mpi.edu.bd",
                name = "Rahman Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.EARLY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("28511")),
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "l1", roomNumber = "Lab-1", roomType = ClassroomType.LAB, department = "ALL", labSpecialty = LabSpecialty.COMPUTER.key),
        )
        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )
        val seen = mutableListOf<RoutineGenerationProgress>()
        RoutineGeneratorEngine.generateRoutine(
            config = config,
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1000L,
            onProgress = { seen.add(it) },
        )
        assertTrue(seen.isNotEmpty(), "Expected at least one progress report")
        assertTrue(seen.all { it.fraction in 0f..1f }, "Progress fraction out of range: ${seen.map { it.fraction }}")
        val last = seen.last()
        assertEquals(last.demandsTotal, last.demandsDone, "Final progress must report all demands done")
        assertTrue(
            seen.map { it.demandsDone }.zipWithNext().all { (a, b) -> b >= a },
            "Progress must not go backwards",
        )
    }

    @Test
    fun generateRoutineHonoursCancellation() {
        // Cooperative cancellation: when shouldCancel returns true the run
        // must stop with a CancellationException instead of a plan. The UI
        // ties this to its generation Job, so Cancel (and leaving the
        // screen) actually stops the work.
        val books = listOf(
            LibraryBook(
                id = "b_prog",
                title = "Programming Essentials",
                subjectCode = "28511",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
                theoryClassesPerWeek = 2,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "COMPUTER",
                credit = "3",
            ),
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "t1@mpi.edu.bd",
                name = "Rahman Sir",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                timePreference = TeacherTimePreference.EARLY,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("28511")),
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(id = "r1", roomNumber = "101", roomType = ClassroomType.THEORY, department = "ALL"),
            ClassroomItem(id = "l1", roomNumber = "Lab-1", roomType = ClassroomType.LAB, department = "ALL", labSpecialty = LabSpecialty.COMPUTER.key),
        )
        val config = RoutineConfig(
            shift1StartTime = "08:00",
            shift2StartTime = "13:30",
            periodDurationMinutes = 45,
            periodsPerDay = 7,
            activeSemesters = listOf("১ম সেমিস্টার"),
        )
        assertFailsWith<CancellationException> {
            RoutineGeneratorEngine.generateRoutine(
                config = config,
                books = books,
                teachers = teachers,
                classrooms = classrooms,
                generatedBy = "admin@mpi.edu.bd",
                nowMillis = 1000L,
                shouldCancel = { true },
            )
        }
    }
}
