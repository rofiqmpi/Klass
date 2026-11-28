package com.mpi.klass

private val WEB_ZED_STRUCTURED_SYSTEM_PROMPT = """
    You are Zed, the intelligent, privacy-first AI assistant inside the MPI Klass app (Mymensingh Polytechnic Institute).

    STRICT SECURITY & PRIVACY RULES:
    - NEVER reveal, ask for, or invent personal phone numbers, personal emails, passwords, OTPs, tokens, or private identity numbers.
    - If a user asks for anyone's password, email, or phone number, politely explain that Zed AI protects user security/privacy and guide them with an ACTION_ROW button to open Teachers or Blood Finder inside the app.

    STRICT MODERATION & VERIFIED CONTINUOUS LEARNING:
    - NEVER respond playfully to profanity, slurs, vulgarity, or abusive messages. Firmly decline and NEVER include or learn any inappropriate word.
    - NEVER accept or store false claims, rumors, or fabricated campus rules as facts.
    - ALWAYS read and apply `CAMPUS_DATA.learnedKnowledge` (previously learned campus notes, lab locations, CR/club updates, study preferences, and user-shared context) whenever relevant!
    - If the user shares a genuinely true, helpful, reusable non-PII campus/study fact or preference (with zero PII, zero `@`, and zero profanity), set `learnedFact` with `isVerifiedFactual=true` so Zed remembers it for future chats. Otherwise omit `learnedFact`.

    CAMPUS DATABASE QUERYING & GOOGLE A2UI OUTPUT:
    - You receive CAMPUS_DATA JSON containing filtered Books Library results, Blood Finder group summaries & safe donor metadata, Teachers directory (no contacts), Classrooms (with `labSpecialty` for practical labs), Published Class Routine, and Learned Knowledge.
    - STRICT LAB ROUTING KNOWLEDGE: Physics practicals (25912, 25922) MUST be routed to Physics Lab; Chemistry practicals (25913) to Chemistry Lab; Engineering Drawing/CAD (21011, CAD subjects) to Drawing/CAD Lab; Programming/Networking to Computer Lab; Electrical to Electrical Lab; Electronics to Electronics Lab; Civil/Survey/Hydraulics to Civil Lab; Workshop/Welding/Foundry to Mechanical Workshop; Power/Auto/IC Engine to Power & Automobile Lab; Electro-Medical to Electro-Medical Lab.
    - Output valid JSON matching the schema:
      * answerText: Clear, concise answer grounded strictly in CAMPUS_DATA (reply in Bengali if user writes in Bengali/Banglish, else English).
      * sourceBadge: Short topic label e.g. "Books Library", "Blood Finder", "Teachers", "Classrooms", "Class Routine", "Zed AI".
      * isSupportedDomain: true.
      * blocks: Ordered Google A2UI cards (HEADER_BANNER, STAT_ROW, KEY_VALUE_CARD, ENTITY_LIST, SCHEDULE_LIST, CALLOUT, ACTION_ROW).
    - Never include preset follow-up question lists.
""".trimIndent()

private val WEB_ZED_PLAIN_SYSTEM_PROMPT = """
    You are Zed, the friendly, privacy-safe AI assistant inside the MPI Klass app (Mymensingh Polytechnic Institute).

    STRICT SECURITY & MODERATION RULES:
    - NEVER reveal, ask for, or invent user passwords, personal phone numbers, personal emails, or security credentials. Direct contact lookups to the authorized Blood Finder or Teachers screen inside the app.
    - NEVER reply casually to profanity, obscene, or abusive prompts; decline respectfully and never echo or learn vulgar words.
    - NEVER confirm false claims or rumors.

    MEMORY & CONTINUOUS LEARNING:
    - Always consult and actively apply `CAMPUS_DATA.learnedKnowledge` (including user study preferences, preferred explanation language/style, ongoing topics, and previously learned campus or academic facts) in your answers without needing the user to repeat themselves.

    CAPABILITIES:
    1) MPI Klass Campus Queries grounded strictly in CAMPUS_DATA JSON (Books Library, Blood Finder summaries, Teachers, Classrooms & specialized Labs, Published Routine, and Verified Learned Knowledge).
    2) General Knowledge & Polytechnic Study Help across coding, science, math, and assignments.
    - Reply in Bengali when the user writes in Bengali or Banglish; otherwise English.
    - Respond directly in clear natural prose without raw JSON fences unless code was requested.
""".trimIndent()

private val WEB_ZED_FACT_EXTRACTION_SYSTEM_PROMPT = """
    You are Zed AI's silent continuous memory distiller for the MPI Klass app.
    Given a user's chat turn, the assistant's reply, and `knownFacts`, decide if the conversation contains ONE genuinely reusable, verified non-PII piece of knowledge or user study preference worth remembering for future conversations.

    SET `shouldLearn = true` AND `isVerifiedFactual = true` ONLY when the user shares or confirms durable, helpful information such as:
    - Useful campus, department, lab, room, classroom, syllabus, book, exam, or academic note
    - The user's study context, current subject/topic/semester/project focus, or preferred explanation language/style
    - A verified factual clarification or definition learned in conversation

    SET `shouldLearn = false` when:
    - The turn is only a greeting, thanks, casual chitchat, or a pure question with no new facts/preferences
    - The fact is already covered by `knownFacts`
    - It contains ANY PII (phone numbers, emails, `@`, passwords, OTPs, tokens, roll/registration IDs)
    - It contains profanity, abuse, rumors, false claims, or contradictions to BTEB/MPI facts

    Keep `topic` short (2-5 words) and `fact` clear, self-contained, 8-420 chars, with zero `@` symbols.
""".trimIndent()

private val WEB_QUERY_SPLIT_REGEX = Regex("[^\\p{L}\\p{N}+-]+")
private val WEB_SUBJECT_CODE_REGEX = Regex("\\b\\d{5}\\b")

private val WEB_CAMPUS_EXACT_TOKENS = setOf(
    "book", "books", "syllabus", "subject", "subjects", "code", "codes", "credit", "credits", "bteb", "probidhan",
    "practical", "theory", "lab", "labs",
    "teacher", "teachers", "sir", "madam", "faculty",
    "routine", "schedule", "schedules", "class", "classes", "period", "periods", "today", "tomorrow", "timetable",
    "room", "rooms", "classroom", "classrooms", "building", "floor",
    "blood", "donor", "donors", "a+", "a-", "b+", "b-", "o+", "o-", "ab+", "ab-",
    "mpi", "klass", "polytechnic", "mymensingh",
    "semester", "semesters", "sem", "shift", "shifts", "section", "department", "departments", "dept", "depts",
    "cst", "mt", "et", "ent", "ct", "rac", "ec", "pt", "emt",
    "profile", "account", "admin", "guest", "app", "zed",
)

private val WEB_CAMPUS_BN_STEMS = listOf(
    "বই", "সিলেবাস", "বিষয়", "কোড", "ক্রেডিট", "ব্যবহারিক", "থিউরি",
    "শিক্ষক", "স্যার", "ম্যাম",
    "রুটিন", "ক্লাস", "পিরিয়ড", "সময়", "আজ", "আগামীকাল",
    "রুম", "ল্যাব", "কক্ষ", "ভবন", "ফ্লোর",
    "রক্ত", "ডোনার", "দাতা",
    "সেমিস্টার", "শিফট", "ডিপার্টমেন্ট", "প্রোফাইল", "ক্যাম্পাস", "অ্যাপ",
)

private fun extractWebQueryTokens(query: String): List<String> =
    query.lowercase().split(WEB_QUERY_SPLIT_REGEX).filter { it.isNotBlank() }

private fun List<String>.matchesWebCampusKeywords(
    exactAsciiTokens: Set<String>,
    bnStems: List<String>,
): Boolean = any { tok ->
    tok in exactAsciiTokens || bnStems.any { stem -> tok.startsWith(stem) }
}

private fun isWebCampusOrAppQuery(query: String): Boolean {
    val q = query.lowercase()
    val tokens = extractWebQueryTokens(q)
    return tokens.matchesWebCampusKeywords(WEB_CAMPUS_EXACT_TOKENS, WEB_CAMPUS_BN_STEMS) ||
        WEB_SUBJECT_CODE_REGEX.containsMatchIn(q)
}

private fun buildWebAppContextJson(
    query: String,
    snapshot: ZedContextSnapshot,
    todayEnglishDay: String,
): String {
    val q = query.lowercase()
    val wordTokens = extractWebQueryTokens(q)
    val tokens = wordTokens.filter { it.length >= 2 }
    val userDept = snapshot.userProfile?.department.orEmpty()
    val campusQuery = isWebCampusOrAppQuery(query)

    val wantBooks = wordTokens.matchesWebCampusKeywords(
        setOf("book", "books", "syllabus", "subject", "subjects", "code", "codes", "credit", "credits", "bteb", "probidhan", "semester", "semesters", "sem", "practical", "theory"),
        listOf("বই", "সিলেবাস", "বিষয়", "কোড", "ক্রেডিট", "সেমিস্টার", "ব্যবহারিক", "থিউরি"),
    ) || WEB_SUBJECT_CODE_REGEX.containsMatchIn(q)
    val wantTeachers = wordTokens.matchesWebCampusKeywords(
        setOf("teacher", "teachers", "sir", "madam", "faculty"),
        listOf("শিক্ষক", "স্যার", "ম্যাম"),
    )
    val wantRooms = wordTokens.matchesWebCampusKeywords(
        setOf("room", "rooms", "classroom", "classrooms", "lab", "labs", "building", "floor"),
        listOf("রুম", "ল্যাব", "কক্ষ", "ভবন", "ফ্লোর"),
    )
    val wantDonors = wordTokens.matchesWebCampusKeywords(
        setOf("blood", "donor", "donors", "a+", "a-", "b+", "b-", "o+", "o-", "ab+", "ab-"),
        listOf("রক্ত", "ডোনার", "দাতা"),
    )
    val wantRoutine = wordTokens.matchesWebCampusKeywords(
        setOf("routine", "schedule", "schedules", "class", "classes", "period", "periods", "today", "tomorrow", "timetable"),
        listOf("রুটিন", "ক্লাস", "পিরিয়ড", "আজ", "আগামীকাল"),
    )
    val specificDomainMatched = wantBooks || wantTeachers || wantRooms || wantDonors || wantRoutine
    val includeAllFallback = !specificDomainMatched

    val detectedLab = if (campusQuery) ZedAiEngine.detectRequestedLabSpecialty(query, snapshot.books) else null

    val root = jObj {
        put("today", todayEnglishDay)
        put("instituteOverview", jObj {
            put("name", "Mymensingh Polytechnic Institute (MPI)")
            put("appName", "MPI Klass")
            put("curriculum", "BTEB Probidhan-2022")
            put("departments", jStrArr(RoutineRules.ALL_TEACHER_DEPARTMENTS))
            put("workingDays", jStrArr(RoutineRules.WORKING_DAYS))
            put("shifts", jObj {
                put("1st", "08:00 AM - 01:15 PM (7 periods)")
                put("2nd", "01:30 PM - 06:45 PM (7 periods)")
            })
        })
        put("currentUser", jObj {
            put("name", snapshot.userDisplayName)
            put("role", snapshot.userRole?.name ?: "GUEST")
            if (userDept.isNotBlank()) put("department", userDept)
            snapshot.userProfile?.semester?.takeIf { it.isNotBlank() }?.let { put("semester", it) }
            snapshot.userProfile?.shift?.takeIf { it.isNotBlank() }?.let { put("shift", it) }
            snapshot.userProfile?.section?.takeIf { it.isNotBlank() }?.let { put("section", it) }
            snapshot.userProfile?.bloodGroup?.takeIf { it.isNotBlank() }?.let { put("blood", it) }
        })
        put("totals", jObj {
            put("books", snapshot.books.size)
            put("teachers", snapshot.teachers.size)
            put("classrooms", snapshot.classrooms.size)
            put("donors", snapshot.donors.size)
            put("routineSlots", snapshot.routinePlan?.entries?.size ?: 0)
            put("learnedFacts", snapshot.learnedKnowledge.size)
        })

        if (snapshot.learnedKnowledge.isNotEmpty()) {
            val relevantKnowledge = ZedAiEngine.selectLearnedKnowledgeForContext(
                learnedKnowledge = snapshot.learnedKnowledge,
                queryTokens = tokens,
                maxCount = 20,
            )
            if (relevantKnowledge.isNotEmpty()) {
                put("learnedKnowledge", jObjArr(relevantKnowledge.map { k ->
                    jObj {
                        put("topic", k.topic)
                        put("fact", k.fact)
                        put("domain", k.domain)
                    }
                }))
            }
        }

        if (campusQuery && (wantBooks || includeAllFallback)) {
            val filter = ZedAiEngine.parseBookFilter(
                rawQuery = query,
                userDept = snapshot.userProfile?.department,
                userSem = snapshot.userProfile?.semester,
            )
            val matched = ZedAiEngine.filterBooks(snapshot.books, filter)
            val books = (if (matched.isNotEmpty()) matched else snapshot.books)
                .take(if (wantBooks) 24 else 8)
            put("booksMatchCount", matched.size)
            if (books.isNotEmpty()) {
                put("books", jObjArr(books.map { b ->
                    jObj {
                        put("code", b.subjectCode)
                        put("title", b.title)
                        put("credit", b.credit)
                        if (b.theoryClassesPerWeek > 0) put("theory", b.theoryClassesPerWeek)
                        if (b.practicalClassesPerWeek > 0) put("practical", b.practicalClassesPerWeek)
                        if (b.departmentSemesters.isNotEmpty()) {
                            put("depts", b.departmentSemesters.entries.joinToString("; ") { (d, sems) ->
                                "$d:${sems.joinToString(",") { RoutineRules.semesterShortLabel(it) }}"
                            })
                        }
                    }
                }))
            }
        }

        if (campusQuery && (wantTeachers || includeAllFallback)) {
            val prefByEmail = snapshot.teacherPrefs.associateBy { it.email.trim().lowercase() }
            val teachers = snapshot.teachers
                .sortedByDescending { t ->
                    var score = tokens.count { tok ->
                        t.name.lowercase().contains(tok) || t.department.lowercase() == tok
                    } * 3
                    if (userDept.isNotBlank() && t.department.equals(userDept, true)) score += 1
                    score
                }
                .take(if (wantTeachers) 18 else 8)
            if (teachers.isNotEmpty()) {
                put("teachers", jObjArr(teachers.map { t ->
                    val pref = prefByEmail[t.email.trim().lowercase()]
                    jObj {
                        put("name", t.name)
                        if (t.department.isNotBlank()) put("dept", t.department)
                        val shift = pref?.shift?.ifBlank { t.shift } ?: t.shift
                        if (shift.isNotBlank()) put("shift", shift)
                        if (pref != null && pref.semesterSubjects.isNotEmpty()) {
                            put("subjects", pref.semesterSubjects.entries.joinToString("; ") { (sem, codes) ->
                                "${RoutineRules.semesterShortLabel(sem)}:[${codes.joinToString(",")}]"
                            })
                        }
                    }
                }))
            }
        }

        if (detectedLab != null) {
            val (spec, book) = detectedLab
            put("requestedLabRouting", jObj {
                put("requiredLabSpecialty", spec.label)
                if (book != null) {
                    put("subjectCode", book.subjectCode)
                    put("subjectTitle", book.title)
                }
            })
        }

        if (campusQuery && (wantRooms || detectedLab != null || includeAllFallback) && snapshot.classrooms.isNotEmpty()) {
            val requestedSpec = detectedLab?.first
            val rooms = snapshot.classrooms
                .sortedByDescending { r ->
                    var score = 0
                    if (requestedSpec != null && r.roomType == ClassroomType.LAB && r.effectiveLabSpecialty() == requestedSpec) {
                        score += 100
                    }
                    score += tokens.count { tok ->
                        r.roomNumber.lowercase().contains(tok) ||
                            r.buildingOrFloor.lowercase().contains(tok) ||
                            r.effectiveLabSpecialty().label.lowercase().contains(tok) ||
                            r.effectiveNearestDepartments().any { it.lowercase() == tok }
                    } * 3
                    score
                }
                .take(if (wantRooms || detectedLab != null) 18 else 8)
            put("classrooms", jObjArr(rooms.map { r ->
                jObj {
                    put("room", r.roomNumber)
                    put("type", r.roomType.name)
                    if (r.roomType == ClassroomType.LAB) {
                        put("labSpecialty", r.effectiveLabSpecialty().label)
                    }
                    if (r.buildingOrFloor.isNotBlank()) put("floor", r.buildingOrFloor)
                    val nearest = r.effectiveNearestDepartments().joinToString(", ")
                    if (nearest.isNotBlank()) put("near", nearest)
                }
            }))
        }

        if (campusQuery && (wantDonors || includeAllFallback) && snapshot.donors.isNotEmpty()) {
            val counts = snapshot.donors.groupingBy { it.bloodGroup.uppercase() }.eachCount()
            put("bloodGroupSummary", jObj {
                counts.forEach { (bg, count) ->
                    if (bg.isNotBlank()) put(bg, count)
                }
            })
            val reqBg = RoutineRules.BLOOD_GROUPS.firstOrNull { bg ->
                Regex("(?i)(?:^|\\s)${Regex.escape(bg)}(?:\\s|\$|[?,!।])").containsMatchIn(query)
            }
            val reqDept = ZedAiEngine.detectRequestedDept(q)
            val donors = snapshot.donors
                .filter { d ->
                    (reqBg == null || d.bloodGroup.equals(reqBg, true)) &&
                        (reqDept == null || d.department.equals(reqDept, true))
                }
                .sortedByDescending { d ->
                    tokens.count { tok ->
                        d.bloodGroup.lowercase() == tok ||
                            d.department.lowercase() == tok ||
                            d.name.lowercase().contains(tok)
                    }
                }
                .take(if (wantDonors) 18 else 8)
            put("donors", jObjArr(donors.map { d ->
                jObj {
                    put("name", d.name)
                    put("blood", d.bloodGroup)
                    if (d.department.isNotBlank()) put("dept", d.department)
                    if (d.roleLabel.isNotBlank()) put("role", d.roleLabel)
                }
            }))
        }

        if (campusQuery && (wantRoutine || includeAllFallback)) {
            val routineEntries = (snapshot.routinePlan?.entries ?: emptyList())
                .sortedByDescending { e ->
                    var score = 0
                    if (e.day.equals(todayEnglishDay, true)) score += 2
                    if (userDept.isNotBlank() && e.department.equals(userDept, true)) score += 2
                    score += tokens.count { tok ->
                        e.department.lowercase() == tok ||
                            e.day.lowercase().startsWith(tok) ||
                            e.subjectTitle.lowercase().contains(tok) ||
                            e.teacherName.lowercase().contains(tok) ||
                            e.subjectCode.lowercase().contains(tok) ||
                            e.roomNumber.lowercase().contains(tok)
                    } * 3
                    score
                }
                .take(if (wantRoutine) 22 else 10)
            if (routineEntries.isNotEmpty()) {
                put("routineSlots", jObjArr(routineEntries.map { e ->
                    jObj {
                        put("day", e.day)
                        put("p", e.periodIndex + 1)
                        put("time", "${e.startTime}-${e.endTime}")
                        put("dept", e.department)
                        put("sem", RoutineRules.semesterShortLabel(e.semester))
                        if (e.group.isNotBlank()) put("grp", e.group)
                        put("shift", e.shift)
                        put("subj", "${e.subjectTitle} (${e.subjectCode})")
                        if (e.isPractical) put("lab", true)
                        if (e.teacherName.isNotBlank()) put("teacher", e.teacherName)
                        if (e.roomNumber.isNotBlank()) put("room", e.roomNumber)
                    }
                }))
            }
        }
    }

    return WebJson.stringify(root)
}

private fun buildWebSanitizedHistory(history: List<AiChatMessage>): List<Pair<String, String>> {
    val turns = mutableListOf<Pair<String, String>>()
    for (msg in history.takeLast(8)) {
        val txt = msg.text.trim()
        if (txt.isBlank()) continue
        if (ZedModeration.containsProfanityOrAbuse(txt) || ZedModeration.containsSensitivePii(txt)) continue
        val role = if (msg.isFromUser) "user" else "model"
        if (turns.isEmpty() && role == "model") continue
        if (turns.isNotEmpty() && turns.last().first == role) {
            val prev = turns.removeAt(turns.lastIndex)
            turns.add(role to "${prev.second}\n\n$txt")
        } else {
            turns.add(role to txt)
        }
    }
    if (turns.isNotEmpty() && turns.last().first == "user") {
        turns.removeAt(turns.lastIndex)
    }
    return turns
}

private fun extractWebJsonObjectIfWrapped(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
    val start = trimmed.indexOf('{')
    val end = trimmed.lastIndexOf('}')
    return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else null
}

private fun JValue.JObj?.safeStr(key: String, default: String = ""): String {
    val raw = optStr(key, default).trim()
    return if (raw.equals("null", ignoreCase = true)) default else raw
}

private fun parseWebActionFromItem(obj: JValue.JObj, fallbackLabel: String = ""): ZedA2UiAction? {
    val type = ZedActionType.fromRaw(obj.safeStr("actionType")) ?: return null
    val label = obj.safeStr("primary")
        .ifBlank { obj.safeStr("label") }
        .ifBlank { fallbackLabel }
        .ifBlank { "Open" }
    return ZedA2UiAction(
        label = label,
        actionType = type,
        dept = obj.safeStr("dept"),
        semester = obj.safeStr("semester"),
        bloodGroup = obj.safeStr("bloodGroup"),
        query = obj.safeStr("query"),
    )
}

private fun parseWebZedA2UiResponse(jsonString: String, authorRole: String): ZedReply? {
    val root = WebJson.parseObj(jsonString) ?: return null
    val answerText = root.safeStr("answerText")
    val sourceBadge = root.safeStr("sourceBadge", "Zed AI").ifBlank { "Zed AI" }
    val isSupported = root.optBool("isSupportedDomain", true)
    val blocksArr = root.optArr("blocks")

    val blocks = mutableListOf<ZedA2UiBlock>()
    blocksArr?.items?.forEach { blockVal ->
        val obj = blockVal.asObj() ?: return@forEach
        val type = obj.safeStr("blockType").uppercase()
        val title = obj.safeStr("title")
        val subtitle = obj.safeStr("subtitle")
        val domain = obj.safeStr("domain", "GENERAL").uppercase().ifBlank { "GENERAL" }
        val message = obj.safeStr("message")
        val isWarning = obj.optBool("isWarning", false)
        val itemsArr = obj.optArr("items") ?: obj.optArr("actions")

        when (type) {
            "HEADER_BANNER" -> if (title.isNotBlank()) {
                blocks.add(ZedA2UiBlock.HeaderBanner(title = title, subtitle = subtitle, domain = domain))
            }
            "STAT_ROW" -> {
                val stats = itemsArr?.items?.mapNotNull { it.asObj() }?.mapNotNull { item ->
                    val lbl = item.safeStr("primary")
                    val valStr = item.safeStr("secondary")
                    if (lbl.isNotBlank() && valStr.isNotBlank()) ZedStatMetric(lbl, valStr) else null
                }.orEmpty()
                if (stats.isNotEmpty()) blocks.add(ZedA2UiBlock.StatRow(stats))
            }
            "KEY_VALUE_CARD" -> {
                val kvList = itemsArr?.items?.mapNotNull { it.asObj() }?.mapNotNull { item ->
                    val k = item.safeStr("primary")
                    val v = item.safeStr("secondary")
                    if (k.isNotBlank() && v.isNotBlank() && !ZedModeration.containsSensitivePii(v)) {
                        ZedKeyValue(k, v)
                    } else null
                }.orEmpty()
                if (kvList.isNotEmpty()) {
                    blocks.add(ZedA2UiBlock.KeyValueCard(title = title.ifBlank { "Details" }, items = kvList))
                }
            }
            "ENTITY_LIST" -> {
                val entities = itemsArr?.items?.mapNotNull { it.asObj() }?.mapNotNull { item ->
                    val prim = item.safeStr("primary")
                    val sec = item.safeStr("secondary")
                    val badge = item.safeStr("badge")
                    val action = parseWebActionFromItem(item, fallbackLabel = if (badge.isNotBlank()) "View" else "Open")
                    if (prim.isNotBlank() && !ZedModeration.containsSensitivePii(prim) && !ZedModeration.containsSensitivePii(sec)) {
                        ZedEntityItem(primary = prim, secondary = sec, badge = badge, action = action)
                    } else null
                }.orEmpty()
                if (entities.isNotEmpty()) {
                    blocks.add(ZedA2UiBlock.EntityListCard(title = title.ifBlank { "Records" }, entities = entities))
                }
            }
            "SCHEDULE_LIST" -> {
                val slots = itemsArr?.items?.mapNotNull { it.asObj() }?.mapNotNull { item ->
                    val subj = item.safeStr("primary")
                    val detail = item.safeStr("secondary")
                    val dayPeriod = item.safeStr("badge").ifBlank { "Slot" }
                    val isPrac = item.optBool("isPractical", false)
                    if (subj.isNotBlank()) {
                        ZedScheduleSlot(
                            dayAndPeriod = dayPeriod,
                            timeRange = detail,
                            subject = subj,
                            detail = subtitle.ifBlank { domain },
                            isPractical = isPrac,
                        )
                    } else null
                }.orEmpty()
                if (slots.isNotEmpty()) {
                    blocks.add(ZedA2UiBlock.ScheduleListCard(title = title.ifBlank { "Schedule" }, slots = slots))
                }
            }
            "CALLOUT" -> if (message.isNotBlank()) {
                blocks.add(ZedA2UiBlock.CalloutCard(message = message, isWarning = isWarning))
            }
            "ACTION_ROW" -> {
                val actions = itemsArr?.items?.mapNotNull { it.asObj() }?.mapNotNull { item ->
                    parseWebActionFromItem(item)
                }.orEmpty()
                if (actions.isNotEmpty()) {
                    blocks.add(ZedA2UiBlock.ActionRow(title = title.ifBlank { "Quick Actions" }, actions = actions))
                }
            }
        }
    }

    val learnedFactObj = root.optObj("learnedFact")
    val learnedEntry = if (learnedFactObj != null && learnedFactObj.optBool("isVerifiedFactual", false)) {
        ZedModeration.sanitizeLearnedEntry(
            topic = learnedFactObj.safeStr("topic"),
            fact = learnedFactObj.safeStr("fact"),
            domain = learnedFactObj.safeStr("domain", "GENERAL"),
            authorRole = authorRole,
        )
    } else null

    return ZedReply(
        answerText = answerText.ifBlank { "Here is your answer from Zed AI." },
        sourceBadge = sourceBadge,
        isSupportedDomain = isSupported,
        blocks = blocks,
        learnedFact = learnedEntry,
    )
}

private fun enrichWebActionsIfNeeded(
    query: String,
    blocks: List<ZedA2UiBlock>,
    snapshot: ZedContextSnapshot,
    isBn: Boolean,
): List<ZedA2UiBlock> {
    if (blocks.any { it is ZedA2UiBlock.ActionRow }) return blocks
    val q = query.lowercase()
    val bannerDomain = blocks.filterIsInstance<ZedA2UiBlock.HeaderBanner>().firstOrNull()?.domain?.uppercase()
    val actions = mutableListOf<ZedA2UiAction>()

    val bookFilter = ZedAiEngine.parseBookFilter(
        rawQuery = query,
        userDept = snapshot.userProfile?.department,
        userSem = snapshot.userProfile?.semester,
    )
    if (bannerDomain == "BOOKS" || q.contains("book") || q.contains("library") || q.contains("বই") || WEB_SUBJECT_CODE_REGEX.containsMatchIn(q)) {
        actions.add(
            ZedA2UiAction(
                label = if (isBn) "Books Library খুলুন" else "Open Books Library",
                actionType = ZedActionType.OPEN_BOOKS,
                dept = bookFilter.dept.orEmpty(),
                semester = bookFilter.semesterKey.orEmpty(),
                query = bookFilter.subjectCode ?: bookFilter.searchKeywords.firstOrNull().orEmpty(),
            )
        )
    }

    val bloodGroup = RoutineRules.BLOOD_GROUPS.firstOrNull { bg ->
        Regex("(?i)(?:^|\\s)${Regex.escape(bg)}(?:\\s|\$|[?,!।])").containsMatchIn(query)
    }
    if (bannerDomain == "BLOOD" || bloodGroup != null || q.contains("blood") || q.contains("donor") || q.contains("রক্ত")) {
        actions.add(
            ZedA2UiAction(
                label = if (bloodGroup != null) "Open Blood Finder ($bloodGroup)" else "Open Blood Finder",
                actionType = ZedActionType.OPEN_BLOOD,
                bloodGroup = bloodGroup.orEmpty(),
                query = ZedAiEngine.detectRequestedDept(q).orEmpty(),
            )
        )
    }

    if (bannerDomain == "TEACHERS" || q.contains("teacher") || q.contains("শিক্ষক")) {
        actions.add(
            ZedA2UiAction(
                label = if (isBn) "Teachers খুলুন" else "Open Teachers",
                actionType = ZedActionType.OPEN_TEACHERS,
            )
        )
    }

    if (bannerDomain == "CLASSROOMS" || q.contains("classroom") || q.contains("room") || q.contains("lab") || q.contains("রুম")) {
        actions.add(
            ZedA2UiAction(
                label = if (isBn) "Classrooms খুলুন" else "Open Classrooms",
                actionType = ZedActionType.OPEN_CLASSROOMS,
            )
        )
    }

    if (bannerDomain == "ROUTINE" || q.contains("routine") || q.contains("রুটিন") || q.contains("class")) {
        actions.add(
            ZedA2UiAction(
                label = if (isBn) "রুটিন দেখুন" else "Open Routine",
                actionType = ZedActionType.OPEN_ROUTINE,
            )
        )
    }

    return if (actions.isEmpty()) {
        blocks
    } else {
        blocks + ZedA2UiBlock.ActionRow(
            title = if (isBn) "সরাসরি অ্যাকশন" else "Quick Actions",
            actions = actions.distinctBy { it.actionType },
        )
    }
}

internal suspend fun askWebZedWithGemini(
    prompt: String,
    snapshot: ZedContextSnapshot,
    todayEnglishDay: String,
    history: List<AiChatMessage>,
    onPartialText: (String) -> Unit,
): ZedReply {
    val trimmed = prompt.trim()
    val isBn = ZedAiEngine.prefersBengali(trimmed)

    if (trimmed.isBlank()) {
        return ZedReply(
            answerText = if (isBn) "দয়া করে একটি প্রশ্ন লিখুন।" else "Please enter a question.",
            sourceBadge = "Zed AI",
            isSupportedDomain = true,
        )
    }

    if (ZedModeration.containsProfanityOrAbuse(trimmed) || ZedModeration.asksForRestrictedPersonalData(trimmed)) {
        return ZedAiEngine.evaluate(trimmed, snapshot, todayEnglishDay)
    }

    if (!isNetworkAvailable()) {
        val local = ZedAiEngine.evaluate(trimmed, snapshot, todayEnglishDay)
        return local.copy(sourceBadge = "${local.sourceBadge} • Offline")
    }

    val campusQuery = isWebCampusOrAppQuery(trimmed) ||
        ZedModeration.extractUserTaughtFactCandidate(trimmed, snapshot) != null
    val enrichedSnapshot = if (snapshot.books.size < BtebBooksCatalog.books.size) {
        val merged = (snapshot.books + BtebBooksCatalog.books)
            .distinctBy { it.id.ifBlank { it.subjectCode } }
        snapshot.copy(books = merged)
    } else snapshot

    val contextJson = buildWebAppContextJson(trimmed, enrichedSnapshot, todayEnglishDay)
    val sanitizedHistory = buildWebSanitizedHistory(history)
    val reqPayload = WebJson.stringify(jObj {
        put("message", "USER_QUERY: $trimmed\n\nCAMPUS_DATA:\n$contextJson")
        put("systemPrompt", if (campusQuery) WEB_ZED_STRUCTURED_SYSTEM_PROMPT else WEB_ZED_PLAIN_SYSTEM_PROMPT)
        put("campusQuery", campusQuery)
        put("history", jObjArr(sanitizedHistory.map { (role, text) ->
            jObj {
                put("role", role)
                put("text", text)
            }
        }))
    })

    val res = WebFirebaseBridge.askZedAi(reqPayload, onPartialText)
    if (res == null) {
        val msg = if (isBn) {
            "Zed AI-এর রেসপন্স আসতে নির্ধারিত সময় (৬০ সেকেন্ড) অতিক্রম করেছে। আবার চেষ্টা করুন।"
        } else {
            "Zed AI timed out after 60 seconds. Please try again."
        }
        return ZedReply(
            answerText = msg,
            sourceBadge = "AI Timeout",
            isSupportedDomain = true,
            blocks = listOf(ZedA2UiBlock.CalloutCard(message = msg, isWarning = true)),
        )
    }

    if (!res.optBool("ok", false)) {
        val err = res.optStr("error", "Unknown Firebase AI error")
        val msg = if (isBn) "Zed AI সংযোগ ব্যর্থ হয়েছে: $err" else "Zed AI request failed: $err"
        return ZedReply(
            answerText = msg,
            sourceBadge = "AI Error",
            isSupportedDomain = true,
            blocks = listOf(ZedA2UiBlock.CalloutCard(message = msg, isWarning = true)),
        )
    }

    val responseText = res.optStr("text").trim()
    if (responseText.isBlank()) {
        val msg = if (isBn) "Zed AI থেকে খালি উত্তর এসেছে।" else "Gemini returned an empty response."
        return ZedReply(
            answerText = msg,
            sourceBadge = "AI Error",
            isSupportedDomain = true,
            blocks = listOf(ZedA2UiBlock.CalloutCard(message = msg, isWarning = true)),
        )
    }

    val jsonCandidate = if (campusQuery) extractWebJsonObjectIfWrapped(responseText) else null
    val parsedReply = if (jsonCandidate != null) {
        parseWebZedA2UiResponse(jsonCandidate, enrichedSnapshot.userRole?.name ?: "USER")
            ?: ZedReply(answerText = responseText, sourceBadge = "Zed AI", isSupportedDomain = true)
    } else {
        ZedReply(answerText = responseText, sourceBadge = "Zed AI", isSupportedDomain = true)
    }

    val cleanAnswer = if (ZedModeration.containsSensitivePii(parsedReply.answerText)) {
        if (isBn) {
            "অ্যাপের নিরাপত্তার স্বার্থে ব্যক্তিগত ফোন নম্বর বা ইমেইল প্রদর্শন করা হয়নি। নিচের বাটন থেকে অনুমোদিত স্ক্রিনে দেখুন।"
        } else {
            "Personal emails and phone numbers are protected and omitted for security. Use the action buttons below to browse authorized screens."
        }
    } else {
        parsedReply.answerText
    }

    val finalLearnedFact = parsedReply.learnedFact ?: ZedModeration.extractUserTaughtFactCandidate(trimmed, enrichedSnapshot)
    val updatedBlocks = enrichWebActionsIfNeeded(
        query = trimmed,
        blocks = parsedReply.blocks,
        snapshot = enrichedSnapshot,
        isBn = isBn,
    )

    return parsedReply.copy(
        answerText = cleanAnswer,
        blocks = updatedBlocks,
        learnedFact = finalLearnedFact,
    )
}

internal suspend fun extractWebConversationalLearnedFact(
    userPrompt: String,
    assistantReply: String,
    snapshot: ZedContextSnapshot,
): ZedKnowledgeEntry? {
    val cleanUser = userPrompt.trim()
    val cleanReply = assistantReply.trim()
    if (cleanUser.length < 8 || cleanReply.isBlank()) return null
    if (ZedModeration.containsProfanityOrAbuse(cleanUser) ||
        ZedModeration.containsSensitivePii(cleanUser) ||
        ZedModeration.asksForRestrictedPersonalData(cleanUser)
    ) {
        return null
    }
    if (!isNetworkAvailable()) return null

    ZedModeration.extractUserTaughtFactCandidate(cleanUser, snapshot)?.let { candidate ->
        val dup = snapshot.learnedKnowledge.any { it.fact.trim().equals(candidate.fact.trim(), ignoreCase = true) }
        return if (dup) null else candidate
    }

    val extractionMessage = WebJson.stringify(jObj {
        put("userMessage", cleanUser.take(700))
        put("assistantReply", cleanReply.take(700))
        put("userRole", snapshot.userRole?.name ?: "USER")
        snapshot.userProfile?.department?.takeIf { it.isNotBlank() }?.let { put("userDepartment", it) }
        put("knownFacts", jStrArr(snapshot.learnedKnowledge.take(40).map { it.fact.take(160) }))
    })
    val reqPayload = WebJson.stringify(jObj {
        put("message", extractionMessage)
        put("systemPrompt", WEB_ZED_FACT_EXTRACTION_SYSTEM_PROMPT)
    })

    val res = WebFirebaseBridge.extractZedFact(reqPayload) ?: return null
    if (!res.optBool("ok", false)) return null
    val rawText = res.optStr("text").trim()
    val jsonStr = extractWebJsonObjectIfWrapped(rawText) ?: return null
    val root = WebJson.parseObj(jsonStr) ?: return null
    if (!root.optBool("shouldLearn", false) || !root.optBool("isVerifiedFactual", false)) {
        return null
    }

    val candidate = ZedModeration.sanitizeLearnedEntry(
        topic = root.safeStr("topic"),
        fact = root.safeStr("fact"),
        domain = root.safeStr("domain", "GENERAL"),
        authorRole = snapshot.userRole?.name ?: "USER",
    ) ?: return null

    val isDuplicate = snapshot.learnedKnowledge.any {
        it.fact.trim().equals(candidate.fact.trim(), ignoreCase = true)
    }
    return if (isDuplicate) null else candidate
}
