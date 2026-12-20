package com.mpi.klass

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.mpi.klass.theme.ThemeMode

class SharedCommonTest {

    @Test
    fun quickFilterFormatsBadgeAndNormalizesGroups() {
        val cstFilter = RoutineQuickFilter(
            semesterKey = "৬ষ্ঠ সেমিস্টার",
            shift = RoutineRules.SHIFT_2,
            department = "CST",
            group = "Group C",
        )
        assertEquals("6/2/CST-A", cstFilter.toBadgeText())
        assertEquals(listOf("Group A", "Group B"), RoutineRules.groupsForDepartment("CST"))
        assertEquals(listOf("Group A", "Group B", "Group C"), RoutineRules.groupsForDepartment("CT"))
        assertEquals(listOf("Group A", "Group B", "Group C"), RoutineRules.groupsForDepartment("ET"))
    }

    @Test
    fun activeActionNotificationsMatchRoleAndPermissionState() {
        val studentActions = PushScheduleMath.activeActionNotificationIds(
            role = UserRole.STUDENT,
            studentProfile = null,
            teacherPref = null,
            publishedPlan = null,
            permissionGranted = false,
        )
        assertTrue("action_complete_profile" in studentActions)
        assertTrue("action_enable_push" in studentActions)

        val guestActions = PushScheduleMath.activeActionNotificationIds(
            role = null,
            studentProfile = null,
            teacherPref = null,
            publishedPlan = null,
            permissionGranted = true,
        )
        assertEquals(listOf("action_guest_signin"), guestActions)
    }

    @Test
    fun validateLoginPasswordChecksStrengthAndSecurityRules() {
        assertEquals(
            "লগইন পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে",
            validateLoginPassword("Ab1@xy", "Ab1@xy"),
        )
        assertEquals(
            "পাসওয়ার্ডে কোনো স্পেস ব্যবহার করা যাবে না",
            validateLoginPassword("Abc 123@!", "Abc 123@!"),
        )
        assertEquals(
            "ইমেইল বা সহজ পাসওয়ার্ডের পরিবর্তে শক্তিশালী পাসওয়ার্ড দিন",
            validateLoginPassword("Rofiq@123", "Rofiq@123", email = "rofiq@gmail.com"),
        )
        assertEquals(
            "পাসওয়ার্ডে অন্তত একটি বড় (A-Z) ও একটি ছোট (a-z) অক্ষর থাকতে হবে",
            validateLoginPassword("abcdef1@!", "abcdef1@!"),
        )
        assertEquals(
            "পাসওয়ার্ডে অন্তত একটি সংখ্যা (0-9) থাকতে হবে",
            validateLoginPassword("Abcdefg@!", "Abcdefg@!"),
        )
        assertEquals(
            "পাসওয়ার্ডে অন্তত একটি বিশেষ চিহ্ন (@, #, $, ! ইত্যাদি) থাকতে হবে",
            validateLoginPassword("Abcdef12", "Abcdef12"),
        )
        assertEquals(
            "উভয় পাসওয়ার্ড একরকম হতে হবে",
            validateLoginPassword("Strong#2026", "Strong#2025"),
        )
        assertEquals(null, validateLoginPassword("Strong#2026", "Strong#2026", email = "rofiq@gmail.com"))

        val strongEval = evaluatePasswordStrength("Strong#2026", email = "rofiq@gmail.com")
        assertTrue(strongEval.isAcceptable)
        assertEquals(PasswordStrengthLevel.STRONG, strongEval.level)

        val weakEval = evaluatePasswordStrength("12345678")
        assertTrue(!weakEval.isAcceptable)
        assertEquals(PasswordStrengthLevel.WEAK, weakEval.level)
    }

    @Test
    fun welcomeButtonLabelsTranslateCleanly() {
        assertEquals("শুরু করুন", AppStrings.registrationBtn(AppLanguage.BENGALI))
        assertEquals("Get Started", AppStrings.registrationBtn(AppLanguage.ENGLISH))
        assertEquals("সাপোর্ট", AppStrings.supportBtn(AppLanguage.BENGALI))
        assertEquals("Support", AppStrings.supportBtn(AppLanguage.ENGLISH))
        assertEquals("লগইন", AppStrings.loginBtn(AppLanguage.BENGALI))
        assertEquals("Login", AppStrings.loginBtn(AppLanguage.ENGLISH))
    }

    @Test
    fun localizedEnglishLabelsTranslateToBengali() {
        assertEquals("সব", AppStrings.translate("All", AppLanguage.BENGALI))
        assertEquals("সম্পর্কে", AppStrings.translate("About", AppLanguage.BENGALI))
        assertEquals("প্রোফাইল এডিট", AppStrings.translate("প্রোফাইল এডিট", AppLanguage.BENGALI))
    }

    @Test
    fun themeLabelsUseProfessionalBilingualNames() {
        assertEquals("লাইট মোড", ThemeMode.LIGHT.getDisplayName())
        assertEquals("ডার্ক মোড", ThemeMode.DARK.getDisplayName())
        assertEquals("সিস্টেম ডিফল্ট", ThemeMode.DEFAULT.getDisplayName())
        assertEquals("Light mode", AppStrings.translate(ThemeMode.LIGHT.getDisplayName(), AppLanguage.ENGLISH))
        assertEquals("Dark mode", AppStrings.translate(ThemeMode.DARK.getDisplayName(), AppLanguage.ENGLISH))
        assertEquals("System default", AppStrings.translate(ThemeMode.DEFAULT.getDisplayName(), AppLanguage.ENGLISH))
    }

    @Test
    fun customKeyboardIncludesRareSymbolsEmojisAndDeletesWholeEmojiTokens() {
        val allSpecial = KlassKeyboardLayouts.specialRow1 +
            KlassKeyboardLayouts.specialRow2 +
            KlassKeyboardLayouts.specialRow3 +
            KlassKeyboardLayouts.specialRow4
        assertTrue("§" in allSpecial)
        assertTrue("◈" in allSpecial)
        assertTrue("❖" in allSpecial)
        assertTrue("⌘" in allSpecial)
        assertTrue("∞" in allSpecial)

        val allEmojis = KlassKeyboardLayouts.emojiRow1 +
            KlassKeyboardLayouts.emojiRow2 +
            KlassKeyboardLayouts.emojiRow3
        assertTrue("🔐" in allEmojis)
        assertTrue("🛡️" in allEmojis)
        assertTrue("⚡" in allEmojis)
        assertTrue("🗝️" in allEmojis)

        // Ensure multi-byte surrogate emojis & variation-selector emojis delete cleanly in one tap
        assertEquals("ab", popLastKeyboardToken("ab🔐"))
        assertEquals("ab", popLastKeyboardToken("ab🛡️"))
        assertEquals("a", popLastKeyboardToken("ab"))
        assertEquals("", popLastKeyboardToken("🗝️"))
        assertEquals("", popLastKeyboardToken(""))
    }

    @Test
    fun passwordCryptoGeneratesSaltedHashesAndVerifiesCorrectly() {
        val saltA = "0123456789abcdef0123456789abcdef"
        val saltB = "fedcba9876543210fedcba9876543210"
        val hashA = PasswordCrypto.pbkdf2HmacSha256("Strong#2026", saltA)
        val hashB = PasswordCrypto.pbkdf2HmacSha256("Strong#2026", saltB)

        assertEquals(64, hashA.length)
        assertTrue(hashA != hashB, "Different salts must produce different hashes")
        assertTrue(PasswordCrypto.verifyPassword("Strong#2026", saltA, hashA))
        assertTrue(PasswordCrypto.verifyPassword("Strong#2026", saltB, hashB))
        assertTrue(!PasswordCrypto.verifyPassword("Wrong#2026", saltA, hashA))
        assertTrue(!PasswordCrypto.verifyPassword("Strong#2026", saltB, hashA))
        assertTrue(!PasswordCrypto.verifyPassword("", saltA, hashA))
        assertTrue(!PasswordCrypto.verifyPassword("Strong#2026", "", hashA))
        assertTrue(!PasswordCrypto.verifyPassword("Strong#2026", saltA, ""))
        assertTrue(!PasswordCrypto.verifyPassword("Strong#2026", saltA, "0".repeat(64)))
    }

    @Test
    fun btebCatalogHasUniqueSubjectsWithExplicitLabData() {
        val books = BtebBooksCatalog.books
        assertEquals(178, books.size)
        assertEquals(178, books.map { it.subjectCode }.distinct().size)
        assertEquals(178, books.map { it.id }.distinct().size)
        assertEquals(352, books.sumOf { it.departmentSemesters.values.sumOf { sems -> sems.size } })
        assertTrue(books.all { it.departmentSemesters.keys.all { d -> d in RoutineRules.TECH_DEPARTMENTS } })
        for (book in books) {
            if (book.practicalClassesPerWeek > 0) {
                assertTrue(book.requiredLabSpecialty() != null, "Missing lab type: ${book.subjectCode}")
                assertTrue(book.practicalBlockPeriods in 1..book.practicalClassesPerWeek)
            } else {
                assertEquals("", book.labSpecialty)
                assertEquals(0, book.practicalBlockPeriods)
            }
        }
        val math2 = books.single { it.subjectCode == "25921" }
        assertEquals(RoutineRules.TECH_DEPARTMENTS.toSet(), math2.departmentSemesters.keys)
        assertEquals("4", math2.creditFor("CST"))
        assertEquals("2", math2.creditFor("EMT"))
    }

    @Test
    fun dataModelsRoundTripCleanFields() {
        val teacher = TeacherSchedulingPref(
            name = "Teacher", department = "CST", shift = RoutineRules.SHIFT_1,
            preferredSubjectCodes = listOf("28511", "28511"),
            maxClassesPerWeek = 18, unavailableTimes = listOf("Sunday:0"),
        )
        assertEquals(listOf("28511"), teacher.effectivePreferredSubjectCodes())
        assertEquals(18, teacher.copy().maxClassesPerWeek)

        val room = ClassroomItem(
            id = "r1", roomNumber = "101", roomType = ClassroomType.LAB,
            labSpecialty = LabSpecialty.COMPUTER.key, capacity = 40,
            shifts = listOf(RoutineRules.SHIFT_1),
        )
        assertEquals(LabSpecialty.COMPUTER, room.effectiveLabSpecialty())

        val plan = RoutinePlan(status = RoutinePlanStatus.PUBLISHED.key)
        assertTrue(plan.isPublished())
        assertEquals(RoutinePlanStatus.DRAFT, RoutinePlan(status = "junk").planStatus())
    }
}
