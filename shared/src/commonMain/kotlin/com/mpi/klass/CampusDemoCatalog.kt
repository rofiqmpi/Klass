package com.mpi.klass

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Realistic Mymensingh Polytechnic Institute (MPI) campus classrooms, specialized labs,
 * and faculty dataset for full-campus verification and Admin one-tap demo testing.
 */
object CampusDemoCatalog {

    val demoClassrooms: List<ClassroomItem> by lazy {
        val allShifts = listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2)
        val rooms = mutableListOf<ClassroomItem>()

        fun addLab(
            id: String,
            roomNumber: String,
            floor: String,
            specialty: LabSpecialty,
            near: List<String> = emptyList(),
            capacity: Int = 40,
        ) {
            rooms.add(
                ClassroomItem(
                    id = id,
                    roomNumber = roomNumber,
                    buildingOrFloor = floor,
                    roomType = ClassroomType.LAB,
                    department = "ALL",
                    nearestDepartment = near.joinToString(", "),
                    nearestDepartments = near,
                    shifts = allShifts,
                    capacity = capacity,
                    labSpecialty = specialty.key,
                )
            )
        }

        // Non-Tech labs (official site, Non-Tech page: "3 labs: Physics,
        // Chemistry, Mathematics"). One lab per subject, shared by both shifts.
        addLab("demo_lab_physics", "Physics Lab", "Science Building, 1F", LabSpecialty.PHYSICS)
        addLab("demo_lab_chemistry", "Chemistry Lab", "Science Building, 1F", LabSpecialty.CHEMISTRY)
        addLab("demo_lab_math", "Mathematics Lab", "Science Building, 1F", LabSpecialty.GENERAL)

        // No standalone Drawing Lab exists at the institute (no Drawing Lab
        // found on the official site). Engineering Drawing (21011) and CAD
        // subjects use the Civil AutoCAD Lab below, whose specialty is
        // DRAWING (the engine itself maps "cad" to DRAWING).

        // CST: the official site has no CST department page; the only
        // evidenced lab is the generic "Computer Lab" (Wikipedia + a 2024
        // e-GP tender for the Basic Computer Lab). No Software, Network or
        // Hardware lab was found by name — none is invented here. All CST
        // practicals therefore share this one lab.
        addLab("demo_lab_cst_computer", "Computer Lab", "IT & Academic Bldg, 1F", LabSpecialty.COMPUTER, listOf("CST"))

        // Electrical labs (official site, Electrical page: 3 workshops + 3 labs).
        addLab("demo_lab_et_power", "Electrical Power Shop", "Electrical Block, 1F", LabSpecialty.ELECTRICAL, listOf("ET"))
        addLab("demo_lab_et_wiring", "Electrical Wiring Shop", "Electrical Block, 1F", LabSpecialty.ELECTRICAL, listOf("ET"))
        addLab("demo_lab_et_machine", "Electrical Machine Shop", "Electrical Block, 2F", LabSpecialty.ELECTRICAL, listOf("ET"))
        addLab("demo_lab_et_basic", "Basic Electrical Lab", "Electrical Block, 2F", LabSpecialty.ELECTRICAL, listOf("ET"))
        addLab("demo_lab_et_av", "Audio Visual Lab", "Electrical Block, 3F", LabSpecialty.ELECTRICAL, listOf("ET"))
        // Multimedia Lab is shared with Mechanical & Power (official site).
        addLab("demo_lab_et_multimedia", "Multimedia Lab", "Electrical Block, 3F", LabSpecialty.ELECTRICAL, listOf("ET", "MT", "PT"))

        // Electronics labs (official site, Electronics page: 4 named labs).
        addLab("demo_lab_ent_circuit", "Electronics Circuit Lab", "Academic Bldg 3, 2F", LabSpecialty.ELECTRONICS, listOf("ENT"))
        addLab("demo_lab_ent_advanced", "Advanced Electronics Lab", "Academic Bldg 3, 2F", LabSpecialty.ELECTRONICS, listOf("ENT"))
        addLab("demo_lab_ent_microprocessor", "Microprocessor & Digital Electronics Lab", "Academic Bldg 3, 3F", LabSpecialty.ELECTRONICS, listOf("ENT"))
        addLab("demo_lab_ent_microcontroller", "Microcontroller & Digital Electronics Lab", "Academic Bldg 3, 3F", LabSpecialty.ELECTRONICS, listOf("ENT"))

        // Civil labs (official site, Civil page: 4 shops + 2 labs).
        // The AutoCAD Lab carries the DRAWING specialty: it is the room
        // where Engineering Drawing (21011) and CAD subjects are taught.
        addLab("demo_lab_civil_masonry", "Masonry Shop", "Civil Block, 1F", LabSpecialty.CIVIL, listOf("CT"))
        addLab("demo_lab_civil_survey", "Survey Shop", "Civil Block, 1F", LabSpecialty.CIVIL, listOf("CT"))
        addLab("demo_lab_civil_plumbing", "Plumbing Shop", "Civil Block, 2F", LabSpecialty.CIVIL, listOf("CT"))
        addLab("demo_lab_civil_wood", "Wood Shop", "Civil Block, 2F", LabSpecialty.CIVIL, listOf("CT"))
        addLab("demo_lab_civil_soil", "Soil Lab", "Civil Block, 3F", LabSpecialty.CIVIL, listOf("CT"))
        addLab("demo_lab_civil_autocad", "AutoCAD Lab", "Civil Block, 3F", LabSpecialty.DRAWING, listOf("CT"))

        // Mechanical labs (official site, Mechanical page: 5 distinct rooms).
        addLab("demo_lab_mt_material", "Material Testing Lab", "Workshop Complex, G/1F", LabSpecialty.MECHANICAL_WORKSHOP, listOf("MT"))
        addLab("demo_lab_mt_machine", "Machine Shop", "Workshop Complex, G/1F", LabSpecialty.MECHANICAL_WORKSHOP, listOf("MT"))
        addLab("demo_lab_mt_metal", "Metal Shop", "Workshop Complex, G/1F", LabSpecialty.MECHANICAL_WORKSHOP, listOf("MT"))
        addLab("demo_lab_mt_welding", "Welding Shop", "Workshop Complex, 1F", LabSpecialty.MECHANICAL_WORKSHOP, listOf("MT"))
        addLab("demo_lab_mt_foundry", "Foundry Shop", "Workshop Complex, 1F", LabSpecialty.MECHANICAL_WORKSHOP, listOf("MT"))

        // Power labs (official site, Power page: 4 shops/labs).
        addLab("demo_lab_pt_heat", "Heat Engine Lab", "Power Workshop, 1F", LabSpecialty.POWER_AUTO, listOf("PT"))
        addLab("demo_lab_pt_auto", "Automobile Shop", "Power Workshop, 1F", LabSpecialty.POWER_AUTO, listOf("PT"))
        addLab("demo_lab_pt_rac", "RAC Shop", "Power Workshop, 2F", LabSpecialty.POWER_AUTO, listOf("PT"))
        addLab("demo_lab_pt_hydraulics", "Hydraulics Lab", "Power Workshop, 2F", LabSpecialty.POWER_AUTO, listOf("PT"))

        // Electro-Medical: UNVERIFIED placeholder. The official EMT page is
        // empty and no EMT lab name was found in any source — but EMT is a
        // running department (200 seats/shift) whose practicals must happen
        // somewhere. Keep exactly one biomedical lab and rename it when the
        // real name is confirmed; without it, EMT practicals would be routed
        // into Electronics labs.
        addLab("demo_lab_emt_biomedical", "EMT-Biomedical-Lab", "Medical Tech Wing, 1F", LabSpecialty.BIOMEDICAL, listOf("EMT"), 35)

        // No separate general-purpose practical room is listed by the
        // institute; the Non-Tech Mathematics Lab above carries the GENERAL
        // specialty for any unmatched practical subject.

        // Theory Classrooms across Buildings 1-4 (91 rooms for full 7-semester 112-group capacity)
        val theoryAllocation = listOf(
            "CST" to (101..112),
            "CT" to (201..217),
            "ET" to (301..317),
            "MT" to (401..412),
            "PT" to (501..512),
            "ENT" to (601..611),
            "EMT" to (701..710),
        )
        theoryAllocation.forEachIndexed { bIdx, (dept, range) ->
            range.forEach { num ->
                rooms.add(
                    ClassroomItem(
                        id = "demo_th_$num",
                        roomNumber = num.toString(),
                        buildingOrFloor = "Academic Bldg ${(bIdx % 4) + 1}, ${((num % 100) / 4) + 1}F",
                        roomType = ClassroomType.THEORY,
                        department = "ALL",
                        nearestDepartment = dept,
                        nearestDepartments = listOf(dept),
                        shifts = allShifts,
                        capacity = 60,
                    )
                )
            }
        }

        rooms
    }

    /**
     * Generates a complete, conflict-free faculty list across Non-Tech (Physics, Chemistry, Drawing,
     * Math, Humanities) and all 7 technical departments (CST, CT, ET, MT, PT, ENT, EMT) for
     * both shifts so every BTEB Probidhan-2022 subject in BtebBooksCatalog has assigned teachers.
     */
    val demoTeachers: List<TeacherSchedulingPref> by lazy {
        val books = BtebBooksCatalog.books
        val teachers = mutableListOf<TeacherSchedulingPref>()

        fun buildSemMapForCodes(targetCodes: Set<String>): Map<String, List<String>> {
            val map = linkedMapOf<String, MutableSet<String>>()
            for (b in books) {
                if (b.subjectCode !in targetCodes) continue
                for (sems in b.departmentSemesters.values) {
                    for (sem in sems) {
                        val key = RoutineRules.canonicalSemesterKey(sem).ifBlank { sem }
                        map.getOrPut(key) { linkedSetOf() }.add(b.subjectCode)
                    }
                }
            }
            return map.mapValues { it.value.toList() }
        }

        val physicsCodes = setOf("25912", "25922")
        val chemCodes = setOf("25913")
        val drawingCodes = setOf("21011")
        val mathCodes = setOf("25911", "25921", "25931")
        val langHumCodes = setOf("25711", "25712", "25721", "25722", "25811", "25812", "25831", "25841", "25851", "25852", "25853")

        val nonTechSpecs = listOf(
            // Physics (8)
            Triple("physics1", "Dr. Mahfuzur Rahman (Physics)", physicsCodes),
            Triple("physics2", "Sabina Yasmin (Physics)", physicsCodes),
            Triple("physics3", "Tariqul Islam (Physics)", physicsCodes),
            Triple("physics4", "Nusrat Sultana (Physics)", physicsCodes),
            Triple("physics5", "Mahbub Alam (Physics)", physicsCodes),
            Triple("physics6", "Farhana Yeasmin (Physics)", physicsCodes),
            Triple("physics7", "Kamrul Ahsan (Physics)", physicsCodes),
            Triple("physics8", "Monira Khatun (Physics)", physicsCodes),
            // Chemistry (5)
            Triple("chem1", "Nazmul Haque (Chemistry)", chemCodes),
            Triple("chem2", "Farzana Akter (Chemistry)", chemCodes),
            Triple("chem3", "Sajjad Hossain (Chemistry)", chemCodes),
            Triple("chem4", "Ashrafun Nahar (Chemistry)", chemCodes),
            Triple("chem5", "Habibul Bashar (Chemistry)", chemCodes),
            // Drawing (6)
            Triple("draw1", "Engr. Kamrul Hasan (Drawing)", drawingCodes),
            Triple("draw2", "Engr. Mizanur Rahman (Drawing)", drawingCodes),
            Triple("draw3", "Engr. Mahmudul Hasan (Drawing)", drawingCodes),
            Triple("draw4", "Engr. Rashedul Islam (Drawing)", drawingCodes),
            Triple("draw5", "Engr. Tarek Aziz (Drawing)", drawingCodes),
            Triple("draw6", "Engr. Shakhawat Hossain (Drawing)", drawingCodes),
            // Mathematics (12)
            Triple("math1", "Anisur Rahman (Math)", mathCodes),
            Triple("math2", "Nusrat Jahan (Math)", mathCodes),
            Triple("math3", "Rafiqul Islam (Math)", mathCodes),
            Triple("math4", "Kamal Uddin (Math)", mathCodes),
            Triple("math5", "Sirajul Islam (Math)", mathCodes),
            Triple("math6", "Ruksana Begum (Math)", mathCodes),
            Triple("math7", "Enamul Haque (Math)", mathCodes),
            Triple("math8", "Tanjina Akter (Math)", mathCodes),
            Triple("math9", "Saifur Rahman (Math)", mathCodes),
            Triple("math10", "Meherun Nesa (Math)", mathCodes),
            Triple("math11", "Zahirul Islam (Math)", mathCodes),
            Triple("math12", "Al-Amin Hossain (Math)", mathCodes),
            // Humanities & Management (13)
            Triple("hum1", "Selina Begum (Non-Tech)", langHumCodes),
            Triple("hum2", "Mosharraf Hossain (Non-Tech)", langHumCodes),
            Triple("hum3", "Nasrin Akter (Non-Tech)", langHumCodes),
            Triple("hum4", "Zakaria Ahmed (Non-Tech)", langHumCodes),
            Triple("hum5", "Feroza Begum (Non-Tech)", langHumCodes),
            Triple("hum6", "Abul Kalam (Non-Tech)", langHumCodes),
            Triple("hum7", "Shirin Akter (Non-Tech)", langHumCodes),
            Triple("hum8", "Nizamul Haque (Non-Tech)", langHumCodes),
            Triple("hum9", "Rokeya Sultana (Non-Tech)", langHumCodes),
            Triple("hum10", "Sazzadul Karim (Non-Tech)", langHumCodes),
            Triple("hum11", "Tasnim Jahan (Non-Tech)", langHumCodes),
            Triple("hum12", "Rehana Parvin (Non-Tech)", langHumCodes),
            Triple("hum13", "Maksudur Rahman (Non-Tech)", langHumCodes),
        )

        // Full semester->subject map per tech dept (identical for both shifts);
        // kept so the both-shift part-timers below can reuse it.
        val deptFullSemMaps = mutableMapOf<String, Map<String, List<String>>>()

        for (shift in listOf(RoutineRules.SHIFT_1, RoutineRules.SHIFT_2)) {
            val shiftKey = if (shift == RoutineRules.SHIFT_1) "s1" else "s2"
            nonTechSpecs.forEachIndexed { idx, (slug, name, codes) ->
                teachers.add(
                    TeacherSchedulingPref(
                        email = "demo_${slug}_$shiftKey@mpi.edu.bd",
                        name = "$name [${shift.substringBefore(" ")}]",
                        department = "Non-Tech",
                        shift = shift,
                        timePreference = TeacherTimePreference.entries[idx % 3],
                        semesterSubjects = buildSemMapForCodes(codes),
                        schedulingSetupComplete = true,
                    )
                )
            }

            // Technical departments: 12-18 faculty per dept per shift so all 7 semesters stay balanced
            val deptNames = mapOf(
                "CST" to listOf(
                    "Shafiqul Islam", "Taslima Khatun", "Jahangir Alam", "Mehedi Hasan", "Ariful Islam", "Shamima Akter",
                    "Rakibul Hasan", "Naimul Islam", "Sadia Afrin", "Tanvirul Haque", "Foysal Ahmed", "Sabbir Rahman",
                    "Farhan Sadik", "Tarek Mahmud", "Sumona Akter",
                ),
                "CT" to listOf(
                    "Abdur Razzaque", "Habibur Rahman", "Ferdous Ara", "Kamruzzaman", "Masud Rana", "Salma Khatun",
                    "Touhidul Islam", "Nurul Amin", "Sohel Rana", "Mahmudur Rahman", "Elias Kabir", "Jannatul Ferdous",
                    "Monowar Hossain", "Shamim Reza", "Azharul Islam", "Farida Parvin", "Mokhlesur Rahman", "Nasir Uddin",
                    "Rafiqul Hasan", "Sharmin Jahan",
                ),
                "ET" to listOf(
                    "Mostafizur Rahman", "Delwar Hossain", "Sharmin Sultana", "Monirul Islam", "Kawsar Ahmed", "Hasina Begum",
                    "Azizul Haque", "Lutfur Rahman", "Rezaul Haque", "Shamim Ahmed", "Tariqul Alam", "Nasima Akter",
                    "Babul Mia", "Harun-or-Rashid", "Sohag Hossain", "Dilruba Khanam", "Abul Bashar", "Shariful Alam",
                    "Kamal Hossain", "Farzana Yasmin",
                ),
                "MT" to listOf(
                    "Golam Kibria", "Zakir Hossain", "Ashraful Alam", "Nizam Uddin", "Mofazzal Hossain", "Jasim Uddin",
                    "Sadek Ali", "Humayun Kabir", "Mainul Islam", "Rashida Khatun", "Mostafa Kamal", "Jahidul Islam", "Nuruzzaman",
                    "Imran Mahmud",
                ),
                "PT" to listOf(
                    "Badrul Alam", "Saiful Islam", "Rezaul Karim", "Motiur Rahman", "Aminul Islam", "Shahabuddin",
                    "Tofazzal Hossain", "Khairul Bashar", "Shariful Islam", "Asmaul Husna", "Rofiqul Islam", "Belal Hossain", "Mizanur Mia",
                    "Zahid Hasan",
                ),
                "ENT" to listOf(
                    "Shahinur Rahman", "Tahmina Akter", "Khaled Mahmud", "Imran Hossain", "Biplob Hossain", "Moushumi Akter",
                    "Rubel Mia", "Ahsan Habib", "Sumaiya Islam", "Ashikur Rahman", "Laila Begum", "Rashedul Karim",
                    "Sabbir Ahmed", "Nusrat Ferdous",
                ),
                "EMT" to listOf(
                    "Dr. Humayun Kabir", "Roksana Parvin", "Tanvir Ahmed", "Faruk Hossain", "Nadia Islam", "Shoriful Islam",
                    "Sumon Mia", "Dr. Farzana Islam", "Mizanur Chowdhury", "Tania Sultana", "Mahfuzul Haque", "Arifa Khatun",
                ),
            )

            for (dept in RoutineRules.TECH_DEPARTMENTS) {
                val deptBooks = books.filter { b ->
                    b.departmentSemesters.keys.any { RoutineRules.normalizeDepartmentShort(it) == dept } &&
                        b.subjectCode !in physicsCodes &&
                        b.subjectCode !in chemCodes &&
                        b.subjectCode !in drawingCodes &&
                        b.subjectCode !in mathCodes &&
                        b.subjectCode !in langHumCodes
                }
                val faculty = deptNames[dept].orEmpty()
                val semMap = linkedMapOf<String, MutableSet<String>>()
                deptBooks.forEach { b ->
                    b.departmentSemesters.forEach { (d, sems) ->
                        if (RoutineRules.normalizeDepartmentShort(d) == dept) {
                            sems.forEach { sem ->
                                val sk = RoutineRules.canonicalSemesterKey(sem).ifBlank { sem }
                                semMap.getOrPut(sk) { linkedSetOf() }.add(b.subjectCode)
                            }
                        }
                    }
                }
                val fullSemMap = semMap.mapValues { it.value.toList() }
                deptFullSemMaps[dept] = fullSemMap
                faculty.forEachIndexed { idx, fname ->
                    teachers.add(
                        TeacherSchedulingPref(
                            email = "demo_${dept.lowercase()}_${idx + 1}_$shiftKey@mpi.edu.bd",
                            name = "$fname ($dept)",
                            department = dept,
                            shift = shift,
                            timePreference = TeacherTimePreference.entries[idx % 3],
                            semesterSubjects = fullSemMap,
                            schedulingSetupComplete = true,
                        )
                    )
                }
            }
        }

        // Part-time teachers who teach BOTH shifts: a blank shift means the
        // engine matches them for either shift (see findMatchingTeachers).
        // Real staffing has part-timers who are not shift-locked.
        val partTimerNames = mapOf(
            "CST" to listOf("Mominul Haque", "Shahana Akter", "Abu Sayed"),
            "CT" to listOf("Fazlul Karim", "Rina Akter", "Abdul Motaleb"),
            "ET" to listOf("Sahab Uddin", "Lubna Yasmin", "Mahmudul Karim"),
            "MT" to listOf("Abdus Salam", "Nasima Begum", "Enamul Kabir"),
            "PT" to listOf("Abdul Aziz", "Farhana Sultana", "Kamal Pasha"),
            "ENT" to listOf("Toufiq Ahmed", "Shahnaz Parvin", "Imran Chowdhury"),
            "EMT" to listOf("Dr. Selim Reza", "Jahanara Begum", "Aminul Haque"),
        )
        for (dept in RoutineRules.TECH_DEPARTMENTS) {
            val fullSemMap = deptFullSemMaps[dept].orEmpty()
            partTimerNames[dept].orEmpty().forEachIndexed { idx, fname ->
                teachers.add(
                    TeacherSchedulingPref(
                        email = "demo_${dept.lowercase()}_pt${idx + 1}@mpi.edu.bd",
                        name = "$fname ($dept, Part-time)",
                        department = dept,
                        shift = "",
                        timePreference = TeacherTimePreference.ANY,
                        semesterSubjects = fullSemMap,
                        schedulingSetupComplete = true,
                    )
                )
            }
        }
        // Non-Tech part-timers (blank shift): one each for Math, Physics and
        // Humanities — they teach only non-tech subjects (BTEB 257/258/259).
        listOf(
            Triple("demo_nt_math_pt@mpi.edu.bd", "Abdul Mannan (Math)", mathCodes),
            Triple("demo_nt_physics_pt@mpi.edu.bd", "Shamsun Nahar (Physics)", physicsCodes),
            Triple("demo_nt_hum_pt@mpi.edu.bd", "Rokeya Begum (Non-Tech)", langHumCodes),
        ).forEach { (email, name, codes) ->
            teachers.add(
                TeacherSchedulingPref(
                    email = email,
                    name = "$name (Part-time)",
                    department = "Non-Tech",
                    shift = "",
                    timePreference = TeacherTimePreference.ANY,
                    semesterSubjects = buildSemMapForCodes(codes),
                    schedulingSetupComplete = true,
                )
            )
        }
        teachers
    }

    /**
     * Merge Firestore teachers over the demo catalog: the demo teachers are
     * the base so the generator and the Teacher Corner always show full
     * staffing (330 demo teachers); a real Firestore teacher wins when the
     * same email exists in both (matched by lowercase-trimmed email).
     * Read-time merge only — it never writes, deletes or overwrites
     * Firestore data, and demo teachers stay visible until the user deletes
     * the demo data himself. Previously the generator used the demo list
     * only when Firestore was completely empty, so a single real teacher
     * meant the routine was generated with just a handful of teachers.
     */
    fun mergeTeachers(firestoreTeachers: List<TeacherSchedulingPref>): List<TeacherSchedulingPref> {
        val merged = demoTeachers.associateBy { it.email.trim().lowercase() }.toMutableMap()
        firestoreTeachers.forEach { pref ->
            val key = pref.email.trim().lowercase()
            if (key.isNotEmpty()) merged[key] = pref
        }
        return merged.values.toList()
    }

    /** Demo-catalog teacher as a directory row. Demo rows are app-bundled, not Firestore data. */
    fun TeacherSchedulingPref.toDirectoryItem(): TeacherDirectoryItem = TeacherDirectoryItem(
        email = email.trim().lowercase(),
        name = name,
        department = department,
        shift = shift,
        isDemo = true,
    )

    /** Same merge for the Teacher Corner: demo rows as the base, Firestore rows win on email. */
    fun mergeDirectoryTeachers(firestoreTeachers: List<TeacherDirectoryItem>): List<TeacherDirectoryItem> {
        val merged = demoTeachers.map { it.toDirectoryItem() }.associateBy { it.email }.toMutableMap()
        firestoreTeachers.forEach { item ->
            val key = item.email.trim().lowercase()
            if (key.isNotEmpty()) merged[key] = item.copy(email = key)
        }
        return merged.values.toList()
    }

    suspend fun seedDemoCampusToFirestore(): Result<Pair<Int, Int>> = coroutineScope {
        var roomsSaved = 0
        var teachersSaved = 0
        var firstErr: Throwable? = null
        demoClassrooms.chunked(24).forEach { batch ->
            val results = batch.map { room ->
                async { saveClassroomInFirestore(room) }
            }.map { it.await() }
            results.forEach { res ->
                if (res.isSuccess) roomsSaved++ else if (firstErr == null) firstErr = res.exceptionOrNull()
            }
        }
        demoTeachers.chunked(24).forEach { batch ->
            val results = batch.map { teacher ->
                async { saveTeacherSchedulingPrefInFirestore(teacher) }
            }.map { it.await() }
            results.forEach { res ->
                if (res.isSuccess) teachersSaved++ else if (firstErr == null) firstErr = res.exceptionOrNull()
            }
        }
        if (roomsSaved > 0 || teachersSaved > 0) {
            Result.success(roomsSaved to teachersSaved)
        } else {
            Result.failure(firstErr ?: Exception("Failed to seed demo campus data"))
        }
    }
}
