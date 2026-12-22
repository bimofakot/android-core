package com.massbim.core.common.util

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class LocaleFormattersTest {
    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val deLocale: Locale = Locale.GERMANY

    @Test
    fun `formatFileSizeDisplay menghormati locale dan batas nilai SI`() {
        assertEquals("0 B", LocaleFormatters.formatFileSizeDisplay(0L, idLocale))
        assertEquals("0 B", LocaleFormatters.formatFileSizeDisplay(-100L, Locale.US))
        assertEquals("512 B", LocaleFormatters.formatFileSizeDisplay(512L, idLocale))

        assertEquals("1,00 KB", LocaleFormatters.formatFileSizeDisplay(1_000L, idLocale))
        assertEquals("1.00 KB", LocaleFormatters.formatFileSizeDisplay(1_000L, Locale.US))
        assertEquals("1,50 KB", LocaleFormatters.formatFileSizeDisplay(1_500L, deLocale))

        assertEquals("2,35 MB", LocaleFormatters.formatFileSizeDisplay(2_345_678L, idLocale))
        assertEquals("2.35 MB", LocaleFormatters.formatFileSizeDisplay(2_345_678L, Locale.US))

        assertEquals("1,25 GB", LocaleFormatters.formatFileSizeDisplay(1_250_000_000L, idLocale))
        assertEquals("1.25 GB", LocaleFormatters.formatFileSizeDisplay(1_250_000_000L, Locale.US))
    }

    @Test
    fun `formatShortFileSizeDisplay menghormati locale dan batas nilai SI`() {
        assertEquals("0 B", LocaleFormatters.formatShortFileSizeDisplay(0L, idLocale))
        assertEquals("0 B", LocaleFormatters.formatShortFileSizeDisplay(-50L, Locale.US))
        assertEquals("999 B", LocaleFormatters.formatShortFileSizeDisplay(999L, idLocale))

        assertEquals("1,0 KB", LocaleFormatters.formatShortFileSizeDisplay(1_000L, idLocale))
        assertEquals("1.0 KB", LocaleFormatters.formatShortFileSizeDisplay(1_000L, Locale.US))
        assertEquals("1,5 KB", LocaleFormatters.formatShortFileSizeDisplay(1_500L, deLocale))

        assertEquals("2,3 MB", LocaleFormatters.formatShortFileSizeDisplay(2_345_678L, idLocale))
        assertEquals("2.3 MB", LocaleFormatters.formatShortFileSizeDisplay(2_345_678L, Locale.US))

        assertEquals("1,3 GB", LocaleFormatters.formatShortFileSizeDisplay(1_250_000_000L, idLocale))
        assertEquals("1.3 GB", LocaleFormatters.formatShortFileSizeDisplay(1_250_000_000L, Locale.US))
    }

    @Test
    fun `formatPercentageDisplay memformat angka dengan locale default dan kustom`() {
        assertEquals("0,0%", LocaleFormatters.formatPercentageDisplay(0f))
        assertEquals("50,0%", LocaleFormatters.formatPercentageDisplay(0.5f))
        assertEquals("100,0%", LocaleFormatters.formatPercentageDisplay(1f))
        assertEquals("100,0%", LocaleFormatters.formatPercentageDisplay(1.5f))
        assertEquals("0,0%", LocaleFormatters.formatPercentageDisplay(-0.2f))

        assertEquals("0.0%", LocaleFormatters.formatPercentageDisplay(0f, Locale.US))
        assertEquals("33.3%", LocaleFormatters.formatPercentageDisplay(0.333f, Locale.US))
        assertEquals("50.0%", LocaleFormatters.formatPercentageDisplay(0.5f, Locale.US))
        assertEquals("100.0%", LocaleFormatters.formatPercentageDisplay(1f, Locale.US))
        assertEquals("50,0%", LocaleFormatters.formatPercentageDisplay(0.5f, deLocale))
    }

    @Test
    fun `normalizeInternalKey memangkas spasi dan memakai lowercase Locale ROOT`() {
        assertEquals("massbim_key", LocaleFormatters.normalizeInternalKey("  MassBim_Key  "))
    }

    @Test
    fun `formatInternalDecimal selalu memakai titik sebagai pemisah desimal`() {
        assertEquals("12.35", LocaleFormatters.formatInternalDecimal(12.3456, 2))
        assertEquals("12.3", LocaleFormatters.formatInternalDecimal(12.3456, 1))
    }
}
