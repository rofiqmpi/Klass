package com.mpi.klass

/**
 * Platform time helpers.
 *
 * These `expect` declarations previously lived at the end of ZedModels.kt,
 * which was deleted with the Blood Finder / AI removal. The `actual`
 * implementations in ZedTime.android.kt and WebActuals.kt (wasmJs) still
 * exist, and the profile date-of-birth picker still calls
 * `currentYearMonthDay()`, so the declarations are restored here.
 */
expect fun currentDayNameEnglish(): String

expect fun currentYearMonthDay(): Triple<Int, Int, Int>
