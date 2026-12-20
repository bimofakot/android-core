package com.massbim.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

public class ThemeModeTest {
    @Test
    public fun `fromKey returns matching ThemeMode for known storage keys`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
    }

    @Test
    public fun `fromKey falls back to SYSTEM for null, empty, blank, or unknown keys`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("   "))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("amoled"))
    }

    @Test
    public fun `fromKey is case sensitive and falls back to SYSTEM`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("Light"))
    }

    @Test
    public fun `storageKey values are unique across all entries`() {
        val keys = ThemeMode.entries.map { it.storageKey }
        assertEquals(keys.size, keys.toSet().size)
    }
}
