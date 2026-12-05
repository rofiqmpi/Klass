package com.mpi.klass

import com.mpi.klass.theme.ThemeMode
import com.mpi.klass.theme.nextThemeMode
import com.mpi.klass.theme.nextThemeModeCycle
import kotlin.test.Test
import kotlin.test.assertEquals

class DayNightSceneTest {

    @Test
    fun nextThemeModeTogglesDayAndNight() {
        assertEquals(ThemeMode.DARK, nextThemeMode(isDark = false))
        assertEquals(ThemeMode.LIGHT, nextThemeMode(isDark = true))
    }

    @Test
    fun nextThemeModeCycleRotatesAcrossAllThreeModes() {
        assertEquals(ThemeMode.DARK, nextThemeModeCycle(ThemeMode.LIGHT))
        assertEquals(ThemeMode.DEFAULT, nextThemeModeCycle(ThemeMode.DARK))
        assertEquals(ThemeMode.LIGHT, nextThemeModeCycle(ThemeMode.DEFAULT))
    }
}
