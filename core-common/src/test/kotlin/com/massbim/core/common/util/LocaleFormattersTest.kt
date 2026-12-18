package com.massbim.core.common.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LocaleFormattersTest {

    @Test
    fun `formatPercentageDisplay memformat angka dengan locale default dan kustom`() {
        assertEquals("50,0%", LocaleFormatters.formatPercentageDisplay(0.5f))
        assertEquals("100,0%", LocaleFormatters.formatPercentageDisplay(1.5f))
        assertEquals("0,0%", LocaleFormatters.formatPercentageDisplay(-0.2f))
        assertEquals("50.0%", LocaleFormatters.formatPercentageDisplay(0.5f, Locale.US))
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
