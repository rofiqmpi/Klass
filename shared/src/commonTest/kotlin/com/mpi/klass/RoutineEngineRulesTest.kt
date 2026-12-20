package com.mpi.klass

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Batch 2 routine-engine rules, proven on small realistic fixtures
 * (test-only data; no demo data in production):
 * exact weekly counts, correct lab type, zero clashes, teacher
 * preference / maximum / unavailable respected, clear unplaced reasons,
 * and the publish validation gate.
 */
class RoutineEngineRulesTest {

    private val sem1 = "১ম সেমিস্টার"

    private fun book(
        code: String,
        title: String,
        theory: Int,
        practical: Int,
        labSpecialty: String = "",
        dept: String = "CST",
    ) = LibraryBook(
        id = "b_$code",
        title = title,
        subjectCode = code,
        departmentSemesters = mapOf(dept to listOf(sem1)),
        theoryClassesPerWeek = theory,
        practicalClassesPerWeek = practical,
        practicalBlockPeriods = if (practical > 0) 3 else 0,
        labSpecialty = labSpecialty,
        credit = "3",
    )

    private fun teacher(
        email: String,
        shift: String,
        preferred: List<String>,
        maxPerWeek: Int = 0,
        unavailable: List<String> = emptyList(),
        dept: String = "CST",
    ) = TeacherSchedulingPref(
        email = email,
        name = email.substringBefore("@"),
        department = dept,
        shift = shift,
        preferredSubjectCodes = preferred,
        maxClassesPerWeek = maxPerWeek,
        unavailableTimes = unavailable,
        schedulingSetupComplete = true,
    )

    private fun theoryRoom(number: String) = ClassroomItem(
        id = "room_$number",
        roomNumber = number,
        roomType = ClassroomType.THEORY,
        department = "ALL",
    )

    private fun labRoom(number: String, specialty: LabSpecialty) = ClassroomItem(
        id = "room_$number",
        roomNumber = number,
        roomType = ClassroomType.LAB,
        department = "ALL",
        labSpecialty = specialty.key,
    )

    private fun config() = RoutineConfig(periodsPerDay = 7, activeSemesters = listOf(sem1))

    /** CST semester 1, both shifts, three subjects, fully staffed and roomed. */
    private fun exactFixture(): Triple<List<LibraryBook>, List<TeacherSchedulingPref>, List<ClassroomItem>> {
        val books = listOf(
            book("28511", "Programming Essentials", theory = 2, practical = 3, labSpecialty = "COMPUTER"),
            book("25912", "Physics-I", theory = 2, practical = 3, labSpecialty = "PHYSICS"),
            book("25712", "English-I", theory = 2, practical = 0),
        )
        val teachers = listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2).flatMap { shift ->
            val tag = if (shift == RoutineRules.SHIFT_1) "s1" else "s2"
            listOf(
                teacher("prog_$tag@mpi.edu.bd", shift, listOf("28511")),
                teacher("phys_$tag@mpi.edu.bd", shift, listOf("25912"), dept = "Non-Tech"),
                teacher("eng_$tag@mpi.edu.bd", shift, listOf("25712"), dept = "Non-Tech"),
            )
        }
        val rooms = listOf(
            theoryRoom("101"),
            theoryRoom("102"),
            labRoom("CL-1", LabSpecialty.COMPUTER),
            labRoom("PL-1", LabSpecialty.PHYSICS),
            // A wrong-type lab that must never receive these practicals.
            labRoom("EL-1", LabSpecialty.ELECTRONICS),
        )
        return Triple(books, teachers, rooms)
    }

    @Test
    fun exactCountsCorrectLabsAndZeroClashes() {
        val (books, teachers, rooms) = exactFixture()
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = rooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )

        assertEquals(
            emptyList(),
            plan.conflicts.map { it.reason },
            "Fully staffed/roomed fixture must place everything with no conflicts",
        )
        // 2 groups x 2 shifts x (2+3 + 2+3 + 2) periods.
        assertEquals(48, plan.entries.size)
        assertEquals(emptyList<String>(), RoutineGeneratorEngine.validatePlan(plan.entries))

        val roomsByNumber = rooms.associateBy { it.roomNumber }
        for (shift in listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2)) {
            for (group in listOf("Group A", "Group B")) {
                for (b in books) {
                    val mine = plan.entries.filter {
                        it.shift == shift && it.group == group && it.subjectCode == b.subjectCode
                    }
                    assertEquals(
                        b.theoryClassesPerWeek,
                        mine.count { !it.isPractical },
                        "Theory count for ${b.subjectCode} $shift $group",
                    )
                    assertEquals(
                        b.practicalClassesPerWeek,
                        mine.count { it.isPractical },
                        "Practical count for ${b.subjectCode} $shift $group",
                    )
                }
            }
        }
        // Theory in theory rooms, practicals only in the correct lab type.
        for (e in plan.entries) {
            val room = roomsByNumber.getValue(e.roomNumber)
            if (e.isPractical) {
                assertEquals(ClassroomType.LAB, room.roomType)
                val needed = books.single { it.subjectCode == e.subjectCode }.requiredLabSpecialty()
                assertEquals(needed, room.effectiveLabSpecialty(), "Wrong lab for ${e.subjectCode}")
            } else {
                assertEquals(ClassroomType.THEORY, room.roomType)
            }
        }
        assertTrue(plan.entries.none { it.roomNumber == "EL-1" }, "Wrong-type lab must stay unused")

        // Practical blocks are contiguous 3-period runs.
        val practicals = plan.entries.filter { it.isPractical }
            .groupBy { "${it.shift}|${it.group}|${it.subjectCode}" }
        for ((key, list) in practicals) {
            assertEquals(3, list.size, key)
            assertEquals(1, list.map { it.day }.distinct().size, "Block split across days: $key")
            val periods = list.map { it.periodIndex }.sorted()
            assertEquals(listOf(periods[0], periods[0] + 1, periods[0] + 2), periods, "Block not contiguous: $key")
        }

        // Publish gate: exact validation passes.
        assertEquals(
            emptyList<String>(),
            RoutineGeneratorEngine.validateRoutine(
                entries = plan.entries,
                config = config(),
                books = books,
                teachers = teachers,
                classrooms = rooms,
                requireExactCounts = true,
            ),
        )
    }

    @Test
    fun teacherPreferenceComesFirst() {
        val books = listOf(book("28511", "Programming Essentials", theory = 2, practical = 0))
        val teachers = listOf(
            // Idle, but never selected this subject: must not be assigned.
            teacher("idle@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("25911")),
            teacher("preferring@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("28511")),
            teacher("preferring2@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("28511")),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = listOf(theoryRoom("101"), theoryRoom("102")),
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        assertTrue(plan.entries.isNotEmpty())
        assertTrue(plan.entries.none { it.teacherEmail == "idle@mpi.edu.bd" })
        assertTrue(
            plan.entries.filter { it.shift == RoutineRules.SHIFT_1 }
                .all { it.teacherEmail == "preferring@mpi.edu.bd" },
        )
    }

    @Test
    fun maxClassesPerWeekIsRespected() {
        // One group-subject is 2 theory + 3 practical = 5 periods/week.
        val books = listOf(
            book("28511", "Programming Essentials", theory = 2, practical = 3, labSpecialty = "COMPUTER"),
        )
        val teachers = listOf(
            teacher("capped@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("28511"), maxPerWeek = 5),
            teacher("other@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("28511")),
            teacher("day@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("28511")),
        )
        val rooms = listOf(theoryRoom("101"), labRoom("CL-1", LabSpecialty.COMPUTER))
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = rooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        val shift1 = plan.entries.filter { it.shift == RoutineRules.SHIFT_1 }
        assertEquals(10, shift1.size, "Both groups must still be placed exactly")
        val cappedPeriods = shift1.count { it.teacherEmail == "capped@mpi.edu.bd" }
        assertTrue(cappedPeriods in 1..5, "Capped teacher took $cappedPeriods periods, max is 5")
        // The second group went to the other preferring teacher.
        val groupTeachers = shift1.groupBy { it.group }
            .mapValues { (_, list) -> list.map { it.teacherEmail }.distinct() }
        assertTrue(groupTeachers.values.all { it.size == 1 })
        assertEquals(
            setOf("capped@mpi.edu.bd", "other@mpi.edu.bd"),
            groupTeachers.values.flatten().toSet(),
        )
        assertEquals(
            emptyList<String>(),
            RoutineGeneratorEngine.validateRoutine(
                plan.entries, config(), books, teachers, rooms, requireExactCounts = true,
            ),
        )
    }

    @Test
    fun unavailableTimesAreRespected() {
        val books = listOf(
            book("28511", "Programming Essentials", theory = 3, practical = 3, labSpecialty = "COMPUTER"),
        )
        val unavailable = (0..6).map { "Sunday:$it" } + listOf("Monday:0", "Monday:1")
        val teachers = listOf(
            teacher("busy@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("28511"), unavailable = unavailable),
            teacher("day@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("28511")),
        )
        val rooms = listOf(theoryRoom("101"), theoryRoom("102"), labRoom("CL-1", LabSpecialty.COMPUTER))
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = rooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        val shift1 = plan.entries.filter { it.shift == RoutineRules.SHIFT_1 }
        assertEquals(12, shift1.size, "Both groups placed exactly despite unavailable times")
        assertTrue(shift1.none { it.day == "Sunday" }, "Class placed on unavailable Sunday")
        assertTrue(
            shift1.none { it.day == "Monday" && it.periodIndex in 0..1 },
            "Class placed in unavailable Monday periods",
        )
        assertEquals(
            emptyList<String>(),
            RoutineGeneratorEngine.validateRoutine(
                plan.entries, config(), books, teachers, rooms, requireExactCounts = true,
            ),
        )
    }

    @Test
    fun unplacedReasonsWhenImpossible() {
        // No Physics Lab configured: practicals stay unplaced with the
        // reason named, and the wrong lab is never used.
        val books = listOf(
            book("25912", "Physics-I", theory = 1, practical = 3, labSpecialty = "PHYSICS"),
        )
        val teachers = listOf(
            teacher("phys1@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("25912"), dept = "Non-Tech"),
            teacher("phys2@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("25912"), dept = "Non-Tech"),
        )
        val rooms = listOf(theoryRoom("101"), labRoom("EL-1", LabSpecialty.ELECTRONICS))
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = rooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        assertTrue(plan.entries.none { it.isPractical }, "Practical must not use the wrong lab")
        assertTrue(plan.entries.none { it.roomNumber == "EL-1" })
        assertTrue(plan.entries.any { !it.isPractical }, "Theory still places")
        assertTrue(
            plan.conflicts.any { it.reason.contains("No Physics Lab is configured") },
            "Expected a clear no-physics-lab reason, got: ${plan.conflicts.map { it.reason }}",
        )
        // Publish gate blocks this plan (counts are not exact), while the
        // hard-rules check on what was placed is clean.
        assertTrue(
            RoutineGeneratorEngine.validateRoutine(
                plan.entries, config(), books, teachers, rooms, requireExactCounts = true,
            ).isNotEmpty(),
            "Publish validation must fail while practicals are unplaced",
        )
        assertEquals(
            emptyList<String>(),
            RoutineGeneratorEngine.validateRoutine(
                plan.entries, config(), books, teachers, rooms, requireExactCounts = false,
            ),
        )
    }

    @Test
    fun unplacedReasonWhenNoTeacherSelectedSubject() {
        val books = listOf(book("28511", "Programming Essentials", theory = 2, practical = 0))
        val teachers = listOf(
            teacher("other@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("25911")),
            teacher("other2@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("25911")),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = listOf(theoryRoom("101")),
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        assertTrue(plan.entries.isEmpty())
        assertTrue(
            plan.conflicts.any { it.reason.contains("No teacher has selected 28511") },
            "Expected a clear no-teacher reason, got: ${plan.conflicts.map { it.reason }}",
        )
    }

    @Test
    fun unplacedReasonWhenEveryTeacherAtMax() {
        val books = listOf(
            book("28511", "Programming Essentials", theory = 2, practical = 3, labSpecialty = "COMPUTER"),
        )
        val teachers = listOf(
            // Demand is 5 periods/group; cap 4 can never take a group.
            teacher("capped@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("28511"), maxPerWeek = 4),
            teacher("day@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("28511")),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = listOf(theoryRoom("101"), labRoom("CL-1", LabSpecialty.COMPUTER)),
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        assertTrue(plan.entries.none { it.shift == RoutineRules.SHIFT_1 })
        assertTrue(
            plan.conflicts.any { it.reason.contains("maximum classes per week") },
            "Expected a clear max-classes reason, got: ${plan.conflicts.map { it.reason }}",
        )
    }

    @Test
    fun unplacedReasonWhenLabTypeMissingFromCatalogData() {
        // Practical subject with no explicit lab type: never guessed from
        // the title, even though a Physics Lab exists.
        val books = listOf(
            book("99911", "Physics Lab Work", theory = 0, practical = 3, labSpecialty = ""),
        )
        val teachers = listOf(
            teacher("t1@mpi.edu.bd", RoutineRules.SHIFT_1, listOf("99911")),
            teacher("t2@mpi.edu.bd", RoutineRules.SHIFT_2, listOf("99911")),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = listOf(labRoom("PL-1", LabSpecialty.PHYSICS)),
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        assertTrue(plan.entries.isEmpty())
        assertTrue(
            plan.conflicts.any { it.reason.contains("no explicit lab type") },
            "Expected a clear missing-lab-type reason, got: ${plan.conflicts.map { it.reason }}",
        )
    }

    @Test
    fun publishValidationRejectsTamperedPlans() {
        val (books, teachers, rooms) = exactFixture()
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = config(),
            books = books,
            teachers = teachers,
            classrooms = rooms,
            generatedBy = "admin@mpi.edu.bd",
            nowMillis = 1_000L,
        )
        fun errors(entries: List<RoutineEntry>) = RoutineGeneratorEngine.validateRoutine(
            entries, config(), books, teachers, rooms, requireExactCounts = true,
        )
        assertEquals(emptyList<String>(), errors(plan.entries))

        // Practical moved into a theory room.
        val practicalIdx = plan.entries.indexOfFirst { it.isPractical }
        val wrongRoom = plan.entries.mapIndexed { idx, e ->
            if (idx == practicalIdx) e.copy(roomId = "room_101", roomNumber = "101") else e
        }
        assertTrue(errors(wrongRoom).any { it.contains("outside a lab") || it.contains("wrong lab") })

        // One theory class removed: counts no longer exact.
        val theoryIdx = plan.entries.indexOfFirst { !it.isPractical }
        val missing = plan.entries.filterIndexed { idx, _ -> idx != theoryIdx }
        assertTrue(errors(missing).any { it.contains("Theory count is not exact") })

        // Duplicate slot: teacher/room/group overlap.
        val duplicated = plan.entries + plan.entries.first().copy(id = "dup")
        assertTrue(errors(duplicated).any { it.contains("overlap") })

        // Broken practical block: one period moved to another day.
        val broken = plan.entries.mapIndexed { idx, e ->
            if (idx == practicalIdx) {
                e.copy(day = if (e.day == "Thursday") "Sunday" else "Thursday")
            } else {
                e
            }
        }
        assertTrue(errors(broken).isNotEmpty(), "Broken practical block must fail validation")
    }
}
