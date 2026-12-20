package com.mpi.klass

import com.mpi.klass.theme.LottieIconCatalog
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class SharedLogicAndroidHostTest {

    @Test
    fun allLottieIconCompositionsParseCleanly() = runBlocking {
        val iconNames = listOf(
            "Notification", "MessageBubble", "Refresh", "TrashCan", "PhoneSolid",
            "Sparkle", "UsersGroup", "UsersRectangle", "Download", "Search", "LightMode",
            "DarkMode", "AutoMode", "Filter", "Plus", "Send", "Droplet", "Check", "Book",
            "CalendarDays", "GraduationCap", "DoorOpen", "Crown", "Shield",
            "Palette", "Clock", "Edit", "Person", "SolidUser", "UserTie",
            "UserNurse", "Lock", "Login", "Logout", "InfoCircle", "HelpCircle",
            "Home", "Award", "Close", "BackArrow", "RightArrow",
            "Camera", "LanguageGlobe", "IdCard", "Registration", "FileLines",
            "Database", "LocationDot", "EnvelopeSolid", "Eye", "EyeOff",
            "Copy", "Pin", "HandWave", "UserPlus", "Swap", "Warning",
            "ChevronRight", "ChevronDown", "MoreVert", "MoreHoriz",
            "LayerGroup", "VenusMars", "Ring", "PrayingHands",
        )

        iconNames.forEach { name ->
            assertTrue(
                LottieIconCatalog.hasBespokeAnimation(name),
                "Expected bespoke Lottie animation for $name",
            )
            val json = LottieIconCatalog.jsonFor(name)
            val composition = LottieCompositionSpec.JsonString(json).load()
            assertEquals(60.0, composition.durationFrames.toDouble(), 0.01, "Expected 60 frames for $name")
        }

        val genericComposition = LottieCompositionSpec.JsonString(LottieIconCatalog.jsonFor("UnknownFallback")).load()
        assertEquals(60.0, genericComposition.durationFrames.toDouble(), 0.01)
    }

    @Test
    fun multiNearestDepartmentRoomRanksMatchingDepartmentsFirst() {
        val parsed = ClassroomItem(nearestDepartment = "CST, CT")
        assertEquals(listOf("CST", "CT"), parsed.effectiveNearestDepartments())

        val books = listOf(
            LibraryBook(
                id = "b1",
                subjectCode = "66611",
                title = "Computer Application",
                credit = "2",
                theoryClassesPerWeek = 1,
                practicalClassesPerWeek = 0,
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
            )
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "t@mpi.edu",
                name = "Teacher A",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("66611")),
                schedulingSetupComplete = true,
            )
        )
        val classrooms = listOf(
            ClassroomItem(
                id = "r_other",
                roomNumber = "501",
                roomType = ClassroomType.THEORY,
                department = "ALL",
                nearestDepartment = "MT",
                nearestDepartments = listOf("MT"),
                shifts = listOf(RoutineRules.SHIFT_1),
            ),
            ClassroomItem(
                id = "r_near_multi",
                roomNumber = "201",
                roomType = ClassroomType.THEORY,
                department = "ALL",
                nearestDepartment = "CST, CT",
                nearestDepartments = listOf("CST", "CT"),
                shifts = listOf(RoutineRules.SHIFT_1),
            ),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = RoutineConfig(activeSemesters = listOf("১ম সেমিস্টার")),
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu",
            nowMillis = 1_000L,
        )
        assertTrue(plan.entries.isNotEmpty(), "Expected generated routine entries")
        assertTrue(plan.entries.all { it.roomNumber == "201" }, "Expected multi-select CST/CT room 201 to be chosen over MT room 501")
    }

    @Test
    fun routineEngineFilterSubsetsAndPracticalSpansWorkCleanly() {
        assertEquals(listOf(2, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(4, "AUTO_2_3"))
        assertEquals(listOf(3, 3), RoutineGeneratorEngine.splitPracticalIntoBlocks(6, "AUTO_2_3"))
        assertEquals(listOf(2, 2, 2), RoutineGeneratorEngine.splitPracticalIntoBlocks(6, "TWO_PERIODS"))
        assertEquals(listOf(2), RoutineGeneratorEngine.splitPracticalIntoBlocks(1, "TWO_PERIODS"))

        val books = listOf(
            LibraryBook(
                id = "b_active",
                subjectCode = "66611",
                title = "Computer Application",
                credit = "2",
                theoryClassesPerWeek = 0,
                practicalClassesPerWeek = 3,
                practicalBlockPeriods = 3,
                labSpecialty = "COMPUTER",
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
            ),
            LibraryBook(
                id = "b_inactive",
                subjectCode = "65911",
                title = "Mathematics 1",
                credit = "4",
                theoryClassesPerWeek = 3,
                practicalClassesPerWeek = 0,
                departmentSemesters = mapOf("CST" to listOf("১ম সেমিস্টার")),
            ),
        )
        val teachers = listOf(
            TeacherSchedulingPref(
                email = "active_teacher@mpi.edu",
                name = "Active Teacher",
                department = "CST",
                shift = RoutineRules.SHIFT_1,
                semesterSubjects = mapOf("১ম সেমিস্টার" to listOf("66611", "65911")),
                schedulingSetupComplete = true,
            ),
        )
        val classrooms = listOf(
            ClassroomItem(
                id = "room_lab_1",
                roomNumber = "301",
                roomType = ClassroomType.LAB,
                nearestDepartment = "CST",
                shifts = listOf(RoutineRules.SHIFT_1),
                labSpecialty = LabSpecialty.COMPUTER.key,
            ),
        )
        val plan = RoutineGeneratorEngine.generateRoutine(
            config = RoutineConfig(
                periodsPerDay = 7,
                activeSemesters = listOf("১ম সেমিস্টার"),
            ),
            books = books,
            teachers = teachers,
            classrooms = classrooms,
            generatedBy = "admin@mpi.edu",
            nowMillis = 5_000L,
            activeBookCodes = setOf("b_active"),
            activeTeacherEmails = setOf("active_teacher@mpi.edu"),
            activeClassroomIds = setOf("room_lab_1"),
        )
        assertTrue(plan.entries.isNotEmpty(), "Expected practical slots generated")
        assertTrue(plan.entries.none { it.subjectCode == "65911" }, "Inactive book must be excluded")
        assertTrue(plan.entries.all { it.isPractical && it.subjectCode == "66611" })
        // Each group (A, B) has 3 consecutive periods in practical block
        val groupAPeriods = plan.entries.filter { it.group == "Group A" }.map { it.periodIndex }.sorted()
        assertEquals(3, groupAPeriods.size)
        assertEquals(listOf(groupAPeriods[0], groupAPeriods[0] + 1, groupAPeriods[0] + 2), groupAPeriods)
    }

    @Test
    fun legacyConnectionsPrivacyMapsToPrivate() {
        assertEquals(ProfilePrivacy.PRIVATE, ProfilePrivacy.fromKey("CONNECTIONS"))
    }

    @Test
    fun primaryAdminEmailAndFullBtebCatalogConfigured() {
        assertEquals("mdrofiqmpi@gmail.com", PRIMARY_ADMIN_EMAIL)
        assertEquals(178, BtebBooksCatalog.books.size)
        assertTrue(BtebBooksCatalog.books.all { it.id.startsWith("bteb_") })
    }

    @Test
    fun subjectLabSpecialtyInferenceAndRoomMatchingWorks() {
        val booksByCode = BtebBooksCatalog.books.associateBy { it.subjectCode }
        assertEquals(LabSpecialty.PHYSICS, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("25912")))
        assertEquals(LabSpecialty.PHYSICS, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("25922")))
        assertEquals(LabSpecialty.CHEMISTRY, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("25913")))
        assertEquals(LabSpecialty.DRAWING, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("21011")))
        assertEquals(LabSpecialty.COMPUTER, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("28511")))
        assertEquals(LabSpecialty.ELECTRICAL, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("26711")))
        assertEquals(LabSpecialty.CIVIL, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("26431")))
        assertEquals(LabSpecialty.BIOMEDICAL, RoutineGeneratorEngine.requiredLabSpecialty(booksByCode.getValue("28641")))
        // A practical subject without explicit lab data has no lab type:
        // it must stay unplaced rather than be routed by title guessing.
        assertEquals(
            null,
            RoutineGeneratorEngine.requiredLabSpecialty(
                LibraryBook(subjectCode = "99999", title = "Physics Lab Work", practicalClassesPerWeek = 3),
            ),
        )

        // Room specialty is explicit data only — never guessed from the name.
        val namedPhysicsLab = ClassroomItem(roomNumber = "Physics Lab 1", roomType = ClassroomType.LAB)
        assertEquals(LabSpecialty.GENERAL, namedPhysicsLab.effectiveLabSpecialty())
        val explicitPhysicsLab = ClassroomItem(
            roomNumber = "Room 9",
            roomType = ClassroomType.LAB,
            labSpecialty = LabSpecialty.PHYSICS.key,
        )
        assertEquals(LabSpecialty.PHYSICS, explicitPhysicsLab.effectiveLabSpecialty())
    }

    @Test
    fun fullCampusDemoRoutineGeneratesCleanlyWithZeroClashesAndProperLabRouting() {
        val roomsByNumber = CampusDemoCatalog.demoClassrooms.associateBy { it.roomNumber }
        val semesterSets = listOf(
            listOf("১ম সেমিস্টার", "৩য় সেমিস্টার", "৫ম সেমিস্টার", "৭ম সেমিস্টার"),
            listOf("২য় সেমিস্টার", "৪র্থ সেমিস্টার", "৬ষ্ঠ সেমিস্টার"),
            RoutineRules.ALL_SEMESTER_KEYS,
        )

        semesterSets.forEach { semSet ->
            val plan = RoutineGeneratorEngine.generateRoutine(
                config = RoutineConfig(periodsPerDay = 7, activeSemesters = semSet),
                books = BtebBooksCatalog.books,
                teachers = CampusDemoCatalog.demoTeachers,
                classrooms = CampusDemoCatalog.demoClassrooms,
                generatedBy = PRIMARY_ADMIN_EMAIL,
                nowMillis = 10_000L,
            )
            assertTrue(plan.entries.isNotEmpty(), "Expected entries for semesters $semSet")
            val errors = plan.conflicts.filter { it.severity.equals("ERROR", ignoreCase = true) }
            assertEquals(
                emptyList(),
                errors,
                "Expected zero ERROR conflicts for semesters $semSet, got: ${errors.joinToString { it.reason }}",
            )
            // Day model (user rule, 2026-12-04): at most 5 classes per group per
            // day on the 7-period grid. The demo fixture's slot demand is ~97% of
            // the grid, so the old engine only reached zero conflicts by placing
            // 6-7 classes on some group-days — which the rule forbids. Under the
            // cap a handful of lectures cannot be packed and are reported as
            // unplaced-lecture WARNINGs (never hidden, never an ERROR, never an
            // overlap).
            //
            // Labs are the binding constraint (user rule: ONE lab per subject,
            // shared by both shifts — the demo catalog now lists the institute's
            // real labs, 30 rooms, verified against mpi.polytech.gov.bd).
            // Practical demand far exceeds the lab slots, so most unplaced
            // lectures are practicals. The test therefore asserts the shape of
            // the residue instead of zero conflicts: only unplaced-lecture
            // WARNINGs — "Could not fit" (theory), "Could not place"
            // (practical) and "Only N class(es)" (a group-day left under the
            // 3-class minimum because its lectures could not be placed) — and
            // the total unplaced periods stay under a per-term bound.
            // Batch 2 strict lab routing: a practical may only use a lab of
            // its own explicit type, so overflow practicals that the old
            // engine placed in a "compatible" wrong lab are now honestly
            // unplaced (e.g. all CST practicals share the one Computer Lab).
            // Unplaced therefore rises until the institute configures more
            // labs of each type; the bounds below are regression guards
            // against runaway failure, not quality targets. The ALL-7 set
            // never runs in reality (odd and even semesters never run
            // together), so its bound is loosest.
            assertTrue(
                plan.conflicts.all {
                    it.severity.equals("WARNING", ignoreCase = true) &&
                        (it.reason.startsWith("Could not fit") ||
                            it.reason.startsWith("Could not place") ||
                            it.reason.startsWith("Only "))
                },
                "Expected only unplaced-lecture WARNING conflicts for semesters $semSet, got: ${plan.conflicts.joinToString { "${it.severity}: ${it.reason}" }}",
            )
            val unplacedTheoryPeriods = plan.conflicts.sumOf { conflict ->
                Regex("""Could not fit (\d+) theory period""").find(conflict.reason)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            }
            val unplacedPracticalPeriods = plan.conflicts.sumOf { conflict ->
                Regex("""Could not place (\d+) practical period""").find(conflict.reason)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            }
            val unplacedPeriods = unplacedTheoryPeriods + unplacedPracticalPeriods
            // Per-term bound (percent of placed entries) under strict
            // correct-lab routing — see note above.
            val unplacedBoundPercent = when (semSet.size) {
                4 -> 150
                3 -> 150
                else -> 300
            }
            assertTrue(
                unplacedPeriods * 100 < unplacedBoundPercent * plan.entries.size,
                "Expected unplaced periods ($unplacedPeriods = $unplacedTheoryPeriods theory + $unplacedPracticalPeriods practical) under $unplacedBoundPercent% of placed entries (${plan.entries.size}) for semesters $semSet",
            )
            // The user's hard cap: no group-day may exceed 5 classes.
            val dayClassCounts = RoutineGeneratorEngine.countClassesPerGroupDay(plan.entries)
            assertTrue(
                dayClassCounts.values.all { it <= RoutineGeneratorEngine.MAX_CLASSES_PER_GROUP_PER_DAY },
                "Expected at most ${RoutineGeneratorEngine.MAX_CLASSES_PER_GROUP_PER_DAY} classes per group per day for semesters $semSet, got: ${dayClassCounts.filter { it.value > RoutineGeneratorEngine.MAX_CLASSES_PER_GROUP_PER_DAY }}",
            )

            // 1. Physics practicals ONLY in Physics Labs; Chemistry practicals ONLY in Chemistry Labs; 21011 ONLY in Drawing Labs
            val practicalEntries = plan.entries.filter { it.isPractical }
            assertTrue(practicalEntries.isNotEmpty(), "Expected practical sessions")
            // Field-venue rule (user, 2026-12-04): Physical Education (25812)
            // is taught on the campus field and takes NO room — every one of
            // its practicals must carry the Field venue instead of a lab.
            val peEntries = practicalEntries.filter { it.subjectCode == "25812" }
            assertTrue(peEntries.isNotEmpty(), "Expected Physical Education practicals for semesters $semSet")
            assertTrue(
                peEntries.all { it.roomNumber == RoutineGeneratorEngine.FIELD_VENUE_ROOM_NUMBER },
                "Physical Education (25812) must use the Field venue, got: ${peEntries.map { it.roomNumber }.toSet()}",
            )
            practicalEntries.forEach { entry ->
                // Field-venue practicals have no room by design — exempt from
                // the LAB-room check below.
                if (entry.roomNumber == RoutineGeneratorEngine.FIELD_VENUE_ROOM_NUMBER) return@forEach
                val room = roomsByNumber[entry.roomNumber]
                assertTrue(room != null, "Expected valid room for ${entry.roomNumber}")
                assertEquals(ClassroomType.LAB, room.roomType, "Practical ${entry.subjectCode} assigned to non-LAB ${entry.roomNumber}")
                // Every practical sits in a lab of its explicit type.
                val neededSpec = RoutineGeneratorEngine.requiredLabSpecialty(
                    BtebBooksCatalog.books.single { it.subjectCode == entry.subjectCode },
                )
                assertEquals(
                    neededSpec,
                    room.effectiveLabSpecialty(),
                    "Practical ${entry.subjectCode} placed in wrong lab ${entry.roomNumber}",
                )
                when (entry.subjectCode) {
                    "25912", "25922" -> assertEquals(
                        LabSpecialty.PHYSICS,
                        room.effectiveLabSpecialty(),
                        "Physics practical ${entry.subjectCode} placed in wrong lab ${entry.roomNumber}",
                    )
                    "25913" -> assertEquals(
                        LabSpecialty.CHEMISTRY,
                        room.effectiveLabSpecialty(),
                        "Chemistry practical ${entry.subjectCode} placed in wrong lab ${entry.roomNumber}",
                    )
                    "21011" -> assertEquals(
                        LabSpecialty.DRAWING,
                        room.effectiveLabSpecialty(),
                        "Engineering Drawing 21011 placed in wrong lab ${entry.roomNumber}",
                    )
                }
            }

            // Full rules validation (exact counts off, since overflow is
            // legitimately unplaced): no hard violation may exist.
            assertEquals(
                emptyList<String>(),
                RoutineGeneratorEngine.validateRoutine(
                    entries = plan.entries,
                    config = RoutineConfig(periodsPerDay = 7, activeSemesters = semSet),
                    books = BtebBooksCatalog.books,
                    teachers = CampusDemoCatalog.demoTeachers,
                    classrooms = CampusDemoCatalog.demoClassrooms,
                    requireExactCounts = false,
                ),
                "Generated plan must pass hard-rules validation for semesters $semSet",
            )

            // 2. Zero teacher, room, and student-group overlaps across all generated slots
            val teacherSlots = HashSet<String>()
            val roomSlots = HashSet<String>()
            val groupSlots = HashSet<String>()
            val groupSubjectTeachers = HashMap<String, String>()

            plan.entries.forEach { e ->
                assertTrue(
                    teacherSlots.add("${e.shift}|${e.day}|${e.periodIndex}|${e.teacherEmail.lowercase()}"),
                    "Teacher double-booked: ${e.teacherName} at ${e.shift} ${e.day} P${e.periodIndex + 1}",
                )
                // The field venue is not a room: any number of field classes
                // may share a slot on different fields.
                if (!RoutineGeneratorEngine.isFieldVenue(e.roomNumber)) {
                    assertTrue(
                        roomSlots.add("${e.shift}|${e.day}|${e.periodIndex}|${e.roomNumber}"),
                        "Room double-booked: ${e.roomNumber} at ${e.shift} ${e.day} P${e.periodIndex + 1}",
                    )
                }
                assertTrue(
                    groupSlots.add("${e.shift}|${e.department}|${e.semester}|${e.group}|${e.day}|${e.periodIndex}"),
                    "Student group double-booked: ${e.department} ${e.semester} ${e.group} at ${e.day} P${e.periodIndex + 1}",
                )
                val gsKey = "${e.shift}|${e.department}|${e.semester}|${e.group}|${e.subjectCode}"
                val prevTeacher = groupSubjectTeachers.putIfAbsent(gsKey, e.teacherEmail.lowercase())
                if (prevTeacher != null) {
                    assertEquals(prevTeacher, e.teacherEmail.lowercase(), "Single-teacher lock violated for $gsKey")
                }
            }
        }
    }

    @Test
    fun slotEditValidationDetectsConflictsCleanly() {
        val entries = listOf(
            RoutineEntry(
                id = "slot_1",
                shift = RoutineRules.SHIFT_1,
                day = "Sunday",
                periodIndex = 0,
                department = "CST",
                semester = "১ম সেমিস্টার",
                group = "Group A",
                subjectCode = "25912",
                subjectTitle = "Physics - I",
                teacherName = "Prof. A",
                teacherEmail = "a@mpi.edu",
                roomNumber = "Physics-Lab-1",
                isPractical = true,
            ),
            RoutineEntry(
                id = "slot_2",
                shift = RoutineRules.SHIFT_1,
                day = "Sunday",
                periodIndex = 2,
                department = "CST",
                semester = "১ম সেমিস্টার",
                group = "Group A",
                subjectCode = "25911",
                subjectTitle = "Mathematics - I",
                teacherName = "Prof. B",
                teacherEmail = "b@mpi.edu",
                roomNumber = "101",
                isPractical = false,
            ),
        )

        val clashes = RoutineGeneratorEngine.validateSlotEdit(
            allEntries = entries,
            editingEntryId = "slot_2",
            targetShift = RoutineRules.SHIFT_1,
            targetDay = "Sunday",
            targetPeriod = 0,
            targetDepartment = "CST",
            targetSemester = "১ম সেমিস্টার",
            targetGroup = "Group A",
            targetTeacherEmail = "a@mpi.edu",
            targetRoomNumber = "Physics-Lab-1",
        )
        assertEquals(3, clashes.size, "Expected teacher, room, and group overlap warnings")

        val noClash = RoutineGeneratorEngine.validateSlotEdit(
            allEntries = entries,
            editingEntryId = "slot_2",
            targetShift = RoutineRules.SHIFT_1,
            targetDay = "Monday",
            targetPeriod = 1,
            targetDepartment = "CST",
            targetSemester = "১ম সেমিস্টার",
            targetGroup = "Group A",
            targetTeacherEmail = "b@mpi.edu",
            targetRoomNumber = "101",
        )
        assertEquals(emptyList(), noClash)
    }

    @Test
    fun localStudentSetupAsksOnlyFourSelections() {
        val steps = profileSetupSteps(UserRole.STUDENT, localOnly = true)
        assertEquals(
            listOf(
                ProfileField.DEPARTMENT,
                ProfileField.SEMESTER,
                ProfileField.SHIFT,
                ProfileField.SECTION,
            ),
            steps.map { it.field },
        )
        assertTrue(steps.all { it.required }, "Every local student step must be mandatory")
    }

    @Test
    fun adminSetupAsksOnlyNameAndPhone() {
        val steps = profileSetupSteps(UserRole.ADMIN)
        assertEquals(
            listOf(ProfileField.NAME, ProfileField.PHONE),
            steps.map { it.field },
        )
    }

    @Test
    fun studentLocalSetupCompletionRequiresAllFourSelections() {
        assertTrue(
            !StudentLocalSetup(department = "CST").isComplete,
            "A partial student setup must not count as complete",
        )
        assertTrue(
            StudentLocalSetup(
                department = "CST",
                semester = "1st Semester",
                shift = RoutineRules.SHIFT_1,
                section = "Group A",
            ).isComplete,
            "All four selections must count as complete",
        )
        val asProfile = StudentLocalSetup(
            department = "CST",
            semester = "1st Semester",
            shift = RoutineRules.SHIFT_1,
            section = "Group A",
        ).toStudentProfile()
        assertEquals("CST", asProfile.department)
        assertEquals("Group A", asProfile.section)
        assertTrue(asProfile.profileSetupComplete)
    }

    @Test
    fun profileSetupStepsAreAllMandatoryWithoutParentFields() {
        val studentSteps = profileSetupSteps(UserRole.STUDENT)
        val teacherSteps = profileSetupSteps(UserRole.TEACHER)
        assertTrue(studentSteps.isNotEmpty(), "Expected student onboarding steps")
        assertTrue(teacherSteps.isNotEmpty(), "Expected teacher onboarding steps")
        assertTrue(studentSteps.all { it.required }, "Every student setup step must be mandatory")
        assertTrue(teacherSteps.all { it.required }, "Every teacher setup step must be mandatory")
        assertTrue(
            ProfileField.entries.none { it.name.contains("FATHER") || it.name.contains("MOTHER") },
            "Parent fields must not exist in ProfileField",
        )
        assertTrue(
            studentSteps.none { it.title.contains("পিতা") || it.title.contains("মাতা") },
            "Parent steps must be omitted from profile setup",
        )
    }

    @Test
    fun facebookDobWheelUtilitiesAndValidationWorkCleanly() {
        assertTrue(isLeapYear(2000))
        assertTrue(isLeapYear(2024))
        assertTrue(!isLeapYear(1900))
        assertEquals(29, daysInMonth(2024, 2))
        assertEquals(28, daysInMonth(2023, 2))
        assertEquals(30, daysInMonth(2025, 4))
        assertEquals(31, daysInMonth(2025, 1))

        assertEquals(Triple(2004, 2, 29), parseIsoDob("2004-02-31"))
        assertEquals("2004-02-29", formatIsoDob(2004, 2, 31))
        assertEquals("2005-08-05", formatIsoDob(2005, 8, 5))

        assertTrue(validateProfileField(ProfileField.NAME, "   ", isBengali = true) != null)
        assertEquals(null, validateProfileField(ProfileField.PHONE, "01712345678", isBengali = false))
        assertTrue(validateProfileField(ProfileField.PHONE, "1234", isBengali = false) != null)
        assertEquals(null, validateProfileField(ProfileField.CONTACT_EMAIL, "student@mpi.edu", isBengali = false))
        assertTrue(validateProfileField(ProfileField.CONTACT_EMAIL, "invalid-email", isBengali = false) != null)
        assertEquals(null, validateProfileField(ProfileField.DOB, "2005-08-15", isBengali = false))
        assertTrue(validateProfileField(ProfileField.DOB, "", isBengali = true) != null)
    }

    @Test
    fun klassRuntimeConfigAcceptsSecretInjectedFields() {
        // No Gemini API key field exists any more: AI runs through Firebase
        // AI Logic + App Check, so no direct key is baked into the APK.
        val prevSiteKey = KlassRuntimeConfig.recaptchaSiteKey
        val prevDb = KlassRuntimeConfig.firestoreDatabaseId
        val prevUpdate = KlassRuntimeConfig.appUpdateUrl
        try {
            KlassRuntimeConfig.recaptchaSiteKey = "site-key-placeholder"
            KlassRuntimeConfig.firestoreDatabaseId = "custom-db"
            KlassRuntimeConfig.appUpdateUrl = "https://example.com/update.json"
            assertEquals("site-key-placeholder", KlassRuntimeConfig.recaptchaSiteKey)
            assertEquals("custom-db", KlassRuntimeConfig.firestoreDatabaseId)
            assertEquals("https://example.com/update.json", KlassRuntimeConfig.appUpdateUrl)
        } finally {
            KlassRuntimeConfig.recaptchaSiteKey = prevSiteKey
            KlassRuntimeConfig.firestoreDatabaseId = prevDb
            KlassRuntimeConfig.appUpdateUrl = prevUpdate
        }
    }
    @Test
    fun klassUpdateUtilsNormalizesUrlsAndVersionsCleanly() {
        assertEquals(
            "https://api.github.com/repos/rofiqmpi/Klass/releases/latest",
            KlassUpdateUtils.normalizeUpdateFeedUrl("https://github.com/rofiqmpi/Klass/releases/latest"),
        )
        assertEquals(
            "https://api.github.com/repos/rofiqmpi/Klass/releases/latest",
            KlassUpdateUtils.normalizeUpdateFeedUrl("https://github.com/rofiqmpi/Klass"),
        )
        assertEquals(
            "https://api.github.com/repos/rofiqmpi/Klass-Releases/releases/latest",
            KlassUpdateUtils.normalizeUpdateFeedUrl("https://github.com/rofiqmpi/Klass-Releases/releases/latest"),
        )
        assertEquals(
            "https://raw.githubusercontent.com/rofiqmpi/Klass/master/update.json",
            KlassUpdateUtils.normalizeUpdateFeedUrl("https://github.com/rofiqmpi/Klass/blob/master/update.json"),
        )
        assertEquals(
            "https://drive.usercontent.google.com/download?id=1AbCdEfGhI&export=download&confirm=t",
            KlassUpdateUtils.normalizeApkDownloadUrl("https://drive.google.com/file/d/1AbCdEfGhI/view?usp=sharing"),
        )
        assertEquals(
            "https://www.dropbox.com/s/xyz/Klass-release.apk?dl=1",
            KlassUpdateUtils.normalizeApkDownloadUrl("https://www.dropbox.com/s/xyz/Klass-release.apk?dl=0"),
        )
        assertTrue(KlassUpdateUtils.compareSemanticVersions("v1.0.2", "1.0.1") > 0)
        assertEquals(0, KlassUpdateUtils.compareSemanticVersions("v1.0.2", "1.0.2"))
        assertTrue(KlassUpdateUtils.compareSemanticVersions("1.0.1", "1.0.2") < 0)
    }
}